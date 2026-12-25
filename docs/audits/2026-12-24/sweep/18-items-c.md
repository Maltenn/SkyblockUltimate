# Sweep 18-items-c

Area: `features/items`, classes N to R with their helpers, and all of `features/performance` and `features/social`.

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| Medium. NPC shop profit forgot what you carry after every warp. The first profile line of a connection comes after the inventory and cleared it, so "You can buy 2", the "buy" marks and the missing cost stayed away until the inventory changed or a menu closed. | Only a real switch from one profile to another clears the stock. | `NpcShopProfitTest.profileLineAfterAWarpKeepsTheStock` |
| Low. A particle typed with a capital letter in Hidden particles (`Crit`) was never hidden. | The list is read in lower case. | `PerformanceTest.presetsReachTheRenderLimitsPerIsland` |

Both tests failed on the old code.

## Found, not fixed

- `SupercraftMax` clears its inventory on the first profile line in the same way as the shop did. It belongs to the letter S. Read in the code only, no test written.
- `OrderBook`: chat shortens the price of a large order ("202k each"), so a claim line cannot match the exact order price and is skipped. The open Manage Orders menu normally corrects the card at once, so a visible fault is not proven.
- `RecipeBookModel`: recipe data that reloads while the book is open could leave an old row number. Very rare, not reproduced.

## Read without a fault

- Items: name list, NPC sale limit, NPC shop card and patterns, obtained date, opened minions, Bazaar orders, pair game, pets (active, candy, labels, profit, picks, experience), Piggy Bank, pinned items, Power Stones, price tooltips, cards and history, production estimate, progress rate, Quick Craft guard, rabbits, rarity backgrounds, raw form, recipe book and viewer, reforges, reorder and rewards.
- Performance and social: every class.

## Only live Hypixel can settle

- Claim part of a Bazaar order priced above 100k each and close the menu at once. Does the Orders card show the right amount left to claim?
- Warp, then open an NPC shop as the first menu. Do the marks for what you can buy show at once?
