"use strict";

const { boards, titles, modes, slots } = catalog;
const current = boards.length - 1;
const seasons = Array.from({ length: current + 1 }, (_, i) => [
  current - i,
  i === current ? "Special events" : "Season " + (current - i),
]);
const platforms = ["crossplay", "steam", "psn", "xbox"];
const labels = ["Crossplay", "Steam", "PlayStation", "Xbox"];
const metrics = {
  rankScore: "RS",
  fans: "fans",
  cashouts: "$",
  points: "pts",
  fame: "fame",
  tournamentWins: "wins",
  score: "score",
  xp: "XP",
  level: "level",
  currentProgress: "progress",
  goal: "goal",
  leagueNumber: "league no.",
};
const metric = (r) => Object.keys(metrics).find((k) => r[k] != null);
const score = (r, k = metric(r)) =>
  k ? (k === "cashouts" ? "$" + num(r[k]) : num(r[k]) + " " + metrics[k]) : "—";
const series = (s, m) => (s ? "Season " + s + " / " : "") + titles[m];
const multi = (s, m) => s === 1 || s === 2 || m === "ob";
const filters = (s, m, prefix = "", pl = "crossplay") =>
  select("Season", prefix + "year", seasons, s) +
  select(
    "Mode",
    prefix + "mode",
    boards[s].map((m) => [m, titles[m]]),
    m,
  ) +
  (multi(s, m)
    ? select(
        "Platform",
        prefix + "platform",
        platforms.map((p, i) => [p, labels[i]]),
        pl,
      )
    : "");
const cache = new Map();
async function feed(s, m, pl = "crossplay", query = "", club = false, force = false) {
  if (!boards[s]?.includes(m) || !platforms.includes(pl)) throw Error("Unknown board");
  const event = m.startsWith("ce"),
    id = s ? "s" + s + m : m;
  let path = event
    ? "community-event/" + id
    : "leaderboard/" + id + (id.startsWith("cb") ? "" : "/" + (multi(s, m) ? pl : "crossplay"));
  let url = "https://api.the-finals-leaderboard.com/v1/" + path;
  if (query && !event)
    url +=
      "?limit=250&offset=0&" + (club ? "exactClubTag=true&clubTag=" : "name=") + encodeURIComponent(query);
  const old = cache.get(url);
  if (!force && old && Date.now() - old.time < (s === current ? 600000 : 86400000)) return old.result;
  const time = Date.now();
  const result = (async () => {
    const res = await fetch(url, { cache: force ? "reload" : "default", signal: AbortSignal.timeout(22000) });
    if (!res.ok) throw Error("Leaderboard unavailable (" + res.status + ")");
    const body = await res.json(),
      rows = event ? body.data?.entries : body.data;
    if (!Array.isArray(rows) || (!query && body.count > rows.length)) throw Error("Incomplete leaderboard");
    return { rows, time };
  })();
  const item = { time, result, large: !query || event };
  cache.set(url, item);
  const large = [...cache.keys()].filter((k) => cache.get(k).large);
  if (large.length > 5) cache.delete(large[0]);
  if (cache.size > 220) cache.delete(cache.keys().next().value);
  try {
    return await result;
  } catch (e) {
    if (cache.get(url) === item) cache.delete(url);
    throw e;
  }
}
const lower = (v) => String(v || "").toLowerCase();
const eq = (x, y) => lower(x) === lower(y);
const favs = () => read("favorites", []);
const favkey = (id, club) => (club ? "c:" : "p:") + id;
function star(id, club = false) {
  const key = favkey(id, club),
    on = favs().some((k) => eq(key, k));
  return ib("star", on ? "Remove favorite" : "Add favorite", "star", key, on ? "starred" : "");
}
actions.star = (key, b) => {
  const list = favs(),
    on = list.some((v) => eq(v, key));
  save("favorites", on ? list.filter((v) => !eq(v, key)) : [...list, key]);
  for (const i of $$("[data-do=star]"))
    if (eq(i.dataset.v, key)) i.outerHTML = star(key.slice(2), key.startsWith("c:"));
  if (route === "favorites") drawTable();
};
function leagueName(league) {
  return lower(league).match(/ruby|diamond|platinum|gold|silver|bronze/)?.[0];
}
const badge = (league) =>
  leagueName(league) ? `<img class="badge" alt="" src="/assets/${leagueName(league)}.webp">` : "";
const mark = (r) =>
  r.clubTag
    ? `<button type="button" data-do="club" data-v="${esc(r.clubTag)}" title="${esc(r.officialClubName || "Club members")}" class="club ${r.officialClubName ? "official" : ""}">${esc(r.clubTag)}</button>`
    : "";
const handles = (r) =>
  ["steamName", "psnName", "xboxName"]
    .map((k, i) =>
      r[k]
        ? `<span title="${labels[i + 1]}">${icon(["steam", "playstation", "xbox"][i], 13)}${esc(r[k])}</span>`
        : "",
    )
    .join("");
const playerName = (id) => esc(id).replace(/(#\d{4})$/, "<small>$1</small>");
const delta = (n) =>
  n
    ? `<span class="${n > 0 ? "up" : "down"}">${n > 0 ? "+" : "−"}${num(Math.abs(n))}</span>`
    : '<span class="muted">—</span>';
let year = current,
  mode = "",
  platform = "crossplay",
  rows = [],
  clubs = [],
  search = "",
  league = "",
  sortKey = "rank",
  dir = 1,
  pg = 0,
  per = read("size", 10),
  pair = ["", ""],
  currentBoard = "",
  historyToken = 0;
const boardId = () => [year, mode, platform].join("/");
function resetBoard() {
  search = league = "";
  sortKey = "rank";
  dir = 1;
  pg = 0;
}
changes.year = (v) => {
  year = +v;
  if (!boards[year].includes(mode)) mode = boards[year][0];
  platform = "crossplay";
  resetBoard();
  render();
};
changes.mode = (v) => {
  mode = v;
  platform = "crossplay";
  resetBoard();
  render();
};
changes.platform = (v) => {
  platform = v;
  resetBoard();
  render();
};
function groupClubs(list) {
  let coll = new Map();
  for (const r of list) {
    if (!r.clubTag) continue;
    const id = lower(r.clubTag);
    if (!coll.has(id))
      coll.set(id, {
        name: r.clubTag,
        clubTag: r.clubTag,
        officialClubName: r.officialClubName,
        roster: [],
        score: 0,
        unit: metric(r),
      });
    let c = coll.get(id);
    c.roster.push(r);
    c.score += Number(r[c.unit] || 0);
    c.officialClubName ||= r.officialClubName;
  }
  let groups = [...coll.values()].sort((a, b) => b.score - a.score || a.name.localeCompare(b.name));
  groups.forEach((c, i) => {
    c.rank = i && groups[i - 1].score === c.score ? groups[i - 1].rank : i + 1;
    c.members = c.roster.length;
  });
  return groups;
}
const clubScore = (c) => (c.unit ? score({ [c.unit]: c.score }, c.unit) : "—");
function podium(list) {
  return list
    .slice(0, 3)
    .map(
      (r, i) =>
        `<button data-do="player" data-v="${esc(r.name)}" class="place"><b>${i + 1}<sup>${["st", "nd", "rd"][i]}</sup></b><span>${r.clubTag ? `<small>[${esc(r.clubTag)}]</small> ` : ""}${playerName(r.name)}</span><span>${score(r)}</span>${badge(r.league)}</button>`,
    )
    .join("");
}
async function arena(force = false) {
  const t = ticket;
  main.innerHTML =
    poster("Leaderboard", filters(year, mode, "", platform)) +
    `<div class="tabbar"><div class="wrap row"><nav>${boardTabs.map((a) => navLink(a, route)).join("")}${btn("boardMenu", boardTabs.slice(3).find((a) => a[0] === route)?.[1] || "More", "chevron-down", "", "mobileMenu")}</nav><div class="row status"><small id="time">Fetching standings…</small>${ib("refresh", "Refresh standings", "refresh-cw")}</div></div></div><div id="arena" class="wrap page"><div class="loading">Loading ${esc(series(year, mode))}…</div></div>`;
  $("nav [aria-current]", $(".tabbar")).scrollIntoView({ block: "nearest", inline: "nearest" });
  try {
    const board = await feed(year, mode, platform, "", false, force);
    if (ticket !== t) return;
    rows = board.rows;
    clubs = groupClubs(rows);
    currentBoard = boardId();
    $("#podium").innerHTML = podium(rows);
    $("#time").textContent =
      "Loaded " + new Date(board.time).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
    if (route === "compare") return compareView();
    if (route === "stats") return statsView();
    const isClub = route === "clubs",
      isFav = route === "favorites",
      lookup = isClub || route === "players";
    $("#arena").innerHTML =
      `<div class="toolbar boardControls"><div class="row">${searchBox(isClub ? "Club tag or name" : lookup ? "Embark ID or platform name" : "Search standings", search)}${lookup ? btn("crossSeason", "All seasons", "history") : ""}${!lookup && rows.some((r) => r.league) ? select("Filter league", "league", [["", "All leagues"], ...new Set(rows.map((r) => r.league?.split(" ")[0]).filter(Boolean))], league) : ""}</div><div class="row"><span class="muted" id="count"></span>${select(
        "Rows per page",
        "size",
        [10, 25, 50, 100].map((n) => [n, n + " rows"]),
        per,
      )}<div class="row pager" id="pager"></div></div></div>${isFav ? '<div id="favOther"></div>' : ""}<div id="mobileSort"></div><div id="table"></div>`;
    $("#filter").oninput = (e) => {
      search = e.target.value;
      pg = 0;
      drawTable();
    };
    if (lookup)
      $("#filter").onkeydown = (e) => {
        if (e.key === "Enter") actions.crossSeason();
      };
    drawTable();
  } catch (e) {
    if (ticket !== t) return;
    $("#time").textContent = "Unavailable";
    $("#arena").innerHTML = empty(
      "Standings unavailable",
      "The public feed could not be loaded. Your private roster is still available.",
      btn("refresh", "Retry", "refresh-cw"),
    );
  }
}
changes.sortBy = (k) => actions.sort(k);
actions.crossSeason = () => {
  const club = route === "clubs",
    name = club ? search.trim().replace(/^\[|\]$/g, "") : search.trim();
  if (!name || (!club && !exact(name))) {
    modal(
      "All seasons",
      input(
        club ? "Club tag" : "Full Embark ID",
        "key",
        name,
        club ? "Club tag" : "Name#0000",
        'required maxlength="90"',
      ),
      "Search",
      (v) => {
        if (!club && !exact(v.key.trim())) throw Error("Use Name#0000.");
        search = v.key.trim();
        if (!search) throw Error("Enter a tag.");
        $("#filter").value = search;
        pg = 0;
        drawTable();
        actions.crossSeason();
        return false;
      },
    );
    return;
  }
  if (club) actions.club(name);
  else actions.player(name);
  lookupHistory(name, true, club, $("#timeline", dialog));
};
actions.boardMenu = () =>
  modal("Leaderboard", boardTabs.map(([k, v, i]) => btn("go", v, i, k, "tile")).join(""));
actions.refresh = () => {
  ticket++;
  arena(true);
};
changes.league = (v) => {
  league = v;
  pg = 0;
  drawTable();
};
changes.size = (v) => {
  per = save("size", +v);
  pg = 0;
  drawTable();
};
actions.pg = (v) => {
  pg = +v;
  drawTable();
};
actions.sort = (k) => {
  dir = sortKey === k ? -dir : ["rank", "name"].includes(k) ? 1 : -1;
  sortKey = k;
  pg = 0;
  drawTable();
};
function head(k, label) {
  return `<button data-do="sort" data-v="${k}" class="col ${k === sortKey ? "sorted" : ""}">${label}${icon(k === sortKey ? (dir === 1 ? "arrow-up" : "arrow-down") : "arrow-up-down", 14)}</button>`;
}
function drawTable() {
  const club = route === "clubs",
    fav = route === "favorites",
    q = lower(search.trim()),
    list = favs().map(lower);
  if (fav)
    $("#favOther").innerHTML = `<div class="row wraprow">${favs()
      .map(
        (k) =>
          `<div class="row">${btn(k.startsWith("c:") ? "club" : "player", k.slice(2), k.startsWith("c:") ? "shield" : "user-round", k.slice(2))}${star(k.slice(2), k.startsWith("c:"))}</div>`,
      )
      .join("")}</div>`;
  let data = (club ? clubs : rows).filter(
    (r) =>
      (!fav ||
        list.includes("p:" + lower(r.name)) ||
        (r.clubTag && list.includes("c:" + lower(r.clubTag)))) &&
      (!league || r.league?.startsWith(league)) &&
      (!q ||
        [r.name, r.clubTag, r.officialClubName, r.steamName, r.psnName, r.xboxName].some((x) =>
          lower(x).includes(q),
        )),
  );
  const val = (r) => (sortKey === "score" && !club ? r[metric(r)] || 0 : (r[sortKey] ?? 0));
  data.sort(
    (a, b) =>
      dir * (sortKey === "name" ? String(val(a)).localeCompare(String(val(b))) : val(a) - val(b)) ||
      a.rank - b.rank,
  );
  const end = Math.max(0, Math.ceil(data.length / per) - 1);
  pg = Math.min(pg, end);
  $("#count").textContent = num(data.length) + (club ? " club" : " player") + (data.length === 1 ? "" : "s");
  const pageBtn = (v, ic, l) =>
    ib("pg", l, ic, v).replace("<button", v === pg ? "<button disabled" : "<button");
  $("#pager").innerHTML =
    pageBtn(0, "chevrons-left", "First page") +
    pageBtn(Math.max(0, pg - 1), "chevron-left", "Previous page") +
    `<span>${pg + 1} / ${num(end + 1)}</span>` +
    pageBtn(Math.min(end, pg + 1), "chevron-right", "Next page") +
    pageBtn(end, "chevrons-right", "Last page");
  const hasLeague = rows.some((r) => r.league);
  $("#mobileSort").innerHTML =
    select(
      "Sort standings",
      "sortBy",
      [
        ["rank", "Rank"],
        club ? ["members", "Members"] : ["change", "24h change"],
        ["name", club ? "Club" : "Player"],
        ...(!club && hasLeague ? [["leagueNumber", "League"]] : []),
        ["score", "Score"],
      ],
      sortKey,
    ) +
    ib("sort", "Reverse sort", dir === 1 ? "arrow-up" : "arrow-down", sortKey) +
    "<small>" +
    (club ? "Club totals" : "Player standings") +
    "</small>";
  $("#table").innerHTML = data.length
    ? `<div class="board ${club ? "clubTable" : hasLeague ? "" : "noLeague"}"><div class="thead">${head("rank", "Rank")}${head(club ? "members" : "change", club ? "Members" : "24h change")}${head("name", club ? "Club" : "Player")}${!club && hasLeague ? head("leagueNumber", "League") : ""}${head("score", mode || club ? "Score" : "Rank score")}<span></span></div>${data
        .slice(pg * per, (pg + 1) * per)
        .map(
          (r) =>
            `<div class="standing"><strong class="rank">${num(r.rank)}</strong><div class="delta">${club ? r.members : delta(r.change)}</div><div class="identity"><div>${mark(r)}<button class="player" data-do="${club ? "club" : "player"}" data-v="${esc(r.name)}">${club ? esc(r.officialClubName || r.name) : playerName(r.name)}</button></div><div class="connections">${club ? esc("Top player · " + r.roster[0].name) : handles(r)}</div></div>${!club && hasLeague ? `<div class="league">${badge(r.league)}${esc(r.league || "—")}</div>` : ""}<div class="points">${club ? clubScore(r) : score(r)}</div>${star(r.name, club)}</div>`,
        )
        .join("")}</div>`
    : empty(
        fav && !list.length ? "No favorites yet" : "No matches on this board",
        fav ? "Star a player or club to follow their standings." : "Try another board or clear your filters.",
        btn("clearBoard", "Show standings", "trophy"),
      );
}
actions.clearBoard = () => {
  resetBoard();
  go("leaderboard");
};
function statsView() {
  const dist = new Map();
  for (let r of rows) {
    let k = r.league?.split(" ")[0] || r.sponsor || "No league";
    dist.set(k, (dist.get(k) || 0) + 1);
  }
  const movers = [...rows]
    .filter((r) => r.change > 0)
    .sort((a, b) => b.change - a.change)
    .slice(0, 10);
  $("#arena").innerHTML =
    `<div class="columns"><section class="panel flow"><h2>${num(rows.length)} players · ${num(clubs.length)} clubs</h2>${[...dist].map(([k, n]) => `<div><div class="between"><span class="row">${badge(k)}${esc(k)}</span><b>${num(n)}</b></div><meter value="${n}" max="${rows.length}"></meter></div>`).join("")}</section><section class="panel flow"><h2>Biggest climbs · 24h</h2>${movers.length ? movers.map((r) => `<div class="between">${btn("player", r.name, "", r.name, "plain")}${delta(r.change)}</div>`).join("") : "<p>No positive changes reported.</p>"}</section></div>`;
}
function resultRow(r, s, m, pl) {
  return `<div class="result"><div><b>${esc(series(s, m))}</b><small>${esc([r.league, r.sponsor, r.clubTag].filter(Boolean).join(" · "))}</small></div><span class="row">${badge(r.league)}#${num(r.rank)}</span><b>${score(r)}</b>${exact(r.name) ? ib("make", "Make a card", "id-card", JSON.stringify([r.name, s, m, pl])) : ""}</div>`;
}
const detailsBlock = (r) =>
  r
    ? `<div class="flow"><div class="row">${mark(r)}${esc(r.officialClubName)} ${badge(r.league)}${esc(r.league)} ${r.change ? delta(r.change) + " over 24h" : ""}</div><div class="connections">${handles(r)}</div><div class="row wraprow">${Object.keys(
        metrics,
      )
        .filter((k) => r[k] != null && k !== metric(r) && k !== "leagueNumber")
        .map((k) => tag(score(r, k)))
        .join("")}</div></div>`
    : "<p>No placement in " + esc(series(year, mode)) + ".</p>";
function rosterAction(id, r) {
  const p = players().find((p) => eq(p.fields.tag, id));
  const rank = r && !mode && r.rankScore != null && r.league;
  return (
    (p ? btn("viewSaved", "View player", "users", p.id) : btn("toRoster", "Add to roster", "plus", id)) +
    (rank && p ? btn("useRank", "Review rank", "trophy", p.id) : "")
  );
}
actions.viewSaved = (id) => {
  actions.person(id);
};
actions.useRank = (id) => {
  const p = byId(id),
    row = rows.find((r) => eq(r.name, p.fields.tag));
  if (!row || mode || !row.league || row.rankScore == null) return;
  confirmDo(
    "Update saved rank?",
    p.fields.tag +
      " · " +
      series(year, mode) +
      " · " +
      row.league +
      " / " +
      score(row) +
      ". This replaces the saved rank and points.",
    "Update rank",
    () => {
      changePlayer(id, { rank: row.league.split(" ")[0], points: String(row.rankScore) });
      notify("Rank updated");
    },
  );
};
actions.player = (id) => {
  const r = rows.find((r) => eq(r.name, id));
  modal(
    id,
    `<div class="row wraprow quickActions">${star(id)}${btn("compareWith", "Compare", "git-compare-arrows", id)}${exact(id) ? rosterAction(id, r) : ""}</div>${detailsBlock(r)}${r ? resultRow(r, year, mode, platform) : ""}<div class="row wraprow">${btn("career", "Season results", "history", id)}${btn("all", "All seasons", "trophy", id)}</div><div id="timeline" class="flow"></div>`,
    "",
    null,
    true,
  );
};
actions.club = (id) => {
  const c = clubs.find((v) => eq(v.name, id));
  modal(
    "[" + id + "] " + (c?.officialClubName || ""),
    `<div class="row wraprow">${star(id, true)}${btn("allClub", "All seasons", "history", id)}</div><div id="timeline" class="flow"></div>${c ? `<h3>#${num(c.rank)} · ${num(c.members)} members · ${clubScore(c)}</h3>${c.roster.map((r) => `<div class="between">${btn("player", r.name, "", r.name, "plain")}<span>#${num(r.rank)} · ${score(r)}</span></div>`).join("")}` : "<p>No members on this board.</p>"}`,
    "",
    null,
    true,
  );
};
actions.career = (id) => lookupHistory(id, false, false);
actions.all = (id) => lookupHistory(id, true, false);
actions.allClub = (id) => lookupHistory(id, true, true);
async function lookupHistory(
  id,
  all,
  club,
  target = dialog.open ? $("#timeline", dialog) : $("#timeline"),
  season = year,
) {
  const token = ++historyToken;
  const jobs = (all ? seasons.map((v) => v[0]).filter((s) => (club ? s >= 5 : s > 0)) : [season]).flatMap(
    (s) => boards[s].map((m) => [s, m]),
  );
  let i = 0,
    done = 0,
    failed = 0;
  const found = [],
    results = [];
  const paint = () => {
    if (!target.isConnected || token !== historyToken) return;
    let best = results.slice().sort((a, b) => a.rank - b.rank)[0];
    const aliases = new Set(
      results.flatMap((r) => (club ? [r.name] : [r.steamName, r.psnName, r.xboxName])).filter(Boolean),
    );
    const summary = results.length
      ? club
        ? "<p>" + aliases.size + " players across published results</p>"
        : "<p>Best finish · #" +
          num(best.rank) +
          " on " +
          esc(best.label) +
          '</p><div class="row wraprow">' +
          [...aliases].map((s) => tag(s)).join("") +
          "</div>"
      : done === jobs.length
        ? "<p>No published results found on the available boards.</p>"
        : "";
    target.innerHTML =
      `<div class="between"><b>${esc(id)} · ${found.filter(Boolean).length} results</b><small>${done} / ${jobs.length} boards ${failed ? "· " + failed + " unavailable" : ""}</small></div>` +
      summary +
      found.filter(Boolean).join("");
  };
  paint();
  async function worker() {
    while (i < jobs.length && target.isConnected && token === historyToken) {
      const n = i++,
        [s, m] = jobs[n];
      try {
        const board = await feed(s, m, "crossplay", id, club);
        let matches = board.rows.filter((r) => eq(club ? r.clubTag : r.name, id));
        for (const r of matches) results.push({ ...r, label: series(s, m) });
        if (matches.length)
          found[n] = club
            ? `<div class="between">${btn("visitClub", series(s, m), "shield", JSON.stringify([s, m, id]), "plain")}<span>${matches.length} members · ${clubScore(groupClubs(matches)[0])}</span></div>`
            : resultRow(matches[0], s, m, "crossplay");
      } catch {
        failed++;
      }
      done++;
      paint();
    }
  }
  await Promise.all([worker(), worker(), worker()]);
}
actions.visitClub = async (value) => {
  const [s, m, id] = JSON.parse(value);
  year = s;
  mode = m;
  platform = "crossplay";
  resetBoard();
  dialog.close();
  ticket++;
  await arena();
  if (currentBoard === boardId()) actions.club(id);
};
actions.compareWith = (id) => {
  pair = [id, ""];
  go("compare");
};
function compareView() {
  $("#arena").innerHTML =
    `<form class="compareForm">${input("First player", "first", pair[0], "Name#0000", 'list="names" required')}${input("Second player", "second", pair[1], "Name#0000", 'list="names" required')}<datalist id="names">${opts(
      rows.slice(0, 50).map((r) => r.name),
      "",
    )}</datalist><button class="primary">${icon("git-compare-arrows")}Compare</button></form><div id="results"></div>`;
  const f = $(".compareForm");
  f.onsubmit = (e) => {
    e.preventDefault();
    pair = [f.first.value.trim(), f.second.value.trim()];
    let matches = pair.map((id) => rows.find((r) => eq(r.name, id)));
    $("#results").innerHTML =
      `<div class="columns">${matches.map((r, i) => `<section class="panel flow"><h2>${esc(pair[i])}</h2>${r ? resultRow(r, year, mode, platform) : ""}${detailsBlock(r)}${btn("all", "All seasons", "history", pair[i])}</section>`).join("")}</div><div class="panel flow" id="timeline"></div>`;
    if (pair.every(exact)) {
      $("#results").insertAdjacentHTML(
        "beforeend",
        btn("compareSeason", "Compare all modes", "git-compare-arrows") +
          '<div class="flow" id="seasonDiff"></div>',
      );
    }
    if (matches.every(Boolean)) {
      const [a, b] = matches,
        unit = metric(a);
      $("#results").insertAdjacentHTML(
        "afterbegin",
        `<h3>${esc(a.rank <= b.rank ? a.name : b.name)} · ${num(Math.abs(a.rank - b.rank))} ${Math.abs(a.rank - b.rank) === 1 ? "place" : "places"} apart ${unit && unit === metric(b) ? "· " + score({ [unit]: Math.abs(a[unit] - b[unit]) }, unit) + " difference" : ""}</h3>`,
      );
    }
  };
  if (pair.every(Boolean)) f.requestSubmit();
}

actions.compareSeason = async () => {
  const area = $("#seasonDiff"),
    ids = [...pair],
    s = year;
  let shared = 0,
    unavailable = 0,
    wins = [0, 0];
  area.innerHTML = "<h3>Comparing modes…</h3>";
  for (const m of boards[s]) {
    if (!area.isConnected) return;
    try {
      const [a, b] = await Promise.all(
        ids.map(async (id) => (await feed(s, m, "crossplay", id)).rows.find((r) => eq(r.name, id))),
      );
      if (a && b) {
        shared++;
        if (a.rank !== b.rank) wins[a.rank < b.rank ? 0 : 1]++;
      }
      const result = (r) => (r ? "#" + num(r.rank) + " · " + score(r) : "—");
      if (a || b)
        area.insertAdjacentHTML(
          "beforeend",
          '<div class="versus"><strong>' +
            esc(titles[m]) +
            "</strong><span>" +
            result(a) +
            "</span><span>" +
            result(b) +
            "</span></div>",
        );
    } catch {
      unavailable++;
    }
  }
  $("h3", area).textContent =
    shared +
    " shared boards · " +
    ids[0] +
    " leads on " +
    wins[0] +
    " / " +
    ids[1] +
    " on " +
    wins[1] +
    (unavailable ? " · " + unavailable + " unavailable" : "");
};
