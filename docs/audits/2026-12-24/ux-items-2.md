# Items, second half: easy to use (#1375)

Lane `items-2`: every feature from `items.gui_scale` to `items.wiki`. Read as a player who never opened the docs.
The game was not started: panel widths, some a little longer now, and live text are unchecked.

## What was confusing and what changed

**Bare question marks and codes on cards.** They now say what is missing.

| Where | Before | After |
| --- | --- | --- |
| Sacks, Museum, Wardrobe worth | `?` | `no price` |
| Stats Tuning | `? pts`, `Next point in 5 MP` | `points unknown`, `Next point in 5 Magical Power` |
| Reforge advice | `Str`, `CD`, `CC`, `AS`, `120k roll` | `Strength`, `Crit Dmg`, `Crit Chance`, `Attack Speed`, `120k per roll` |
| Craft plan | `64 crafts: ?` | `maybe ready` and "open your sacks once" |
| Supercraft | `Max ?`, `Limit` | `Max unknown`, `Runs out` |
| Item prices | `1d 940M · 3d 925M` | `usual 1d 940M · 3d 925M` |
| Estimated value | `ench`, `aow`, `Raw cost` | `enchants`, `Art of War`, `Cost to build` |

**Color was the only sign.** Marks added: worn (✓) and favorite (★) sets, the best way to sell (`best`), Fann's
`cheapest` training, the material that `runs out first`.

**Settings words.** About 60 names and lines. Units after a comma, "0 is off" moved to the line below, one word for
each kind of alert (small line, small notice, chat message). Two were untrue: "Big message when a pet is maxed" and
"Big message" in Sack alerts both show a small notice, and now say so.

**Features that sound alike** now say how they differ: Storage search (everything you own), Island chests (which chest),
Inventory search (the open menu), Storage previews (hover a backpack); Item prices (without upgrades), Estimated value
(with them), Selling prices (where to sell); the four sack features; Item and Consumable protection.

**Shopping list is now Buy list**, as its card, recipe book and playtest already called it. Searching "shopping list"
still finds it. The Garden keeps its own "Shopping list" for visitors.

**Commands.** `/sbu find`, `/sbu recipe`, `/sbu guiscale`, `/sbu wiki` and `/sbu history` answer a bare, wrong or empty
use with one line and an example.

**Search.** 21 new questions in `settings-queries/items.txt`.

## Left as it is

- No default, setting id or saved value changed, and no setting was removed.
- `BIN` and `AH`: players use these words. `~` (a guess) and `+` (at least) stay; the setting's line explains them.
- `p2` beside a Wardrobe set (page 2): the row has no room for more.

## For Marc

1. **Wardrobe loadouts and Wardrobe overview** both list sets beside the same menu; one hides the other's list. Merge them?
2. **Craft plan and Buy list** both take a list of items to craft, and Buy list can follow Craft plan. One list would do.
3. **Sack alerts**: "Small notice" and "Small notice with picture" are nearly the same. Drop one, or make one a real big message?

## Needed in shared files (not edited)

- `platform` `SbuCommands`: `/sbu recipe` with the feature off, and "No recipe for x", need a next step; `/sbu protect`
  does not say when Item protection is off.
- `platform` `RecipeStacks` shows `?` for an unknown cost in REI and JEI.
- `sbu_shared`: "Rows on the card" against the word list's "line"; "Distance in blocks" against "Distance, blocks".
- First half of items: City Project's button **+ Shopping list** adds to the Buy list and should carry that name.
- `items.sack_watch` counts list entries it cannot read, but no text tells the player.

## Second reading of round one (everyday, social, items, appearance)

Every changed text was held against the code that shows it.

| Where | Round one said | True, and now |
| --- | --- | --- |
| Bazaar flips | `Open Manage Orders to update` (that never cleared it) | `Some orders were missed` |
| Reforge advice | `Fortune` for three different stats | `Mine Fortune`, `Farm Fortune`, `Forage Fortune` |
| Calculator | `letter 1` for the third character | `(character 3)`, nothing when the sum just stops too early |
| Usual prices (medians) | `average`, `today` | `usual`, `1 day` |
| Hoppity collection | `found 10 times`, `to go` | `with all 10 copies`, `still gain` |
| Sacks on Ironman | `no price NPC` | `no price` |
| Settings lines | named "Merge repeats" and "HUD cards key", which no longer exist | the names on the screen |

A Bazaar tax test and an auction panel test had become looser with the new words and are exact again.

Picked up again on 2026-12-25: about 1,150 changed texts read (450 setting words, 700 lines in code), 30 faults.
The settings words held up; the faults were in cards and command answers.

| Where | Round one said | Now |
| --- | --- | --- |
| Great Spook setting | `Shorter for each Fear` (a Fear is also the mob) | `Shorter per point of Fear` |
| Own wiki address | must hold `{title} or {query}` (it needs both) | `{title}` in the page and `{query}` in the search |
| `/sbu alias add 9a ...` | not 1 to 24 letters, digits or _ (it was) | also says: start with a letter |
| Witches Stew | `?: open your sacks`, shown for `~` and `12+` as well | `Open your sacks` |
| Auction ending notice | `<item> · your bid leads, ends in 30s` | `<item> · you lead · 30s left` |

`ExamplesWorkTest` types every command that an everyday message suggests (alias, nav, radial, log, timer, todo);
14 of them had no test. No test was weakened in round one, and no pattern, id or saved string was touched.
Open: cards send the player to `/widget`, `/tab` or `/tablist` for the same Hypixel menu; one word needs a live check.
