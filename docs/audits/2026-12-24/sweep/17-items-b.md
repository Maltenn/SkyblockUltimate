# Sweep 17, items F to M

Scope: `features/items`, all classes whose names start with F to M, plus `BazaarFlip`, `ChocolateFactory` and the shared
warp helpers they use. The first three faults have one cause: after a warp the profile id arrives last and wiped what had just been read.

## Fixed

| Severity | Fault | Fix | Test (seen failing on the old code) |
| --- | --- | --- | --- |
| Medium | **Compactor and Deletor:** the ✔ and ✖ marks, the "Personal Deletor removes this" warning, the card and all values vanished after each warp, until something in the inventory changed. The next snapshot only comes with a change. | Only a different profile clears them. | `ItemCompactorTest.inventoryReadBeforeTheProfileIdStays` |
| Low | **Museum:** the inventory read before the id was thrown away. Items you carry were not "owned" in the Missing panel, and the Museum flag on a carried item was not learned, until the inventory changed. | It is kept and read as soon as the id is known. | `MuseumTest.inventoryReadBeforeTheProfileIdCounts` |
| Low | **Fame:** the first Bits purchase after each warp was not added to the total. | The first id keeps the purse reading. Another profile or server still starts over. | `FameTest.firstPurchaseAfterAWarpCounts` |
| Low, alert is off by default | **Minion helper:** each return to the island reported every blocked minion again, as a line, the warning sound and the `items.minion_status` trigger. | Remembered per profile until the minion was seen working. News waits for the profile id. | `MinionHelperTest.comingHomeDoesNotReportTheSameMinionsAgain` |

## Found, not fixed

- **Bazaar flips, two equal buy orders:** cancelling one leaves both in the ledger and "Check orders" stays until Reset all. Which of two
  equal orders went makes no difference, so one could simply be removed. An existing test (`FlipLedgerTest.cancels`) asks for today's behaviour: a decision.
- **Bazaar flips, equal price lots:** they share the oldest date (documented). A large order claimed over more than `stock_days` retires what
  was claimed minutes ago with it, and its sale then counts as "No cost". The newest date would avoid that: a decision.
- **Rabbit Hitman:** opening Chocolate Factory in the moment between a warp and the profile id replaces the saved Hitman reading, so slot
  costs are unknown until Hitman is opened again. Read in the code, not reproduced, and its panel is off by default.

## Read without a fault

Factory reading, ranking and cards, fair price, Fann, fills, fuel bar, George, Guardian check, menu size, Harp, head size, history links, Hitman and
milestones otherwise, icon labels, Inferno minion, inventory search and tidy, island chests, island NPCs, item details, estimate, protection,
sources, value and wiki, listing quote, loadouts, menu focus, menu value, Midas, minion chests, storage, table and upgrades, modified mark.

## Only live Hypixel can settle

- **Compactor:** carry a Personal Deletor, warp, touch nothing. The mark must still be on it after ten seconds.
- **Fame:** open Booster Cookie, warp, buy one thing for Bits, hover the Community Shop icon. The Fame left must have dropped by the price.
- **Minions:** turn on `status_alert`, leave a minion blocked, go to the Hub and back. No second line.
- **Museum:** with a missing item in the inventory, warp, open its Museum category. The row must say "owned".
