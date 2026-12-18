// Package handler stores opaque, client-encrypted rooms in an isolated repository.
package handler

import (
	"bytes"
	"context"
	"crypto/aes"
	"crypto/cipher"
	"crypto/rand"
	"crypto/sha256"
	"crypto/subtle"
	"encoding/hex"
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"os"
	"regexp"
	"strings"
	"time"

	"github.com/go-git/go-billy/v5/memfs"
	git "github.com/go-git/go-git/v5"
	"github.com/go-git/go-git/v5/plumbing"
	"github.com/go-git/go-git/v5/plumbing/object"
	"github.com/go-git/go-git/v5/plumbing/transport/ssh"
	"github.com/go-git/go-git/v5/storage/memory"
	xssh "golang.org/x/crypto/ssh"
)

const origin = "ssh://git@ssh.github.com:443/w-rakeeb/tf-track-vault.git"
const github = "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIOMqqnkVzrm0SdG6UOoqKLsabgH5C9okWi0dh2l9GKJl"

type request struct {
	Team *command `json:"team"`
	Key  string   `json:"key"`
	Base string   `json:"base"`
	Data []byte   `json:"data"`
}
type reply struct {
	Leader string   `json:"leader,omitempty"`
	Self   string   `json:"self,omitempty"`
	Joined []string `json:"joined,omitempty"`
	Invite string   `json:"invite,omitempty"`
	Paused bool     `json:"paused,omitempty"`
	Team   *lineup  `json:"team,omitempty"`
	Error  string   `json:"error,omitempty"`
	Rev    string   `json:"rev"`
	Data   []byte   `json:"data,omitempty"`
}

func digest(b []byte) string {
	h := sha256.Sum256(b)
	return hex.EncodeToString(h[:])
}
func allowed(key string) bool {
	if len(key) != 64 {
		return false
	}
	for _, v := range strings.Split(os.Getenv("ROOMS"), ",") {
		if subtle.ConstantTimeCompare([]byte(digest([]byte(key))), []byte(v)) == 1 {
			return true
		}
	}
	return false
}

func Handler(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Cache-Control", "no-store")
	w.Header().Set("Content-Type", "application/json")
	if r.Method != "POST" {
		w.WriteHeader(405)
		return
	}
	var q request
	if json.NewDecoder(http.MaxBytesReader(w, r.Body, 1600000)).Decode(&q) != nil || len(q.Data) > 1048576 || (len(q.Data) > 0 && len(q.Data) < 28) {
		w.WriteHeader(400)
		return
	}
	if q.Team != nil {
		if !q.Team.valid() || len(q.Data) != 0 || q.Key != "" {
			w.WriteHeader(400)
			return
		}
	} else if !allowed(q.Key) {
		w.WriteHeader(403)
		return
	}
	ctx, cancel := context.WithTimeout(r.Context(), 22*time.Second)
	defer cancel()
	ans, status := exchange(ctx, q)
	w.WriteHeader(status)
	json.NewEncoder(w).Encode(ans)
}

func exchange(ctx context.Context, q request) (reply, int) {
	auth, err := ssh.NewPublicKeys("git", []byte(os.Getenv("VAULT_KEY")), "")
	if err != nil {
		return reply{}, 503
	}
	host, _, _, _, err := xssh.ParseAuthorizedKey([]byte(github))
	if err != nil {
		return reply{}, 503
	}
	auth.HostKeyCallback = xssh.FixedHostKey(host)
	auth.HostKeyAlgorithms = []string{xssh.KeyAlgoED25519}
	fs := memfs.New()
	repo, err := git.CloneContext(ctx, memory.NewStorage(), fs, &git.CloneOptions{
		Auth: auth, URL: origin, Depth: 1, SingleBranch: true, ReferenceName: plumbing.NewBranchReferenceName("main"), Tags: git.NoTags,
	})
	if err != nil {
		return reply{}, 502
	}
	path := digest([]byte(q.Key)) + ".bin"
	if q.Team != nil {
		path = "team-" + digest([]byte(q.Team.Code)) + ".bin"
	}
	f, err := fs.Open(path)
	var old []byte
	if err == nil {
		defer f.Close()
		old, err = io.ReadAll(f)
		if err != nil {
			return reply{}, 502
		}
	} else if !errors.Is(err, os.ErrNotExist) {
		return reply{}, 502
	}
	ver := digest(old)
	var result reply
	if q.Team != nil {
		if len(old) == 0 && q.Team.Action == "create" {
			files, err := fs.ReadDir(".")
			if err != nil || len(files) > 512 {
				return reply{Error: "Team storage full"}, 200
			}
		}
		result, q.Data = apply(old, *q.Team, ver)
		if q.Data == nil {
			return result, 200
		}
		q.Base = ver
	}
	if len(q.Data) == 0 {
		if q.Base == ver {
			return reply{Rev: ver}, 200
		}
		return reply{Rev: ver, Data: old}, 200
	}
	if ver != q.Base {
		return reply{}, 409
	}
	if bytes.Equal(q.Data, old) {
		return reply{Rev: ver}, 200
	}
	out, err := fs.Create(path)
	if err != nil {
		return reply{}, 502
	}
	if _, err = out.Write(q.Data); err != nil {
		return reply{}, 502
	}
	if err = out.Close(); err != nil {
		return reply{}, 502
	}
	wt, err := repo.Worktree()
	if err != nil {
		return reply{}, 502
	}
	if _, err = wt.Add(path); err != nil {
		return reply{}, 502
	}
	_, err = wt.Commit("Sync encrypted roster", &git.CommitOptions{Author: &object.Signature{Name: "TF TRACK", Email: "sync@tftrack.invalid", When: time.Now()}})
	if err != nil {
		return reply{}, 502
	}
	// A non-fast-forward push never replaces a concurrent writer.
	if err = repo.PushContext(ctx, &git.PushOptions{Auth: auth}); err != nil {
		return reply{}, 409
	}
	result.Rev = digest(q.Data)
	return result, 200
}

type lineup struct {
	Name    string   `json:"name"`
	Mode    int      `json:"mode"`
	Members []string `json:"members"`
}
type command struct {
	Action, Code, Token, Rev, ID, Invite, Leader string
	Lineup                                       lineup
}
type teamRecord struct {
	Leader, Invite string
	Paused         bool
	Squad          lineup
	Owner          string
	Access         map[string]string
	Removed        map[string]bool
}

var codePattern = regexp.MustCompile("^[A-F0-9]{32}$")
var playerPattern = regexp.MustCompile("^[^#\\x00-\\x1f]{1,85}#[0-9]{4}$")
var slots = []int{3, 3, 3, 3, 5, 5, 8, 1, 5, 3, 8}

func (q command) valid() bool {
	if !codePattern.MatchString(q.Code) || !codePattern.MatchString(q.Token) || q.Code == q.Token {
		return false
	}
	if q.Leader != "" && (!playerPattern.MatchString(q.Leader) || strings.TrimSpace(q.Leader) != q.Leader) {
		return false
	}
	if q.Invite != "" && !codePattern.MatchString(q.Invite) {
		return false
	}
	switch q.Action {
	case "join", "rename":
		return playerPattern.MatchString(q.ID) && strings.TrimSpace(q.ID) == q.ID
	case "read", "leave", "delete", "rotate", "revoke":
		return true
	case "create", "update":
		t := q.Lineup
		if len(strings.TrimSpace(t.Name)) == 0 || len(t.Name) > 192 || t.Mode < 0 || t.Mode >= len(slots) || len(t.Members) < 1 || len(t.Members) > slots[t.Mode] {
			return false
		}
		seen := map[string]bool{}
		for _, id := range t.Members {
			k := strings.ToLower(id)
			if strings.TrimSpace(id) != id || !playerPattern.MatchString(id) || seen[k] {
				return false
			}
			seen[k] = true
		}
		return true
	}
	return false
}
func apply(old []byte, q command, rev string) (reply, []byte) {
	fail := func(s string) (reply, []byte) { return reply{Error: s}, nil }
	// The vault stores ciphertext only. Neither the invitation nor device tokens are persisted there.
	key := sha256.Sum256([]byte("squad-v1:" + q.Code))
	block, _ := aes.NewCipher(key[:])
	box, _ := cipher.NewGCM(block)
	token := digest([]byte(q.Token))
	t := teamRecord{Owner: token, Access: map[string]string{}, Removed: map[string]bool{}}
	if len(old) > 0 {
		n := box.NonceSize()
		if len(old) < n {
			return fail("Invalid team")
		}
		plain, err := box.Open(nil, old[:n], old[n:], nil)
		if err != nil || json.Unmarshal(plain, &t) != nil || t.Owner == "" {
			return fail("Team closed")
		}
	} else if q.Action != "create" {
		return fail("Check your invitation code")
	}
	leader := token == t.Owner
	member := t.Access[token]
	result := reply{Team: &t.Squad, Rev: rev}
	describe := func() reply {
		result.Leader = t.Leader
		result.Paused = t.Paused
		if leader {
			result.Self = t.Leader
			result.Invite = t.Invite
		} else {
			result.Self = t.Access[token]
		}
		for _, id := range t.Access {
			result.Joined = append(result.Joined, id)
		}
		return result
	}
	contains := func(l lineup, id string) bool {
		for _, v := range l.Members {
			if strings.EqualFold(v, id) {
				return true
			}
		}
		return false
	}
	rotate := func() bool {
		b := make([]byte, 16)
		if _, err := rand.Read(b); err != nil {
			return false
		}
		t.Invite = strings.ToUpper(hex.EncodeToString(b))
		t.Paused = false
		return true
	}
	switch q.Action {
	case "read":
		if !leader && member == "" {
			return fail("Membership ended")
		}
		return describe(), nil
	case "create":
		if len(old) > 0 {
			if leader {
				return describe(), nil
			}
			return fail("Code in use")
		}
		if q.Leader != "" {
			if !contains(q.Lineup, q.Leader) {
				return fail("Include the leader in the lineup")
			}
			t.Leader = q.Leader
			if !rotate() {
				return fail("Try again")
			}
		}
		t.Squad = q.Lineup
	case "rotate", "revoke":
		if !leader {
			return fail("Only the leader can manage invitations")
		}
		if q.Rev != rev {
			return fail("Refresh the team first")
		}
		if t.Leader == "" {
			return fail("Set your leader ID first")
		}
		if q.Action == "revoke" {
			t.Paused = true
			t.Invite = ""
		} else if !rotate() {
			return fail("Try again")
		}
	case "rename":
		if member == "" || leader {
			return fail("Members only")
		}
		if q.Rev != rev {
			return fail("Refresh the team first")
		}
		if t.Removed[strings.ToLower(q.ID)] || contains(t.Squad, q.ID) && !strings.EqualFold(q.ID, member) {
			return fail("Choose another ID")
		}
		for i, v := range t.Squad.Members {
			if strings.EqualFold(v, member) {
				t.Squad.Members[i] = q.ID
			}
		}
		t.Access[token] = strings.ToLower(q.ID)
	case "join":
		if t.Paused || subtle.ConstantTimeCompare([]byte(t.Invite), []byte(q.Invite)) != 1 {
			return fail("Invitation inactive. Ask for a new code")
		}
		if strings.EqualFold(q.ID, t.Leader) {
			return fail("That ID belongs to the leader")
		}
		if leader || member != "" {
			return describe(), nil
		}
		id := strings.ToLower(q.ID)
		if t.Removed[id] {
			return fail("Ask the leader to add you again")
		}
		for _, v := range t.Access {
			if v == id {
				return fail("Already joined on another device")
			}
		}
		present := false
		for _, v := range t.Squad.Members {
			if strings.ToLower(v) == id {
				present = true
			}
		}
		if !present {
			if len(t.Squad.Members) >= slots[t.Squad.Mode] {
				return fail("Team is full")
			}
			t.Squad.Members = append(t.Squad.Members, q.ID)
		}
		t.Access[token] = id
	case "update", "delete":
		if !leader {
			return fail("Only the leader can edit")
		}
		if q.Rev != rev {
			return fail("Team changed. Refresh before editing.")
		}
		if q.Action == "delete" {
			t = teamRecord{}
			result.Team = nil
			break
		}
		if q.Leader != "" {
			if t.Leader != "" && !strings.EqualFold(q.Leader, t.Leader) {
				return fail("Leader cannot be changed here")
			}
			for _, id := range t.Access {
				if strings.EqualFold(id, q.Leader) {
					return fail("This ID is already joined")
				}
			}
			t.Leader = q.Leader
		}
		if t.Leader != "" && !contains(q.Lineup, t.Leader) {
			return fail("Keep the leader in the lineup")
		}
		keep := map[string]bool{}
		for _, id := range q.Lineup.Members {
			k := strings.ToLower(id)
			keep[k] = true
			delete(t.Removed, k)
		}
		for _, id := range t.Squad.Members {
			k := strings.ToLower(id)
			if !keep[k] {
				t.Removed[k] = true
			}
		}
		if len(t.Removed) > 100 {
			return fail("Create a new team to reset the removal list")
		}
		for k, v := range t.Access {
			if !keep[v] {
				delete(t.Access, k)
			}
		}
		t.Squad = q.Lineup
	case "leave":
		if member == "" {
			return fail("Membership ended")
		}
		delete(t.Access, token)
		for i, v := range t.Squad.Members {
			if strings.ToLower(v) == member {
				t.Squad.Members = append(t.Squad.Members[:i], t.Squad.Members[i+1:]...)
				break
			}
		}
		result.Team = nil
	default:
		return fail("Invalid action")
	}
	plain, _ := json.Marshal(t)
	nonce := make([]byte, box.NonceSize())
	if _, err := rand.Read(nonce); err != nil {
		return fail("Try again")
	}
	return describe(), box.Seal(nonce, nonce, plain, nil)
}
