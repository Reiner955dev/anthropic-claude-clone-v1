const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs/promises");
const os = require("node:os");
const path = require("node:path");
const { inspectApkArchive } = require("../src/worker");

function makeZip(entries) {
  const localParts = [];
  const centralParts = [];
  let offset = 0;
  for (const [name, value] of entries) {
    const filename = Buffer.from(name);
    const data = Buffer.from(value);
    const local = Buffer.alloc(30 + filename.length + data.length);
    local.writeUInt32LE(0x04034b50, 0);
    local.writeUInt16LE(20, 4);
    local.writeUInt16LE(0, 6);
    local.writeUInt16LE(0, 8);
    local.writeUInt32LE(0, 14);
    local.writeUInt32LE(data.length, 18);
    local.writeUInt32LE(data.length, 22);
    local.writeUInt16LE(filename.length, 26);
    local.writeUInt16LE(0, 28);
    filename.copy(local, 30);
    data.copy(local, 30 + filename.length);
    localParts.push(local);

    const central = Buffer.alloc(46 + filename.length);
    central.writeUInt32LE(0x02014b50, 0);
    central.writeUInt16LE(20, 4);
    central.writeUInt16LE(20, 6);
    central.writeUInt16LE(0, 8);
    central.writeUInt16LE(0, 10);
    central.writeUInt32LE(0, 16);
    central.writeUInt32LE(data.length, 20);
    central.writeUInt32LE(data.length, 24);
    central.writeUInt16LE(filename.length, 28);
    central.writeUInt16LE(0, 30);
    central.writeUInt16LE(0, 32);
    central.writeUInt32LE(0, 38);
    central.writeUInt32LE(offset, 42);
    filename.copy(central, 46);
    centralParts.push(central);
    offset += local.length;
  }
  const centralDirectory = Buffer.concat(centralParts);
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0);
  end.writeUInt16LE(entries.length, 8);
  end.writeUInt16LE(entries.length, 10);
  end.writeUInt32LE(centralDirectory.length, 12);
  end.writeUInt32LE(offset, 16);
  return Buffer.concat([...localParts, centralDirectory, end]);
}

async function withArchive(entries, callback) {
  const directory = await fs.mkdtemp(path.join(os.tmpdir(), "orbit-apk-test-"));
  const file = path.join(directory, "sample.apk");
  try {
    await fs.writeFile(file, makeZip(entries));
    await callback(file);
  } finally {
    await fs.rm(directory, { recursive: true, force: true });
  }
}

test("Orbit Shield accepts a ZIP archive containing AndroidManifest.xml", async () => {
  await withArchive([["AndroidManifest.xml", "manifest"], ["classes.dex", "dex"]], async file => {
    const result = await inspectApkArchive(file);
    assert.equal(result.manifestPresent, true);
    assert.equal(result.zipEntries, 2);
  });
});

test("Orbit Shield rejects archives without AndroidManifest.xml", async () => {
  await withArchive([["classes.dex", "dex"]], async file => {
    await assert.rejects(inspectApkArchive(file), /AndroidManifest\.xml is missing/);
  });
});

test("Orbit Shield rejects ZIP entries that attempt path traversal", async () => {
  await withArchive([["AndroidManifest.xml", "manifest"], ["../outside.txt", "bad"]], async file => {
    await assert.rejects(inspectApkArchive(file), /Unsafe archive path|invalid relative path/);
  });
});
