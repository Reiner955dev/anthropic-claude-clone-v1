require("dotenv").config();
const fs=require("node:fs");
const fsp=require("node:fs/promises");
const os=require("node:os");
const path=require("node:path");
const net=require("node:net");
const crypto=require("node:crypto");
const {Pool}=require("pg");
const yauzl=require("yauzl");
const {S3Client,GetObjectCommand}=require("@aws-sdk/client-s3");
const {sha256File,hasZipHeader}=require("./security");
const pool=new Pool({connectionString:process.env.DATABASE_URL,max:4});
const s3=new S3Client({region:process.env.S3_REGION,endpoint:process.env.S3_ENDPOINT||undefined,forcePathStyle:Boolean(process.env.S3_ENDPOINT),credentials:{accessKeyId:process.env.S3_ACCESS_KEY_ID,secretAccessKey:process.env.S3_SECRET_ACCESS_KEY}});
const sleep=ms=>new Promise(resolve=>setTimeout(resolve,ms));
async function streamToFile(stream,destination){
  await new Promise((resolve,reject)=>{
    const out=fs.createWriteStream(destination,{flags:"wx",mode:0o600});
    stream.pipe(out);stream.on("error",reject);out.on("error",reject);out.on("finish",resolve);
  });
}
async function inspectApkArchive(file){
  if(!(await hasZipHeader(file))) throw new Error("File does not have a ZIP/APK header");
  return new Promise((resolve,reject)=>{
    yauzl.open(file,{lazyEntries:true,autoClose:true,validateEntrySizes:true,strictFileNames:true},(error,zip)=>{
      if(error)return reject(error);
      let entries=0,totalExpanded=0,manifest=false,settled=false;
      const fail=err=>{if(!settled){settled=true;try{zip.close();}catch(_){}reject(err);}};
      zip.on("error",fail);
      zip.on("entry",entry=>{
        entries++;totalExpanded+=entry.uncompressedSize||0;
        if(entry.fileName==="AndroidManifest.xml")manifest=true;
        if(entry.fileName.startsWith("/")||entry.fileName.split("/").includes(".."))return fail(new Error("Unsafe archive path"));
        if(entries>10000||totalExpanded>1024*1024*1024)return fail(new Error("APK archive exceeds inspection limits"));
        zip.readEntry();
      });
      zip.on("end",()=>{
        if(settled)return;settled=true;
        if(!manifest)return reject(new Error("AndroidManifest.xml is missing"));
        resolve({zipEntries:entries,expandedBytes:totalExpanded,manifestPresent:true});
      });
      zip.readEntry();
    });
  });
}
async function scanWithClamAv(file){
  const host=process.env.CLAMAV_HOST||"127.0.0.1",port=Number(process.env.CLAMAV_PORT||3310);
  return new Promise((resolve,reject)=>{
    const socket=net.createConnection({host,port});let response="";
    socket.setTimeout(120000);
    socket.on("connect",()=>{
      socket.write("zINSTREAM\0");
      const input=fs.createReadStream(file);
      input.on("data",chunk=>{
        const len=Buffer.alloc(4);len.writeUInt32BE(chunk.length);
        if(!socket.write(Buffer.concat([len,chunk]))){input.pause();socket.once("drain",()=>input.resume());}
      });
      input.on("end",()=>socket.write(Buffer.alloc(4)));
      input.on("error",reject);
    });
    socket.on("data",data=>response+=data.toString("utf8"));
    socket.on("end",()=>{
      if(response.includes("FOUND"))resolve({clean:false,engine:"ClamAV",result:response.trim()});
      else if(response.includes("OK"))resolve({clean:true,engine:"ClamAV",result:response.trim()});
      else reject(new Error("Unexpected ClamAV response: "+response));
    });
    socket.on("timeout",()=>{socket.destroy();reject(new Error("ClamAV timeout"));});
    socket.on("error",reject);
  });
}
async function processOne(row){
  const temp=path.join(os.tmpdir(),"orbit-"+crypto.randomUUID()+".apk");
  let stage="download";
  try{
    const object=await s3.send(new GetObjectCommand({Bucket:process.env.S3_BUCKET,Key:row.object_key}));
    await streamToFile(object.Body,temp);
    stage="archive";
    const archive=await inspectApkArchive(temp);
    stage="antivirus";
    const hash=await sha256File(temp);
    const scan=await scanWithClamAv(temp);
    const scanStatus=scan.clean?"clean":"detected";
    const reviewStatus=scan.clean?"pending_review":"rejected";
    await pool.query("UPDATE app_versions SET sha256=$1,scan_status=$2,review_status=$3,scan_report=$4::jsonb WHERE id=$5",[hash,scanStatus,reviewStatus,JSON.stringify({...archive,...scan,completedAt:new Date().toISOString(),automatedScanIsNotAGuarantee:true}),row.id]);
    console.log("Scanned version",row.id,scanStatus);
  }catch(err){
    const message=String(err.message||"Scanner unavailable").slice(0,300);
    if(stage==="archive"){
      await pool.query(
        "UPDATE app_versions SET scan_status='error',review_status='rejected',scan_report=scan_report || $1::jsonb WHERE id=$2",
        [JSON.stringify({error:message,invalidArchive:true,completedAt:new Date().toISOString()}),row.id]
      );
      console.error("Rejected invalid APK archive",row.id,message);
    }else{
      const attempts=Number(row.scan_report?.attempts||0)+1;
      const terminal=attempts>=5;
      const retryAfter=new Date(Date.now()+Math.min(300,15*Math.pow(2,attempts-1))*1000).toISOString();
      await pool.query(
        "UPDATE app_versions SET scan_status=$1,review_status='quarantined',scan_report=scan_report || $2::jsonb WHERE id=$3",
        [terminal?"unavailable":"queued",JSON.stringify({error:message,attempts,retryAfter,requiresManualReview:true}),row.id]
      );
      console.error("Scan unavailable for",row.id,"attempt",attempts,message);
    }
  }finally{await fsp.unlink(temp).catch(()=>{});}
}
async function main(){
  if(!process.env.DATABASE_URL||!process.env.S3_BUCKET||!process.env.S3_ACCESS_KEY_ID||!process.env.S3_SECRET_ACCESS_KEY)throw new Error("Worker storage/database configuration is incomplete");
  console.log("Orbit Shield worker started; untrusted APKs are never executed.");
  for(;;){
    try{
      await pool.query("UPDATE app_versions SET scan_status='queued',scan_report=scan_report || jsonb_build_object('requeuedAt',now()) WHERE scan_status='processing' AND (scan_report->>'startedAt')::timestamptz < now() - interval '20 minutes'");
      const result=await pool.query("WITH next_job AS (SELECT id FROM app_versions WHERE review_status='quarantined' AND scan_status='queued' AND (scan_report->>'retryAfter' IS NULL OR (scan_report->>'retryAfter')::timestamptz <= now()) ORDER BY created_at LIMIT 1 FOR UPDATE SKIP LOCKED) UPDATE app_versions v SET scan_status='processing',scan_report=scan_report || jsonb_build_object('startedAt',now()) FROM next_job WHERE v.id=next_job.id RETURNING v.id,v.object_key,v.scan_report");
      if(result.rowCount)await processOne(result.rows[0]);else await sleep(5000);
    }catch(err){console.error("Worker loop error:",err.message);await sleep(8000);}
  }
}
if(require.main===module)main().catch(err=>{console.error(err);process.exit(1);});
module.exports={inspectApkArchive,scanWithClamAv};
