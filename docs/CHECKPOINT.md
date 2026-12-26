# TF TRACK • Next milestone

## Android and web 1.8

The roster works offline. Public GitHub releases supply updates. The data vault remains separate and private. The Vercel project deploys the **service** directory from **main**. Its root serves [TF TRACK on the web](https://tf-track.vercel.app/).

- The TFT monogram and Saira typeface are available on both platforms. Saved appearance preferences remain in place.
- **Scan Discord** reads a camera image or screenshot locally. Review the display name and username before applying them. The old link lookup is retired.
- Custom Ranked and Sponsor cards use self-entered stats. Leaderboard cards use published results. Website links are available only for published cards.

## Next Android review

- Review Community and expanded profiles once reliable account data is available.
- Evaluate verified team identity, leader recovery, service capacity and abuse controls before wider rollout. The current five-team cap is local. Team IDs are self-reported.
- Check small phones, tablets and enlarged text on more physical devices.

## Website and Android interoperability

- [Website guide](WEB.md) · Public leaderboard card links, private rosters, session history, team invitations and settings are available.

- Test additional phones and low-bandwidth connections. Explore offline loading of the web client.
- Join an existing encrypted room by code. Read the same profiles, photos, custom fields, session keys and per-field timestamps as Android.
- Use the existing sync protocol in [Development](DEVELOPMENT.md). Validate encryption, merging, conflict handling and backup interoperability with test data before connecting a real roster.
- Keep keys and codes out of URLs, analytics, public source, deploy previews and server logs. Keep private storage separate from public application releases.
- Retain the zero Vercel Blob design. Monitor GitHub storage and function costs before expanding access.
- Evaluate additional OCR languages and test camera accuracy with glare, stylized names and lower-resolution displays.

## Profile and community checkpoints

- **Name history** · Record changes to Embark IDs, Discord usernames, display names and platform aliases over time. Retain the source and observed date of each change. Keep an immutable local profile ID through renames. Let the owner correct a mistaken match. Never infer past names from an unrelated player who reused a name.
- **Profile privacy** · Let users hide their current name, individual platform aliases and former names independently. Apply these choices to roster views, public profiles, search, comparisons and exported cards, with a preview of the recipient’s view. Keep private aliases out of shared data unless explicitly included.
- **Verified sign-in** · Investigate supported Embark and Discord authorization. Keep local ID lookup available. Require proof of ownership before claiming a public profile.
- **Community profiles** · Expand the public player page, comments and positive or negative reputation. Plan abuse reporting, rate limits, removal and moderation first.
- **Meta and loadouts** · Design the meta directory and a shareable loadout builder. References include [THE FINALS Loadout](https://thefinalsloadout.com/meta-weapons) and [Randomizer](https://the-finals-randomizer.vercel.app/-/HVMS32GOFBMOSPEMMGBD).
- **Public stats** · All Seasons uses supported seasonal feeds for native player and club histories. Keep exact Embark IDs separate until a stable identity source can link renames. Add a live creator feed when platform access is available.
- **Portability** · Plan optional export and private sync of named lineups, public favorites and card drafts separately from shared roster notes.

## Later

Evaluate a Windows client after the website shares a working roster with Android.
