# TF TRACK

An Android and web roster, team planner and leaderboard companion for **THE FINALS**. Find a teammate by Embark ID, remember how they played, and pick up where you left off.

[**Open website**](https://tf-track.vercel.app/)　·　[Website guide](docs/WEB.md)　·　[**Download signed APK**](https://github.com/w-rakeeb/tf-track/releases/latest)　·　[Field guide](docs/GUIDE.md)　·　[Build & sync](docs/DEVELOPMENT.md)　·　[Credits](docs/CREDITS.md)　·　[Roadmap](docs/CHECKPOINT.md)

<p>
  <img src="docs/roster.png" width="31%" alt="Roster cards with league emblems and ratings" />
  <img src="docs/more.png" width="31%" alt="Profile, teams, players, clubs, comparisons and favorites" />
  <img src="docs/studio.png" width="31%" alt="Identity card preview and design controls" />
</p>

### Play together

- **More** · Save a local profile, explore clubs, compare two contestants and favorite public IDs. Lead a team, manage invitation codes or join a lineup. Explore creators and official channels.
- **Rankings** · Search players and clubs across all seasons or focus on one mode. Chart placements, explore club history and drill into a single season. Explore placements, platform aliases, club stats and member contributions from the [Enhanced Leaderboard API](https://api.the-finals-leaderboard.com/). Compare with [Embark’s standings](https://id.embark.games/the-finals/leaderboards/s12).
- **Scan Discord** from the camera or a screenshot. Check the display name and username before adding them to a draft. The recognition engine runs locally.
- **Card Studio** · Design a custom Ranked or Sponsor card with any full Embark ID, even outside the published standings. Export a 1080 × 660 PNG or switch to live leaderboard results.
- **Capture** an Embark ID, callouts, builds, experience, league, points and notes. Select presets and your own tags in separate groups.
- **Find** players by combining keyword, multi-select tags, custom fields and session mode. Star teammates and switch between cards, grid and compact rows.
- **Remember** each session with a date, mode, number of games and a note.
- **Move** your roster with a local JSON backup or an encrypted shared room. Share an Arena or After dark PNG card with optional Discord details and notes or send a filtered list as text.
- **Personalize** the interface with six accents, seven typefaces including Saira and light, dark or system mode.

### Privacy

Public downloads require no GitHub account. Your roster stays local until you join a private room. Shared storage is invite-only. Android requests only internet access. The system camera handles photos and the file picker provides the selected screenshot. TF TRACK never uploads scan images. Shared rosters use a separate private GitHub repository. Room codes, player data and signing material are excluded from this project. Screenshots use fictional profiles.

Players and Clubs run entirely in native Android views. Public search results and club snapshots are cached on the device. Older seasons can be reused for up to 30 days. The first full club search can use substantial data. The Creators page loads channel portraits from Twitch and YouTube. The leaderboard receives submitted searches and the saved ID when you open My profile. Local IDs do not prove account ownership. Card drafts, favorites and local lineups stay on the device. Sharing a team sends its name, mode and member IDs to the service for encrypted storage in the private GitHub vault. Treat invitation codes as private. The separate Web leaderboard opens the third-party site in an Android WebView. Scan images are processed locally. Only the names you confirm enter your draft.

[Preview a shared player card](docs/card.png) · [Open the player editor](docs/editor.png) · [Review a scan](docs/scan.png) · [See custom tags](docs/tags.png)

Android 8.0+ · Built by [w-rakeeb](https://github.com/w-rakeeb) · Independent fan project
