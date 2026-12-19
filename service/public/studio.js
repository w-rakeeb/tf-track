"use strict";

const inks = ["#d41638", "#c57c06", "#195cca", "#7e36bf", "#087861", "#363440"];
const cardOptions = ["Club", "League", "Placement", "Score", "Platforms"];
let art = read("art", {
  year: current,
  mode: "",
  pl: "crossplay",
  pose: "champion",
  ink: 0,
  omit: ["Platforms"],
});
let drawing = 0;
const loadImage = async (path) => {
  const im = new Image();
  im.src = path;
  await im.decode();
  return im;
};
async function paintCard(canvas, id, club, line, stats, footer, pose, color) {
  const version = ++drawing;
  const tier = stats.find((s) => s.badge)?.badge;
  const [im, gem] = await Promise.all([
    loadImage("/assets/" + pose + ".webp"),
    tier ? loadImage("/assets/" + tier + ".webp") : null,
    document.fonts.load("48px arena"),
    document.fonts.ready,
  ]);
  if (version !== drawing || !canvas.isConnected) return;
  const ctx = canvas.getContext("2d");
  const text = (str, x, y, size, max, display = false, fill = "#fff") => {
    ctx.fillStyle = fill;
    ctx.font = display ? `${size}px arena` : `600 ${size}px geist`;
    ctx.fillText(display ? String(str).toUpperCase() : str, x, y, max);
  };
  ctx.fillStyle = "#151318";
  ctx.fillRect(0, 0, 1080, 660);
  ctx.fillStyle = color;
  ctx.beginPath();
  ctx.moveTo(656, 0);
  ctx.lineTo(1080, 0);
  ctx.lineTo(1080, 416);
  ctx.lineTo(504, 416);
  ctx.fill();
  ctx.save();
  ctx.beginPath();
  ctx.rect(0, 0, 1080, 416);
  ctx.clip();
  ctx.fillStyle = "#ffffff18";
  for (let i = 0; i < 8; i++) {
    ctx.save();
    ctx.translate(680 + i * 50, 0);
    ctx.transform(1, 0, -0.36, 1, 0, 0);
    ctx.fillRect(0, 0, 14, 420);
    ctx.restore();
  }
  ctx.drawImage(im, pose === "champion" ? 530 : 512, 6, 602, (602 * im.height) / im.width);
  ctx.restore();
  text(line, 48, 65, 26, 540, false, "#e0dbe3");
  if (club) text(club, 48, 158, 34, 474, true, "#e0dbe3");
  const parts = id.split("#");
  text(parts[0], 42, 267, 104, 520, true);
  if (parts[1]) text("#" + parts[1], 48, 338, 52, 430, true);
  const width = 986 / Math.max(1, stats.length);
  for (const [i, s] of stats.entries()) {
    let x = 48 + width * i;
    text(s.label, x, 478, 22, width - 14, false, "#c7c2ce");
    if (s.badge && gem) {
      ctx.drawImage(gem, x, 501, 62, 62);
      x += 71;
    }
    text(s.value, x, 555, 64, width - (s.badge ? 88 : 18), true);
  }
  text(footer, 48, 621, 23, 800, false, "#e0dbe3");
  text("TF TRACK  ///", 887, 624, 33, 145, true, "#ff526d");
}
function studioLink(a) {
  const q = new URLSearchParams({
    id: a.id,
    s: a.year,
    m: a.mode,
    p: a.pl,
    pose: a.pose,
    color: a.ink,
    hide: a.omit.join(","),
  });
  return "studio?" + q;
}
function openArt(query) {
  let q = new URLSearchParams(query),
    id = q.get("id") || "",
    s = Number(q.get("s")),
    m = q.get("m"),
    pl = q.get("p");
  if (exact(id) && boards[s]?.includes(m) && platforms.includes(pl))
    art = {
      id,
      year: s,
      mode: m,
      pl,
      pose: q.get("pose") === "runner" ? "runner" : "champion",
      ink: inks[q.get("color")] ? Number(q.get("color")) : 0,
      omit: cardOptions.filter((v) => q.get("hide")?.split(",").includes(v)),
    };
}
actions.make = (v) => {
  const [id, s, m, pl] = JSON.parse(v);
  art = { ...art, id, year: s, mode: m, pl, build: "", line: "" };
  save("art", art);
  go("studio");
};
changes.artyear = (v) => {
  art.year = +v;
  art.pl = "crossplay";
  if (!boards[v].includes(art.mode)) art.mode = boards[v][0];
  render();
};
changes.artmode = (v) => {
  art.mode = v;
  art.pl = "crossplay";
  render();
};
changes.artplatform = (v) => {
  art.pl = v;
  render();
};
async function studio(force = false) {
  const a = { ...art, id: art.id || profile().id || "" },
    s = a.year,
    m = a.mode;
  const t = ticket;
  page(
    "Card Studio",
    `<div class="studio"><div class="flow"><canvas width="1080" height="660" aria-label="Card preview"></canvas><div class="row wraprow" id="exports"></div><small id="legend">Public standings are locked. Personal details are optional.</small></div><div class="panel flow"><form class="row" id="lookup">${input("Embark ID", "tag", a.id, "Name#0000", 'maxlength="90" required')}<button class="primary" aria-label="Find player">${icon("search")}</button></form><div class="row wraprow">${filters(s, m, "art", a.pl)}</div><div class="row wraprow">${select(
      "Artwork",
      "pose",
      [
        ["champion", "Champion"],
        ["runner", "Runner"],
      ],
      a.pose,
    )}${inks.map((color, i) => `<button class="swatch" data-do="paint" style="background:${color}" data-v="${i}" aria-label="Color ${i + 1}">${a.ink === i ? icon("check", 15) : ""}</button>`).join("")}</div><div id="options" class="flow"></div></div></div>`,
  );
  const form = $("#lookup"),
    canvas = $("canvas"),
    panel = $("#options");
  const search = () => {
    const id = form.elements.tag.value.trim();
    if (!exact(id)) {
      panel.textContent = "Enter Name#0000 to find a player.";
      return;
    }
    art = { ...a, id, ...(!eq(a.id, id) ? { line: "", build: "" } : {}) };
    save("art", art);
    history.replaceState(null, "", "#studio");
    render();
  };
  form.onsubmit = (e) => {
    e.preventDefault();
    search();
  };
  form.elements.tag.oninput = () => {
    if (exact(form.elements.tag.value.trim())) search();
    else {
      $("#exports").innerHTML = "";
      panel.textContent = "Enter a full Embark ID.";
    }
  };
  const repaint = () => {
    art = a;
    save("art", a);
    render();
  };
  changes.pose = (v) => {
    a.pose = v;
    repaint();
  };
  actions.paint = (v) => {
    a.ink = +v;
    repaint();
  };
  const paint = (stats = [], club = "", footer = "") =>
    paintCard(canvas, a.id || "Your ID", club, series(s, m), stats, footer, a.pose, inks[a.ink]);
  paint();
  if (!exact(a.id)) {
    panel.textContent = "Enter your full Embark ID to load standings.";
    return;
  }
  panel.textContent = "Looking up standings…";
  let row;
  try {
    row = (await feed(s, m, a.pl, a.id, false, force)).rows.find((r) => eq(r.name, a.id));
  } catch {
    if (t === ticket)
      panel.innerHTML = empty("Board unavailable", "", btn("retryCard", "Retry", "refresh-cw"));
    return;
  }
  if (t !== ticket || form.elements.tag.value.trim() !== a.id) return;
  if (!row) {
    panel.innerHTML =
      '<p>No match on this board. Checking other modes…</p><div class="row wraprow" id="other"></div>';
    let total = 0,
      failed = 0;
    for (const k of boards[s]) {
      if (k === m || t !== ticket) continue;
      try {
        const r = (await feed(s, k, a.pl, a.id)).rows.find((r) => eq(r.name, a.id));
        if (r && t === ticket) {
          total++;
          $("#other", panel).insertAdjacentHTML(
            "beforeend",
            btn("make", titles[k] + " #" + num(r.rank), "trophy", JSON.stringify([r.name, s, k, a.pl])),
          );
        }
      } catch {
        failed++;
      }
    }
    $("p", panel).textContent =
      (total ? "Found on other boards" : "No published result this season.") +
      (failed ? " Some boards unavailable." : "");
    return;
  }
  a.id = row.name;
  const club = row.clubTag ? "Club  [" + row.clubTag + "] " + (row.officialClubName || "") : "";
  const platforms = [row.steamName, row.psnName, row.xboxName].filter(Boolean).join(" / ");
  const values = {
    Club: club,
    League: !m ? row.league : "",
    Placement: "#" + num(row.rank),
    Score: metric(row) ? score(row) : "",
    Platforms: platforms,
  };
  panel.innerHTML = `<div class="between"><h3>Show on card</h3>${ib("retryCard", "Refresh", "refresh-cw")}</div>${Object.entries(
    values,
  )
    .filter(([, v]) => v)
    .map(
      ([k, v]) =>
        `<label class="check"><input type="checkbox" value="${k}" ${a.omit.includes(k) ? "" : "checked"}>${k}<span>${esc(v)}</span></label>`,
    )
    .join(
      "",
    )}<label>Contestant${select("Contestant", "build", [["", "Hidden"], "Light", "Medium", "Heavy"], a.build)}</label>${input("Signature", "line", a.line, "Optional", 'maxlength="65"')}`;
  const draw = async () => {
    a.omit = $$(".check input:not(:checked)", panel).map((c) => c.value);
    a.build = $("[name=build]", panel).value;
    a.line = $("[name=line]", panel).value;
    art = a;
    save("art", a);
    let visible = (k) => (a.omit.includes(k) ? "" : values[k]);
    const stats = ["Placement", "League", "Score"]
      .filter(visible)
      .map((k) => ({ label: k, value: values[k], badge: k === "League" ? leagueName(row.league) : "" }));
    await paint(
      stats,
      visible("Club"),
      [a.build, a.line, visible("Platforms")].filter(Boolean).join("  /  "),
    );
  };
  panel.oninput = draw;
  await draw();
  if (t !== ticket) return;
  $("#exports").innerHTML =
    btn("saveCard", "Save PNG", "download", "", "primary") +
    btn("shareCard", "Share image", "share-2") +
    btn("cardLink", "Copy link", "link");
  $("#legend").textContent =
    "Links use public results and artwork. Your signature and contestant stay off the link.";
  actions.saveCard = () => sharePng(canvas, "TF-TRACK.png");
  actions.shareCard = () => sharePng(canvas, "TF-TRACK.png", true);
  actions.cardLink = () => copy(location.origin + "/#" + studioLink(a));
}
actions.retryCard = () => {
  ticket++;
  studio(true);
};
actions.rosterShare = (id) => {
  const p = byId(id),
    f = p.fields;
  let opts = {
    Discord: read("discord", true),
    Gameplay: true,
    Behavior: true,
    Rank: true,
    Games: true,
    Notes: false,
  };
  const data = {
    Discord: [f.display, f.user ? "@" + f.user : ""].filter(Boolean).join(" · "),
    Gameplay: f.gameplay,
    Behavior: f.behavior,
    Rank: f.rank,
    Games: games(p) + " games",
    Notes: f.notes,
  };
  modal(
    "Share player card",
    `<canvas width="1080" height="660"></canvas><div class="picks">${Object.keys(opts)
      .filter((k) => data[k])
      .map((k) => pick(k, opts[k]))
      .join(
        "",
      )}</div><div class="row">${btn("saveRoster", "Save PNG", "download")}${btn("shareRoster", "Share image", "share-2", "", "primary")}</div>`,
    "",
    null,
    true,
  );
  const c = $("canvas", dialog);
  function draw() {
    let get = (k) => (opts[k] && data[k] ? data[k].replaceAll("\n", ", ") : "");
    paintCard(
      c,
      f.tag,
      get("Discord"),
      "Roster / Player notes",
      ["Gameplay", "Behavior", "Rank"]
        .filter(get)
        .map((k) => ({ label: k, value: get(k), badge: k === "Rank" ? leagueName(f.rank) : "" })),
      [get("Games"), opts.Rank && f.points ? num(f.points) + " RS" : "", get("Notes")]
        .filter(Boolean)
        .join(" / "),
      "runner",
      inks[0],
    );
  }
  $(".picks", dialog).onchange = (e) => {
    opts[e.target.value] = e.target.checked;
    draw();
  };
  actions.saveRoster = () => sharePng(c, "Roster.png");
  actions.shareRoster = () => sharePng(c, "Roster.png", true);
  draw();
};
