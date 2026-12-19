"use strict";

const assert = require("node:assert/strict"),
  fs = require("node:fs"),
  vm = require("node:vm"),
  path = require("node:path"),
  { execFileSync } = require("node:child_process");
const dir = fs.mkdtempSync("work/interop-");
const java = process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, "bin", "java") : "java";
const jar = "work/json.jar",
  cp = [jar, dir].join(path.delimiter);
const run = (action) =>
  execFileSync(java, ["-cp", cp, "com.wrakeeb.tftrack.WebInterop", dir, action], { stdio: "inherit" });
const files = (k) => path.join(dir, k);
const get = (k) => fs.readFileSync(files(k), "utf8");
const set = (k, v) => fs.writeFileSync(files(k), v);
async function test() {
  execFileSync(java + "c", [
    "-cp",
    jar,
    "-d",
    dir,
    "source/java/Roster.java",
    "source/java/Cloud.java",
    "tools/WebInterop.java",
  ]);
  const code = crypto.randomUUID().replaceAll("-", "");
  set("test.code", code);
  run("start");
  const source = ["catalog", "storage"]
    .map((n) => fs.readFileSync("service/public/" + n + ".js", "utf8"))
    .join("\n");
  const context = vm.createContext({
    structuredClone,
    crypto,
    AbortSignal,
    TextEncoder,
    TextDecoder,
    clearTimeout,
    setTimeout,
    atob,
    btoa,
    localStorage: { getItem: () => null, setItem() {} },
    updateCloud() {},
    dialog: { open: true },
    notify() {},
  });
  const api = vm.runInContext(
    source + "\n;({decode,encode,keys,seal,unseal,merge,synchronize,changePlayer,players})",
    context,
  );
  const { aes, key } = await api.keys(code);
  assert.equal(key, get("java.address"));
  assert.equal(await api.unseal(aes, get("java.sealed")), get("java.json"));
  const players = api.decode(get("java.json"));
  let conflict = false,
    wrote = false;
  context.fetch = async (url, o) => {
    assert.equal(url, "/api/sync");
    const q = JSON.parse(o.body);
    assert.equal(q.key, key);
    if (q.data) {
      if (!conflict) {
        conflict = true;
        return new Response(null, { status: 409 });
      }
      assert.equal(q.base, "revision2");
      set("web.sealed", q.data);
      wrote = true;
      return Response.json({ rev: "revision3" });
    }
    let data = get("java.sealed");
    if (conflict) {
      let p = structuredClone(players);
      p[0].fields.display = "Alex";
      p[0].edits.display = Date.now();
      data = await api.seal(aes, api.encode(p));
    }
    return Response.json({ rev: conflict ? "revision2" : "revision1", data });
  };
  await api.synchronize(false, code);
  api.changePlayer(players[0].id, { notes: "Updated" });
  await api.synchronize(true);
  assert.ok(conflict && wrote);
  set("web.json", api.encode(api.players()));
  assert.equal(api.players()[0].fields.display, "Alex");
  assert.throws(() => api.decode('{"tftrack":2,"players":[]}'));
  assert.throws(() => api.decode(api.encode([...players, ...players])));
  const old = api.players()[0],
    del = structuredClone(old);
  del.fields.removed = "yes";
  del.edits.removed = Date.now() + 2;
  let tomb = api.merge([old], [del])[0];
  assert.equal(tomb.fields.notes, undefined);
  assert.equal(api.merge([tomb], [old], true)[0].fields.removed, "no");
  run("finish");
  console.log("Passed round trip, conflict retry, independent edits, invalid data, redaction and restore.");
}
test().then(
  () => process.exit(0),
  (err) => {
    console.error(err);
    process.exit(1);
  },
);
