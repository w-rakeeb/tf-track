# TF TRACK on the web

[Product tour](https://tf-track.vercel.app/showcase/) · [Standings](https://tf-track.vercel.app/) · [Roster](https://tf-track.vercel.app/#roster) · [Teams](https://tf-track.vercel.app/#teams) · [Card Studio](https://tf-track.vercel.app/#studio)

## Find a player

Choose a season and mode, then filter by player, club or platform. Use **/** or **Ctrl K** to focus search. Click a name for details, an invitation to compare or a card. Gold tags mark named official clubs in the feed. Select **Players** or **Clubs** and use **All seasons** with a full Embark ID or club tag to search published boards. Only the same ID is matched. A renamed account can have a separate history. Club totals sum published members and ties share a position.

**Compare** accepts two full IDs. Pick the same board to see placement and score differences or compare all modes. **Stats** summarizes the selected feed. A dash means an absent measurement or no position change. **Favorites** follows public players and clubs in this browser.

The [Enhanced Leaderboard](https://the-finals-leaderboard.com/) provides public standings. Board coverage varies. The current season can lag the game and some players don't appear. The load time is when your browser fetched the data. Use refresh to request it again. A missing result says nothing about account ownership. An All Seasons search may make many small requests. Close the dialog to stop requesting more.

## Bring your roster from Android

1. In Android **Settings → Storage & sync**, make a JSON backup. In a shared room, use **Sync now**, then **Room code → Copy code**.
2. On a trusted browser open **Roster → Sync** or the cloud button in the header. Paste the private code and select **Connect & merge**. This uploads local entries, including notes and session history. Use a fresh browser profile if you want to keep your existing browser data separate.
3. Open **Storage & sync** to check status. Saving triggers sync. While the page is visible you can check every two or five minutes, or on open and edits. Use **Sync now** before closing if a change matters. The newest field edit wins. A deletion leaves a minimal marker. A restore can revive a deleted player.
4. For a one-time transfer, use **Export JSON** or **Restore backup** in the same panel. A backup is readable by anyone with the file. It includes active players and sessions, excluding access codes, preferences and team credentials.

The browser stores roster data and credentials in local site storage. The roster is encrypted in your browser for sync. Anyone with your room code can edit the shared roster. Disconnecting retains your local data. Clear site data only after exporting a backup and considering the team access you will lose. Existing authorized rooms work with the web client. Creating new rooms is operator-managed.

## Track games

Use **Add player** or **+** and enter Name#0000. Choose multiple presets or add your own options under **Your tags**. Existing custom labels stay on saved players. Deselect an option to remove it from a player. Empty custom fields disappear on save.

For Discord, enter the display name and then the username. **Scan Discord** lets you capture a camera photo, choose an image or paste a screenshot. The browser downloads the scanner when you first read text. All image processing runs locally. Frame the two lines and choose **Read text**. The scanner looks for the handle beneath the display name and drops trailing status text after common Discord separators. Check both fields before **Use names**, especially punctuation and digits. You can swap the lines or type corrections. The English model may miss decorative characters, non-Latin text or icons. Save the player to keep your edits. Use **Photo** separately for an avatar.

Games entered in the editor are the games played before logging sessions. Use **History** to record the mode, date, game count and note. The roster totals both. A private player card uses your notes and manual ratings. Check its visibility settings before sending. Review a filtered list before copying it.

## Set up a team

Save your full ID in **My profile**. It identifies you in a lineup but does not authenticate your game account. Create up to five teams per browser, including teams you join. The creator is the leader. To let people join, open **Invitations**, create a private code and share it directly. Invitations are separate from room codes. An invited player can claim an unclaimed listed ID. Refresh after other members join. Leaders can edit the lineup, replace invitations, pause new joins or delete the team. Members can update their team ID and leave.

Your browser holds its own membership or leader credential. Site data deletion can permanently lose that access. Shared lineups use the same team service as Android. A roster code does not copy your local teams, access keys, profile, favorites, themes or drafts.

## Make a card

**Custom** works with any full Embark ID. Choose Ranked for league and rank score, or Sponsor for sponsor name and fans. Add placement and club if you want them shown. Enter digits without commas. Leave optional fields blank to hide them. Manual entries stay in this browser and the image carries a **Custom** label.

For published results, choose the card icon on a result or switch to **Leaderboard** in Card Studio. Public details are read-only. League emblems appear for Ranked. If the board has no result, use **Make a custom card**.

Select artwork, accent, contestant and signature. Save a 1080 × 660 PNG or share it. If device sharing is unavailable the browser tries image copy or download.

On leaderboard cards, **Copy link** opens a fresh lookup for the public ID, board and display options. The result can change. The link omits your personal text, contestant and roster notes. Hidden public fields are display choices and can be shown again. Save the image for a fixed snapshot.

## Privacy and hosting

[Source](https://github.com/w-rakeeb/tf-track) · [Operations](DEVELOPMENT.md) · [Data and artwork credits](CREDITS.md)

Public stats requests go to the leaderboard provider. Discord scan images stay on the device. Camera access ends on capture or when you close the scanner. Creator portraits load from Twitch and YouTube. The app does not install an analytics tracker. The private sync service and the public website share the Vercel project. No Vercel Blob storage is used. Hosting, GitHub and upstream service limits still apply.
