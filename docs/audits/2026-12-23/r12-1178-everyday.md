# Twelfth pass: PR 1178 (My profit, garden, mining, spade reminder) and PR 1160

Read whole: `CustomProfit`, `ProfitBasket`, `ProfitBook`, `ProfitCommands`, `PickupBook`, `PickupLog`, `SackRows`, `Mantid`, `GardenQuiet`,
`PestLedger`, `MiningQuiet`, `SpadeReminder`, `SpadeGuesser`, `DianaBurrows`, `BurrowPatterns`, and the tests of the new classes.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Spade reminder (`SpadeReminder`) | It waits for the fight by comparing the mob's name with the dig line. Tags carry a tier ("Exalted Minotaur", SBO `DianaMobDetect.kt`) and the Siamese Lynxes are called Bagheera and Azrael (Skysoft `EventFeatureConfig.kt`), so "Chain done · use your spade" came in the middle of those fights | The tier is allowed in front and the lynx names are known |
| Burrow chains (`DianaBurrows`, older) | Only totals of 4 and 8 counted. An Archaic Spade gives 6 and Erudite adds 2 (docs/game), so those players had no chain progress, no triggers and no reminder. SBO reads any total | Any total from 2 up counts |
| My profit and Pickups (`SackRows`) | A gemstone's name starts with its stat icon. If the item list has another icon or none, the row had no id: My profit skipped it and showed "at least" from then on, Pickups gave it no value | The icon is skipped, and a gemstone falls back to its id (`ROUGH_RUBY_GEM`) |
| My profit lists (`ProfitBook`) | One entry with a typing mistake, or from a newer version, was deleted for good by the next `/sbu profit` command | Unreadable entries are saved again unchanged |
| Mantid stacks (`Mantid`) | The first profile id after landing counted as a profile change and dropped kills made before it | Only a change from a known profile clears them |
| Fossil shapes (PR 1160) | The notice said LGPL-3.0-only | LGPL-3.0-or-later, as `fabric.mod.json` says at the named commit |

## Checked, nothing to fix

- Double counting in My profit: pickup then sack, withdrawal, menu moves, drop and re-pick, sack compaction and lists that share an item.
- Late sack reports across a warp: matches and the time window survive, another profile starts empty, nothing goes to the old profile.
- Share codes: 16 KiB limit both ways, strict fields, nothing executed, a pasted list gets a free name and id. Deleted ids are never reused.
- `PickupBook`: the new "no credit" path leaves the Pickups card as it was.
- `GardenQuiet`: only the exact hoe pitch, vacuum shots only with a vacuum in hand and one second after. Relative sounds are left alone.
- `MiningQuiet`: each sound is watched only in its own case, and an unknown heat, height, area or corpse count leaves it audible.
- `MineshaftMarks`: "corpses left" is now 0 instead of absent when all are found. Nothing else in the mod reads it.
- Fossil shapes: the file at the named commit is the same as our local copy, and all six shapes, tile counts and turns match it.
- Defaults: My profit's card starts hidden, Mantid and both quiet features start off, the reminder is one small line per chain.

## Needs a live check or a decision

- **Personal compactor.** The raw loss is recognised only when it is an exact multiple of the recipe. A pickup in the same tick
  (155 + 10 - 160) is not, so up to one craft can be missing from the raw count. Record one compactor run.
- **Gemstone sack rows**: no recording has one. The icon comes from item names and chest rewards in Skyblocker and SkyHanni.
- Both harp rules in `mining.quiet` also silence other harp notes in those moments, and a vacuum in hand silences other players' shots. Documented.
- Any sack row without a known id marks every list in place as "at least" until it is reset, even if the item is on no list.
- Chains of 6 or 10: the totals come from the game guide and SBO, no recording has one.
