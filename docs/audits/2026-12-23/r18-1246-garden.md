# Eighteenth pass: PRs 1246 and 1250, Garden

Reviewed `git diff 81e2f7800 HEAD -- features/garden api`: every changed method, old against new.

| Where | What was wrong | Now |
| --- | --- | --- |
| `VisitorStock` (shopping list) | With the same inventory and no visitor menu, the list was no longer worked out again. Hypixel's item list loads without an event, so on a first launch the list could go on without prices and miss items you carry, until the next price update (up to 5 minutes). Before PR 1246 the next inventory or menu change corrected it. | A new item list counts as a change (`Prices.catalogVersion`), as newly loaded recipes already did. Test: `aLateItemListReachesAnUnchangedInventory`. |

## Checked, nothing to fix

- **Farming weight**: the short score after a harvest gives the full score's result (own and co-op, pests on and off, unknown crop,
  mushrooms last). Menu readings, profile change, cost table, settings and overrides all force a full score. Daily lines, milestone
  label, hint text, island list and the saved text read as before; old saves load.
- **Fortune**: skipped refreshes are only those with the same Fortune lines, the same crop (also the Sunflower and Moonflower hour) and the same
  second. Prices, armor, pet, tab, menu, island and profile still refresh on their own.
- **Milestones and farming rate**: kept progress follows the count, the hint follows crop, time and rate source, slot tiers follow the icon pattern.
- **Plot costs**: hover cards and tooltips are made late, but from prices fixed for that view; every price, setting or menu change replaces the view.
- **Visitor list otherwise**: sack ages, recipes, warps, profile switch, first reading after a warp, alerts.
- **Visitor marks and offers**: a visitor without a body or name tag never gave a mark. Closing the offer still clears panel and tint.
- **Vacuum and stereo**: a snapshot holds slots 0 to 35 only, so the loops see every item; the first disc in slot order still counts.
- **`LineMatcher` and `TitleMatch`**: a match is always read before the matcher's next line; remote corrections drop the literal and the
  kept title; all new literals are in every text their pattern accepts, in the same letter case; titles arrive already stripped.

## Left alone

- An offer whose amounts overflow a 64-bit number drops the visitor from the list one change later than before. Not possible in the game.
- Kept milestone slot tiers follow a remote correction of the icon pattern, not one of the shared `garden.name` pattern, until the next warp.
