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
