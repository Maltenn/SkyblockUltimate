# Sweep 16-items-a: features/items, classes A to E

| Fault | Fix | Test |
| --- | --- | --- |
| Accessories: taking an accessory out of the bag pulls the next page's first item forward, so a page read earlier still lists it. The card ranked that upgrade twice, and the plan and `accessory.upgradable` counted it twice. | An id is ranked and counted once, where it was seen last. Hover cards stay on every slot. | `AccessoryAdviceTest.anItemSeenOnTwoPagesIsRankedOnce` (failed before the fix) |

## Read without a fault

Auction and Bazaar features, Anvil helper, armor colours, Brewing Stand, calendar times, Chocolate Factory and Shop,
Chronomatron, City Project, Compactors, ability cooldowns, cookie and Bits, Coral's fish, craft cost, planner and helper,
custom looks, Dark Auction, dungeon quality and salvage, Essence, evolving and stacking items, Exp Sharing, experiments,
equipment and enchantment lore.

By design, so left alone: Bazaar flips merge purchases of the same item and price under the oldest date, so new stock
can age out early (prices.md says so). The Anvil helper compares enchantments only.

## Found, not fixed

- A lower tier listed on two pages for the same reason still counts twice under **Duplicates**. Two real copies look the
  same to us and both can be sold, so there is no safe rule. Opening the older page again corrects it.
- **Coins per Bit** uses market prices on Ironman. prices.md lets resale comparisons keep their own prices, but the Chocolate
  Shop and NPC shops follow the profile. This is a choice to make, not a proven fault.

## Only live Hypixel can settle

- `items.ah_undercut` offers its price in any sign opened within 30 seconds, because no source shows the sign's text.
  Check: choose a listing price, then open the custom duration sign. The price must not be offered there.
