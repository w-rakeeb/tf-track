<a href="https://tf-track.vercel.app/showcase/">
  <picture>
    <source media="(max-width: 680px)" srcset="docs/showcase/cover-mobile.webp">
    <img width="100%" src="docs/showcase/cover.webp" alt="Play with them again. TF TRACK on Android and the web remembers your teammates in THE FINALS.">
  </picture>
</a>

<p align="center">
  <a href="https://tf-track.vercel.app/#roster"><strong>Web app</strong></a> ·
  <a href="https://github.com/w-rakeeb/tf-track/releases/latest/download/TF-TRACK.apk"><strong>Android APK</strong></a> ·
  <a href="https://tf-track.vercel.app/showcase/"><strong>Tour</strong></a>
</p>

**TF TRACK** is a teammate journal for **THE FINALS** on Android and the web. Save the player who held the last cashout, find them by a callout you remember, and invite them back for the next round.

<a href="https://tf-track.vercel.app/showcase/#roster">
  <picture>
    <source media="(max-width: 680px)" srcset="docs/showcase/roster-mobile.webp">
    <img width="100%" src="docs/showcase/roster.webp" alt="Add from Discord. A phone shows the player editor, with Orbit Prime and orbit.prime_27 captured on separate lines.">
  </picture>
</a>

Start with a full Embark ID. Scan the two Discord names on your device, check the spelling and add your own gameplay, behavior or voice tags. Find a player later by keyword, tag, mode or favorite.

<a href="https://tf-track.vercel.app/showcase/#teams">
  <picture>
    <source media="(max-width: 680px)" srcset="docs/showcase/teams-mobile.webp">
    <img width="100%" src="docs/showcase/teams.webp" alt="Build a trio. Match history and a three-person Ranked Cashout lineup with a leader, a joined player and a listed teammate.">
  </picture>
</a>

Log a session with the date, mode, games played and a note. Build a lineup from your roster. As leader, you can invite teammates, manage members and replace an invitation code.

<a href="https://tf-track.vercel.app/showcase/#ranks">
  <picture>
    <source media="(max-width: 680px)" srcset="docs/showcase/ranks-mobile.webp">
    <img width="100%" src="docs/showcase/ranks.webp" alt="Check the gap. Example standings on a laptop show 891 rank score between Redline and Kestrel.">
  </picture>
</a>

Look up a player or club across published seasons. Compare scores, follow changes in placement and save public IDs to favorites. Coverage depends on the [Enhanced Leaderboard](https://the-finals-leaderboard.com/). A missing result can mean the player is outside that board’s published range.

<a href="https://tf-track.vercel.app/showcase/#cards">
  <picture>
    <source media="(max-width: 680px)" srcset="docs/showcase/cards-mobile.webp">
    <img width="100%" src="docs/showcase/cards.webp" alt="Make your card. A Diamond ranked card and a Sponsor fan card for the same contestant.">
  </picture>
</a>

Export a **1080 × 660 PNG** from published results or design a custom Ranked or Sponsor card. When sharing a roster card, choose whether to include Discord details and personal notes.

## Keep your roster

Use the app locally without signing in. Export a JSON backup before switching devices, or join the same encrypted room on Android and the web. **Anyone with your room code can read and edit that roster.** Team invitations use a separate code.

[Android guide](docs/GUIDE.md) · [Web guide](docs/WEB.md) · [Releases](https://github.com/w-rakeeb/tf-track/releases/latest)

<details>
<summary><strong>Privacy and data sources</strong></summary>

- The system camera and file picker provide one image at a time. Text recognition runs on your device. Only names you confirm go into the draft. The Android app requests internet access only.
- Public searches and the ID used for a profile lookup go to the leaderboard provider. Profile IDs do not verify account ownership. Older season results may be cached for 30 days. The first all-season club lookup can use substantial data.
- Creators load portraits from Twitch and YouTube. The separate Web leaderboard opens a third-party site in Android WebView.
- Room sync uses a separate private GitHub repository. Sharing a lineup sends its name, mode and member IDs to the team service for encrypted storage. Local favorites, card drafts, themes and team credentials do not travel with a room code.
- The showcase uses fictional profiles and sample scores. Find the signed APK and its checksum on the [releases page](https://github.com/w-rakeeb/tf-track/releases/latest).

</details>

<details>
<summary><strong>Development and credits</strong></summary>

[Build and sync](docs/DEVELOPMENT.md) · [Roadmap](docs/CHECKPOINT.md) · [Artwork, fonts and licenses](docs/CREDITS.md) · [Leaderboard API](https://api.the-finals-leaderboard.com/)

</details>

Android 8.0+ · Built by [w-rakeeb](https://github.com/w-rakeeb)<br>
Independent fan project for THE FINALS
