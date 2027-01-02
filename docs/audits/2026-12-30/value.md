# Item values and item text, 2026-12-30

Every place that gives a player's own item a coin value or an advice, checked with the real price files of the day, and the
menu pages of the live recordings (2026-12-14 and 2026-12-29) sent through all features with their default settings and compared with the raw pages.

## Fixed

| File | What the player saw | Proof |
| --- | --- | --- |
| `Prices.copyKey`/`exactKey`, `MenuValue`, `NetWorthBook`, `GeorgeSale`, `PriceCards`, `AuctionUndercut` | A level 100 pet had the price of a level 1 one in tooltips, the menu value, trades, protection, George's advice and the net worth. An epic Guardian for 5M counted as 100k. In the net worth and the menu value the first pet of a kind set the price of all | 149 pets have both prices, 133 differ by over 10%, median 2.75 times |
| `Prices.usualBin`, `usualClean` in `value`, `valueOf`, `ItemEstimate`, `CraftCost`, `BitsShop`, `Equipment`, `NetWorthPrices` | One absurd listing was the value of the item: Bait Ring 300M (usually 460k), Hardened Diamond Boots 36.7M (200k), a plain Giant Cleaver 250M (others from 6.7M). Craft cost then promised that profit | 77 of 3,095 items with averages stood over twice their usual price, 72 of 2,266 "without upgrades" prices too |
| `NetWorthBook` | A click on Sort in the Pets menu changed the net worth by up to 1.5B: each page then holds other pets, so some were missing and some counted twice. A half loaded page replaced a full one | Recording 2026-12-14, 3.94B, 3.14B, 2.36B without any change of pets; now the same after Sort |
| `BestiaryPage`, `BestiaryMemory` | The SkyBlock Guide page "Guide ➜ Professional" opened the Bestiary panel and saved "✖ Inferno Demonlord Tier IV" and "✖ Taming Cap Increase LIX" as mob families. Saved ones are dropped | Recording 2026-12-14: its goals also say "Progress to Tier IV: 0%" |
| `AltarEstimate` | At the Draconic Altar a recombobulated or starred piece counted as a plain one, so the sacrifice looked better than it is | `+RECOMB` and `+5STAR` prices |
| `CraftCostLines` | Parts had the game's internal ids for names ("Raw Fish:3", "Carrot Item", "Ink Sack:4", "Nether Stalk") and tiny amounts were "0×" | Hypixel's item list: `RAW_FISH:3` is Pufferfish |
| `ShopRates` | Garden shops and Resale beside the same menu gave two rates for one trade (235.5k and 266.2k per Silver medal for Anita's Ring), because only one took fees off the materials | Recorded Anita page |

**Done 2027-01-01.** Net worth adds the shared estimator's resale share to each bare copy.
Star listings remain excluded (`BLADE_OF_THE_VOLCANO+5STAR` 140M, plain 120k).

## Checked and fine

- Recombobulated, starred and enchanted items in tooltips, menu value, trades, auctions, wardrobe (`ItemEstimate`, `ListingPrice`); a missing part is "No price for ...", never 0.
- `SalvageVerdict` keeps upgraded pieces, so "Safe to salvage" only meets plain ones. `ShopPricer`, `ShopRates`, `CouponRates`, `RewardPricer`, `CorpseLedger`, `DarkAuctionItems`, `CrownWorth` already use the usual price when a listing is too high.
- All 730 sack percentages in the recordings; skill, collection and pet levels on icons; Accessory Bag, Bits, crop milestones, Fortune, Chocolate Factory, calendar, loadouts, Fairy Souls, plots, warps. No feature failed on any page.

## Still open

Some of these were fixed the same day: [r2-left](r2-left.md).

- Pets kept as items in Backpacks and the Ender Chest are remembered by kind: `StorageStore` saves `priceKey`, which searches and pictures also use.
- ~~`auction.outbid` compares the top bid with the lowest BIN of a plain copy: the bid keeps only the id.~~ **Done 2027-01-01.** [Bids](../../everyday.md#auctions) remembers the copy and checks current prices when outbid.
- ~~Buying costs (`CraftGraph`, `ShoppingListPrice`) take the price of a copy without upgrades even when one with upgrades is far cheaper.~~ **Done 2027-01-01.** Crafting, shopping, missing Museum pieces and prestige use the cheaper valid offer.
- A price without any average cannot be judged (20 skinned trained pets, 17 trained ones).
- The recordings hold no enchantments, stars or uuids of items: chest books and upgraded gear in real menus were only checked in unit tests.
- "Mana Cost: 50% of max" (Mana Flux) and "Cooldown: 48 hours" are not read by the cooldown patterns; nothing wrong is shown.
