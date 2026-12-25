# Round 10, part A: PR 1476 in items and everyday

Three faults fixed, each with a test that failed before.

| Where | What was wrong | Now |
| --- | --- | --- |
| `Todos`, `tab:` text | only the lines under a tab section's heading were read, so `tab: Mining Fiesta` never ticked at `Event: Mining Fiesta` | the heading counts too |
| `Todos` (same commit) | a section that comes together with its text, such as Fire Sales, passed for a first look and did not count | it counts once the tab list was there before; a warp still starts over |
| `NetWorthBook` | an older save holds the Bait Bag as page one of the Fishing Bag; opened again it went to page 51 and both counted, for good, as the Fishing Bag has left the game (0.27.2) | bag pages of older files are dropped and read again when the bag is opened |
| `ShoppingListBook.resize` | an item listed by id and by name got the new amount twice, so 9 asked for 18 | one entry holds the amount |

## Checked, nothing to fix

| Where | Why it holds |
| --- | --- |
| `FactoryGoal`, `ShopGoal` | saved per profile, late profile id after a warp, one goal at a time, one line per goal, damaged labels read as none; a click only marks and sends nothing |
| `OrderNames` | display only, off by default; the owner stays in a mixed co-op list |
| `ShownEnchants`, `EnchantLore` | only for items without an id; unknown words stay as they are |
| `LevelCost` | the line follows the icon and the level; not in the Rift |
| `TrackerPause`, `CoinTracker`, `SkillTracker`, `CustomProfit`, `ProfitBasket` | the pause lives in the service, so a warp keeps it; saved totals do not move; no time of the pause is counted |
| `BazaarLimit` | one day per account, Alpha apart, older days per profile taken over |
| `AuctionBid`, `Auctions`, `IslandBeacon`, `Museum` | marks on menu slots only |
| `EnchantedClock` | the reminder is off (0) by default, survives a warp and starts again after a profile switch |
| `WarpAlias` | one answer, whichever of filter and pattern runs first |

## Open

- On the day of the update only: trades of two profiles in `BazaarLimit` can miss a few if both hold an older day and the
  second one's is longer. Gone at the next reset.
- A tab section that disappears and comes back with the same text counts again for a task with several times.
- "Bait Bag" as a menu title is still without proof; `docs/unproven-text.md` lists the Fishing Bag, which is gone.

## Not covered

The game itself; `SlotText`'s label key and corner beyond the feature side; the changes in `api`, `core` and `platform`
behind these features; the settings words; `docs/audits/options` beyond the lines that name these features.
