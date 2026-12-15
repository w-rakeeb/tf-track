# TF TRACK • Next milestone

## Android 1.1

The roster works offline. Public GitHub releases supply updates. The data vault remains separate and private. The Vercel project deploys the **service** directory from **main**. Its root currently serves a small status page.

## Website planned next

- Preserve the TF TRACK logo, poster, colors and roster layouts. Add a responsive roster, player editor, match timeline and leaderboard search.
- Join an existing encrypted room by code. Read the same profiles, photos, custom fields, session keys and per-field timestamps as Android.
- Use the existing sync protocol in [Development](DEVELOPMENT.md). Validate encryption, merging, conflict handling and backup interoperability with test data before connecting a real roster.
- Keep keys and codes out of URLs, analytics, public source, deploy previews and server logs. Keep private storage separate from public application releases.
- Retain the zero Vercel Blob design. Monitor GitHub storage and function costs before expanding access.
- Explore an optional Discord bot for lookup inside authorized servers. Discord has no supported global username directory for this use.

## Later

Evaluate a Windows client after the website shares a working roster with Android.
