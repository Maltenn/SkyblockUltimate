# Easy to use: mining (#1375)

Read: every feature, setting, card, notice, chat line and command of `features/mining`. About 200 language lines, 50 classes and
21 new search queries changed or added. No default, look, id or Hypixel pattern was touched.

## What was confusing

| Before | Now |
| --- | --- |
| `Claw Fossil?`, `Divan ?` for a guess | `probably Claw Fossil`, `Divan, about here` |
| `?`, `~+200`, `+1.2M +?` for missing prices | `no price`, `price unknown`, `+200 or more`, `+1.2M, some unknown` |
| `80 left · you 6 · 4 more` (Don Expresso) | `needs 80 · you gave 6 · give 4 more` |
| `New day · /hotm` | `New buff · open /hotm` |
| `Umber corpse · key`, `✔` | `Umber corpse · needs a key`, `· looted` |
| `today` on a number that counts the session | `this session` |
| An unknown block as `minecraft:...` | Its name in words |
| Dark Monolith shown as `Egg` | `Dark Monolith` |
| HotM perks that are off only in red | The word `off` as well |
| `Unknown place` for a real Hollows place not found yet | It says that place is not found yet |
| Bare or mistyped `/sbu hollows`, `/sbu veins`, `/sbu perk` | One line with what to type |

## Settings that said something untrue

- `mineshaft.portal_alert` promised an alert when an entrance opens. It sounds 10 seconds before it closes.
- `scatha.pet_title`, `scrap.best_alert` and `fossil_profit.fossil_alert` promised a big message. They show a small notice.
- Settings that show nothing alone now say what else to turn on: `weight.milestone_step`, `gem_profit.milestone_every`,
  `mineshaft.count_breaks`, `treasure_chests.count_loot`.
- `nucleus.party_coords` and `hollows_locations.read_party` read alike. Each now says what it does with the coordinates.

"0 is off" moved from names to descriptions. "Mining panel" and "row" became "Mining card" and "Show on the mining card".

## Left as it is

- "Net" in hover texts and "m" for blocks: short, and used by every module.
- The Fossil Excavator slot colors stand alone on the slots. The description explains them, and marks would be a new look.
- A gem vein seen once keeps `?` after its name. It shows only with **Show single finds**, which is off.
- Values for players' own widgets and rules (`mining.gem_unpriced`, `mining.hotm_refund`) keep `?`: saved rules may compare with it.

## Wanted in shared files

- `SbuCommands.hollows`: "Enable Hollows places in the Crystal Hollows" → "Turn on Crystal Hollows places and go to the Crystal Hollows".
- `setting_word.range` and `radius`: "Distance, blocks" and "Radius, blocks", as the word rule asks.
- `setting_word.max_rows`, `rows` and `hud_rows`: "Lines on the card".
- `playtest.json`: the Fossil Muncher step expects "with a ?" (now "probably"), and the mining weight step expects `~` (now "at least").

## For Marc

Nothing: no default broke the quiet rules. The new words were checked by tests, not in the game or on Hypixel.
Longer lines ("needs 80 · you gave 6 · give 4 more") are worth a look at a small window size.

## Second reader

- The Excavator card showed the raw key `hud.mining.fossil_profit` as its title. It says "Excavation", and a test reads it.
- The Wishing Compass row still said "Tracing…" before its first hint.
- `/sbu veins` answers with `share` and `remove`, the words the help shows.
- Sharing a place says "Enter fills it in", as the world, fishing and calculator hints do.
