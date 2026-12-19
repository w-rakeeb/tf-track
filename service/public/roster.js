"use strict";

const fields = catalog.FIELDS.slice(8);
const fieldTitle = (k) => (k.startsWith("extra:") ? k.slice(6) : catalog.GROUPS[fields.indexOf(k)]);
const customKeys = (p) => Object.keys(p.fields).filter((k) => k.startsWith("extra:") && p.fields[k]);
const values = (v) => (v ? v.split("\n").filter(Boolean) : []);
const games = (p) =>
  Object.entries(p.fields).reduce(
    (n, [k, v]) => n + (k.startsWith("log:") ? Number(v.split("\n")[0]) : 0),
    +p.fields.games || 0,
  );
const byId = (id) => players().find((p) => p.id === id);
const timestamp = (k) => Number(k.split(":")[1]);
const when = (n) =>
  new Date(n).toLocaleString([], {
    year: "numeric",
    month: "short",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
const avatar = (f) =>
  f.photo
    ? `<img class="avatar" src="data:image/jpeg;base64,${esc(f.photo)}" alt="">`
    : `<span class="avatar">${esc(f.tag[0].toUpperCase())}</span>`;
const chips = (val) =>
  values(val)
    .map((s) => tag(s))
    .join("");
let rq = "",
  onlyStars = false,
  conditions = {},
  order = "Recent",
  historyMode = "";
function roster(history = false) {
  const list = players();
  page(
    history ? "History" : "Roster",
    `<div class="toolbar rosterControls"><div class="row">${searchBox("Search players and tags", rq)}${ib("filters", "Filter roster", "sliders-horizontal", "", Object.keys(conditions).length ? "active" : "")}${ib("only", "Starred only", "star", "", onlyStars ? "starred" : "")}</div><div class="row">${history ? select("Game mode", "historyMode", [["", "All modes"], ...modes], historyMode) : select("Sort players", "order", ["Recent", "Name", "Games played", "Rank points", "Rank"], order)}${
      history
        ? ""
        : [
            ["Cards", "rows-3"],
            ["Grid", "layout-grid"],
            ["List", "list"],
          ]
            .map(([name, i]) => ib("layout", name, i, name, name === read("layout", "Cards") ? "active" : ""))
            .join("")
    }${!history ? ib("listShare", "Share filtered roster", "share-2") : ""}${btn("sync", "Sync", "cloud")}${btn(history ? "session" : "new", history ? "Log session" : "Add player", "plus", "", "primary")}</div></div><div class="row wraprow" id="filters"></div><div id="records"></div>`,
    `<span>${list.length} player${list.length === 1 ? "" : "s"} &nbsp; / &nbsp; ${list.filter((p) => p.fields.favorite === "yes").length} starred</span>`,
  );
  $("#filter").oninput = (e) => {
    rq = e.target.value;
    drawRoster();
  };
  drawRoster();
}
function drawRoster() {
  const hist = route === "history",
    query = lower(rq.trim());
  let list = players().filter(
    ({ fields: f }) =>
      (!onlyStars || f.favorite === "yes") &&
      Object.entries(conditions).every(([k, vs]) => vs.some((v) => values(f[k]).includes(v))) &&
      Object.entries(f).some(
        ([k, v]) => k !== "photo" && lower((k.startsWith("extra:") ? k.slice(6) : "") + v).includes(query),
      ),
  );
  $("#filters").innerHTML = Object.entries(conditions)
    .map(([k, v]) => btn("removeFilter", fieldTitle(k) + " · " + v.join(", "), "x", k))
    .join("");
  const area = $("#records");
  actions.listShare = () => {
    if (!list.length) return notify("No players to share.");
    const body = list
      .map(({ fields: f }) =>
        [
          ["Embark ID", f.tag],
          ["Discord Name", f.display],
          ["Discord Username", f.user],
          ...[...fields, ...customKeys({ fields: f })].map((k) => [fieldTitle(k), values(f[k]).join(", ")]),
          ["Notes", f.notes],
        ]
          .filter(([, v]) => v)
          .map(([k, v]) => k + ": " + v)
          .join("\n"),
      )
      .join("\n\n-----\n\n");
    modal(
      "Share filtered roster",
      '<p>Review the Discord details and private notes below. You can edit this copy before sharing.</p><textarea name="body" rows="10">' +
        esc(body) +
        "</textarea>",
      "Copy text",
      (v) => copy(v.body),
    );
  };
  let logs = list
    .flatMap((p) =>
      Object.entries(p.fields)
        .filter(
          ([k, v]) => k.startsWith("log:") && v && (!historyMode || v.includes("[" + historyMode + "]")),
        )
        .map(([k, v]) => ({ p, k, v })),
    )
    .sort((a, b) => timestamp(b.k) - timestamp(a.k));
  if (hist && logs.length) {
    area.innerHTML = logs
      .map(
        ({ p, k, v }) =>
          `<div class="log">${avatar(p.fields)}<div><button class="plain" data-do="person" data-v="${p.id}">${esc(p.fields.tag)}</button><small>${when(timestamp(k))} · ${esc(v.split("\n")[0])} games</small><div class="pre">${esc(v.split("\n").slice(1).join("\n"))}</div></div>${ib("unlog", "Remove session", "trash-2", p.id + "|" + k)}</div>`,
      )
      .join("");
    return;
  }
  if (hist || !list.length) {
    area.innerHTML = empty(
      hist ? "No sessions here" : players().length ? "No matches" : "Start your roster",
      hist
        ? "Log a game with a saved teammate."
        : players().length
          ? "Clear a filter or try another search."
          : "Add a player or connect the room from your Android app.",
      `<div class="row wraprow">${btn("new", "Add player", "plus")}${btn("sync", "Storage & sync", "cloud")}${btn("paste", "Paste notes", "clipboard")}</div>`,
    );
    return;
  }
  const val = (p) =>
    order === "Games played"
      ? games(p)
      : order === "Rank points"
        ? +p.fields.points || 0
        : order === "Rank"
          ? catalog.PRESETS[6].indexOf(values(p.fields.rank)[0])
          : last(p);
  list.sort((a, b) => (order === "Name" ? a.fields.tag.localeCompare(b.fields.tag) : val(b) - val(a)));
  area.className = "records " + read("layout", "Cards");
  area.innerHTML = list
    .map((p) => {
      let f = p.fields,
        dc = [f.display, f.user ? "@" + f.user : ""].filter(Boolean).join(" · ");
      return `<article class="record"><div class="row">${avatar(f)}<button class="plain who" data-do="person" data-v="${p.id}"><b>${esc(f.tag)}</b><small>${dc ? icon("discord", 14) + esc(dc) : "No Discord"}</small></button>${ib("pin", "Star player", "star", p.id, f.favorite === "yes" ? "starred" : "")}</div><div class="row wraprow">${chips(f.gameplay)}${chips(f.behavior)}</div><div class="row wraprow foot">${badge(f.rank)}${esc([f.rank, games(p) + " games", f.points ? num(f.points) + " RS" : ""].filter(Boolean).join(" · "))}${ib("session", "Log session", "circle-plus", p.id)}</div></article>`;
    })
    .join("");
}
changes.order = (v) => {
  order = v;
  drawRoster();
};
changes.historyMode = (v) => {
  historyMode = v;
  drawRoster();
};
actions.only = () => {
  onlyStars = !onlyStars;
  roster(route === "history");
};
actions.layout = (v) => {
  save("layout", v);
  roster();
};
actions.removeFilter = (k) => {
  delete conditions[k];
  drawRoster();
};
actions.pin = (id) => {
  changePlayer(id, { favorite: byId(id).fields.favorite === "yes" ? "no" : "yes" });
  roster();
};
function group(k, selected, canAdd = true) {
  let choices = [
    ...new Set([
      ...(catalog.PRESETS[fields.indexOf(k)] || []),
      ...players().flatMap((p) => values(p.fields[k])),
      ...selected,
    ]),
  ];
  return `<details class="group" data-k="${esc(k)}"><summary>${esc(fieldTitle(k))}<span>${esc(selected.join(" · ") || "Choose")}</span>${icon("chevron-down", 15)}</summary><div class="picks">${choices.map((v) => pick(v, selected.includes(v))).join("")}</div>${canAdd ? `<div class="row"><input placeholder="Custom option" maxlength="90" aria-label="Custom option">${ib("custom", "Add custom option", "plus")}</div>` : ""}</details>`;
}
const pick = (v, checked) =>
  `<label><input type="checkbox" value="${esc(v)}" ${checked ? "checked" : ""}><span>${esc(v)}</span></label>`;
const chosen = (el) => $$(".picks input:checked", el).map((c) => c.value);
function refreshGroup(el) {
  $("summary span", el).textContent = chosen(el).join(" · ") || "Choose";
}
dialog.addEventListener("change", (e) => {
  if (e.target.closest(".group")) refreshGroup(e.target.closest(".group"));
});
dialog.addEventListener("keydown", (e) => {
  if (e.key === "Enter" && e.target.matches(".group input:not([type=checkbox]),[name=extra]")) {
    e.preventDefault();
    e.target.parentElement.querySelector("button").click();
  }
});
actions.custom = (_, b) => {
  const g = b.closest(".group"),
    field = b.previousElementSibling,
    v = field.value.trim();
  if (!v) return;
  const opt = $$(".picks input", g).find((el) => el.value === v);
  if (opt) opt.checked = true;
  else $(".picks", g).insertAdjacentHTML("beforeend", pick(v, true));
  field.value = "";
  refreshGroup(g);
};
actions.addExtra = (_, b) => {
  let el = b.previousElementSibling,
    v = el.value.trim();
  if (!v) return;
  if ($$(".group", dialog).some((g) => eq(fieldTitle(g.dataset.k), v)))
    return notify("This field already exists");
  $("#groups").insertAdjacentHTML("beforeend", group("extra:" + v, []));
  el.value = "";
  $("#groups").lastElementChild.open = true;
  $("#groups").lastElementChild.querySelector("input:not([type=checkbox])").focus();
};
actions.filters = () =>
  modal(
    "Filter roster",
    [...new Set([...fields, ...players().flatMap(customKeys)])]
      .map((k) => group(k, conditions[k] || [], false))
      .join("") + btn("resetFilters", "Clear all", "rotate-ccw"),
    "Apply filters",
    () => {
      conditions = Object.fromEntries(
        $$(".group", dialog)
          .map((g) => [g.dataset.k, chosen(g)])
          .filter(([, v]) => v.length),
      );
      drawRoster();
    },
  );
actions.resetFilters = () => {
  conditions = {};
  onlyStars = false;
  rq = historyMode = "";
  dialog.close();
  render();
};
actions.toRoster = (tag) => {
  const r = rows.find((r) => eq(r.name, tag));
  dialog.close();
  editPlayer(
    "",
    tag,
    !mode && r?.league && r.rankScore != null
      ? { rank: r.league.split(" ")[0], points: String(r.rankScore) }
      : {},
  );
};
actions.new = () => editPlayer();
actions.edit = (id) => editPlayer(id);
function editPlayer(id = "", name = "", seed = {}) {
  const old = byId(id)?.fields || {},
    tag = old.tag || name;
  let photo = old.photo || "";
  let f = modal(
    id ? "Edit player" : "Add player",
    `<div class="row"><div id="preview">${avatar({ tag: tag || "?", photo })}</div><label class="button">${icon("camera")}Photo<input type="file" accept="image/*" id="photo" hidden></label>${ib("noPhoto", "Clear photo", "x")}</div>${input("Embark ID", "tag", tag, "Name#0000", 'required maxlength="90"')}<div class="two">${input("Discord name", "display", old.display)}${input("Discord username", "user", old.user)}</div><div class="row">${input("Discord ID or profile link", "discord", old.discord)}${btn("lanyard", "Look up", "discord")}</div><div id="groups">${[...fields, ...customKeys({ fields: old })].map((k) => group(k, values(old[k] || seed[k]))).join("")}</div><div class="row"><input name="extra" placeholder="New custom field" aria-label="New custom field" maxlength="42">${ib("addExtra", "Add field", "plus")}</div><div class="two">${input("Games before sessions", "games", old.games, "0", 'inputmode="numeric" pattern="[0-9]{0,7}"')}${input("Rank points", "points", old.points || seed.points, "0", 'inputmode="numeric" pattern="[0-9]{0,7}"')}</div><label>Notes<textarea name="notes" maxlength="5000">${esc(old.notes)}</textarea></label>`,
    "Save player",
    (v) => {
      v.tag = v.tag.trim();
      if (!exact(v.tag) && (!id || old.tag !== v.tag)) throw Error("Use a full Embark ID such as Name#0000.");
      if (players().some((p) => p.id !== id && eq(p.fields.tag, v.tag)))
        throw Error("This player is already on your roster.");
      if (id && !byId(id)) throw Error("Player no longer available");
      delete v.extra;
      v.photo = photo;
      for (let g of $$(".group", f)) v[g.dataset.k] = chosen(g).join("\n");
      const changes = Object.fromEntries(Object.entries(v).filter(([k, value]) => (old[k] || "") !== value));
      changePlayer(id, changes);
      rq = "";
      conditions = {};
      onlyStars = false;
      notify("Player saved");
      go("roster");
    },
    true,
  );
  function show() {
    if (f.isConnected) $("#preview").innerHTML = avatar({ tag: f.elements.tag.value || "?", photo });
  }
  actions.noPhoto = () => {
    photo = "";
    show();
  };
  const resize = async (file) => {
    const im = await createImageBitmap(file),
      c = document.createElement("canvas");
    c.width = c.height = 128;
    let side = Math.min(im.width, im.height);
    c.getContext("2d").drawImage(
      im,
      (im.width - side) / 2,
      (im.height - side) / 2,
      side,
      side,
      0,
      0,
      128,
      128,
    );
    im.close();
    photo = c.toDataURL("image/jpeg", 0.75).split(",")[1];
    show();
  };
  $("#photo").onchange = async (e) => {
    if (e.target.files[0])
      try {
        await resize(e.target.files[0]);
      } catch {
        notify("Cannot read this photo");
      }
  };
  actions.lanyard = async () => {
    const id = f.elements.discord.value.match(
      /^(?:https?:\/\/(?:www\.)?discord(?:app)?\.com\/users\/)?(\d{15,21})\/?$/,
    )?.[1];
    if (!id) {
      const local = players().find(
        (p) => p.fields.user && eq(p.fields.user, f.elements.user.value.trim().replace(/^@/, "")),
      );
      if (!local)
        return notify("Enter a Discord ID or profile link. Online lookup requires Lanyard enrollment.");
      f.elements.display.value = local.fields.display || "";
      f.elements.discord.value = local.fields.discord || "";
      photo = local.fields.photo || photo;
      show();
      return;
    }
    if (
      !window.confirm("Look up this Discord ID through Lanyard? Only participating profiles are available.")
    )
      return;
    const r = await fetch("https://api.lanyard.rest/v1/users/" + id),
      u = (await r.json()).data?.discord_user;
    if (!u) return notify("This Discord profile is unavailable through Lanyard.");
    f.elements.display.value = u.global_name || u.username;
    f.elements.user.value = u.username;
    if (u.avatar)
      await resize(
        await (
          await fetch(`https://cdn.discordapp.com/avatars/${id}/${encodeURIComponent(u.avatar)}.png?size=128`)
        ).blob(),
      );
  };
}
actions.person = (id) => {
  const p = byId(id),
    f = p.fields;
  modal(
    f.tag,
    `<div class="row">${avatar(f)}<div>${esc(f.display)}<small>${esc(f.user ? "@" + f.user : f.discord)}</small></div></div><div class="row wraprow">${btn("edit", "Edit", "square-pen", id)}${btn("session", "Log session", "plus", id)}${btn("rosterShare", "Share card", "share-2", id)}${ib("delete", "Delete player", "trash-2", id)}</div><div class="between">${games(p)} games · ${num(f.points || 0)} RS ${badge(f.rank)}</div>${[
      ...fields,
      ...customKeys(p),
    ]
      .filter((k) => f[k])
      .map(
        (k) => `<div><small>${esc(fieldTitle(k))}</small><div class="row wraprow">${chips(f[k])}</div></div>`,
      )
      .join("")}<p class="pre">${esc(f.notes)}</p>${Object.keys(f)
      .filter((k) => k.startsWith("log:") && f[k])
      .sort()
      .reverse()
      .map((k) => `<div><small>${when(timestamp(k))}</small>${esc(f[k].replace("\n", " games · "))}</div>`)
      .join("")}`,
  );
};
actions.delete = (id) =>
  confirmDo(
    "Delete " + byId(id).fields.tag + "?",
    room
      ? "This removes the player and sessions on all synced devices."
      : "This also removes their sessions.",
    "Delete",
    () => {
      changePlayer(id, { removed: "yes" });
      render();
    },
  );
actions.unlog = (v) =>
  confirmDo("Remove session?", "The game count will be updated.", "Remove", () => {
    let [id, k] = v.split("|");
    changePlayer(id, { [k]: "" });
    drawRoster();
  });
actions.session = (id) => {
  if (!players().length) return actions.new();
  const now = new Date();
  modal(
    "Log session",
    `<label>Player${select(
      "Player",
      "player",
      players().map((p) => [p.id, p.fields.tag]),
      id,
    )}</label><label>Mode${select("Mode", "game", modes, read("game", modes[0]))}</label>${input("Games", "games", 1, "", 'type="number" min="1" max="9999" required')}${input("Date and time", "date", new Date(+now - now.getTimezoneOffset() * 60000).toISOString().slice(0, 16), "", 'type="datetime-local" required')}<label>Notes<textarea name="note" maxlength="4900"></textarea></label>`,
    "Save session",
    (v) => {
      changePlayer(v.player, {
        ["log:" + new Date(v.date).getTime() + ":" + crypto.randomUUID()]:
          Number(v.games) + "\n[" + v.game + "] " + v.note,
      });
      save("game", v.game);
      notify("Session saved");
      render();
    },
  );
};
actions.paste = () =>
  modal(
    "Paste player notes",
    '<p>Start each record with Embark ID followed by a colon and Name#0000. Existing IDs are skipped.</p><textarea name="notes" required rows="10" placeholder="Embark ID: Name#0000&#10;Gameplay: Strong&#10;Behavior: Friendly, Calm"></textarea>',
    "Import players",
    (v) => {
      let add = [],
        p;
      for (const line of v.notes.split("\n")) {
        let match = line
          .trim()
          .replace(/^[-*•]\s*/, "")
          .match(/^([^:]+):\s*(.+)$/);
        if (!match) continue;
        let k = lower(match[1].trim()),
          val = match[2].trim();
        if (k === "embark id" || k === "player tag") {
          if (!exact(val)) throw Error("Include the four-digit code for " + val);
          if ([...players(), ...add].some((x) => eq(x.fields.tag, val))) {
            p = null;
            continue;
          }
          p = { id: crypto.randomUUID(), fields: { tag: val }, edits: {} };
          add.push(p);
        } else if (p) {
          let key =
            {
              "discord name": "display",
              "discord username": "user",
              "rank points": "points",
              games: "games",
              notes: "notes",
              behaviour: "behavior",
            }[k] || fields[catalog.GROUPS.findIndex((t) => eq(t, k))];
          if (typeof key === "string")
            p.fields[key] = fields.includes(key) ? val.split(/,\s*/).join("\n") : val;
        }
      }
      if (!add.length) throw Error("No new players found.");
      for (let p of add) for (let k of Object.keys(p.fields)) p.edits[k] = Date.now();
      persist([...db, ...add]);
      schedule(1500);
      notify(add.length + " added");
      go("roster");
    },
  );
