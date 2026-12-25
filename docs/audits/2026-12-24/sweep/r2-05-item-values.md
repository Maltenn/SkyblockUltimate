# Sweep round 2, 05: every number in coins

Read: features that show a price, value, profit or a best pick. Tests ran for api, core, testkit, items, foraging,
combat and dungeons.

| Fault | Fix | Test |
| --- | --- | --- |
| Attribute shards and single enchanted books had no price by name. Shards showed no value in tooltips and menus, and Bazaar orders for both were never checked for being outbid | `ProductNames` in `api.price`, used by `priceKey` and `idForName` | `PriceServiceTest`, `BazaarWatchTest` |
| The Chameleon from a Tree Gift had no price | It is priced as its shard | `TreeGiftsTest` |
| Coins per Bit counted one item of a stack | The whole stack counts | `ItemsTest` |
| "Looting VII" could find the old Bazaar product, which has no orders (source: SBO `ItemPrices.kt`) | The new product is asked first | `PriceServiceTest.lootingMeansTheProductThatIsTraded` |
| Menu value and Trade value showed a complete total when an enchant had no price, and a `+` for earlier prestige tiers that the total does not count. The colour of the trade verdict follows that mark | Both ask the estimate itself, as the tooltip does | `EssenceCostsTest.panelsMarkOnlyWhatTheirTotalLeavesOut` |

Each test was seen failing on the old code.

## Read without a fault

- Engine: price service, tables, craft graph, recipe plan, craft quotes.
- Items: estimate and its parts, sell method, shops, auctions, George, pet leveling, Bazaar orders and flips, minions,
  accessories, City Project, Coral's fish, Dark Auction, Stonks, crafting helper, shopping list, recipe book.
- Mining, foraging, garden and world: ledgers and quotes of gems, corpses, fossils, Nucleus, coupons, fusion, visitors,
  Composter, pests, Diana loot and gear, Motes.
- Combat, dungeons, fishing and everyday: slayer, Kuudra, dragon and altar profit, chest profit, fishing profit,
  treasure, net worth, pickup log, dice, gifts, auctions.
- The readers of k, M and B amounts: each covers the letters its own pattern allows.

Two features may show different numbers for one item on purpose: loss protection, visitor requests and upgrade costs use
the market also on Ironman, and Croesus and the Composter have their own price settings.

## Only live Hypixel can settle

- Place a Bazaar buy order for Looting VII and open Your Bazaar Orders: the order line shows the best price.
- Hover a shard in the Hunting Box and in the Bazaar: both show the same price.
- Offer an item with an enchant the Bazaar does not sell in a trade: the total ends in `+`.

## Not read

Only the price calls of these were read, not the whole class: Museum, Sack contents and pins, Auction browser, compare and
search, Reforge, Power Stones card, Experiment profit, Hunting Box, Attributes, Fossil Muncher, HotM costs, Plot costs,
Fortune, Rift Motes, Pest profit, Diana history. Not read: Guardian check, NPC limit, Fann training, Wardrobe, Kuudra
records, Visitor log, Bazaar graph.
