"use strict";

const inks = ["#d41638", "#c57c06", "#195cca", "#7e36bf", "#087861", "#363440"];
const cardOptions = ["Club", "League", "Placement", "Score", "Platforms", "Sponsor"];
let art = read("art", {
  year: current,
  mode: "",
  pl: "crossplay",
  pose: "champion",
  ink: 0,
  omit: ["Platforms"],
});
const canvasVersions = new WeakMap();
const loadImage = async (path) => {
  const im = new Image();
  im.src = path;
  await im.decode();
  return im;
};
async function paintCard(canvas, id, club, line, stats, footer, pose, color, custom = false) {
  const version = Symbol();
  canvasVersions.set(canvas, version);
  const saira = document.documentElement.classList.contains("saira");
  const tier = stats.find((s) => s.badge)?.badge;
  const [im, gem] = await Promise.all([
    loadImage("/assets/" + pose + ".webp"),
    tier ? loadImage("/assets/" + tier + ".webp") : null,
    document.fonts.load(saira ? "850 48px saira" : "48px arena"),
    document.fonts.load(saira ? "600 28px saira" : "600 28px geist"),
    document.fonts.ready,
  ]);
  if (version !== canvasVersions.get(canvas) || !canvas.isConnected) return;
  const ctx = canvas.getContext("2d");
  const text = (str, x, y, size, max, display = false, fill = "#fff") => {
    ctx.fillStyle = fill;
    const family = saira ? (display ? "850 " : "600 ") : display ? "" : "600 ";
    const setSize = (n) => {
      ctx.font = family + n + "px " + (saira ? "saira" : display ? "arena" : "geist");
    };
    const s = display ? String(str).toUpperCase() : String(str);
    setSize(size);
    const span = ctx.measureText(s).width;
    if (span > max) setSize(Math.max(21, Math.floor((size * max) / span)));
    let value = s;
    if (ctx.measureText(value).width > max) {
      const letters = Array.from(s);
      while (letters.length && ctx.measureText(letters.join("") + "…").width > max) letters.pop();
      value = letters.join("") + "…";
    }
    ctx.fillText(value, x, y, max);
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
  if (custom) {
    ctx.fillStyle = "#f5ecf1";
    ctx.fillRect(48, 90, 139, 41);
    text("CUSTOM", 61, 120, 26, 113, true, "#17151a");
  }
  if (club) text(club, 48, 176, 32, 478, true, "#e0dbe3");
  const parts = id.split("#");
  text(parts[0], 42, 287, 104, 520, true);
  if (parts[1]) text("#" + parts[1], 48, 355, 47, 430, true);
  let left = 48;
  for (const [i, s] of stats.entries()) {
    const width = stats.length === 4 ? [210, 295, 262, 219][i] : 986 / stats.length;
    let x = left;
    left += width;
    if (i) {
      ctx.fillStyle = "#ffffff22";
      ctx.fillRect(x - 15, 454, 2, 101);
    }
    text(s.label.toUpperCase(), x, 479, 23, width - 24, false, "#c7c2ce");
    if (s.badge && gem) {
      ctx.drawImage(gem, x, 498, 52, 52);
      x += 60;
    }
    text(s.value, x, 545, stats.length === 4 ? 45 : 54, width - (s.badge ? 88 : 28), true);
  }
  text(footer, 48, 621, 23, 800, false, "#e0dbe3");
  text("TF TRACK  ///", 863, 624, 32, 172, true, "#ff526d");
}
function studioLink(a) {
  if (a.manual) throw Error("Share custom cards as images");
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
      manual: false,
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
  art = { ...art, id, manual: false, year: s, mode: m, pl, build: "", line: "" };
  save("art", art);
  go("studio");
};

const manualMode = (m) => m === "" || m === "sponsor";
function resetStudio() {
  save("art", art);
  history.replaceState(null, "", "#studio");
  render();
}
actions.artsource = (v) => {
  art.manual = v === "custom";
  if (art.manual && !manualMode(art.mode)) {
    art.mode = "";
    art.pl = "crossplay";
    if (!art.year) art.year = current;
  }
  resetStudio();
};
changes.artyear = (v) => {
  art.year = +v;
  art.pl = "crossplay";
  if (!boards[v].includes(art.mode)) art.mode = boards[v][0];
  resetStudio();
};
changes.artmode = (v) => {
  art.mode = v;
  art.pl = "crossplay";
  if (!boards[art.year].includes(v)) art.year = current;
  resetStudio();
};
changes.artplatform = (v) => {
  art.pl = v;
  resetStudio();
};
const artColors = ["Arena", "Gold", "Blue", "Violet", "Teal", "Graphite"];
function studioDesign(a) {
  return `<div class="designTools"><label>Artwork${select(
    "Artwork",
    "pose",
    [
      ["champion", "Champion"],
      ["runner", "Runner"],
    ],
    a.pose,
  )}</label>
 <div class="colors" role="group" aria-label="Color">${inks.map((color, i) => `<button class="swatch" type="button" data-do="paint" data-v="${i}" style="--ink:${color}" aria-pressed="${a.ink === i}" aria-label="${artColors[i]}">${a.ink === i ? icon("check", 16) : ""}</button>`).join("")}</div></div>`;
}
function personalDetails(a) {
  return `<div class="cardPersonal"><label>Contestant${select("Contestant", "build", [["", "Hidden"], "Light", "Medium", "Heavy"], a.build)}</label>${input("Signature", "line", a.line, "Optional", 'maxlength="55"')}</div>`;
}
function manualFields(m, d) {
  const numeric = 'inputmode="numeric" maxlength="12" pattern="[0-9]*"';
  const leagues = ["Bronze", "Silver", "Gold", "Platinum", "Diamond"].flatMap((name) => [
    name,
    ...[4, 3, 2, 1].map((n) => name + " " + n),
  ]);
  return `<div class="cardGrid">
 ${input("Club name", "team", d.team, "Optional", 'maxlength="32"')}
 ${m ? input("Sponsor", "sponsor", d.sponsor, "Sponsor name", 'maxlength="32"') : `<label>League${select("League", "tier", [["", "Hidden"], ...leagues, "Ruby"], d.tier)}</label>`}
 ${input("Placement", "place", d.place, "e.g. 12840", numeric)}
 ${input(m ? "Fans" : "Rank score", "points", d.points, m ? "e.g. 56500" : "e.g. 32000", numeric)}
 </div>`;
}
async function studio(force = false) {
  const a = { ...art, id: art.id || profile().id || "" },
    s = a.year,
    m = a.mode,
    t = ticket,
    manual = manualMode(m) && a.manual !== false;
  a.manual = manual;
  const customBoards =
    select(
      "Season",
      "artyear",
      seasons.filter(([n]) => n > 0 && boards[n].includes(m)),
      s,
    ) +
    select(
      "Mode",
      "artmode",
      [
        ["", "Ranked"],
        ["sponsor", "Sponsor"],
      ],
      m,
    );
  const tab = (key, label, on) =>
    `<button type="button" class="${on ? "primary" : ""}" aria-pressed="${on}" data-do="artsource" data-v="${key}">${label}</button>`;
  page(
    "Card Studio",
    `<div class="studio">
   <div class="cardView flow">
    <canvas width="1080" height="660" aria-label="Card preview"></canvas>
    <div id="exports" class="row wraprow"></div>
    <small id="legend" role="status"></small>
   </div>
   <div class="cardTools panel flow">
   <div class="artSource" role="group" aria-label="Stat source">${tab("custom", "Custom", manual)}${tab("published", "Leaderboard", !manual)}</div>
   <div class="cardGrid boards">${manual ? customBoards : filters(s, m, "art", a.pl)}</div>
   <form id="lookup">${input("Embark ID", "tag", a.id, "Name#0000", 'maxlength="90" required spellcheck="false"')}${manual ? "" : `<button class="primary" aria-label="Find player">${icon("search")}</button>`}</form>
   <div id="options" class="flow"></div>
   ${studioDesign(a)}</div></div>`,
  );
  const form = $("#lookup"),
    canvas = $(".cardView canvas"),
    panel = $("#options"),
    exports = $("#exports"),
    legend = $("#legend");
  let row = null,
    paintVersion = 0;
  const draftKey = () => `manual.${s}.${m}.${lower(a.id)}`;
  const previous = () => (exact(a.id) ? read(draftKey(), {}) : {});
  const showManual = () => {
    panel.innerHTML = manualFields(m, previous()) + personalDetails(a);
  };
  const persist = () => {
    art = a;
    save("art", a);
  };
  const showError = (message) => {
    exports.replaceChildren();
    legend.textContent = message;
  };
  async function draw() {
    if (t !== ticket) return;
    const revision = ++paintVersion;
    const field = (k) => $(`[name=${k}]`, panel)?.value || "";
    const hasId = exact(a.id);
    let error = hasId ? "" : "Enter a full Embark ID to export.";
    let club = "",
      stats = [],
      extra = "";
    if (manual || row) {
      a.build = field("build");
      a.line = field("line");
    }
    if (manual) {
      const d = {
        id: a.id,
        team: field("team"),
        tier: field("tier"),
        sponsor: field("sponsor"),
        place: field("place").trim(),
        points: field("points").trim(),
      };
      for (const k of ["place", "points"]) {
        const value = d[k];
        const invalid = value !== "" && (!/^\d{1,12}$/.test(value) || (k === "place" && +value === 0));
        $(`[name=${k}]`, panel).setAttribute("aria-invalid", String(invalid));
        if (invalid) {
          error =
            k === "place"
              ? "Placement must be a whole number above zero."
              : "Enter a whole number for your score.";
          d[k] = "";
        }
      }
      if (hasId && !error) save(draftKey(), d);
      club = d.team.trim() ? "Club  " + d.team.trim() : "";
      if (d.place) stats.push({ label: "Place", value: "#" + num(d.place) });
      if (d.tier) stats.push({ label: "League", value: d.tier, badge: leagueName(d.tier) });
      if (d.sponsor.trim()) stats.push({ label: "Sponsor", value: d.sponsor.trim() });
      if (d.points) stats.push({ label: m ? "Fans" : "Score", value: num(d.points) + (m ? "" : " RS") });
    } else if (row) {
      const values = publishedValues(row, m);
      const checks = $$(".check input", panel);
      for (const box of checks) {
        a.omit = a.omit.filter((k) => k !== box.value);
        if (!box.checked) a.omit.push(box.value);
      }
      const visible = (k) => (a.omit.includes(k) ? "" : values[k]);
      club = visible("Club");
      extra = visible("Platforms");
      for (const k of ["Placement", "League", "Sponsor", "Score"])
        if (visible(k)) {
          const fans = m === "sponsor" && k === "Score" && row.fans != null;
          stats.push({
            label: fans ? "Fans" : k,
            value: fans ? num(row.fans) : values[k],
            badge: k === "League" ? leagueName(row.league) : "",
          });
        }
    }
    if ((manual || row) && a.build) stats.push({ label: "Contestant", value: a.build });
    if (hasId) persist();
    else art = { ...a };
    if (error) showError(error);
    else if (!manual && !row) showError("Select a published result to export.");
    else if (!exports.childElementCount) legend.textContent = "Rendering preview…";
    for (let b of $$("button", exports)) b.disabled = true;
    try {
      await paintCard(
        canvas,
        a.id || "Your ID",
        club,
        series(s, m),
        stats,
        [a.line, extra].filter(Boolean).join("  /  "),
        a.pose,
        inks[a.ink],
        manual,
      );
    } catch {
      if (t === ticket && revision === paintVersion)
        showError("Could not load card artwork. Refresh to retry.");
      return;
    }
    if (t !== ticket || revision !== paintVersion || error || (!manual && !row)) return;
    if (!exports.childElementCount)
      exports.innerHTML =
        btn("saveCard", "Save PNG", "download", "", "primary") +
        btn("shareCard", "Share image", "share-2") +
        (!manual ? btn("cardLink", "Copy link", "link") : "");
    for (let b of $$("button", exports)) b.disabled = false;
    legend.textContent = manual
      ? "Custom stats are labeled on the image. Leave optional fields empty to hide them."
      : "Links include public results and artwork. Your signature and contestant stay on the image.";
    actions.saveCard = () => sharePng(canvas, "TF-TRACK.png");
    actions.shareCard = () => sharePng(canvas, "TF-TRACK.png", true);
    actions.cardLink = () => copy(location.origin + "/#" + studioLink(a));
  }
  changes.pose = (v) => {
    a.pose = v;
    draw();
  };
  actions.paint = (v) => {
    a.ink = +v;
    for (let b of $$(".colors .swatch")) {
      const on = +b.dataset.v === a.ink;
      b.setAttribute("aria-pressed", String(on));
      b.innerHTML = on ? icon("check", 16) : "";
    }
    draw();
  };
  panel.oninput = draw;
  const missing = (msg) => {
    panel.innerHTML = `<div class="missingResult">${esc(msg)}<div class="row wraprow">${btn("artsource", "Make a custom card", "square-pen", "custom")}${ib("retryCard", "Refresh", "refresh-cw")}</div></div>`;
  };
  let savedId = a.id;
  const updateId = () => {
    const id = form.elements.tag.value.trim();
    if (!eq(savedId, id) && exact(id)) {
      if (exact(savedId)) {
        a.line = "";
        a.build = "";
      }
      a.id = id;
      if (manual && (exact(savedId) || previous().id)) showManual();
      savedId = id;
    }
    if (!manual) {
      row = null;
      panel.replaceChildren();
      if (exact(id)) {
        art = { ...a, id };
        resetStudio();
        return;
      }
    }
    a.id = id;
    draw();
  };
  form.elements.tag.oninput = updateId;
  form.onsubmit = (e) => {
    e.preventDefault();
    updateId();
  };
  if (manual) {
    showManual();
    await draw();
    return;
  }
  draw();
  if (!exact(a.id)) return;
  panel.textContent = "Looking up standings…";
  try {
    const match = (await feed(s, m, a.pl, a.id, false, force)).rows.find((r) => eq(r.name, a.id));
    if (t !== ticket || form.elements.tag.value.trim() !== a.id) return;
    row = match;
  } catch {
    if (t === ticket && form.elements.tag.value.trim() === a.id)
      missing("Board unavailable. Try again or use your own stats.");
    return;
  }
  if (!row) {
    missing("No published result for this ID on this board.");
    return;
  }
  a.id = row.name;
  const values = publishedValues(row, m);
  panel.innerHTML = `<div class="between"><h3>Show on card</h3>${ib("retryCard", "Refresh", "refresh-cw")}</div>
 <div class="cardChecks">${Object.entries(values)
   .filter(([, v]) => v)
   .map(
     ([k, v]) =>
       `<label class="check"><input type="checkbox" value="${k}" ${a.omit.includes(k) ? "" : "checked"}>${k}<span>${esc(v)}</span></label>`,
   )
   .join("")}</div>${personalDetails(a)}`;
  await draw();
}
function publishedValues(row, mode) {
  return {
    Club: row.clubTag ? "Club  [" + row.clubTag + "] " + (row.officialClubName || "") : "",
    League: !mode ? row.league : "",
    Sponsor: mode === "sponsor" ? row.sponsor : "",
    Placement: "#" + num(row.rank),
    Score: metric(row) ? score(row) : "",
    Platforms: [row.steamName, row.psnName, row.xboxName].filter(Boolean).join(" / "),
  };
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
