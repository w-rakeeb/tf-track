// Package handler stores opaque, client-encrypted rooms in an isolated repository.
package handler

import (
	"bytes"
	"context"
	"crypto/sha256"
	"crypto/subtle"
	"encoding/hex"
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"os"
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
	Key  string `json:"key"`
	Base string `json:"base"`
	Data []byte `json:"data"`
}
type reply struct {
	Rev  string `json:"rev"`
	Data []byte `json:"data,omitempty"`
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
	if !allowed(q.Key) {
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
	return reply{Rev: digest(q.Data)}, 200
}
