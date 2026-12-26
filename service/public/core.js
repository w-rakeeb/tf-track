"use strict";

const $ = (s, scope = document) => scope.querySelector(s),
  $$ = (s, scope = document) => Array.from(scope.querySelectorAll(s));
const main = $("main"),
  dialog = $("dialog"),
  actions = {},
  changes = {};
const esc = (v) =>
  String(v ?? "").replace(
    /[&<>"']/g,
    (k) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[k],
  );
const icon = (name, size = 18) =>
  name
    ? `<svg width="${size}" height="${size}" aria-hidden="true" class="ico"><use href="/assets/icons.svg#${name}"/></svg>`
    : "";
const num = (n) => Number(n).toLocaleString("en-US");
const btn = (a, label, ico = "", v = "", cls = "") =>
  `<button type="button" class="${cls}" data-do="${a}" data-v="${esc(v)}">${icon(ico)}${esc(label)}</button>`;
const ib = (a, label, ico, v = "", cls = "") =>
  `<button type="button" title="${esc(label)}" aria-label="${esc(label)}" class="ib ${cls}" data-do="${a}" data-v="${esc(v)}">${icon(ico)}</button>`;
const input = (label, name, value = "", ph = "", attrs = "") =>
  `<label>${esc(label)}<input name="${name}" value="${esc(value)}" placeholder="${esc(ph)}" autocomplete="off" ${attrs}></label>`;
const opts = (values, v) =>
  values
    .map((x) => {
      let [id, t] = Array.isArray(x) ? x : [x, x];
      return `<option value="${esc(id)}" ${String(id) === String(v) ? "selected" : ""}>${esc(t)}</option>`;
    })
    .join("");
const select = (label, k, values, v, cls = "") =>
  `<span class="select ${cls}"><select aria-label="${esc(label)}" name="${k}" data-change="${k}">${opts(values, v)}</select>${icon("chevron-down", 15)}</span>`;
const link = (url, text, ico = "external-link") =>
  `<a class="button" target="_blank" rel="noreferrer" href="${esc(url)}">${icon(ico)}${esc(text)}</a>`;
const empty = (title, desc = "", act = "") =>
  `<div class="empty"><h2>${esc(title)}</h2>${desc ? `<p>${esc(desc)}</p>` : ""}${act}</div>`;
const tag = (s, cls = "") => `<span class="tag ${cls}">${esc(s)}</span>`;
const searchBox = (title, q = "") =>
  `<label class="search">${icon("search")}<input type="search" id="filter" placeholder="${esc(title)}" aria-label="${esc(title)}" value="${esc(q)}"><kbd>/</kbd></label>`;
let timer,
  route = "",
  ticket = 0;
const profile = () => read("profile", {});
function notify(str) {
  let t = $("#toast");
  if (dialog.open) {
    const note = $(".error", dialog);
    if (note) {
      note.hidden = false;
      note.textContent = str;
      note.scrollIntoView({ block: "nearest" });
    }
  }
  t.textContent = str;
  t.classList.add("open");
  clearTimeout(timer);
  timer = setTimeout(() => t.classList.remove("open"), 4000);
}
function modal(title, body, ok = "", onDone = null, wide = false) {
  dialog.className = wide ? "wide" : "";
  dialog.innerHTML = `<form><div class="dialogtop"><h2>${esc(title)}</h2>${ib("close", "Close", "x")}</div><div class="flow content">${body}<p class="error" role="alert" hidden></p></div>${ok ? `<div class="dialogend">${btn("close", "Cancel")}<button class="primary" type="submit">${esc(ok)}</button></div>` : ""}</form>`;
  const f = $("form", dialog);
  f.onsubmit = async (e) => {
    e.preventDefault();
    if (!onDone || f.dataset.busy) return;
    let error = $(".error", f),
      submit = $("button[type=submit]", f);
    error.hidden = true;
    f.dataset.busy = "1";
    if (submit) submit.disabled = true;
    try {
      const v = Object.fromEntries(new FormData(f));
      let res = await onDone(v, f);
      if (res !== false && f.isConnected) dialog.close();
    } catch (err) {
      error.hidden = false;
      error.textContent = err.message;
      error.scrollIntoView({ block: "nearest" });
    } finally {
      delete f.dataset.busy;
      if (submit) submit.disabled = false;
    }
  };
  if (!dialog.open) dialog.showModal();
  dialog.scrollTop = 0;
  const field = $("input:not([type=checkbox]):not([type=file])", dialog);
  if (field && innerWidth > 700) field.focus({ preventScroll: true });
  return f;
}
dialog.onclick = (e) => {
  if (e.target === dialog && e.clientX >= 0) {
    let r = dialog.getBoundingClientRect();
    if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom)
      dialog.close();
  }
};
const confirmDo = (title, text, ok, fn) => modal(title, `<p>${esc(text)}</p>`, ok, fn);
actions.close = () => dialog.close();
async function copy(value) {
  try {
    await navigator.clipboard.writeText(value);
    notify("Copied to clipboard");
  } catch {
    modal("Copy", `<textarea readonly>${esc(value)}</textarea>`);
    $("textarea", dialog).select();
  }
}
function download(blob, name) {
  const a = document.createElement("a");
  a.download = name;
  a.href = URL.createObjectURL(blob);
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 30000);
}
function sharePng(canvas, name, share = false) {
  canvas.toBlob(async (b) => {
    if (!b) return notify("Could not create image");
    const files = [new File([b], name, { type: "image/png" })];
    if (share && navigator.canShare?.({ files })) {
      try {
        await navigator.share({ files });
        return;
      } catch (e) {
        if (e.name === "AbortError") return;
      }
    }
    if (share && window.ClipboardItem && navigator.clipboard?.write) {
      try {
        await navigator.clipboard.write([new ClipboardItem({ "image/png": b })]);
        notify("Image copied. Paste it into chat.");
        return;
      } catch {}
    }
    download(b, name);
  }, "image/png");
}
document.addEventListener("click", async (e) => {
  const b = e.target.closest("[data-do]");
  if (!b || b.disabled) return;
  try {
    await actions[b.dataset.do](b.dataset.v, b);
  } catch (err) {
    notify(err.message);
  }
});
document.addEventListener("change", (e) => {
  const c = e.target;
  if (c.dataset.change) changes[c.dataset.change]?.(c.value, c);
});
document.addEventListener("keydown", (e) => {
  if (dialog.open || e.target.matches("input, textarea,select")) return;
  if (e.key === "/" || (e.key === "k" && (e.ctrlKey || e.metaKey))) {
    e.preventDefault();
    if ($("#filter")) $("#filter").focus();
    else go("players");
  }
});
const navItems = [
  ["leaderboard", "Leaderboard", "trophy"],
  ["roster", "Roster", "users"],
  ["history", "History", "history"],
  ["teams", "Teams", "shield"],
  ["studio", "Card Studio", "id-card"],
  ["more", "More", "menu"],
];
const boardTabs = [
  ["leaderboard", "Standings", "chart-no-axes-column"],
  ["players", "Players", "user-round"],
  ["clubs", "Clubs", "shield"],
  ["compare", "Compare", "git-compare-arrows"],
  ["favorites", "Favorites", "star"],
  ["stats", "Stats", "trending-up"],
];
const boardRoute = () => boardTabs.some((t) => t[0] === route);
function go(url) {
  dialog.close();
  if (location.hash === "#" + url) render();
  else location.hash = url;
}
actions.go = go;
function navLink([k, label, i], active) {
  return `<a href="#${k}" ${active === k ? 'aria-current="page"' : ""}>${icon(i, 17)}${esc(label)}</a>`;
}
function header() {
  const active = boardRoute() ? "leaderboard" : route;
  $("header").innerHTML =
    `<div class="wrap top"><a href="#leaderboard" class="brand"><img src="/assets/tf.svg" width="36" height="36" alt="">TF TRACK</a><nav>${navItems.map((t) => navLink(t, active)).join("")}</nav><div class="row tools">${ib("sync", "Roster sync", "cloud")}${ib("go", "Settings", "settings", "settings")}${ib("go", profile().id || "My profile", "circle-user-round", "profile")}</div></div>`;
  $("#mobile").innerHTML = navItems
    .filter((t) => !["teams", "studio"].includes(t[0]))
    .map(([k, label, i]) =>
      navLink(
        [k, k === "leaderboard" ? "Ranks" : label, i],
        ["teams", "studio"].includes(active) ? "more" : active,
      ),
    )
    .join("");
  updateCloud();
}
function updateCloud() {
  const b = $("[data-do=sync]");
  if (!b) return;
  b.innerHTML = icon(syncBusy ? "refresh-cw" : room ? "cloud-check" : "cloud");
  b.title = room ? syncText || "Shared roster" : "Connect a roster";
  b.classList.toggle("spin", syncBusy);
  if ($("#syncText")) $("#syncText").textContent = syncText || "Ready";
}
function poster(title, controls = "", small = false) {
  return `<section class="poster ${small ? "small" : ""}"><div class="wrap art"><div class="heroText"><h1>${esc(title)}</h1><div class="row heroInputs">${controls}</div></div><img class="pose" src="/assets/champion.webp" alt="" fetchpriority="high">${small ? "" : '<div class="podium" id="podium"></div>'}</div></section>`;
}
function page(title, content, controls = "") {
  main.innerHTML = poster(title, controls, true) + `<div class="wrap page">${content}</div>`;
}
const fontNames = ["geist", "cal_sans", "inter", "manrope", "outfit", "spacegrotesk", "saira"];
const accents = ["Arena", "Cashout", "Glacier", "Orchid", "Graphite", "Mint"];
function appearance() {
  const i = read("accent", 0),
    light = read("theme", "dark") === "light";
  let root = document.documentElement;
  root.classList.toggle("light", light);
  root.classList.toggle("saira", +read("font", 6) === 6);
  const color = (
    light
      ? ["#cf1d3c", "#945000", "#005cbb", "#7537be", "#434950", "#00684e"]
      : ["#ff536f", "#ffc238", "#63b6ff", "#bf99ff", "#d2d6e1", "#57e5b4"]
  )[i];
  root.style.setProperty("--signal", color);
  root.style.setProperty("--accent", i === 0 ? "#cf1939" : color);
  root.style.setProperty("--on", i === 0 || light ? "white" : "#141217");
  root.style.setProperty("--font", fontNames[read("font", 6)]);
}
