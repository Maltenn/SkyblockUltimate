# Round 12, part C: PR 1484 in combat, dungeons, fishing and world

Read from the code, not played.

| Where | What was wrong | Now |
| --- | --- | --- |
| `SettingMoves` | The Trophy Fish notice moved from the Fishing card, and its switch with it, but not the one for every Gold (`fishing.tracker.gold_alerts`): who had it on lost it. | It moves too, unless the Fishing card was off and it had no effect. `SettingMovesTest` |
| `WorldShapeRegistry` | With color-blind safe colors, new words were dropped while the marks beside them stayed the same. The seconds of a treasure chest (labels off) stood still until its box changed color. | Marks and words are both compared. `WorldTest` |
| `Arachne`, `Zealots`, `SlayerMinibosses` | The color was dimmed as "Needs" the box, although the line to the mob uses it with the box off. | Not dimmed. Other players' minibosses still need their switch. `StillCountsTest` |
| `SlayerTracker`, `HoppityEggs` | The percent and seconds of "boss soon" and the minutes of "egg respawns" were dimmed with the alert off, but the triggers `slayer.spawn_soon` and `world.hoppity_egg_wasting` still use them. | Not dimmed. `StillCountsTest`, `HoppityEggsWarnTest` |
| `Sacrifice` | "Show profit" was dimmed with the card off, but the estimate beside the altar uses it. | Not dimmed. `StillCountsTest` |
| `LavaView` | The reverse: the own color does nothing without seeing through lava, and only the tint beside it said so. | Both say so. `LavaViewTest` |

Every test was seen failing before its fix, except the one case of a Fishing card that was off.

## Settings that went away here

Compared by script, old ids against new. Three are gone: `dungeons.breaker.slot` and `fishing.tracker.trophy_alerts` (moved already) and
`fishing.tracker.gold_alerts` (above). No feature id changed. Nothing else in the repository reads the old ids.

## Checked, nothing to fix

- **One voice:** End Stone Protector, Dojo quest, puzzle failed, slayer and Ghost drops, rare chest rewards. The feature that speaks says so only
  after its own switch let it, and the other one then waits and speaks if nothing came.
- **Colors:** all former readers against `ColorCode`. Codes with 6 or 8 digits read as before, with the same alpha for six digits (slayer rewards and
  Rift Guide keep theirs). Some that fell back to the default (`#`, names, 8 digits for doors) now count. An empty old value gives the default.
- The new defaults in place of an empty text are the colors that were drawn before.
- The 271 settings in these four areas that name another one: every line that reads one was listed by script and looked at; the code around it
  was opened only where the line left a doubt.

## Open

- A color the player picks is still swapped by the safe colors when it is the shade another mark of the same group uses by default, such as
  green for a missing shuriken. The registry only sees the color, not where it comes from.
- Who switched Trophy Fish off as a whole, but kept the Fishing card, no longer gets a notice for a new fish.
- `RareRewards` waits half a second for the banner; a warp in that moment loses the notice.
- `PlotBorders` (garden, not this part) compares only its shapes before it hands over new words, too.

## Not read

Wording in the language files and search words, `playtest.json`, game tests, and most tests that only changed with the names.
