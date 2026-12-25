# Sweep 12b: PR 1484, engine (2026-12-25)

Scope: `api`, `core`, `domain`, `platform` of `git diff e30e5a67c af4ea0acf`. Each fix has a test that fails without it. Not checked live.

## Fixed

| Where | Was wrong | Now |
| --- | --- | --- |
| `SettingMoves` | The saved "notice for every Gold" (`fishing.tracker.gold_alerts`) was not moved when the notice went to Trophy Fish: who had it on lost it | Moves to `fishing.trophy_collection.gold_alert` |
| `SettingMoves` | A name tag distance set for crowded islands only (`performance.preset_busy` on "My own numbers") stopped working and had no row any more | Becomes the far-away limit for crowded islands only. It waits where that limit is already on for every island, so nothing more is hidden |
| `WorldShapeRegistry` | A group kept its old words when only the words changed: with color-blind safe colors, the seconds over a treasure chest (label off) stood still | New words count as a change |
| `PackPolicy` | Color settings are a kind of their own now and slipped past "nothing but a color": a pack could carry, or bring in, any text in one | Only a color, a color name or nothing, 24 characters at most |
| `DiagnosticsInput` | For the same reason a report showed whatever was once typed into a color setting | A color is shown, anything else is `<text, n chars>` |

## Checked, nothing to fix

- `SettingMoves`: runs on load only, a second load changes nothing, damaged values are left alone. Low air, Dungeonbreaker and sack alert moves.
- `SettingNeeds`: chains, circles, needs in another feature that is off. No feature reads it.
- `ColorCode`, `ColorField`: with and without alpha, `#`, lower case, names, empty, invalid. A picked color keeps the default's opacity.
- Settings page: heights after a change, undo and reset, unfolding lines, clicks and Delete on a dimmed row.
- Confirm steps of alias, nav, radial, to-do, tag, shard, alert and mute, also through the translated words (`clear confirm`).
- Color-blind marks: off, a mark is the same object; closed groups; the 2,000 shape limit counts the words.

## Needs a decision, or left

- With Trophy Fish switched off and the Fishing card on, no new Trophy Fish is announced any more. The move does not switch the whole feature on.
- "My own numbers" everywhere but another preset on crowded islands: the moved name tag limit now counts there too. There is no "all but crowded" choice.
- A pack added before the update and undone after it: a setting that moved in between is not put back. Old packs with such ids say "a setting this version does not know".
- Six typed digits are solid, also where the usual color is see-through (picking a named color keeps it see-through).
