"use strict";

const assert = require("node:assert/strict");
const path = require("node:path");
const fs = require("node:fs");
const vm = require("node:vm");
const root = path.resolve(__dirname, "..");
const dir = path.join(root, "service/public/scan");
const bytes = (file) => fs.readFileSync(path.join(dir, file));
const script = (file) => bytes(file).toString("utf8");
let output;
const context = vm.createContext({
  TesseractCore: require(path.join(dir, "tesseract-core-lstm.js")),
  self: {
    postMessage(msg) {
      output = msg;
    },
  },
});
vm.runInContext(script("scan.js"), context, { filename: "scan.js" });
vm.runInContext(script("recognize.js"), context, { filename: "recognize.js" });
function pair(...labels) {
  const result = context.discordPair([
    labels.map((value, i) => ({ value, x: 10, y: 12 + i * 32, h: i ? 18 : 24, conf: 96 })),
  ]);
  return [result.name, result.username];
}
assert.deepEqual(pair("Orbit Prime", "@orbit.prime_27"), ["Orbit Prime", "orbit.prime_27"]);
assert.deepEqual(pair("FrostByte", "frost_byte « he/him"), ["FrostByte", "frost_byte"]);
assert.deepEqual(pair("Nova", "nova . rush • they/them"), ["Nova", "nova.rush"]);
for (const dot of ["•", "*", "+", "·", "●", "«"]) {
  assert.deepEqual(pair("Nova // Sky's duo ©", "nova.sun_22 " + dot + " Lens 35 mm", "CREW", "Message"),
    ["Nova // Sky's duo", "nova.sun_22"]);
}
assert.deepEqual(pair("A+B", "@orbit_0"), ["A+B", "orbit_0"]);
assert.deepEqual(pair("Blue", "blue.fox", "CLUB"), ["Blue", "blue.fox"]);
assert.deepEqual(pair("星の子", "star.name"), ["星の子", "star.name"]);
for (const lines of [
  ["Display only"],
  ["Roles", "Member Since"],
  ["About Me", "online"],
  ["Orbit Prime", "invalid..handle"],
])
  assert.deepEqual(pair(...lines), ["", ""]);
const bundle = { wasm: bytes("tesseract-core-lstm.wasm"), model: bytes("eng.traineddata") };
async function test() {
  const image = fs.readFileSync(path.join(__dirname, "fixtures", "discord-sample.png"));
  for (let id = 1; id <= 2; id++) {
    await context.self.onmessage({ data: { id, images: [image], bundle: id === 1 ? bundle : undefined } });
    assert.equal(output.id, id);
    assert.equal(output.error, undefined);
    const result = context.discordPair(output.results);
    assert.equal(result.name, "Orbit Prime");
    assert.equal(result.username, "orbit.prime_27");
  }
  console.log("PASS  Bundled OCR, repeated scans, display order, pronoun separators and invalid handles");
}
test().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
