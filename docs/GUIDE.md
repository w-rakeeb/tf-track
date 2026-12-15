# Field guide

[Overview](../README.md) / [Releases](https://github.com/w-rakeeb/tf-track/releases/latest)

## Add players

Tap **Add player** and enter an Embark ID, including the four-digit suffix when available. Only the ID is required. Select multiple blocks in any category. Tap a block again to remove it. Tap a category to open its options. Type a new label and tap **+** or **Done**. Hold a custom option to remove it from the current draft and hide it from future suggestions. Other saved profiles keep their values.

Choose **Add custom field** for an extra category like Playstyle. Create its options just like a built-in category. Removing the field hides it on new forms and clears it on the draft. Other profiles keep their saved values. Suggested fields are device preferences. Saved values travel with each player.

**Prior games** is the number already played before you started logging sessions. **Rank score** can be entered manually or copied from a leaderboard result. Selecting several ranks displays the first one on the card. No game sign-in is required.

For Discord, type a username and choose **Fetch** to reuse a matching profile already saved on another player. For a new contact, enter the details manually or paste a Discord profile link or numeric ID. After confirmation, Fetch checks [Lanyard](https://github.com/Phineas/lanyard) and downloads an available avatar from Discord. A global username search is unavailable. Use **Add photo** to choose an image instead. The app saves a small square thumbnail with the player.

## Ranked standings

Tap **Ranks**. The initial view shows Season 12. Choose another ranked season, search by Embark ID or platform alias, and use **Next** to browse additional results. The external arrow opens [Embark’s official standings](https://id.embark.games/the-finals/leaderboards/s12). In-app standings use the [Enhanced Leaderboard API](https://api.the-finals-leaderboard.com/) and can lag behind the game. Players outside the published list will not appear.

Tap a result for platform names, club, placement, league and rank score when available. **Add to roster** or **Review rank update** opens an editable draft. Saving replaces the recorded rank and score with the draft’s values. From a saved player, **Ranks** submits that player's Embark ID to search for them.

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

Search any part of an ID, handle, tag or note. Tap the sliders for sorting or a tag filter. Use the star above the cards to show favorites. **Settings → Share current list** respects the current filters. Review the names and notes before sending.

Open a profile to copy the exact ID, edit details, star it or preview a PNG card. Notes are excluded by default. The preview shows the tags and contact information you will send. Use **Share image** to choose a destination in Android. **Log games** adds one dated session. Tap a session on the player page to read or remove it. **History** shows sessions across players.

## Save and restore

In **Storage & sync**, export a JSON backup through Android’s file picker. Backups are readable plaintext and exclude deleted records and room codes. Restore merges newer fields by internal record ID. Restoring a backup containing a deleted player can bring them back. Keep your backup and room code separate. Uninstalling removes local data.

## Share a room

Update all linked devices to 1.1 or later before adding custom fields or photos. Version 1.0 cannot read those fields. Room codes are issued by the host and are separate from app downloads. The encrypted room capacity is 1 MiB. Photos consume part of that space.

1. On the provisioned phone, open **Storage & sync → My private room**. Keep a separate copy of the code, then choose **Start syncing** to upload your current roster.
2. On another device, install the same APK. Go to **Storage & sync → Connect with a code** and enter the full code. Start with an empty roster if you only want to download the existing list.
3. Everyone with the code can read, edit and delete players. Joining merges the local list into the shared room. Never join a different room with records you do not intend to share.
4. Changes sync after saving and approximately every 30 seconds while the app is open, with pauses during edits. Use **Sync now** before closing if the change matters. Offline edits stay local until the next successful sync.
5. Different fields merge independently. Simultaneous edits to one field use device timestamps. Use automatic device time. Sessions have individual IDs. Independently created players with identical names on disconnected devices may need manual cleanup.
6. **Disconnect** keeps the local copy. It does not revoke anyone else’s access. Room access is provisioned by the owner. Contact them to change a compromised code.

## Personalize and update

**Settings → Appearance** changes fonts, accent and display mode. **Check for updates** compares your installed version with the latest public GitHub release. If GitHub rate-limits a network, the app uses the version file deployed from this repository. Anyone can download the signed APK. Install over the existing version to preserve your data.
