# Build and operations

## Android

Windows, JDK 21, Android SDK platform android-37.0 and Build Tools 36.0.0. The native Java app targets API 37 and supports API 26 and later. No Gradle project or embedded server credentials are needed.

```powershell
.\Build.ps1 -Sdk $env:ANDROID_HOME -Jdk $env:JAVA_HOME
adb install -r .\release\TF-TRACK.apk
```

The build compiles resources and Java, runs JVM tests with a checksum-pinned JSON test dependency, dexes, aligns, signs and verifies the package. The first build needs Maven Central for the test JAR. Android supplies its own JSON implementation at runtime.

Keep **work/install.p12** and **work/signing.txt** together in secure offline storage. A fresh checkout creates a different key. It cannot update the owner’s installed build. Never commit the work folder. For each release, update Android version metadata and the version displayed in MainActivity, verify the signed APK, publish the versioned GitHub release with its SHA-256 and update **service/public/version.json** to point at the published version. The Vercel production branch is **main**, rooted at **service**. GitHub Releases provides public APK downloads. The app checks the latest non-prerelease tag directly. Publish a vMAJOR.MINOR.PATCH tag and keep the APK filename TF-TRACK.apk. The Vercel version manifest is a fallback for GitHub rate limits and the update source for 1.0 clients.

## Sync service

Run `go test ./...` inside **service** with Go 1.26+. The function uses a write-enabled deploy key restricted to a separate private storage repository. The origin and GitHub host key are pinned in **api/sync.go**. Configure production-only sensitive variables in Vercel.

| Variable | Purpose |
| --- | --- |
| VAULT_KEY | Dedicated OpenSSH private key for the isolated storage repo |
| ROOMS | Comma-separated SHA-256 verifiers, with no spaces |

Generate a fresh random invite with **tools/New-Room.ps1**. Store the code privately. Append only the verifier to the list and redeploy. Removing a verifier denies future requests for that room on the current endpoint. Older deployments and Git history may retain data. After a compromise, migrate to a new code and review access to old deployments. Anyone with source push access can change the production function. Limit collaborators accordingly.

### Protocol for future clients

Normalize the room code to 32 lowercase hex characters with no separators. All hashes below use SHA-256 over UTF-8. Send POST JSON to `/api/sync` over HTTPS. No credentials in URLs.

- **key** is lowercase hex of the digest of `room:` followed by the code. The server stores the hex digest of this key as the verifier and filename.
- **Read** with only key. The reply contains a revision and optional base64 payload.
- **Encrypt** UTF-8 schema v1 JSON with AES-256-GCM using the raw digest of `data:` followed by the code. Prepend a fresh random 12-byte IV to ciphertext with its 16-byte authentication tag and encode in base64.
- **Write** with key, base set to the read revision, and data. Re-read and merge after HTTP 409. Stale revisions and non-fast-forward pushes are rejected. No forced writes.
- Custom labels use newline-delimited values under extra:FIELD keys. Optional photo fields hold a small base64 JPEG. Pre-1.1 clients reject these optional fields. The payload includes players with stable UUIDs, fields and per-field millisecond edit timestamps. Session keys contain a timestamp and UUID. Deletions retain a redacted marker for synchronization.

Designed for small private groups. Maximum encrypted payload is 1 MiB per room. The function shallow-clones the vault into memory. Each changed snapshot creates a commit. Account limits for GitHub, function calls, compute and transfer still apply. There is no Vercel Blob, database, background polling service or paid storage integration.

## Browser

The website uses static HTML, CSS and classic scripts in **service/public**. Serve that directory at the root of a local HTTP server on localhost. No npm install, client secrets or build step is required. The sync function stays at **/api/sync**. Keep the Android update manifest at **/version.json**. Push a feature branch for a Vercel preview before fast-forwarding **main**. Never use real room credentials on preview deployments. Roll back web changes by reverting the web commit and pushing the revert.

After the Android build has installed its pinned **work/json.jar**, set JAVA_HOME to JDK 21 and run **node tools/web-test.cjs** with Node 24 from the repo root. This offline check uses synthetic keys and snapshots in an ignored work directory. It compiles Android Cloud and Roster unchanged, checks two-way encrypted backup interoperability, simulates a concurrent update and tests deletion and restore. Run **go test ./...** in service for the sync function.

The web catalog mirrors Stats, Roster and Community in the Android source. Keep the season lists, metric units, team slots, fields and presets aligned when changing those classes. Never put room codes or team keys into shareable card URLs.

### Discord scanner

Both clients share **service/public/scan**. The web editor loads the worker and OCR engine only after **Read text**. Android packages the same files into assets. The private scan activity allows only the bundled files and an in-memory image on its local origin. The OS camera receives a temporary URI grant for a single JPEG. Shared PNGs remain read-only. A user can always enter both names manually.

Run **node tools/scanner-test.cjs** with Node 24 to verify the packaged WebAssembly engine, English model and name parsing offline. The screenshot fixture contains a fictional profile.

Use a synthetic screenshot with two lines and test dark and light backgrounds. Check cropping, Swap lines, Use names, closing without changes, a failed scan and a second scan. Confirm no raw images or OCR candidates are sent to a network endpoint. Use HTTPS or localhost for the browser camera.

For Card Studio, test a full ID outside leaderboard coverage. Switch between Ranked and Sponsor and verify that placement, score and sponsor or league stay scoped to the player, season and mode. Save an image from each mode. A custom image must show its source and never generate a public result link. Open a real published result to check the separate read-only path.
