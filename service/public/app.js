"use strict";

const repo = "https://github.com/w-rakeeb/tf-track";
function editProfile(next = null) {
  const p = profile();
  modal(
    "My profile",
    input("Embark ID", "id", p.id, "Name#0000", 'required maxlength="90"') +
      `<label>Bio<textarea name="bio" maxlength="240">${esc(p.bio)}</textarea></label><p>Saved in this browser. The ID looks up public results and does not verify account ownership.</p>${p.id ? btn("forget", "Forget profile", "trash-2") : ""}`,
    "Save profile",
    (v) => {
      v.id = v.id.trim();
      if (!exact(v.id)) throw Error("Enter your full Embark ID.");
      save("profile", v);
      dialog.close();
      render();
      if (next) next();
    },
  );
}
actions.editProfile = () => editProfile();
actions.forget = () => {
  localStorage.removeItem(keyPrefix + "profile");
  dialog.close();
  render();
};
function myProfile() {
  const p = profile();
  page(
    "My profile",
    p.id
      ? `<div class="columns"><div class="panel flow"><h2>${esc(p.id)}</h2><p class="pre">${esc(p.bio)}</p><div class="row wraprow">${btn("editProfile", "Edit profile", "square-pen")}${btn("go", "Teams", "shield", "teams")}${btn("make", "Make card", "id-card", JSON.stringify([p.id, year, mode, platform]))}</div></div><div class="flow"><div class="between">${select("Season", "year", seasons, year)}${btn("all", "All seasons", "trophy", p.id)}</div><div id="timeline" class="flow"></div></div></div>`
      : empty(
          "Set your Embark ID",
          "View public season results and use your ID in teams and Card Studio.",
          btn("editProfile", "Set up profile", "user-round", "", "primary"),
        ),
  );
  if (p.id) lookupHistory(p.id, false, false);
}
function morePage() {
  page(
    "More",
    `<div class="columns"><div class="flow"><h2>Locker room</h2>${[["profile", "My profile", "user-round"], ...navItems.slice(3, 5), ["settings", "Settings", "settings"]].map(([k, t, i]) => btn("go", t, i, k, "tile")).join("")}${btn("sync", "Storage & sync", "cloud", "", "tile")}</div><div class="flow"><h2>Explore</h2>${boardTabs.map(([k, t, i]) => btn("go", t, i, k, "tile")).join("")}</div></div><h2>Creators</h2><div class="creators">${catalog.names.map((n, i) => `<a class="panel row" target="_blank" rel="noreferrer" href="https://${i < 6 ? "www.twitch.tv/" : "www.youtube.com/"}${catalog.links[i]}"><img src="${catalog.images[i]}" alt="" loading="lazy"><span>${esc(n)}<small>${icon(i < 6 ? "brand_twitch" : "brand_youtube", 14)}${i < 6 ? "Twitch" : "YouTube"}</small></span></a>`).join("")}</div><h2>Official channels</h2><div class="row wraprow">${catalog.brands.map((n, i) => link("https://" + catalog.urls[i], n, ["discord", "brand_youtube", "brand_twitch", "brand_x", "brand_instagram", "brand_tiktok"][i])).join("")}</div>`,
  );
}
function settings() {
  page(
    "Settings",
    `<div class="columns"><div class="flow"><h2>Appearance</h2><div class="panel flow">${[
      [
        "Theme",
        select(
          "Theme",
          "theme",
          [
            ["dark", "Dark"],
            ["light", "Light"],
          ],
          read("theme", "dark"),
        ),
      ],
      [
        "Accent",
        select(
          "Accent",
          "accent",
          accents.map((x, i) => [i, x]),
          read("accent", 0),
        ),
      ],
      [
        "Typeface",
        select(
          "Typeface",
          "font",
          ["Geist", "Cal Sans", "Inter", "Manrope", "Outfit", "Space Grotesk", "Saira"].map((x, i) => [i, x]),
          read("font", 6),
        ),
      ],
      [
        "Roster layout",
        select("Roster layout", "layoutSetting", ["Cards", "Grid", "List"], read("layout", "Cards")),
      ],
      [
        "Discord on shared cards",
        select(
          "Discord on shared cards",
          "visibility",
          [
            ["yes", "Shown"],
            ["no", "Hidden"],
          ],
          read("discord", true) ? "yes" : "no",
        ),
      ],
    ]
      .map(([text, input]) => `<div class="between">${text}${input}</div>`)
      .join(
        "",
      )}</div><h2>Storage & sync</h2>${btn("sync", room ? "Shared roster" : "Connect Android roster", "cloud")}${btn("paste", "Paste player notes", "clipboard")}</div><div class="flow"><h2>About TF TRACK</h2><div class="panel flow"><p>Independent companion for THE FINALS by w-rakeeb. Game artwork belongs to Embark Studios. Public results come from the Enhanced Leaderboard.</p>${link(repo, "GitHub", "github")}${link(repo + "/blob/main/docs/WEB.md", "Website guide", "book-open")}${link(repo + "/releases/latest", "Latest Android release", "smartphone")}${link("https://the-finals-leaderboard.com/", "Enhanced Leaderboard")}</div><p>Profile, favorites, team access and appearance stay in this browser. Clearing site data removes local access. Only your roster and sessions sync with a roster code.</p></div></div>`,
  );
}
for (let k of ["theme", "font", "accent", "layoutSetting", "visibility"])
  changes[k] = (v) => {
    save(
      k === "layoutSetting" ? "layout" : k === "visibility" ? "discord" : k,
      k === "visibility" ? v === "yes" : v,
    );
    appearance();
  };
actions.sync = () => {
  const f = modal(
    "Storage & sync",
    `<p>${players().length} players in this browser. Backups contain unencrypted player details, photos and sessions. Keep them private.</p><div class="row wraprow">${btn("backup", "Export JSON", "download")}<label class="button">${icon("upload")}Restore backup<input type="file" id="restore" accept=".json,application/json" hidden></label></div>` +
      (room
        ? `<h3>Shared roster</h3><p id="syncText">${esc(syncText || "Ready")}</p>${select(
            "Sync frequency",
            "interval",
            [
              [2, "Every 2 minutes"],
              [5, "Every 5 minutes"],
              [0, "On open and edits"],
            ],
            read("interval", 2),
          )}<div class="row wraprow">${btn("manual", "Sync now", "refresh-cw")}${btn("disconnect", "Disconnect", "cloud-off")}</div>`
        : `<h3>Connect Android roster</h3><p>Copy the 32-character code from Settings → Storage & sync → Room code in TF TRACK. Connecting merges and uploads your local players, notes and sessions. Everyone with this code can edit the roster.</p>${input("Room code", "code", "", "Private room code", 'type="password" required autocomplete="off"')}<p>Only connect on a trusted browser. This browser saves the code and roster locally.</p>`),
    room ? "" : "Connect & merge",
    async (v) => {
      const code = lower(v.code).replace(/[\s-]/g, "");
      if (!/^[a-f0-9]{32}$/.test(code)) throw Error("Enter the full roster code.");
      await synchronize(true, code);
      render();
    },
  );
  $("#restore", f).onchange = async (e) => {
    try {
      const file = e.target.files[0];
      if (!file) return;
      if (file.size > 8000000) throw Error("File too large");
      const data = decode(await file.text()).filter(active);
      if (!data.length) throw Error("No active players found");
      confirmDo(
        "Restore backup?",
        `Merge ${data.length} players and revive deleted entries in this backup? ${room ? "Changes will sync with your shared room." : ""}`,
        "Restore",
        () => {
          persist(merge(db, data, true));
          schedule(1500);
          render();
          notify("Backup restored");
        },
      );
    } catch (err) {
      notify("Cannot restore · " + err.message);
    }
  };
};
actions.backup = () =>
  download(
    new Blob([encode(players())], { type: "application/json" }),
    "TF-TRACK-" + new Date().toISOString().slice(0, 10) + ".json",
  );
changes.interval = (v) => {
  save("interval", +v);
  schedule();
};
actions.manual = () => synchronize(true);
actions.disconnect = () => {
  if (syncBusy) return notify("Wait for sync to finish.");
  confirmDo(
    "Disconnect room?",
    "This browser keeps the roster. Future changes stay here until reconnected.",
    "Disconnect",
    () => {
      if (syncBusy) throw Error("Wait for sync to finish.");
      localStorage.removeItem(keyPrefix + "room");
      room = syncText = "";
      syncCache = null;
      schedule();
      render();
    },
  );
};
function render() {
  ticket++;
  header();
  if (boardRoute()) return arena();
  const pages = {
    roster: () => roster(),
    history: () => roster(true),
    teams: teamsPage,
    profile: myProfile,
    studio,
    more: morePage,
    settings,
  };
  pages[route]();
}
function navigate() {
  dialog.close();
  let [key, q] = location.hash.slice(1).split("?");
  route =
    [...navItems, ...boardTabs].some((t) => t[0] === key) || ["profile", "settings"].includes(key)
      ? key
      : "leaderboard";
  if (route === "studio" && q) openArt(q);
  resetBoard();
  render();
  scrollTo(0, 0);
}
window.addEventListener("hashchange", navigate);
window.addEventListener("storage", (e) => {
  if (!e.key?.startsWith(keyPrefix)) return;
  if (e.key === keyPrefix + "players") db = read("players", []);
  if (e.key === keyPrefix + "room") {
    room = read("room", "");
    syncCache = null;
    schedule();
  }
  if (
    !dialog.open &&
    !document.activeElement.matches("input,textarea") &&
    ["teams", "roster", "history"].includes(route)
  )
    render();
});
document.addEventListener("visibilitychange", () => {
  if (!document.hidden && room) schedule(2000);
});
window.addEventListener("unhandledrejection", (e) => notify(e.reason?.message || "Try again."));
appearance();
navigate();
schedule(600);
