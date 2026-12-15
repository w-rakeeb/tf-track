# Field guide

[Overview](../README.md) / [Releases](https://github.com/w-rakeeb/tf-track/releases/latest)

## Add players

Tap **Add player** and enter an Embark ID, including the four-digit suffix when available. Only the ID is required. Select multiple blocks in any category. Tap a block again to remove it. Use **+ Custom** for your own terms. A few short custom labels from other players appear automatically.

**Prior games** is the number already played before you started logging sessions. **Rank points** is a manually recorded value. Selecting several ranks displays the first one on the card. No game sign-in or automatic stat scraping is involved.

For Discord, type names directly or paste a user link such as `https://discord.com/users/<numeric-id>` and choose **Fetch**. This sends the numeric ID to [Lanyard](https://github.com/Phineas/lanyard) after confirmation. Only participants in that service are available. A username alone can be saved manually.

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

Open a profile to copy the exact ID, edit details, star it or share its report. **Log games** adds one dated session. Tap a session on the player page to read or remove it. **History** shows sessions across players.

## Save and restore

In **Storage & sync**, export a JSON backup through Android’s file picker. Backups are readable plaintext and exclude deleted records and room codes. Restore merges newer fields by internal record ID. Restoring a backup containing a deleted player can bring them back. Keep your backup and room code separate. Uninstalling removes local data.

## Share a room

1. On the provisioned phone, open **Storage & sync → My private room**. Keep a separate copy of the code, then choose **Start syncing** to upload your current roster.
2. On another device, install the same APK. Go to **Storage & sync → Connect with a code** and enter the full code. Start with an empty roster if you only want to download the existing list.
3. Everyone with the code can read, edit and delete players. Joining merges the local list into the shared room. Never join a different room with records you do not intend to share.
4. Changes sync after saving and approximately every 30 seconds while the app is open, with pauses during edits. Use **Sync now** before closing if the change matters. Offline edits stay local until the next successful sync.
5. Different fields merge independently. Simultaneous edits to one field use device timestamps. Use automatic device time. Sessions have individual IDs. Independently created players with identical names on disconnected devices may need manual cleanup.
6. **Disconnect** keeps the local copy. It does not revoke anyone else’s access. Room access is provisioned by the owner. Contact them to change a compromised code.

## Personalize and update

**Settings → Appearance** changes fonts, accent and display mode. **Check for updates** reads the release version from the GitHub-linked deployment. Download the signed APK through GitHub with an account that has access to this private repository. Install over the existing version to preserve your data.
