# Advice about money, 2026-12-28

Every recommendation, price, profit and payback of `features/items` and the money parts of `features/everyday`, played by hand with an
early, a middle and a late player, an Ironman and odd states (issue #1568). Sources: [the guides](../../game/guides/README.md), Hypixel's
item list, the bundled data, and the community wiki where a guide is silent. Read from the code and tested with the players' numbers, not
played on the live server.

## Wrong, and what became of it

| Where | Player | Right answer | We said | Now |
| --- | --- | --- | --- | --- |
| Chocolate Factory: best upgrade, #1 mark, HUD | A day before prestige, an employee that pays back in 5 days | Do not buy it: prestige resets employees and upgrades (guide hoppity) | Buy it | **fixed**: never best, says "Does not pay back before you prestige" |
| Chocolate Shop: Your chocolate, All of them | Late, 50B chocolate, one best item | The shop sells a few of each a year (guide hoppity), so not the whole balance goes into one | Balance × best rate as a sum | **says less now**: "up to", "Enough for" |
| Sell method (off by default) | Ironman with any item | NPC is the only sale | A Bazaar sale as the best one | **fixed**: silent |
| Sell method (off by default) | A thin product, 3 bought in a week | Instant sale; an offer may never fill | Sell offer +20% | **fixed**: "few buyers" |
| Minion storage: coins per hour, payback | Early, Oak or Carrot or Slime Minion | 3 logs away, 3 carrots, 2 slimeballs a harvest (guide minions, wiki minion data) | 1 of each, so a third of the income | **fixed** |
| Minion storage: the same | Slayer minions | Rotten Flesh, String, Obsidian | The tier material from the recipe | **fixed**; Sven Minion shows none |
| Minion storage: price of a crop or log | Early, Carrot or Oak Minion without a compactor | 1/160 of the enchanted item, never less than an NPC pays | The raw Bazaar price, often far too low, so the payback looked too long | **fixed** |
| Minion planner: storage chest (2026-12-31, #1732) | Any, `/sbu minions 7d` | Cobblestone IV with a Medium Storage (6,720 coins): 960 a week, 411 a day at 3 coins (`MinionPlannerTest`) | Never a chest, also not the one that is there | **fixed** |
| Minion planner: Inferno Minion (2026-12-31, #1732) | Blaze Slayer 3 | Left out, because its fuel decides | Left out without a word | **fixed**: a row says where to look |
| Craft cost: Craft and sell | Late, one listing at 40M where 2M is usual | About 2M less fees | Profit from 40M | **fixed** |
| Craft plans: cost | Late, Divan's Drill | Materials and 50M at the Forge (Hypixel item list, recipes) | Materials alone | **fixed** |
| Listing price, sign fill-in | Level 100 pet | What a level 100 pet brings | One coin under a level 1 pet | **says less now**: no price, a hint; level 100 price as soon as it is published |
| George: George or auction | Ironman | George | Auction | **fixed** |
| Pet leveling: profit, picks | Ironman | A pet cannot be sold | A profit | **fixed**: silent |
| Pet leveling: picks | Anyone with few priced pets | Only pets that earn | Losing pets could fill the list | **fixed** |
| Bits shop: coins per Bit | Middle, a 4M Bazaar item | After tax or auction fees | Before tax | **fixed** |
| Bits shop: coins per Bit | Ironman | Nothing can be sold | A coin rate | **fixed**: none |
| Stonks Auction: profit by rank | 25 Stocks at 1.5M, minimum 25M | +12.03M after 1.25% tax | +12.5M | **fixed** |

## Right

| Area | Advice | What was checked |
| --- | --- | --- |
| Chocolate | Time Tower payback and timing, Barn space, Hitman slots, strays | Tower counts its hours per charge; Barn stays out of the ranking; Hitman time comes from the factory page |
| Minions | Next tier, slot cost, cheapest crafts, payback, storage time, hopper, crafted and Bingo minions, Inferno | Held items count once; below-tier minion counts as owned; Inferno loot is before the 1.25% tax (small, left) |
| Crafting | Can craft now, Crafting helper, recipe book, raw form, Supercraft loss, shopping and buy list | Whole batches rounded up; locks and requirements shown; no market on Ironman |
| Forge | Forge advice per hour, Quick Forge | 30% at level 20, Molten Forge on top (guide forge numbers) |
| Bazaar | Flips, order watch, fill estimate, order check, bulk sale, amounts, reorder, daily limit, pins, price history | Tax from one service; an offer in a thin market does not count in the bulk sale; 15B a day |
| Auctions | Fees, time fee, Collect, comparison, browser, listing guard, claims | Fees only from `AuctionFees`; Derpy takes the claim tax four times |
| Values | Item value and breakdown, storage and menu value, net worth, trade value, listing gems | Medians guard the lowest BIN; unknown stays unknown |
| NPC and shops | NPC resale, NPC limit, shop upgrades, shop goals, City Project, Coral, Carrolyn, Piggy Bank | 500M a day; extra materials counted |
| Fame and Bits | Fame rank, cookie, Bits left to claim, rate | 4,800 Bits × the rank's multiplier |
| Pets | Kat plan and upgrade, Fann, Taming cap, leveling route, pet items, Exp Sharing | −0.3% a level at Kat; 0.2% a Taming level; useful XP stops at the cap |
| Experiments | Where XP stops, profit, pairs, notes | Chronomatron 15, Ultrasequencer 20 |
| Museum | Ranking, next milestone, donations needed, tooltip | XP and milestones as in guide museum; an unknown price shows as "+" |
| Accessories | Ranking, budget plan, recombobulators, duplicates, Power Stones, tuning | AP by rarity; five families that take no recombobulator are left out through Hypixel's own flag; a full bag puts new ones last |
| Shards | Attribute levels, shard cost, fusion, Hunting level | Fusion compares both sides at the same price before tax, so the sign and the order are right |
| Events and daily | Dark Auction, Fetchur, Fire Sales, Dice, Cake and Bingo shops, Stonks timing | Midas value follows what was paid; no resale value where the price is not known |
| Coins | Bank interest, death coins, coin tracker, Earnings, own profit lists | Rates start after 20 seconds of activity; own lists say "Before tax" |
| Books and gear | Anvil helper, book routes, enchantment steps, junk books, salvage or sell, Essence shops | Orders or instant as the player chose; salvage only where Hypixel's list allows it |
| Reforges, gear upgrades | Contradictions only (audited in batch 10) | None found |

## Known limits, left as they are

- A single unit price stands for the whole amount in minion slot costs and crafting plans. Thousands of one item cost more than the
  first one; both let the player choose buy orders or say what is counted.
- Fusion profit is before the Bazaar tax on both sides, so it is 1.25% too high in size.
- The accessory list buys at the lowest BIN, which is what the player pays, but one cheap listing can move an accessory up.
- Log minions count 3 items a harvest and the Melon Minion 2.5, the numbers for an island nobody is on. With the player at home they
  make more (4 logs), so the estimate is a little low then. Most of a minion's hours pass while the player is away.
- Mithril 2, Hard Stone 2, Voidling 2.42 and Nether Wart 2.5 items a harvest come from wiki data. No table in our guides confirms them.

## Only the live game can answer

- Cactus per harvest: our guide says 1, the wiki 3. We count 1.
- What a Sven Minion makes, and whether Slime and Magma Cube Minions give 2 or 1.8.
- How the Chocolate Shop writes how many of an item are left this year. With that text the sum for the whole balance could come back.
- How long a Hitman slot rests with the Mafioso attribute.
- The texts of the Stonks Auction, when Stock Exchange returns.
- Prices of trained pets wait for the data repository, not for the game.
