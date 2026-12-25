# Round 6: items, garden and world (PR 1469)

Checked: Bazaar pins, price alerts, BIN listing guard, Bazaar order check, sack guard, shop currencies, accessory counters, storage
tags, off and done marks, Block Zapper preview, contest cape, Fairy Souls Guide marks, burrow chains. All 1,807 recorded menu pages were
replayed through the new features; the guards were asked with the raw items of the recorded pages.

13 text patterns and tables checked, 3 faults fixed (and real numbers taken out of tests), 5 labels raised from OBSERVED to VERIFIED, 1 row still unproven.

## Fixed

| Where | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `BazaarPins`, `/sbu alert below 9m` | "Mining ➜ Coal", "Farming ➜ Carrot", "Combat ➜ Bone" and about 30 more are lists of several products titled like one of them. The panel offered "Pin this product" there and an alert without a name went to Coal | live recording 2026-12-14: 94 of the pages with the line, only 14 were a product's | `BazaarMenus.openProduct`: only a page with the button Buy Instantly (also SkyHanni `BazaarApi.kt`); its first lore line is the full name, as long titles are cut ("Enchantments ➜ Ultimate Enchant") |
| `BazaarPins`, `AlertList.name` | A gemstone's name begins with an icon (`\uE01C Flawed Topaz Gemstone`), so its pin had no click | live recording 2026-12-14, Mining ➜ Gemstones | `ProductNames.withoutIcon`, name shown and searched for without it |
| `OrderCheck` | The order of a gemstone was not found: menu text has lost the icon, a clicked item still has it, the item list has one of the two | same; the confirm button carries the product's own id (`Confirm Buy Order`, live recording 2026-12-17) | The button's id first, then the name; the icon is optional; `ItemCatalog.idsForName` finds a name with and without it, for every feature |
| tests, `game-state.md` | Kill counts and Soulflow of a real recording as examples | | Other numbers |

## Confirmed

- Create BIN Auction (button, `Item price:` in its lore, price icon) and Confirm Buy Order (title, button, both lines): recorded
  2026-12-17. The recorded pages ask as they should when the market is set far away. Labels and `prices.md` corrected.
- Sack of Sacks: all 30 recorded sacks have an id ending in `_SACK` and the line `Right Click to open!`.
- Accessory counters: ids, lines and the counts at which a bonus is full, against the recorded lore of each item.
- `Total Progress: 100%`, `Progress to Complete Category: 100%`, `You have completed this task!`: recorded 2026-12-14.
- `Click to enable!` and `Click to disable!`: recorded on other switches; SkyblockTweaks `MenuHighlights.java` compares the last line of
  the icons in Toggle Potion Effects with both.
- Fairy Souls Guide: `Fairy Souls: 10/17` is the first lore line of all 18 icons, places without an island too.
- `Bulk Claim`, the cloak and `ZORROS_CAPE`: SkyHanni `ZorroCapeContestProtection.kt`.
- Currency names: Bits, Brass, Gems, North Stars and Motes recorded; Pests, Pelts and medals SkyHanni `SkyblockCurrency.kt`. Anita's
  three prices in one currency match the recorded shop. Bingo Points: no reference reads them.
- Storage tags, price alerts and burrow chains read no new game text. The blocks the Block Zapper refuses come from the wiki.

## Rows of unproven.tsv

- Drop row `items.ah_undercut` (create_bin_button, create_bin_price): recorded.
- Replace row `items.order_guard` by the new one: only the sell side is left.
- Keep row `items.menu_state`: the menu itself is not recorded.

## For others

- `items.bazaar_graph` and `items.sell_method` also take "Mining ➜ Coal" for Coal's own page (`BazaarMenus.productId`). It is the
  product of that name, so nothing is wrong, but `openProduct` is the exact answer.
- Hypixel's item list itself could not be read here (host blocked), so whether its gemstone names have the icon is open; both work now.
