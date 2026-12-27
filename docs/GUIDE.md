# Field guide

[Overview](../README.md) / [Releases](https://github.com/w-rakeeb/tf-track/releases/latest)

## Add players

Tap **+** on Roster and enter the complete Embark ID with its four-digit suffix, such as `Orbit#0123`. Older entries keep their original names until you supply the missing code. On History, **+** opens a player picker to log a session. Only the ID is required. Select multiple blocks in any category. Tap a block again to remove it. Tap a category to open its options. Type a new label and tap **+** or **Done**. Hold a custom option to remove it from the current draft and hide it from future suggestions. Other saved profiles keep their values.

Choose **Add custom field** for an extra category like Playstyle. Create its options just like a built-in category. Removing the field hides it on new forms and clears it on the draft. Other profiles keep their saved values. Suggested fields are device preferences. Saved values travel with each player.

**Prior games** is the number already played before you started logging sessions. **Rank score** can be entered manually or copied from a leaderboard result. Selecting several ranks displays the first one on the card. No game sign-in is required.

For Discord, enter the display name first and the username second. **Scan Discord** accepts a camera photo or a screenshot from the system picker. Frame the two lines or drag a box around them, then tap **Read text**. The scanner looks for the username before a status or pronoun separator. Check the spelling, dots, digits and underscores. If the camera returns an unreadable photo, choose **Retake photo** or **Choose image** without leaving the draft. You can swap the lines, select another detected line or type a correction. **Use names** changes only the draft. Save the player when you are ready.

Scanning uses the bundled English text model on the device. Stylized names, non-Latin text, emojis and glare may need manual entry. Use **Add photo** separately to save an avatar. Scans do not become player photos.

In the tag picker, defaults appear first. **Your tags** includes custom options and older labels already saved with players. Hold a custom tag to remove the suggestion. Other players keep their saved values.

[Player editor](editor.png) · [Scan review](scan.png) · [Tag picker](tags.png) · [Ranked card](studio.png) · [Sponsor card](sponsor.png)

## Ranks and More

**Ranks** starts with Season 12. Choose a season or special event, then pick the board. Switch between player and club searches using the icon at the left of the search bar. Early seasons also have platform filters. Use the arrows to change pages. The sort strip opens order, league and page size controls. Tap the selected order to reverse it. Gold tags identify clubs with an official name in the feed. **More → Web leaderboard** opens the provider’s website separately. The external arrow on ranked boards opens [Embark’s official standings](https://id.embark.games/the-finals/leaderboards/s12).

Open a result for platform names, club, placement and the board’s own score. **Add to roster** creates a draft. **Review rank update** lets you review ranked scores before saving. Sponsor fans, World Tour cash and other points never replace rank scores. From a saved player, **Ranks** submits their ID to the ranked board.

The [Enhanced Leaderboard API](https://api.the-finals-leaderboard.com/) supplies public standings. Results can lag behind the game. A missing result means the board did not return it. It says nothing about account ownership or whether someone plays the game.

- **My profile** is the person icon beside Settings on the roster. Settings includes **Storage & sync**, the roster layout and a default for showing Discord details on shared roster cards. My profile saves an Embark ID on this phone. Open the profile to request public standings across the selected season. **Career** opens All Seasons for your ID. The pencil edits your ID and bio or forgets the profile. Use **Make a card** from a season result. Only published leaderboard stats are available. This does not log into Embark. Team and card entries remain separate.
- **Players** and **Clubs** open from **Ranks** or **More**. **All Seasons** is the default. Before you search, you’ll see a preview of the most recent season for the selected mode. Enter an ID or tag to search every supported numbered season. Choose a specific mode to narrow the search. You can still select a single season or browse special events separately.
- **Overview** shows your best placement and latest seasons first. **Career** compares placements in the same mode. The club chart also counts distinct visible players by season. **Seasons** shows each result and flags incomplete seasons. Tap the season to open its full standings. Tap a club mode for individual contributions.
- **Identity** lists platform names and club tags published for the same Embark ID. Different IDs stay separate even if they share a platform name. **Members** groups players by the last season they appeared for a club tag. A tag can change hands and a player missing from the board may still be in the club.
- **Players** accepts a partial name, linked platform alias or full Embark ID. Pick Steam, PlayStation, Xbox or Embark to narrow the match. Exact match ignores capitalization. Open a result for public platform names, club, standings and score changes when available. Tap a board to see its ranking entry.
- **Clubs** accepts a tag, with or without brackets. Club data starts at Season 5. Each position comes from adding published members’ scores on one board and comparing the total with every other club on that board. Equal totals share a position. **Standings** opens each board’s contributing players. **Players** groups results by member, **Stats** shows account links and ranked leagues, and **Roster** filters by ID or alias.
- **Coverage** depends on published entries. Wide searches can be truncated. Retry missing boards if a request fails. Current player results are cached for two minutes and club snapshots for four hours. Older results can be cached on this device for 30 days. Refresh reloads the selected boards. A first all-season club search downloads multiple full leaderboards, so Wi-Fi is recommended.
- **Compare** takes two full IDs. Choose a season. The summary counts shared boards and higher finishes. Rows show available league, movement, level, score, club and mode-specific stats. A dash represents missing data.
- **Favorites** keeps public players and clubs separate from your private roster stars. Revisit a favorite in All Seasons to refresh its saved summary.
- **Teams** saves up to five lineups per device. Set your profile first. Create a team, choose its mode and type part of a name to find roster matches. Your ID takes the leader slot. For older teams, edit and save your lineup to set your leader ID. Free a slot first if needed.
- **Invitations** are optional. Open team settings to create, copy or share a code. The leader can replace a code or revoke it to pause new joins. Existing members keep access. Anyone with the code can join a free slot or claim an unclaimed listed ID. IDs are self-reported. Use **Refresh** for changes. Members can change their own team ID or leave. The leader edits the lineup, removes members or closes the team. Only the creator’s device holds the leader key. Keep its app data safe.
- **Card studio → Custom** works without a public result. Enter a full Embark ID and choose a season. Ranked offers placement, league and rank score. Sponsor offers placement, sponsor and fans. Club, contestant, signature, artwork and color are yours to edit. Tap a row to edit a value, clear it to remove it or uncheck it to hide it on the image. The exported card says **Custom**.
- **Card studio → Leaderboard** uses the selected board’s published numbers. A missing result can mean you are outside its coverage. Switch to Custom or try a different board. A leaderboard result does not verify account ownership.
- **Save PNG** opens the Android file picker. **Share** sends your 1080 × 660 preview to an app you choose. Check the preview before sharing.
- **Player cards** have two layouts and two color treatments. Select which stats, contact and report fields to include. Notes are off by default. Inspect the preview before sharing.
- **Creators** and **Official channels** link to creators and game accounts.

The device stores your profile ID, local lineups, invitation credentials, public favorites and card draft. Shared teams send the name, mode and member IDs to the service over HTTPS. Team records are encrypted in the private GitHub vault. Git history retains older encrypted revisions. A roster backup and shared room include players and sessions only.

## Import notes

Go to **Settings → Paste player notes**. Separate players with a new Embark ID line. Existing IDs are skipped. Review before importing.

```text
Embark ID: Orbit#5723
- Gameplay: Really Good
- Behavior: Friendly, Calm
- Discord Name: Orbit
- Discord Username: orbit.demo
- Main contestants: Light
- Rank: Diamond
```

Use JSON for a complete migration. A text report summarizes the game total and omits individual sessions.

## Find and review

Search any part of an ID, handle, tag or note. Tap the sliders to combine text, starred status and filters. Select several tags within one category to match any of them. A player must match each category you use. The apply button counts matching players. Use the star above the cards to show favorites. **Settings → Share current list** respects the current filters. Review the names and notes before sending.

Open a profile to copy the exact ID, edit details, star it or preview a PNG card. Switch between **Arena** and **After dark**. Uncheck **Discord** to leave out the display name, handle and photo. Notes are excluded by default. Review the image before sending. Use **Share image** to choose a destination in Android. **Log games** adds one dated session with a game mode. Older entries remain under Unspecified. Apply a game mode under History to see only sessions in that mode. Tap a session on the player page to read or remove it. **History** shows sessions across players.

## Save and restore

In **Storage & sync**, export a JSON backup through Android’s file picker. Backups are readable plaintext and exclude deleted records and room codes. Restore merges newer fields by internal record ID. Restoring a backup containing a deleted player can bring them back. Keep your backup and room code separate. Uninstalling removes local data.

## Share a room

Update all linked devices to 1.1 or later before adding custom fields or photos. Version 1.0 cannot read those fields. Room codes are issued by the host and are separate from app downloads. The encrypted room capacity is 1 MiB. Photos consume part of that space.

1. On the provisioned phone, open **Storage & sync → My private room**. Keep a separate copy of the code, then choose **Start syncing** to upload your current roster.
2. On another device, install the same APK. Go to **Storage & sync → Connect with a code** and enter the full code. Start with an empty roster if you only want to download the existing list.
3. Everyone with the code can read, edit and delete players. Joining merges the local list into the shared room. Never join a different room with records you do not intend to share.
4. Changes sync after saving. In **Settings → Roster sync**, choose checks every two minutes (default), every five minutes, or on open and edits only. Periodic checks pause during edits. Use **Sync now** before closing if the change matters. Offline edits stay local until the next successful sync.
5. Different fields merge independently. Simultaneous edits to one field use device timestamps. Use automatic device time. Sessions have individual IDs. Independently created players with identical names on disconnected devices may need manual cleanup.
6. **Disconnect** keeps the local copy. It does not revoke anyone else’s access. Room access is provisioned by the owner. Contact them to change a compromised code.

## Personalize and update

**Settings → Appearance** changes fonts, accent and display mode. Select **Saira** for the leaderboard typeface. Existing font choices are preserved. **Check for updates** compares your installed version with the latest public GitHub release. If GitHub rate-limits a network, the app uses the version file deployed from this repository. Anyone can download the signed APK. Install over the existing version to preserve your data.
