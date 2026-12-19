"use strict";

const teams = () => read("teams", []);
const secret = () => hex(crypto.getRandomValues(new Uint8Array(16))).toUpperCase();
function storeTeam(t, index, remove = false) {
  const list = teams();
  if (remove) list.splice(index, 1);
  else if (index < 0) list.push(t);
  else list[index] = t;
  save("teams", list);
  dialog.close();
  render();
}
let teamBusy = false;
async function command(t, index, action, id = "") {
  if (teamBusy) throw Error("Wait for the current request.");
  teamBusy = true;
  try {
    let code = action === "create" ? secret() : t.code,
      token = action === "create" ? secret() : t.token;
    let r;
    try {
      r = await api({
        team: {
          code,
          token,
          action,
          rev: t.rev || "",
          invite: t.invite || "",
          leader: t.owner ? t.leader : "",
          id,
          lineup: t.team,
        },
      });
    } catch (e) {
      if (index >= 0 && e.message === "Membership ended") {
        storeTeam(t, index, true);
        notify("Your membership has ended.");
        return;
      }
      throw e;
    }
    if (["leave", "delete"].includes(action)) {
      storeTeam(t, index, true);
      return;
    }
    if (!r.team) throw Error("No team returned");
    const result = { ...r, code, token, owner: t.owner };
    storeTeam(result, index);
    if (["rotate", "create"].includes(action)) inviteTeam(index);
    else notify(action === "revoke" ? "Invitations paused" : "Team updated");
  } finally {
    teamBusy = false;
  }
}
function teamsPage() {
  const list = teams();
  const controls =
    list.length < 5
      ? `${btn("teamNew", "Create team", "plus", "", "primary")}${btn("teamJoin", "Join team", "link")}`
      : "";
  page(
    "Teams",
    `<div class="toolbar"><h2>${list.length} / 5 teams</h2><div class="row wraprow">${controls}</div></div><div class="records Cards">${list.map((t, i) => `<section class="panel flow"><div class="between"><div><h2>${esc(t.team.name)}</h2><small>${modes[t.team.mode]} · ${t.team.members.length} / ${slots[t.team.mode]} slots</small></div><div class="row">${t.code ? ib("teamRead", "Refresh team", "refresh-cw", i) : ""}${ib("teamSettings", "Team settings", "settings", i)}</div></div><div class="slots">${Array.from({ length: slots[t.team.mode] }, (_, j) => `<i class="${j < t.team.members.length ? "filled" : ""}"></i>`).join("")}</div>${t.team.members.map((id) => `<div class="between member"><span class="row">${icon(eq(id, t.leader) ? "crown" : "user-round")}${esc(id)}</span><small>${eq(id, t.leader) ? "Leader" : t.joined?.some((x) => eq(x, id)) ? "Joined" : "Listed"}${eq(t.self, id) ? " · You" : ""}</small></div>`).join("")}<div class="between"><small>${!t.code ? "Local" : t.paused ? "Invites paused" : "Shared"}</small>${t.owner ? btn("invite", "Invitations", "link", i) : btn("teamSettings", "My membership", "user-round", i)}</div></section>`).join("")}</div>${!list.length ? empty("Your first lineup", "Create a team with your profile or join by private invitation.") : ""}`,
    `<span>${esc(profile().id || "Set up your Embark ID to play")}</span>`,
  );
}
function requireMe(next) {
  if (teams().length >= 5) return notify("Leave a team to make space.");
  if (!profile().id) return editProfile(next);
  next();
}
actions.teamNew = () => requireMe(() => editTeam(-1));
actions.teamRead = (i) => command(teams()[i], i, "read");
actions.teamJoin = () =>
  requireMe(() => {
    modal(
      "Join team",
      input("Invitation code", "code", "", "Paste the full code", 'required type="password"') +
        `<p>You’ll join as ${esc(profile().id)}. This ID will be visible to teammates.</p>`,
      "Join team",
      async (v) => {
        const full = v.code.toUpperCase().replace(/[\s-]/g, "");
        if (!/^[0-9A-F]{32}([0-9A-F]{32})?$/.test(full)) throw Error("Check the invitation code.");
        const code = full.slice(0, 32);
        if (teams().some((t) => t.code === code)) throw Error("Team already saved.");
        await command(
          { code, token: secret(), invite: full.slice(32), owner: false },
          -1,
          "join",
          profile().id,
        );
      },
    );
  });
actions.teamEdit = (i) => editTeam(+i);
function editTeam(i) {
  const existing = teams()[i],
    t = existing || {
      leader: profile().id,
      self: profile().id,
      owner: true,
      team: { name: "", mode: 0, members: [profile().id] },
    };
  const members = t.team.members;
  const f = modal(
    existing ? "Edit lineup" : "New team",
    `${input("Team name", "teamName", t.team.name, "Team name", 'maxlength="48" required')}<label>Mode${select(
      "Mode",
      "lineupMode",
      modes.map((m, j) => [j, m + " / " + slots[j] + " slots"]),
      t.team.mode,
    )}</label><div class="flow" id="members"></div><div class="row"><input name="newMember" aria-label="Teammate" placeholder="Name#0000" list="suggestions"><datalist id="suggestions"></datalist>${ib("addMember", "Add teammate", "plus")}</div>`,
    "Save team",
    async (v) => {
      if (v.newMember.trim()) add();
      const name = v.teamName.trim();
      if (!name || members.length > slots[v.lineupMode]) throw Error("Check team name and available slots.");
      t.team = { name, mode: +v.lineupMode, members };
      if (t.code) await command(t, i, "update");
      else storeTeam(t, i);
    },
  );
  function redraw() {
    $("#members").innerHTML = members
      .map(
        (id, n) =>
          `<div class="between"><span>${esc(id)}</span>${eq(id, t.leader) ? tag("Leader · You") : ib("removeMember", "Remove member", "x", n)}</div>`,
      )
      .join("");
  }
  actions.removeMember = (n) => {
    members.splice(+n, 1);
    redraw();
  };
  function add() {
    const id = f.newMember.value.trim();
    if (!exact(id) || members.some((x) => eq(x, id))) throw Error("Enter a different full Embark ID.");
    if (members.length >= slots[f.lineupMode.value]) throw Error("This mode is full.");
    members.push(id);
    f.newMember.value = "";
    redraw();
  }
  actions.addMember = add;
  f.newMember.oninput = () => {
    $("#suggestions").innerHTML = opts(
      players()
        .map((p) => p.fields.tag)
        .filter((x) => exact(x) && lower(x).includes(lower(f.newMember.value)))
        .slice(0, 3),
      "",
    );
  };
  redraw();
}
actions.teamSettings = (i) => {
  const t = teams()[i];
  if (t.owner)
    modal(
      t.team.name,
      btn("teamEdit", "Edit lineup", "square-pen", i) +
        btn("invite", "Manage invitations", "link", i) +
        btn("closeTeam", "Delete team", "trash-2", i),
    );
  else
    modal(
      "My membership",
      input(
        "My team ID",
        "id",
        t.team.members.find((id) => eq(id, t.self)),
      ) + btn("closeTeam", "Leave team", "external-link", i),
      "Update ID",
      (v) => {
        if (!exact(v.id)) throw Error("Use your full Embark ID.");
        return command(t, i, "rename", v.id);
      },
    );
};
actions.closeTeam = (i) => {
  const t = teams()[i];
  confirmDo(
    t.owner ? "Delete team?" : "Leave team?",
    t.owner ? "This closes the lineup for everyone." : "You will need an active invitation to return.",
    t.owner ? "Delete" : "Leave",
    () => (t.code ? command(t, i, t.owner ? "delete" : "leave") : storeTeam(t, i, true)),
  );
};
actions.invite = (i) => inviteTeam(+i);
function inviteTeam(i) {
  const t = teams()[i];
  if (!t.code)
    return confirmDo(
      "Start sharing this team?",
      "The team name, mode and player IDs will be stored in the private vault. Anyone with the invitation can join an open slot or claim a listed ID.",
      "Create invitation",
      () => command(t, i, "create"),
    );
  modal(
    "Invite teammates",
    `<p>${esc(t.team.name)} · ${slots[t.team.mode] - t.team.members.length} open slots</p>${t.paused ? "<p>Invitations paused. Existing members still have access.</p>" : `<p>Share privately. Send only to trusted teammates.</p>${btn("inviteCopy", "Copy invitation", "copy", i, "primary")}${navigator.share ? btn("inviteShare", "Share code", "share-2", i) : ""}${btn("revoke", "Revoke code", "lock-keyhole", i)}`}${btn("rotate", t.paused ? "Enable new invitation" : "Replace code", "refresh-cw", i)}`,
  );
}
actions.inviteCopy = (i) => {
  const t = teams()[i];
  return copy(t.code + (t.invite || ""));
};
actions.inviteShare = async (i) => {
  const t = teams()[i];
  try {
    await navigator.share({ text: t.code + (t.invite || "") });
  } catch {}
};
for (const k of ["revoke", "rotate"])
  actions[k] = (i) =>
    confirmDo(
      k === "rotate" ? "Replace code?" : "Pause invitations?",
      "The previous code will stop working. Existing members keep access.",
      "Continue",
      () => command(teams()[i], i, k),
    );
