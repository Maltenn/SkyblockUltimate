# Sweep round 2, 10: everything written to disk

The fault below was seen in failing tests before the fix.

| Fault | Fix | Test |
| --- | --- | --- |
| **High.** A file the mod could not use at start (cut off, from a newer version, or held by another program) was lost: the first save copied it over the last good `.bak`, the second save removed it. This held for settings (when the backup was good), tracker totals, waypoints, HUD layout, saved styles, item looks, pets, quivers, notices, the recording guide, playtest progress and damaged walked paths. | `AtomicFiles` remembers such a file and moves it to `<name>.broken` at the next save. The good `.bak` stays. If it cannot be moved yet, that save fails and nothing is written over. Downloads, command memory, NPC skins and saved chat keep no such copy (a cleared chat must be gone). Forgetting walked paths deletes the kept copy too. | `AtomicFilesTest.aFileFromANewerVersionIsKeptWhenTheGameSaves`, `aDamagedFileNeverReplacesTheGoodBackup`, `aDownloadLeavesNoCopyBehind`; `SettingsPersistenceTest.aSaveKeepsTheDamagedFileAndTheGoodBackup`; `TrackerStoreTest.aDamagedTrackerFileStaysOnDisk`; `WalkedPathBookTest.forgetsTheIslandOnDiskToo` |

This settles two open items of [sweep 25](25-core-ui.md): the settings file held by another program, and the style file from
a newer version. Only one `.broken` copy is kept per file, the latest.

## Found, not fixed

Found by reading, not proven with a test:

- Two game windows in one folder: the last one to save wins for settings, waypoints, styles, HUD layout, pets and quivers.
  Trackers are one file per profile, so two different accounts only share the file used before a profile is known.
- Text replacements: a damaged file starts an empty list although a good `.bak` lies beside it. A test and
  `docs/everyday.md` say this is intended, so it needs a decision.
- `ContestBook` keeps the date of every contest older than the newest 600 without a limit: about 11 characters each, so slow.
- Pets and quivers: a failed write is tried again only at the next change, and one bad entry drops the whole file (now kept aside).
- Waypoints and HUD layout: a single entry that cannot be read is skipped, and is gone from the file after the next save.

## Read without a fault

- When it is saved: settings and waypoints within about 2 seconds, trackers and walked paths within a minute. A normal close saves
  everything and waits up to 5 seconds for the writer. A crash loses only that much.
- `SaveSlot`, `SettingsStore`, `CustomContent`, `BazaarHistory` (old format still loads), chat history (size and server caps),
  command memory, NPC skins, notes, the recorder and far terrain (45 days, capped, saved in one step).
- How about 100 feature books are written and read: separators, caps, old rows, one bad row. Caps on both sides agree in
  `NaturalVeins`, `DianaGearBook`, `HollowsBook`, `SweepCurve` and `VisitorTally`.
- Alpha: tracker files carry the `alpha-` prefix.

Not read, or only searched for caps: how `Accessories`, `GeorgeSale`, `FishingRecords`, `TreasureLog`, `DianaHistory`, `WarpSuggest`,
`TabWidgets` and `BeaconTuner` limit what they save, and `ui/Styles`. No settings file of a released alpha was loaded; old formats were
checked by reading only.

## Only live Hypixel can settle

Nothing. To check by hand: close the game, cut `config/skyblockultimate/settings.json` in half, start, change a setting, wait three
seconds. The settings are back from the backup and `settings.json.broken` holds the cut file.
