# Round 12, part D: PR 1484 in everyday, items, garden, foraging, mining, performance and social

Every hunk of these seven areas read, with `SettingMoves`, `OneVoice` and `ColorCode`. Each fix has a test that fails without it.
Nothing was run in the game.

| Where | What was wrong | Now |
| --- | --- | --- |
| `SettingMoves`, Trophy Fish | "Also for every Gold" moved from the Fishing card (`fishing.tracker.gold_alerts`) without its saved value: who had turned it on lost it | the value moves to `fishing.trophy_collection.gold_alert` |
| `SettingMoves`, name tags | a name tag distance used through "My own numbers" on crowded islands only (`performance.preset_busy`) had no effect any more | it moves to Hide far-away things, on crowded islands only. If that already hides things everywhere, the old number waits, since it would reach too far |
| `PackPolicy` (setup codes) | a color setting is a kind of its own now, and the check for colors asked for a text: a stranger's code could store any text there | only a color, by code or name, or nothing |
| `WorldShapeRegistry` | the words of the color-blind option were dropped when the marks themselves had not changed: a treasure chest's seconds stood still | new words count as a change |
| Settings screen | eight settings said "Needs ..." though something still reads them with that switch off | no longer marked, list below |

Not idle, so no longer dimmed: `event_timers.remind_seconds` (own rules hear of an event this long before),
`frozen_treasure.rare_items` (marks in the ice, own rules), `bank_interest.min_loss` (a value for own widgets), `fees` of the
listing price (the price sign says what you keep), `chocolate_factory.tower_hours` (own rules), `mineshaft.cave_in_seconds` (how long a
shaft is offered to the party), `no_key` of the shaft supplies (the text own rules get) and `wood_rate.guard_seconds` (it counts most
with the axe rule off).

## Checked, nothing to fix

- Rare drops: the Collection log promises before Chat alerts, Pest profit and Corpse profit ask, and its banner counts only once it
  is on screen. With the banner off or hidden the others speak after half a second. The pet, contest, sack goal and craft news are
  told only where something was shown.
- Low air is on by default on every island; the trigger `extra_stats.low_air` stays for own rules while it is off.
- Colors: the shades used for an empty setting before are the defaults now, in all seven areas. Old codes with six or eight digits
  read the same, except where eight digits were refused before.
- Everything that asks before it deletes takes `confirm`, and the editors do not go through these commands.
- The other settings marked "Needs ..." in these areas, against every place that reads them.

## Open

- "My own numbers" everywhere with another preset on crowded islands: the old name tag distance did not count there, and now it does.
  Hide far-away things has no "everywhere but crowded islands".
- A setup code or shared rule made before this version keeps the old ids; they are left out as unknown when somebody adds it.

## Not covered

The settings screen, the color picker and the command table themselves, the words in the language files, the other feature areas,
and the game.
