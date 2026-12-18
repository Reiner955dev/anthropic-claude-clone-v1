const test=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs/promises");
const os=require("node:os");
const path=require("node:path");
const crypto=require("node:crypto");
const {validPackageName,safeEqual,sha256File,hasZipHeader}=require("../src/security");
test("validates Android package names",()=>{
  assert.equal(validPackageName("com.orbit.store"),true);
  assert.equal(validPackageName("org.example_app.client"),true);
  assert.equal(validPackageName("com"),false);
  assert.equal(validPackageName("com..bad"),false);
  assert.equal(validPackageName("../bad.apk"),false);
});
test("compares CSRF tokens safely even when lengths differ",()=>{
  assert.equal(safeEqual("abcd","abcd"),true);
  assert.equal(safeEqual("abcd","abce"),false);
  assert.equal(safeEqual("a","longer"),false);
  assert.equal(safeEqual("",""),true);
});
test("calculates SHA-256 and recognizes ZIP file headers",async()=>{
  const dir=await fs.mkdtemp(path.join(os.tmpdir(),"orbit-test-"));
  const file=path.join(dir,"sample.apk");
  try {
    const bytes=Buffer.from([0x50,0x4b,0x03,0x04,0x00]);
    await fs.writeFile(file,bytes);
    assert.equal(await sha256File(file),crypto.createHash("sha256").update(bytes).digest("hex"));
    assert.equal(await hasZipHeader(file),true);
    await fs.writeFile(file,"not an apk");
    assert.equal(await hasZipHeader(file),false);
  } finally { await fs.rm(dir,{recursive:true,force:true}); }
});
