package handler

import (
	"net/http/httptest"
	"strings"
	"testing"
)

func TestRoomProtection(t *testing.T) {
	key := strings.Repeat("a", 64)
	t.Setenv("ROOMS", digest([]byte(key)))
	if !allowed(key) || allowed(strings.Repeat("b", 64)) || allowed("") {
		t.Fatal("room admission")
	}
	for _, tc := range []struct {
		method, body string
		want         int
	}{
		{"GET", "", 405}, {"POST", "{", 400}, {"POST", "{}", 403}, {"POST", "{\"key\":\"bad\"}", 403},
	} {
		res := httptest.NewRecorder()
		Handler(res, httptest.NewRequest(tc.method, "/api/sync", strings.NewReader(tc.body)))
		if res.Code != tc.want || res.Header().Get("Cache-Control") != "no-store" {
			t.Fatalf("status %d", res.Code)
		}
	}
}
func TestTeam(t *testing.T) {
	q := command{Code: strings.Repeat("A", 32), Token: strings.Repeat("B", 32), Action: "create", Lineup: lineup{Name: "Squad", Members: []string{"One#0123"}}}
	if !q.valid() {
		t.Fatal("validation")
	}
	_, old := apply(nil, q, "")
	if old == nil || strings.Contains(string(old), "One#") {
		t.Fatal("storage")
	}
	join := q
	join.Action = "join"
	join.ID = "Two#4321"
	join.Token = strings.Repeat("C", 32)
	r, newData := apply(old, join, "1")
	if len(r.Team.Members) != 2 {
		t.Fatal("join")
	}
	attack := join
	attack.Action = "update"
	attack.Rev = "2"
	if _, data := apply(newData, attack, "2"); data != nil {
		t.Fatal("member edit")
	}
	q.Action = "update"
	if _, data := apply(newData, q, "2"); data != nil {
		t.Fatal("conflict")
	}
	q.Rev = "2"
	_, removed := apply(newData, q, "2")
	if removed == nil {
		t.Fatal("remove")
	}
	if _, data := apply(removed, join, "3"); data != nil {
		t.Fatal("rejoin")
	}
	join.Action = "read"
	if r, _ := apply(removed, join, "3"); r.Team != nil {
		t.Fatal("read")
	}
}
func TestInvitationLifecycle(t *testing.T) {
	owner := command{Code: strings.Repeat("A", 32), Token: strings.Repeat("B", 32), Action: "create", Leader: "One#0123", Lineup: lineup{Name: "Team", Members: []string{"One#0123"}}}
	r, b := apply(nil, owner, "")
	if !codePattern.MatchString(r.Invite) || r.Leader != owner.Leader {
		t.Fatal("create")
	}
	user := command{Code: owner.Code, Token: strings.Repeat("C", 32), Action: "join", ID: owner.Leader, Invite: r.Invite}
	if _, x := apply(b, user, ""); x != nil {
		t.Fatal("claimed leader")
	}
	user.ID = "Two#2345"
	r, b = apply(b, user, "")
	if b == nil || r.Invite != "" || len(r.Joined) != 1 {
		t.Fatal("join")
	}
	user.Action = "rotate"
	if _, x := apply(b, user, ""); x != nil {
		t.Fatal("member rotated")
	}
	owner.Action = "revoke"
	r, b = apply(b, owner, "")
	if !r.Paused {
		t.Fatal("revoke")
	}
	third := user
	third.Token = strings.Repeat("D", 32)
	third.ID = "New#0234"
	third.Action = "join"
	if _, x := apply(b, third, ""); x != nil {
		t.Fatal("revoked")
	}
	user.Action = "rename"
	user.ID = "Alias#0987"
	r, b = apply(b, user, "")
	if r.Self != "alias#0987" {
		t.Fatal("rename")
	}
	owner.Action = "rotate"
	r, b = apply(b, owner, "")
	if r.Paused || r.Invite == third.Invite {
		t.Fatal("rotate")
	}
	if _, x := apply(b, third, ""); x != nil {
		t.Fatal("old code")
	}
	third.Invite = r.Invite
	if _, x := apply(b, third, ""); x == nil {
		t.Fatal("new code")
	}
	user.Action = "read"
	if r, _ := apply(b, user, ""); r.Team == nil {
		t.Fatal("lost member")
	}
	owner.Action = "update"
	owner.Lineup.Members = []string{"Alias#0987"}
	if _, x := apply(b, owner, ""); x != nil {
		t.Fatal("leader removed")
	}
}
