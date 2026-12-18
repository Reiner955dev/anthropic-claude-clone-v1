const crypto = require("node:crypto");
const fs = require("node:fs");
function validPackageName(value) { return typeof value === "string" && /^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$/.test(value); }
function safeEqual(a,b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  const left=Buffer.from(a), right=Buffer.from(b);
  return left.length===right.length && crypto.timingSafeEqual(left,right);
}
async function sha256File(file) {
  const hash=crypto.createHash("sha256");
  await new Promise((resolve,reject)=>fs.createReadStream(file).on("data",chunk=>hash.update(chunk)).on("end",resolve).on("error",reject));
  return hash.digest("hex");
}
async function hasZipHeader(file) {
  const handle=await fs.promises.open(file,"r");
  try { const bytes=Buffer.alloc(4); const result=await handle.read(bytes,0,4,0);
    return result.bytesRead===4 && bytes[0]===0x50 && bytes[1]===0x4b &&
      ((bytes[2]===0x03&&bytes[3]===0x04)||(bytes[2]===0x05&&bytes[3]===0x06)||(bytes[2]===0x07&&bytes[3]===0x08));
  } finally { await handle.close(); }
}
module.exports={validPackageName,safeEqual,sha256File,hasZipHeader};
