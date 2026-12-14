# Economy, Trading and Minions

> Sources (community Fandom wiki, fetched 2026-12): [Bazaar](https://hypixel-skyblock.fandom.com/wiki/Bazaar), [Auction House](https://hypixel-skyblock.fandom.com/wiki/Auction_House), [Minions](https://hypixel-skyblock.fandom.com/wiki/Minions), [Minion Fuel](https://hypixel-skyblock.fandom.com/wiki/Minion_Fuel), [Bank](https://hypixel-skyblock.fandom.com/wiki/Bank), [Coins](https://hypixel-skyblock.fandom.com/wiki/Coins), [Booster Cookie](https://hypixel-skyblock.fandom.com/wiki/Booster_Cookie), [Bits](https://hypixel-skyblock.fandom.com/wiki/Bits), [Dark Auction](https://hypixel-skyblock.fandom.com/wiki/Dark_Auction), [Trading](https://hypixel-skyblock.fandom.com/wiki/Trading).
> Researched 2026-12 from the community wiki; game updates may have changed details.
>
> **Coverage warning:** the research session's web-fetch budget ran out after 11 fetches (target was 25-50). Not fetched: Minion Upgrades, Community Shop / Bits Shop item list, Fame Rank table, NPC shop page, Mithril/Inferno minion pages, per-minion pages, mayor pages. Items marked **(unverified)** come from general game knowledge, not the wiki, and need checking.

## Overview

The SkyBlock economy has two currencies. **Coins** are the in-game currency (earned from selling, flipping, mob drops, etc.). **Bits** are a secondary currency earned mostly through the **Booster Cookie** and spent in the Community Center / Bits Shop. **SkyBlock Gems** are a real-money currency used in the Community Shop (Booster Cookie costs 325 Gems there).

Coins move through: the purse (carried), the bank (safe, pays interest), the Bazaar (instant market for stackable commodities), the Auction House (player-to-player listings of unique items), NPC shops (fixed sell prices), direct player trading, and the Dark Auction (periodic bidding event). **Minions** are placeable passive-income workers on your private island; they give the early/mid-game coin and collection base, and are a major reason players check the Bazaar. Mods in this space (profit calculators, flip finders, order trackers) are among the most used features of existing SkyBlock mods.

## Mechanics

### Coins, purse, piggy bank, death

- Collected coins go to the **purse**. The scoreboard line says `Purse: <n>` normally and `Piggy: <n>` when you have a Piggy Bank (per wiki; see What the game shows).
- **Coin loss on death:** you lose half the purse (not on other death types that don't "deduct coins"). Reductions:

| Protection | Reduction |
| --- | --- |
| Phoenix pet | 100% |
| Booster Cookie (active) | 100% |
| Piggy Bank | 100%, only if the loss would exceed 20,000 coins (purse 40,000+); becomes Cracked Piggy Bank |
| Cracked Piggy Bank | 75%, same threshold; becomes Broken Piggy Bank |
| Wolf Slayer VIII (Raw Mutton perk) | 5%, stacks |
| Bank V enchantment on armor | 10-50% per piece; two pieces with Bank V negate the loss |

- Piggy Bank can no longer be used to deposit (since 2019-12-03); it only acts as death insurance.
- Coin sources: selling to NPCs (minions themselves cannot be sold), Auction House sales, skill level-up rewards, mob coin drops, Talisman of Coins (public islands), End Island Ender Node (100-4000 coins), fishing treasure.

### Bank

Opened via the Banker NPC (in the Hub) or `/bank` with an active Booster Cookie. Menu: Personal Bank Account, Deposit Coins (whole purse / half / custom amount), Withdraw Coins (all / half / 20% / custom), Recent Transactions (last 10, includes co-op members), Bank Upgrades (appears once you hold 10M coins across purse+bank). Coins in the bank are **safe on death**. No deposit/withdraw fee mentioned.

**Bank tiers** (account upgrades; cost = Enchanted Gold Blocks (EGB) + coins + Gold collection + Museum rank):

| Tier | Max balance | Upgrade cost | Interest bands | Max interest/season |
| --- | --- | --- | --- | --- |
| Starter | 50M | default | 2% (0-10M), 1% (10-15M) | 250,000 |
| Gold | 100M | 1 EGB + 5M, Gold coll. 100K | 2% to 10M, 1% to 20M | 300,000 |
| Deluxe | 250M | 5 EGB + 10M, 250K Gold, Wealthy museum rank | adds 0.5% up to 30M | 350,000 |
| Super Deluxe | 500M | 20 EGB + 25M, 500K Gold, Prosperous | adds 0.2% up to 50M | 390,000 |
| Premier | 1B | 50 EGB + 50M, 1M Gold, Gilded | adds 0.1% (50-160M) | 500,000 |
| Luxurious | 6B | 100 EGB + 100M, 2M Gold, Affluent | adds 0.01% (160M-5.1B) | 1,000,000 |
| Palatial | 60B | 200 EGB + 200M, 3M Gold, Palatial | adds 0.001% (5.1B-55B) | 1,500,000 |

- Total upgrade cost: about 390M coins plus 376 EGB.
- **Interest:** paid once per SkyBlock season (every 31 real hours), on the balance at that time. Mayor **Diaz** multiplies rates by 1.25. Chat on payout: "You have just received [n] coins as interest in your personal bank account!"
- **Co-op:** a co-op shares a bank but each member also has a personal account; wiki test values for co-op personal accounts are about one fifth of the main limits (10M starter ... 200M Premier) with proportionally smaller interest bands.
- First deposit gives 10 free coins (trivia).

### Bazaar

- Unlock: SkyBlock Level 12 (raised from 7 on 2024-07-31). Opened via the Bazaar NPC or `/bz` (needs active Booster Cookie for the command from anywhere).
- Categories: Farming, Mining, Combat, Woods & Fishes, Oddities. Two view modes: Direct (buy/sell price only) and Advanced (order counts, 7-day volumes).
- Four actions per product: **Buy Instantly**, **Sell Instantly**, **Create Buy Order**, **Create Sell Offer**. Instant buys fill from cheapest sell offers (the quote reserves 4% extra; excess refunded). Instant sells fill against best buy orders. Orders wait for a counterpart.
- **Tax:** 1.25% on Bazaar sales. The **Bazaar Flipper** community-upgrade/perk lowers it by 0.125% per level (so 1.25% down to roughly 1.0% at max; exact max level unverified). Whether mayors or Cookie change it: not on the page (unverified; Derpy/other mayor effects not documented here).
- **Limits:** 14 concurrent orders/offers, +7 per Bazaar Flipper level. A sell offer is capped at 1,000,000,000 coins' worth. Orders expire after 7 days.
- **Manage Orders menu:** lists active buy orders and sell offers with items/coins collected, % filled, top vendors. Left click = claim; right click = cancel (only when nothing left to claim). Fully filled buy orders can be flipped into sell offers directly.
- Public API (general knowledge, unverified on wiki): `https://api.hypixel.net/v2/skyblock/bazaar` (no key needed) returns per-product `sell_summary`, `buy_summary`, `quick_status` (buyPrice, sellPrice, volumes, moving week). Item IDs use internal ids like `ENCHANTED_COAL`. Mods read this for profit displays.

### Auction House

- Listings are **BIN** (Buy It Now, instant purchase, no outbidding; 20 s grace after creating) or classic **auctions** (min bid; each bid must be at least the start or 2.5% above the last bid; bidding near the end extends nothing documented here).
- Durations: 1 hour up to 2 days plus custom minutes (wiki older text; modern game allows up to 14 days, unverified).
- **Fees:** creation fee = 1% of starting price plus a duration-scaled fee (exact tiers not on page; commonly cited: 1% base for BIN/auction with extra for longer duration (unverified)). Claim tax: additional 1% when the price is above 1M, capped at 1M coins (older wiki text; modern game uses tiers - unverified).
- Menus: Auction House main menu (Browse Auctions, View Bids, Create Auction, Manage Auctions (the "Auction Master" gold horse armor), Auction Master NPC). Browser filters: search (sign), item tier (Eye of Ender: Common ... Divine/Special/Very Special), sort (Hopper: Highest Bid, Lowest Bid, Ending Soon, Most Bids), BIN filter (Show All / BIN Only / Auctions Only), and category tabs (Weapons, Armor, Accessories, Consumables, Blocks, Misc).
- `/ah` anywhere with active Booster Cookie; `/ah <player>` shows that player's auctions.
- Outbid notices appear in chat and are clickable to open the auction. Exact wording of sold/bought/won messages: not on page. Commonly seen (unverified): `[Auction] <player> bought <item> for <n> coins CLICK`, `[Auction] <player> outbid you by <n> coins for <item> CLICK`.
- **Lowest BIN** is a community concept: the cheapest BIN listing of an item id; it is the standard price reference. Mods compute it by scanning the Auctions API (`/v2/skyblock/auctions`, paged; `/v2/skyblock/auctions_ended` for recent sales) (unverified API names).

### Trading, NPC shops, Dark Auction

- **Trade:** `/trade <player>`, or sneak + right click, or profile menu. Must be on the same server, within ~9 blocks. Menu holds 16 stacks plus a coin slot (icon changes Iron/Gold/Blue by amount). Daily coin trade limits by SkyBlock level: 50M (<50), 1B (50+), 10B (100+). Ironman/Stranded profiles trade only inside their co-op. Minions can be traded though not auctioned; Sacks and Catalysts cannot be traded/auctioned.
- **NPC shops:** NPCs buy items at fixed sell prices (Sell menu / buyback of last items). Details not fetched; use for "sell price vs Bazaar" comparisons. With an active Booster Cookie you can sell items remotely from the cookie menu.
- **Dark Auction:** Sirius appears every 3 SkyBlock days at about 5 minutes before the real hour (1:55, 2:55 pattern) for 35 seconds at a door in the Hub wilderness; need at least 400,000 coins in purse. 45 s preparation, then per item 5 s display + 10 s bidding (resets on bids); about 5 items (7-8 with Scorpius's perk). Coins leave the purse when bidding and are refunded on outbid. Lucius sells accessories after 5/10/15 purchases.

### Booster Cookie, Bits, Fame, Gems

- Cookie: 4 days (real-time, keeps ticking offline), 325 Gems in the Community Shop, one free per account from Elizabeth. Effects: Bits gain, +25 all Wisdom, +15 Magic Find, keep coins on death, permafly on private island/garden, quick commands (/ah /bz /bank /anvil /hex /etable /ab /fb /pb /quiver /show), sell items from the cookie menu, insta-sell material stash to Bazaar, toggle potion effects, +0.25x Chocolate Factory production.
- **Bits:** eating a cookie adds 4,800 Bits to your pool (times Bits multiplier by Fame rank: 1.0x New Player up to 2.26x Supreme = 10,848/cookie). Every 30 minutes you gain 5.2083% of your per-cookie Bits (250 x multiplier). Bits Talisman raises gain. Fame ranks run from Settler (20,000 Fame) to Supreme (230M Fame); full table not fetched.
- Spend Bits: Elizabeth (Community Center) Bits Shop (items such as Bits Talisman, Block Zapper, Rune Sack per changelog; prices not fetched), Experimentation Table cooldown reset (up to 3/day), Wizard Dimensional Infusion (200 Bits).

### Minions

- **Categories:** Farming, Mining, Combat, Foraging, Fishing, Other (Flower, etc.). Types (wiki list): Mining - Cobblestone, Coal, Iron, Gold, Diamond, Lapis, Emerald, Redstone, Quartz, Obsidian, Glowstone, Gravel, Ice, Sand, End Stone, Clay (Snow is listed too); Farming - Wheat, Carrot, Potato, Pumpkin, Melon, Mushroom, Cocoa Beans, Cactus, Sugar Cane, Nether Wart, plus animals Cow, Pig, Chicken, Sheep, Rabbit; Combat - Zombie, Skeleton, Spider, Cave Spider, Creeper, Enderman, Ghast, Slime, Blaze, Magma Cube, Revenant, Tarantula; Foraging - six log types (Oak, Spruce, Birch, Dark Oak, Acacia, Jungle), Flower; Fishing - Fishing. Newer types (Mithril, Inferno, Hard Stone, Vampire, etc.) not covered by the fetched page (unverified).
- **Tiers:** I-XI on the fetched page (tier XII exists for many minions in current game, unverified). Higher tiers shorten the action cooldown and raise storage. Head color changes by tier band.
- **Generation time examples (Tier I -> XI, seconds per action):** Cobblestone 14 -> 7; Coal 15 -> 7; Iron 17 -> 8; Diamond 29 -> 15; Obsidian 45 -> 24; Nether Wart 50 -> 32; Snow 13 -> 6.5. Each action is roughly "work + wait"; production = 1 / (2 x cooldown) per second for most (the minion alternates acting and waiting) (unverified formula - verify).
- **Storage:** base inventory slots from tier; storage chests add Small +3, Medium +9, Large +15 slots.
- **Minion slots:** start at 5, rise with unique minion crafts (tier crafted), max about 24-25 plus slot bonuses.
- **Crafting:** each tier crafted from the previous tier; crafting a new unique tier unlocks the slot and appears in the "Crafted Minions" menu (in SkyBlock Menu).
- **Fuel slot (1):**

| Fuel | Duration | Effect | Bazaar cost (wiki) |
| --- | --- | --- | --- |
| Coal | 30 min | +5% | ~5 |
| Block of Coal | 5 h | +5% | ~47 |
| Enchanted Bread | 12 h | +5% | ~219 |
| Enchanted Coal | 1 day | +10% | ~814 |
| Enchanted Charcoal | 1.5 days | +20% | ~1,799 |
| Solar Panel | infinite (day only) | +25% | ~817K |
| Enchanted Lava Bucket | infinite | +25% | ~193K |
| Magma Bucket | infinite | +30% | ~5.7M |
| Plasma Bucket | infinite | +35% | ~17M (2 Magma + Heat Core) |
| Everburning Flame | infinite | +40% | ~17.2M + 16 Flames |
| Hamster Wheel | 1 day | +50% | ~48K (Sven drop) |
| Foul Flesh | 5 h | +90% | ~29K (Revenant Horror drop) |
| Tasty Cheese | 1 h | x2 output | ~6K (Rat drop) |
| Catalyst | 3 h | x3 output | ~159K |
| Hyper Catalyst | 6 h | x4 output | ~221K |
| Inferno fuels (Rare/Epic/Legendary Hypergolic) | 1 day | x10 / x15 / x20, replaces 4/5 of output with special items | 167K / 586K / 5.6M + distillate |

Prices are the page's snapshot and will be stale; mods should use live Bazaar data. Enchanted Nether Star (3h, triple output) is listed on the Minions page.

- **Automated shipping (1 slot):** Budget Hopper (sells output at 50% NPC price), Enchanted Hopper (90%). Needs the hopper to be NPC-sold (not Bazaar).
- **Upgrade slots (2):** Auto Smelter, Compactor (compacts to enchanted forms), Super Compactor 3000, Diamond Spreading (chance of extra diamond), Minion Expander (+1 range, +5% speed, stacks to 9x9), Flycatcher (+20% speed, Fishing minion), Enchanted Egg, Flint Shovel; Corrupt Soil and Krampus Helmet were asked about but not fetched. Plus Mithril Infusion / Free Will (unverified: Mithril Infusion gives a permanent +10% speed, up to 10 per minion with enchanted mithril... verify).
- **Minion messages (flavor):** examples include "Break's over, back to work!" and "Long time no see".
- **Profit formula:** items/hour = 3600 / (effective action time x 2) (verify), times fuel multiplier; compactor changes sell form; coins/hour = items x sell price (Bazaar instant sell minus tax, or NPC price x hopper %), minus fuel cost per hour, minus nothing else.

### Money-making by stage (general, partly unverified)

Early: farming/mining basics, minions, NPC sells, selling to Bazaar. Mid: Bazaar and Auction House flipping, Dwarven Mines/Crystal Hollows mining, slayers, dungeons. Late: Kuudra, Garden/farming contests, Rift, high-end bazaar flips. The Coins page names early farming and mid-game Bazaar/AH flipping.

## What the game shows

- **Scoreboard:** `Purse: <coins>` or `Piggy: <coins>` line; a `Bits: <n>` line also appears in the sidebar (unverified wording, widely used by mods). Dark Auction has no unique line documented.
- **Chat:** bank interest "You have just received [#] coins as interest in your personal bank account!"; Bazaar order messages (placed / filled / claimed) not documented on the page - community mods match text like `[Bazaar] Your Buy Order for 64x X was filled!` and `[Bazaar] Claimed ...` (unverified; verify in game); Auction outbid notices are clickable; Booster Cookie low-time warnings exist.
- **Menus:** Bank ("Personal Bank Account" screen, Deposit/Withdraw/Recent transactions/Bank Upgrades); Bazaar category menu, product menu with four actions, Manage Orders; Auction House (Auction Master); minion menu titled like "Cobblestone Minion I Menu" containing storage, fuel slot, upgrade slots, shipping slot, and a collect-all / pickup button (layout details unverified).
- **Tab list:** Account/Profile sections (e.g., Bank balance and Interest timer, "Bits" widget; unverified wording). Booster Cookie remaining time appears as an item in the SkyBlock Menu cookie entry and in tab "Cookie Buff" (unverified).
- **Entities:** minions are armor stands with head item and a nametag stand at the top; minion pickup and collection through the menu.

## Where a mod can help

1. **Bazaar flip / profit display** (no rules risk): tooltip with sell-vs-buy margin after 1.25% tax, using the Bazaar API.
2. **Minion profit calculator** (no risk): per-minion coins/hour using generation tables, fuel, compactor, Bazaar prices; compare NPC-hopper vs Bazaar.
3. **Minion timers and overlays** (no risk): "storage full" and "fuel expired" HUD/ESP on minion armor stands, based on stand nametags and the menu's contents; reminder when minions idle.
4. **Order tracker** (no risk): HUD of open Bazaar orders, % filled, expiry (7 days), outbid alerts, from the Manage Orders menu contents and chat.
5. **Auction tools:** lowest-BIN item tooltips, sold/outbid notifications, auction expiry reminders (no risk). BIN snipe finder = information only; an auto-buyer is a rules risk.
6. **Bank/purse HUD:** bank interest timer and expected payout, purse + bank net worth, death-coin-loss warning (no risk).
7. **Booster Cookie timer and Bits HUD**: remaining time, bits available, Fame progress (no risk).
8. **Dark Auction reminder:** countdown (every 3 SkyBlock days, 5 min before the hour) and 400K purse check (no risk).
9. **Coin tracking:** profit per hour session tracker (no risk).
10. **Auto-collect minions, auto-order, auto-flip, bulk bidding macros:** rules risk, avoid.

## Open questions

- Bazaar tax modifiers: exact Bazaar Flipper max level, and effects of mayors/Cookie.
- Exact chat wording for Bazaar orders and Auction sold/bought/won messages; the Auction listing fee tiers and claim tax in the current game (wiki text is older).
- Auction max active auctions, current max duration.
- Minion tier XII, newer minion types, the full upgrade list/recipes, minion slot count formula, current minion nametag/menu layout.
- Bits Shop items and prices, Fame rank table, Community Shop; NPC shop details; mayor perks (Diaz, Derpy, Scorpius, etc.).
- Scoreboard and tab-list exact strings for Purse, Bits, bank interest.
