"use strict";

const keyPrefix = "tftrack.v1.";
function read(k, fallback) {
  let str = localStorage.getItem(keyPrefix + k);
  return str === null ? fallback : JSON.parse(str);
}
function save(k, value) {
  localStorage.setItem(keyPrefix + k, JSON.stringify(value));
  return value;
}
const uuid = /^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/i;
const exact = (id) => /^[^#\x00-\x1f\x7f]{1,85}#[0-9]{4}$/u.test(id) && id === id.trim();
const active = (p) => p.fields.removed !== "yes";
const last = (p) => Math.max(0, ...Object.values(p.edits));
const redact = (p) =>
  active(p)
    ? p
    : {
        id: p.id,
        fields: { tag: "Deleted", removed: "yes" },
        edits: { removed: p.edits.removed || Date.now() },
      };
function decode(str) {
  const data = JSON.parse(str),
    ids = new Set();
  function check(ok) {
    if (!ok) throw Error("Invalid TF TRACK backup or incompatible data.");
  }
  check(data?.tftrack === 1 && Array.isArray(data.players));
  return data.players.map(({ id, fields, edits }) => {
    check(
      uuid.test(id) &&
        !ids.has(id.toLowerCase()) &&
        fields?.tag?.trim() &&
        fields.tag.length <= 90 &&
        !fields.tag.includes("\n") &&
        edits &&
        typeof edits === "object",
    );
    ids.add(id.toLowerCase());
    const stamps = {};
    for (const [k, v] of Object.entries(fields)) {
      const log = /^log:\d{13}:[a-f0-9-]{36}$/.test(k);
      check(
        catalog.FIELDS.includes(k) ||
          k === "removed" ||
          k === "photo" ||
          log ||
          /^extra:[^\x00-\x1f\x7f-\x9f]{1,42}$/u.test(k),
      );
      check(typeof v === "string" && v.length <= (k === "photo" ? 20000 : 5000));
      if (log && v) check(/^[1-9]\d{0,3}(\n[\s\S]*)?$/.test(v));
      if (["points", "games"].includes(k)) check(/^\d{0,7}$/.test(v));
      if (Object.hasOwn(edits, k)) {
        check(Number.isSafeInteger(edits[k]) && edits[k] >= 0 && edits[k] <= 32503680000000);
        stamps[k] = edits[k];
      }
    }
    return redact({ id: id.toLowerCase(), fields, edits: stamps });
  });
}
function encode(players) {
  return JSON.stringify({ tftrack: 1, players });
}
function merge(one, two, restore = false) {
  const all = new Map(structuredClone(one).map((p) => [p.id, p]));
  for (const p of two) {
    let a = all.get(p.id);
    if (!a) {
      all.set(p.id, structuredClone(p));
      continue;
    }
    if (restore && !active(a) && active(p)) {
      const revived = structuredClone(p);
      revived.fields.removed = "no";
      revived.edits.removed = Math.max(Date.now(), last(a) + 1);
      all.set(p.id, revived);
      continue;
    }
    for (const [k, v] of Object.entries(p.fields)) {
      const old = a.edits[k] || 0,
        stamp = p.edits[k] || 0;
      if (stamp > old || (stamp === old && v > (a.fields[k] || ""))) {
        a.fields[k] = v;
        a.edits[k] = stamp;
      }
    }
    all.set(a.id, redact(a));
  }
  return [...all.values()];
}
function packed(players) {
  const sorted = (o) =>
    Object.fromEntries(
      Object.keys(o)
        .sort()
        .map((k) => [k, o[k]]),
    );
  return encode(
    players
      .map((p) => ({ id: p.id, fields: sorted(p.fields), edits: sorted(p.edits) }))
      .sort((a, b) => a.id.localeCompare(b.id)),
  );
}
const hex = (b) => Array.from(new Uint8Array(b), (v) => v.toString(16).padStart(2, "0")).join("");
const base64 = (b) => {
  let str = "";
  for (let n = 0; n < b.length; n += 8192) str += String.fromCharCode(...b.subarray(n, n + 8192));
  return btoa(str);
};
const utf = new TextEncoder();
async function keys(code) {
  const digest = (purpose) => crypto.subtle.digest("SHA-256", utf.encode(purpose + ":" + code));
  return {
    key: hex(await digest("room")),
    aes: await crypto.subtle.importKey("raw", await digest("data"), "AES-GCM", false, ["encrypt", "decrypt"]),
  };
}
async function seal(aes, str) {
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const payload = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv }, aes, utf.encode(str)));
  const out = new Uint8Array(12 + payload.length);
  out.set(iv);
  out.set(payload, 12);
  if (out.length > 1048576) throw Error("Room full. Export a backup and remove large photos.");
  return base64(out);
}
async function unseal(aes, encoded) {
  const b = Uint8Array.from(atob(encoded), (c) => c.charCodeAt(0));
  return new TextDecoder().decode(
    await crypto.subtle.decrypt({ name: "AES-GCM", iv: b.slice(0, 12) }, aes, b.slice(12)),
  );
}
async function api(body) {
  let r = await fetch("/api/sync", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
    cache: "no-store",
    signal: AbortSignal.timeout(30000),
  });
  if (!r.ok)
    throw Object.assign(
      Error(
        r.status === 403
          ? "Room code not recognized."
          : r.status === 409
            ? "Another device edited this room. Try again."
            : "Service unavailable. Try again later.",
      ),
      { status: r.status },
    );
  const result = await r.json();
  if (result.error) throw Error(result.error);
  return result;
}
let db = read("players", []),
  room = read("room", ""),
  syncBusy = false,
  syncTimer,
  syncText = "",
  syncCache;
const players = () => db.filter(active);
function persist(list) {
  const checked = decode(encode(list));
  db = save("players", checked);
}
function changePlayer(id, changes) {
  const current = merge(db, read("players", []));
  const p = current.find((p) => p.id === id) || { id: crypto.randomUUID(), fields: {}, edits: {} };
  if (!active(p)) throw Error("This player was deleted. Restore from backup to recover it.");
  const now = Math.max(last(p) + 1, Date.now());
  for (const [key, v] of Object.entries(changes)) {
    let value = v.trim();
    if ((p.fields[key] || "") !== value) {
      p.fields[key] = value;
      p.edits[key] = now;
    }
  }
  if (!id) current.push(p);
  persist(current);
  schedule(1500);
  return p.id;
}
function schedule(delay) {
  clearTimeout(syncTimer);
  const ms = delay ?? read("interval", 2) * 60000;
  if (room && ms > 0)
    syncTimer = setTimeout(() => {
      if (document.hidden) schedule();
      else synchronize();
    }, ms);
}
async function synchronize(manual = false, join = "") {
  const code = join || room;
  if (!code) return;
  if (syncBusy) {
    if (join) throw Error("Sync in progress. Try again.");
    return;
  }
  syncBusy = true;
  let retry = false;
  syncText = "Syncing…";
  updateCloud();
  try {
    const { key, aes } = await keys(code);
    let base = join ? players() : db;
    for (let attempt = 0; attempt < 3; attempt++) {
      if (!join && room !== code) return;
      let same = !join && syncCache?.key === key && syncCache.body === packed(base);
      const remote = await api({ key, ...(same ? { base: syncCache.rev } : {}) });
      let rev = remote.rev;
      if (typeof rev !== "string") throw Error("Invalid server response");
      let merged = base;
      if (!same || rev !== syncCache.rev) {
        const other = remote.data ? decode(await unseal(aes, remote.data)) : [];
        merged = merge(other, base);
        if (!join && room !== code) return;
        if (packed(merged) !== packed(other)) {
          try {
            rev = (await api({ key, base: rev, data: await seal(aes, encode(merged)) })).rev;
          } catch (e) {
            if (e.status === 409 && attempt < 2) continue;
            throw e;
          }
        }
      }
      if (!join && room !== code) return;
      const latest = merge(merged, join ? players() : db);
      retry = packed(latest) !== packed(merged);
      const changed = packed(latest) !== packed(db);
      if (changed) persist(latest);
      if (join) room = save("room", code);
      syncCache = { key, rev, body: packed(merged) };
      syncText = "Synced at " + new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
      if (manual) notify("Roster synced");
      if (changed && !dialog.open && ["roster", "history"].includes(route)) render();
      break;
    }
  } catch (e) {
    syncText = "Pending · " + e.message;
    if (join) throw e;
    if (manual) notify(syncText);
  } finally {
    syncBusy = false;
    updateCloud();
    schedule(retry ? 1500 : undefined);
  }
}
