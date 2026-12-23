# Fifth pass: items and Garden, 2026-12-22

Scope: what PRs 1031 to 1071 changed in `features/items` and `features/garden`, with core `BazaarHistory` and
`PriceService`, api `MenuItemPatterns` and `TextInputs`. The classes were read whole. Nothing was checked on the
live server.

## Fixed

Each has a test that failed before the fix.

| Where | What was wrong | Now |
| --- | --- | --- |
| `Essence` | The essence missing in a shop is offered in the Bazaar's amount sign for five minutes, but a warp forgot it. Without a Booster Cookie the way to the Bazaar is a warp. | Kept over a warp, per profile (`Kept`). |
| `Essence` | The offer did not count essence bought meanwhile, and stayed after the last perk was bought. | Counts what the tab list shows now, and ends with the last perk. |
| `MinionStorage`, `MinionChests` | Back from another page of the minion's menu, after more than 5 s, the chest beside it was forgotten. The card left it out, and Collect All then taught too high an XP rate, which is saved. | The clicked minion is remembered until all menus are closed. |
| `CollectWatch` | Taking the last stack by hand counted as Collect All and added the chest's items. The saved XP rate came out too low. | When it could be either, nothing is learned. |
| `AuctionSearch` | `items.ah_search_count` showed 0 after a warp, then jumped to the old count plus one. Older than this round. | Shows the session's count at once. |

## Checked, nothing to fix

- **Data against NotEnoughUpdates-REPO `e36b8e31`** (the commit named in the files): minion speeds, storage and
  products, the recipe catalogue that prices every minion tier, and mob drops, trades and NPC places all come out identical when built
  again. All essence perk costs match `essenceshops.json`, perk by perk.
- **Old saves:** crafted minions are saved in the same form as before. Only the old per-minion requirements are removed
  (`MinionBookTest`). Learned XP rates kept their form. A version 1 Bazaar history loads and gets its days from its hours.
- **XP rates** are learned from the player's own collections, not from a table. The rates between raw and compacted
  forms follow the recipes.
- **Bazaar:** history rings, medians, chart slots, the 30 day window, the key's one command per press and its refusals.
- **Shops:** stock during a purchase and after a warp, NPC prices on Ironman, essence price check, Menu focus titles
  (SkyHanni), Quick Craft shading with the same rule as the guard.
- **Item details:** dates, Midas totals, drill parts, egg steps, pet candy, armor colors (Skyblocker `Constants.java`).
- **Fann, recipe book, search signs, Builder's Wand and Ruler:** Fann formulas and texts match SkyHanni `FannCost.kt`. Search
  suggestions are only written on a click.
- **Garden:** cactus counting (same reach as Skyblocker `FarmingHud.java`), falling cactus, plot icons and saves, build
  limit (SkyHanni `GardenPlotApi.kt`), plot map clicks, running sprays, steady crops.

## Needs a live check or a decision

- **Items per action** for ten or so minions are averages of the vanilla block's drops, everything else counts as 1.
  No reference has them. Carrot, Potato and Cocoa count as 1 and may be higher, so their income would read too low.
- **Minion chest titles** have no reference (`menu.minion_storage.chest`). If they differ, the chest is never read and
  the card keeps asking to open it.
- **Reopened minion menu:** if Hypixel sends the menu again empty after a click that collects nothing, the chest is
  forgotten until it is opened again. Record one.
- **Price paid on Midas items:** only the label is known from a reference, not the number after it.
- **Full in** counts the minion's own storage only, not the chest beside it.
