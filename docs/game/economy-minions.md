# Economy, Trading and Minions

> **Out of date in places (organizer, 2026-12-20):** this file is a Fandom snapshot from 2026-12-14. Since then 0.28 (2026-12-08) cut the coins lost on death from half the purse to **10%**, and 0.27.3 (2026-11-17) cut crop NPC prices (Wheat 6 to 2.5, Cactus 4 to 1.5). Read the death-loss and money-making notes below with that in mind; current rules, rates and the change history are in [guides/making-money.md](guides/making-money.md), which wins where the two differ. **Minions (organizer, 2026-12-24):** the slot numbers, unlocks and list below were corrected for 0.28; setups, paybacks and prices are in [guides/minions.md](guides/minions.md).

> Sources: community Fandom wiki (hypixel-skyblock.fandom.com), full-text snapshot 2026-12-14. Main pages: Bazaar, Bazaar/UI/General, Auction House, Auction House/UI, Bank, Bank/UI, Personal Bank, Purse, Coins, Piggy Bank, Booster Cookie, Booster Cookie/UI, Bits, Bits Shop, Bits Shop/UI, Fame Ranks/Table, SkyBlock Gems, Elizabeth, Account & Profile Upgrades, Fire Sale, Trading, Trades, Dark Auction, Sacks, Diaz, Derpy, Minions, Minions/Modifiers, Minion Fuel/Table, Minion Upgrades/Table, Minion Storage/Table, Minion Crystal/Table, Automated Shipping (+ Table), Enchanted Hopper, Minion Expander, Crafted Minions/UI, Minions/Minion List, Time Systems, Changelog/2024/July 2 and July 9.
>
> Coverage notes: the wiki renders the per-minion "Stats" tables (seconds per action, storage per tier) and Bazaar prices through templates that are not in the snapshot, so a full generation-time table could NOT be extracted (see Open questions). Chat messages for Bazaar orders and Auction sales are not recorded on the wiki either. Several wiki pages are old (the Auction House/UI page is from 2022, Crafted Minions/UI from 2024-05); where pages disagree this is flagged.

## Overview

SkyBlock has three currencies and one premium currency:

| Currency | Earned by | Spent on |
| --- | --- | --- |
| **Coins** | everything (selling, mobs, flipping, minions, interest) | Bazaar, Auction House, NPC shops, trading |
| **Bits** | only while a **Booster Cookie** is active, plus boss/event tasks that drain the cookie's pool | Elizabeth's Bits Shop, Experimentation Table reset, Dimensional Infusion, tuning templates, dyes |
| **SkyBlock Gems** | real money (Hypixel Store); 75 free on first talk with Elizabeth; MVP++ gets 500/month (since 2025-11-21) | Booster Cookie, Account & Profile Upgrades, Fire Sales, Taylor's seasonal bundles, Barn skins |
| **Fame** | spending Bits (1 per Bit) and Gems (200 per Gem) with Elizabeth, plus City Projects | determines Fame Rank, which sets the Bits multiplier and election votes |

Coins live in the **purse** (carried, partly lost on death), the **bank** (safe, pays interest), the Bazaar (instant commodity market), the Auction House (unique items), NPC shops (fixed prices), player trades and the Dark Auction. **Minions** are placeable, passive item generators on the Private Island and the main early/mid-game coin and collection source. Items listed on the Bazaar cannot be sold on the Auction House.

Mod relevance: price tooltips, profit trackers, order trackers, bank/cookie timers and minion overlays are among the most common features of existing SkyBlock mods; almost all of it is "information only" and safe.

## Mechanics

### Time units used below

1 SkyBlock day = 20 real minutes; 1 SkyBlock month = 31 days = 10 h 20 min; 1 season (3 months) = 31 real hours (bank interest period); 1 SkyBlock year = 372 days = 124 h = 5 d 4 h. SkyBlock days start at :55, :15 or :35 real minutes (epoch 2019-06-11 17:55 UTC).

### Coins and purse

- Coins appear as `Purse: <n>` in the scoreboard, or `Piggy: <n>` while carrying a Piggy Bank (the wiki marks the Piggy label as "confirm"). Coins can be fractional.
- **Death:** you lose 10% of the purse since 0.28 (half before; fractions are kept, no rounding). No loss on: falling into the void on the Private Island, dying in the Trials of Fire, dying in Dungeons. Reductions:

| Protection | Reduction | Notes |
| --- | --- | --- |
| Legendary Phoenix pet | 100% | |
| Booster Cookie (active) | 100% | |
| Piggy Bank (accessory, Raw Porkchop V) | 100% | only triggers if you would lose over 20k (purse 40k+); becomes Cracked Piggy Bank |
| Cracked Piggy Bank | 75% | same threshold; becomes Broken Piggy Bank (no effect) |
| Wolf Slayer level 8 | extra 5% | stacks (cracked piggy + wolf = 80%) |
| Bank enchantment (ultimate) | 10-50% per level | two armor pieces with Bank V negate the loss fully |

- Piggy Bank can no longer be used to deposit (since 2019-12-03). It works from inventory or accessory bag.
- Coin trail colors of the dropped coin heads: Iron 1-9, Gold 10-99, Diamond 100-999, Emerald 1,000-1,999, Redstone 2,000-4,999, Lapis 5,000+.
- **Passive sources:** Coins Allowance profile upgrade (10k-50k coins per daily login, see upgrades), bank interest, Budget/Enchanted Hopper on minions, Talisman/Ring/Artifact/Relic of Coins (coins spawn around you on public islands), Emerald Ring (+5 coins per minute) and Emerald Artifact (+20 per minute).
- **Mob coin modifiers:** Bestiary (+2% per bestiary level of the mob), Grandma Wolf pet (combo kills at 10 and 30), Scavenger Talisman/Ring/Artifact (+0.5-0.75 per monster level), Scavenger enchantment (+0.3-1.8 per level), Bank enchantment (+0.5-2.5), Raider Sword (+20 on level 10+ mobs), Mercenary armor (+5 on level 10+), Eleanor's armor (1.5x Scavenger), Midas Touch attribute (+1-10).
- **Other sources:** skill level-up rewards (up to 1M), selling to merchants, Auction House, player trading, fishing, quests, Spooky Festival brackets, gifts, Mythological Ritual burrows (Griffin pet scales it), mayor Scorpius (up to 1M to his voters), Gilded reforge (Midas Jewel), Bountiful reforge (+0.2 per crop), Gift Talismans (+5-25% gift coins).
- Merchants: you can buy at most 640 of an item per day from NPC merchants / the Trades menu; this rises to 6,400 while mayor **Diaz** is in office.

### Bank

Located in the Village (Banker NPC; Banker Barry and Banker Broadjaw exist elsewhere). The **Personal Bank** item/menu entry (SkyBlock Menu, unlocked at Emerald collection VI) opens the same interface anywhere, but has a cooldown of 1 hour after use; Guy lowers it (Emerald VIII + 200k coins = 20 min, Emerald IX + 1M = 5 min, 250k Emerald + 5M = none). With an active Booster Cookie `/bank` opens it too. Bingo profiles have it with no cooldown.

- Menu actions: Deposit (whole purse / half / specific amount), Withdraw (everything / half / 20% / specific), Recent transactions (last 10, includes co-op members, with time since), Bank Upgrades button (appears once you have held 10M coins at once; the upgrade screen needs 10M in purse + bank combined). K/M suffixes and decimals are accepted. First ever deposit gives 10 free coins. Coins in the bank survive death.
- **Interest:** paid once every SkyBlock season (31 real hours) in tranches by balance (marginal brackets, not flat). Example from the wiki: 15M on a Starter account = 2% of 10M (200,000) + 1% of the next 5M (50,000). Each Museum milestone adds 2% to the interest, up to +72% at milestone 36, the highest reachable now. Interest is shared across tiers by the same bracket table (below). A co-op has a shared bank plus a per-player Personal account whose limits are about one fifth of the main account (Starter 10M, Gold 20M, Deluxe 50M, Super Deluxe 100M, Premier 200M tested).
- **Account tiers** (each requires the previous one; upgrading also gives SkyBlock XP):

| Tier | Max balance | Cost (coins + Enchanted Gold Blocks) | Gold collection | Museum milestone | Brackets (rate up to balance) | Max interest per season |
| --- | --- | --- | --- | --- | --- | --- |
| Starter | 50M | free | - | - | 2% to 10M, 1% to 15M | 250,000 |
| Gold | 100M | 5M + 1 | 100k | - | 2% to 10M, 1% to 20M | 300,000 |
| Deluxe | 250M | 10M + 5 | 250k | milestone 3 (menu text: Wealthy rank) | + 0.5% to 30M | 350,000 |
| Super Deluxe | 500M | 25M + 20 | 500k | milestone 6 (Prosperous) | + 0.2% to 50M | 390,000 |
| Premier | 1B | 50M + 50 | 1M | milestone 10 (Gilded) | + 0.1% to 160M | 500,000 |
| Luxurious | 6B | 100M + 100 | 2M | milestone 14 (Affluent) | + 0.01% to 5.1B | 1,000,000 |
| Palatial | 60B | 200M + 200 | 3M | milestone 18 (Palatial) | + 0.001% to 55B | 1,500,000 |

Total to max: 390M coins + 376 Enchanted Gold Blocks. The menu text still shows the old Museum rank names while the wiki table shows the newer milestone numbers (0.20.8 replaced ranks with milestones).

### Bazaar

- **Unlock:** SkyBlock Level 7 (the level requirement was 12 earlier, lowered to 7 on 2022-10-11; the earlier first-pass note "12" was wrong). Reached via the Bazaar NPC in Bazaar Alley or `/bazaar` (alias `/bz`) with an active Booster Cookie. Not accessible inside the Dark Auction. Ironman/Stranded: only instantly buying Booster Cookies ("Special Bazaar"); Bingo profiles cannot use it at all.
- **Categories:** Farming, Mining, Combat, Woods & Fishes, Oddities (with sub-pages for Shards, Normal and Ultimate Enchantments). Items are grouped under umbrella icons when there are many variants (for example Gemstones, Dwarven Materials). Settings toggle **Direct Mode** (only buy/sell prices) and **Advanced Mode** (order counts, volumes, 7-day instant-buy/sell counts, 7-day average price, "front page data accounts for enchanted recipes").
- **Four actions per product:**
  - *Buy Instantly*: fills from the cheapest sell offers; quote is 4% above the cheapest offer so small moves do not restart it; the excess is refunded; fails and refunds if offers move too much. Max per instant buy is what the inventory can hold (2,240 for normal stacks of 64, 560 for 16-stacks like Ender Pearls, 35 for unstackables, 71,680 for Essence).
  - *Sell Instantly*: sells the whole inventory count to the best buy orders; right-click picks an amount.
  - *Create Buy Order*: amount presets 64 / 160 / 1,024 (unstackable: 1 / 4 / 64), custom up to 71,680 (256 unstackable). Price presets: "Same as Top Order", "Top Order +0.1", "5% of Spread" (5% of lowest sell minus highest buy), or custom.
  - *Create Sell Offer*: puts all of that item in your inventory up; presets "Same as Best Offer", "Best Offer -0.1", "10% of Spread", custom; right-click picks an amount.
- **Bulk tools:** "Sell Inventory Now" (not Essence) and "Sell Sacks Now" in the main menu; per-product **Instasell Ignore** toggle (an ignore list exists since 0.19.3).
- **Limits:** 14 open orders/offers by default; the **Bazaar Flipper** account upgrade adds +7 orders and -0.125% tax per level (2 levels: 28 orders, 1% tax; level I is free, level II costs 100 Gems). Max 1B coins' worth on sell offer at once (and a per-player 1B order limit since 2021-04-06). Orders expire after 7 days (unused coins/items can be reclaimed). Orders are shared by co-op members.
- **Tax:** 1.25% on sales; 1.125% at Flipper I; 1% at Flipper II. The product menu shows `Current tax: 1.1%` style lines (rounded).
- **Anti-scam (patch 0.20.4, 2024-07-09):** a confirmation appears when buying above 2x the 7-day average price or instant-selling below half of it (suppressed for 5 minutes after confirming; not shown for bulk "sell all"); sell offer value is capped at 10x the 7-day average.
- **Order management:** `Manage Orders` shows the co-op's open orders with items/coins to collect, % filled and top vendors; left click claims, right click cancels only when nothing is left to claim; a fully filled buy order can be flipped into a sell offer. Chat notification when an order is filled (added 2020-03-11).
- **Graphs:** "View Graphs" shows buy/sell price, order volumes, instant volumes and moving averages over 24 h / 7 d / 31 d; the data lags about one day.
- **Profit tables:** NPC-buy-then-Bazaar-sell items are listed on the wiki (Bazaar/Profits); the Bazaar warns when you sell inventory for less than the NPC merchant price ("You are selling your items for less than the NPC merchants sell price!").
- **Public API** (general knowledge, not on the wiki; stays [unverified] but widely used by mods): `https://api.hypixel.net/v2/skyblock/bazaar`, no key needed, per product `sell_summary`, `buy_summary`, `quick_status` (buy/sell price, volumes, moving week). Note naming is inverted: the "buy" side lists sell offers.

### Auction House

- **Location:** Hub, west of the Village spawn; Auction Master NPC (Gold Horse Armor entry) and Auction Agents. `/ah` works anywhere with an active Booster Cookie (except in places like Dungeons); `/auctionsearch` exists since 0.19.1; durations accept d/h/m suffixes.
- **Types:** classic auctions and **BIN** (Buy It Now, since 2020-05-19). New BINs have a 20 second grace period before they can be bought. Cancel is possible only for auctions with 0 bids.
- **Browser:** categories Weapons, Armor, Accessories, Consumables, Blocks, Tools & Misc; bottom row: Search (Sign), Sort (Hopper: Highest Bid, Lowest Bid, Ending soon, Most Bids), Item Tier (Eye of Ender: No filter, Common through Very Special, Unobtainable), BIN Filter (Powered Rail: Show All / BIN Only / Auctions Only; the only setting that persists), Reset Settings (Anvil), page arrow. Default view: Weapons, all tiers, Highest Bid. Items disappear from the browser at 4 min 45 s remaining. Sorting by Ending soon puts items with under 5 minutes on the last page.
- **Bidding:** minimum is the starting bid or 2.5% above the top bid; coins leave the purse at bid time and are refunded when outbid. A bid in the last 2 minutes resets the timer to 2 minutes. A warning appears when bidding far over item value. Per-player bid limit scales with SkyBlock Level (1B to 50B since 2024-10-21).
- **Listing limits:** max price 50B (25B before 2024-10-21, 10B before). Max duration 336 h (14 days). Minimum start bid 1 coin. Common items cannot start at more than 5x NPC sell price (the Uncommon limit was removed 2023-06-21).
- **Fees (wiki text; the page mixes ages, the UI example is from 2022):**
  - Duration fee examples from the 2022 UI: 1 h 20, 6 h 45, 12 h 100, 24 h 350, 2 days 1,200 coins; 14 days costs 55,200.
  - Auction listing fee: 5% of starting price (UI example) plus the duration fee; the Trivia says 50B costs 2.5B (5%) as auction, so classic auctions are 5%.
  - BIN listing fee: 1% below 10M, 2% from 10M to 100M, 2.5% above 100M (BIN fees changed in 0.18.5).
  - Claim tax: 1% when collecting over 1M (capped so it cannot push the payout below 1M); Derpy quadruples the collection fee only.
  - Maximum fee ever: 3,000,055,200 coins (4,500,055,200 under Derpy).
- **Auction Stats menu:** seller stats (created, completed with/without bids, highest auction, gold earned, gold spent on fees, per rarity sold) and buyer stats (won, bids, highest bid, gold spent, per rarity bought).
- Chat: you are told in chat when you are outbid or someone buys your BIN, and the line is clickable to open the auction (wording not on the wiki).
- Mayors: **Derpy** quadruples the collection fee; **Dante** (when elected) blocked the Auction House with goons unless you wore a Happy Mask or had a Dante Talisman.
- Community concept: **lowest BIN** is the standard price reference; mods compute it from the Auctions API (`/v2/skyblock/auctions`, `/v2/skyblock/auctions_ended`) [unverified: API names not on the wiki].

### Trading and NPC shops

- **Player trade:** `/trade <player>`, sneak + right click, or profile menu emerald "Send Trade Request". Same server, within 9 blocks. Menu holds 16 stacks plus coins; coin icon tiers: iron 1-99,999, gold 100k-9.99M, blue 10M+. Daily coin limit by SkyBlock Level: 50M (below 50), 1B (50+), 10B (100+). Ironman/Stranded can trade only inside their co-op. First trade gives the "Businessman" achievement. Minions and some untradable-at-AH items can be traded; **Sacks and Catalysts can be neither traded nor auctioned**; dropping items to players was removed 2021-08-13.
- **Trades menu** (Recipe Book emerald "Trades"): server-supplied item swaps unlocked by collections (daily buy limit 640, 6,400 under Diaz). With an active Booster Cookie you can sell items directly from it.
- **NPC merchants** buy at fixed sell prices; Bazaar items can be worth less than the NPC price (the Bazaar warns). Remote selling from the Booster Cookie menu ("Sell Item" hopper).

### Dark Auction

- Every 3 SkyBlock days (every real hour at the :55 mark, "midnight" SkyBlock time); Sirius appears in the Hub wilderness (about 91, 75, 176; Travel Scroll to Dark Auction available). Need 400k coins in the purse to enter. Lobbies: 12 players since 2026-01-19 (min 5), roughly 3x more servers since 2026-01-27; richest players are taken first. Bazaar, Auction House and Personal Bank cannot be used inside.
- Each item is shown 5 s, then 10 s bidding with the timer resetting on each bid; only preset bid amounts; coins deducted at bid and returned on outbid. Winners who disconnect get the item in Jerry's Lost & Found. 5 items per auction (changed 2024-04-24 to add a round); 8 items under mayor **Scorpius**' Darker Auctions perk.
- No-bid message: `[NPC] Sirius: No one made any bids! Let's move on to the next item.`
- Minimum bids (2026): Midas' Sword 100k, Turtle Pet (epic) 500k, Parrot/Sirius' Personal Phone Number/Travel Scroll 1m, Flower Minion 2.5m (always the last item), Wither/Nether Artifact 10m, Ender Artifact/Magic 8 Ball/Dark Purple Dye/Eccentric Painting Bundle 20m, enchant books (Sharpness 6, Giant Killer 6, Protection 6, Growth 6, Power 6) 500k, Vicious 5 10m. Darker Auctions add Sharpness/Protection/Power/Growth/Giant Killer 7 and Counter-Strike 5 books at 10m, Plasma Nucleus 20m, Hegemony Artifact 100m, Midas Staff 100k. Spirit Mask was removed 2026-02-24.
- First visit adds the days to the Calendar and gives 1,000 coins; "Sirius Business" achievement for a full run.

### Booster Cookie

- Item: 4 days duration per cookie (stackable; timer runs offline). Price 325 Gems; bundles 6 for 1,950 and 12 for 3,900. Limit 192 purchases per day. Also buyable on the Bazaar (the only item allowed for Ironman/Stranded). One free untradable, undroppable cookie per account from Elizabeth; compensation cookies are also untradable.
- Effects: ability to gain Bits; +25 on all Wisdom stats; +15 Magic Find; keep coins on death; permafly on Private Island and Garden; AFK immunity there; commands `/ah` `/bazaar` (bz) `/bank` `/accessorybag` (ab) `/fishingbag` (fb) `/anvil` (av) `/hex` `/etable` (et) `/potionbag` (pb) `/rngmeter` (rng) `/quiver` `/show` (showitem) and more (the in-game menu also lists `/timepocket` and `/attributemenu`); sell items from the cookie and trades menu; toggle potion effects (disabled potions keep ticking); insta-sell the Material Stash to the Bazaar; +0.25x Chocolate Factory production; consume Mixins directly from the inventory.
- Chat: `You consumed a Booster Cookie!` followed by one of Sweet!/Delicious!/Savory!/Yummy!/Tasty!/Delectable!/Scrumptious!/Delightful!/Divine!. Cookie expiry warnings exist (added 0.19.2; exact text not on the wiki). Errors: `You may not drop this Booster Cookie!`, `This cookie was given to another player! You may not consume it!`.

### Bits, Fame and the Bits Shop

- **Pool mechanics:** eating a cookie adds 4,800 x Bits Multiplier to the pool "Bits Available". Every 30 minutes you gain 5.2083% of one cookie's worth (250 x multiplier). On login only one tick is granted regardless of offline time. Bits Talisman speeds this up. Bosses/events drain the same pool (so they only speed it up).
- **Fame Ranks** (Fame = 1 per Bit spent + 200 per Gem spent + City Project contributions; shown as Fame Rank in the cookie menu):

| Rank | Fame | Bits mult. | Votes | Bits per cookie |
| --- | --- | --- | --- | --- |
| New Player | 0 | 1.0x | 1 | 4,800 |
| Settler | 20k | 1.1x | 1 | 5,280 |
| Citizen | 80k | 1.2x | 2 | 5,760 |
| Contributor | 200k | 1.3x | 3 | 6,240 |
| Philanthropist | 400k | 1.4x | 5 | 6,720 |
| Patron | 800k | 1.6x | 10 | 7,680 |
| Famous Player | 1.5M | 1.8x | 20 | 8,640 |
| Attache | 3M | 1.9x | 25 | 9,120 |
| Ambassador | 10M | 2.0x | 50 | 9,600 |
| Statesperson | 20M | 2.04x | 75 | 9,792 |
| Senator | 33M | 2.08x | 100 | 9,984 |
| Dignitary | 50M | 2.12x | 100 | 10,176 |
| Councilor | 72M | 2.16x | 100 | 10,368 |
| Minister | 100M | 2.2x | 100 | 10,560 |
| Premier | 135M | 2.22x | 100 | 10,656 |
| Chancellor | 178M | 2.24x | 100 | 10,752 |
| Supreme | 230M | 2.26x | 100 | 10,848 |
| Overseer | 250M | 2.28x | 100 | 10,944 |
| Regent | 290M | 2.3x | 100 | 11,040 |
| Viceroy | 330M | 2.32x | 100 | 11,136 |
| Sovereign | 370M | 2.34x | 100 | 11,232 |
| Archon | 410M | 2.36x | 100 | 11,328 |
| Imperator | 450M | 2.38x | 100 | 11,424 |
| Paragon | 500M | 2.4x | 100 | 11,520 |

The old first-pass note "Supreme is the top rank" is outdated; ranks continue to Paragon. Museum milestones also raise the multiplier.

- **Bits income per event** (drains the pool, times multiplier): Dungeons floors E 3, F1 5, F2 7, F3 9, F4 12, F5 15, F6 20, F7 25; Master Mode M1 10, M2 14, M3 18, M4 22, M5 26, M6 36, M7 100; Kuudra Basic 20, Hot 40, Burning 60, Fiery 80, Infernal 100; Slayer tiers I-V 2/5/8/12/15; Jacob's contest Bronze 40, Silver 50, Gold 60, Platinum 70, Diamond 80; Spooky Festival 100; Crystal Nucleus 20; Mithril Gourmand 20; Commissions 5; Fetchur 10; Puzzler 10; Griffin burrow chain 4; Garden visitors 5; Garden pests 5; Trophy fish gold 15 / diamond 30; Faction quests D 20 up to S 60; Starlyn contests 15 (Common) to 120 (Special); Arachne 5/10; Ender Dragon, End Stone Protector, Magma Cube Boss, Ashfang, Bacte 30 each; Bal, Bladesoul, Mage Outlaw, Barbarian Duke X, Leech Supreme 10; Headless Horseman 5; Goblin Raid 10/25; Raffle 10/30; Jerry gift attacks 10.
- **Spending Bits:** Elizabeth's Bits Shop (menu Community Shop); Experimentation Table cooldown reset (3 per day, rising cost); Wizard Dimensional Infusion 200 Bits; Maxwell tuning templates (up to 8, 30,000 Bits each); Fann Turbo training 500 Bits; applying a Dye 100 Bits; City Projects at higher tiers.
- **Bits Shop prices** (items; the in-game UI shows Block Zapper 15,000 while the item table lists 5,000, so verify in game): God Potion 1,500; Kismet Feather 1,350; Matriarch's Perfume 1,200; Hologram 2,000; Ditto Blob 600; Builder's Wand 12,000; Block Zapper 5,000/15,000 (conflict); Bits Talisman 15,000; Portalizer 4,800; Autopet Rules 2-Pack 21,000; Inferno Fuel Block 75; Bitbug Shard 5,000; Kat Flower 500; Kat Bouquet 2,500; Heat Core 3,000; Hyper Catalyst Upgrade 300; Ultimate Carrot Candy Upgrade 8,000; Colossal Experience Bottle Upgrade 1,200; Jumbo Backpack Upgrade 4,000; Minion Storage X-pender 1,500; Pocket Sack-in-a-Sack 8,000; Dungeon/Rune/Flower/Dwarven/Crystal Hollows Sack 14,000 (untradable); Abiphone Contacts Trio 6,450 and Abicases 15,000-26,000; Pure White/Black Dye 250,000; stacking enchants Expertise/Compact/Cultivating/Champion/Toxophilite 4,000, Hecatomb 6,000; Enrichments 5,000 each (Speed, Intelligence, Critical Damage/Chance, Strength, Defense, Health, Magic Find, Ferocity, Sea Creature Chance, Attack Speed); Accessory Enrichment Swapper 200.
- Rough conversion on the wiki: Bits are valued through the Heat Core price (3,000 Bits); mods can compute "coins per Bit" per item.

### Community Shop (Elizabeth, Community Center)

Requires SkyBlock Level 3 (Elizabeth moved on 2026-01-30 to -6.25, 79, 19.25 after the Hub redesign). Menu "Community Shop" entries: City Projects, Account & Profile Upgrades, Booster Cookie, Bits Shop, FIRE Sales, Hypixel Ranks; the Bits Shop sub-menu lists Kat Items and Upgrade Components. Since 2026-03-23 Elizabeth is an Abiphone contact by default and calls you when an upgrade finishes or a Fire Sale starts. A Gems purchase on a profile with under 2.5 hours of playtime is refused.

**Gem purchase sizes (Hypixel Store):** 700 = $5.99, 1,800 = $14.99, 3,750 = $29.99, 7,600 = $59.99, 17,000 = $119.99 (5% off with a creator code).

**Fire Sales:** limited-stock cosmetics for Gems (pet skins, helmet skins, runes, dyes, barn skins). Chat on start: `FIRE SALE STARTED  Selling [item] in limited quantity (#x)!` then `Visit the Community Shop to grab yours!`. Taylor's seasonal bundles (Lunar New Year, Valentine, Spring, Summer, Fall, Winter) sell skins/runes/dyes for Gems.

**Account & Profile Upgrades** (permanent; skipping time costs 144 Gems per real day, i.e. 6 per hour; some skip costs are cheaper):

| Scope | Upgrade | Levels | Free part | Paid part |
| --- | --- | --- | --- | --- |
| Profile (shared with co-op) | Island Size | 161 to 241 | I free (169) | II-VI 175 Gems, VII-X 200 Gems |
| | Minion Slots | I-V (+1, +2, +3, +4, +5 slots at that level; wiki headline: +5) | all free (1, 4, 8, 16, 24 days) | none |
| | Guests Limit | +1 to +5 | I free | II-V 50 Gems each |
| | Co-op Slots | +3 | none | 600 Gems each (instant) |
| | Coins Allowance | 10k to 50k per login | all free (5-25 days) | none |
| Account | Wardrobe Slots | up to +9 | I free | II 250, III-IX 500 each |
| | Ender Chest Pages | up to 9 pages | I free | II 75, III-VIII 150 each |
| | Accessory Bag | up to +12 slots | all free | none |
| | Sack of Sacks | up to +16 slots | I-II free | III-IV 100, V-VI 200, VII-VIII 300 |
| | Magic Find | +1 to +5 | all free | none |
| | Bazaar Flipper | +7 orders / -0.125% tax per level | I free | II 100 Gems |
| | Garden Farming Fortune | +4 to +40 on the Garden | all free | none |

Minion slot upgrade: the wiki table says +5 slots total from the free profile upgrade, giving 32 slots when combined with crafting (see Minions below).

### Sacks

Sacks add storage space for specific item sets while in your inventory or the **Sack of Sacks** (account upgrades add its slots). Tiers: Small 2,240 per item (35 stacks), Medium 6,720, Large 20,160. Gemstone Sack uses 128,000 / 512,000 / 2,560,000 per gemstone type. Same-type sacks add up; two different sacks holding the same item do not add. Pocket Sack-in-a-Sack (up to 3 times) raises capacity. Types: Agronomy, Husbandry, Mining, Combat, Foraging, Fishing, Gemstone, Nether, Lava Fishing, Dragon, plus Large Enchanted sacks (work with Personal Compactor 4000 and up) and Bits Shop sacks (Dungeon, Rune, Flower, Dwarven, Crystal Hollows). Take items with a click or `/gfs`. Sack contents can be instantly sold to the Bazaar ("Sell Sacks Now"). Sacks cannot be traded or auctioned. Putting a sack in a chest keeps items but blocks storing more once over capacity.

### Mayors that affect the economy

- **Diaz** (revamped 2024-06/07): Volume Trading (double item quantity in Shen's Auctions, extra Shen's Special auctions), Stock Exchange (Stock of Stonks, Trade Center behind the Bazaar, `/warp stonks`), Long Term Investment (the elected Minister reappears next election with all perks), Shopping Spree (NPC-shop buying perk; the Trades daily limit rises from 640 to 6,400).
- **Derpy** (special mayor, 4 perks): TURBO MINIONS (doubles minion output; interacts oddly with Inferno fuel duration), quadruple Auction House collection fee, DOUBLE MOBS HP and a rewards perk.
- **Scorpius:** Darker Auctions (8 items), pays out up to 1M coins to voters. **Dante:** locks official buildings without Happy Mask. The old first-pass claim that Diaz multiplies bank interest is not supported by the wiki (see Open questions).

### Minions

- **Basics:** a minion works a 5x5 area on your Private Island (7x7 / 9x9 with 1 or 2 Minion Expanders). Starting Cobblestone Minion I near Jerry. Tiers I-XI craftable; **Tier XII** exists for most mining/farming/combat minions and is obtained by exchange: Tier XI mining minions at Bulvar (Dwarven Mines entrance), farming minions at Tony's Shop (Trapper's Den), Revenant/Tarantula via XII Upgrade Stones from the Bartender, Fishing and Clay via Upgrade Stones from Lukas the Aquarist, Snow and Ice from Einary, Flower T12 recipe from the Museum. Head patch colors: green II-IV, purple V-VII, orange VII-X, cyan XI. Minions cannot be sold to NPCs or the Auction House but can be traded player to player. Co-op members can use all minions. Crafting a new unique minion gives SkyBlock XP.
- **Action cycle:** minions alternate "action" and "wait", so a minion described as "Time Between Actions: Xs" produces one item set every 2X seconds (Tier I Cobblestone: action every 14 s, 1 cobblestone per 28 s). Speed bonuses are **additive**: `time = base / (1 + sum of bonuses)`. Example: Tier XI Clay base 16 s with +10% fuel is 14.55 s. Mob minions spawn mobs in a 5x5 area (vertical 6 blocks: 3 below, 2 above, 1 at eye level), kill them and collect loot; mobs outside the range are not collected.
- **Slots to place:** start with 5, +1 per milestone of unique minion crafts (new type or new tier), plus 5 from the free profile upgrade. That is 32 in all; the Minecraft Wiki says 33 without naming the last one:

| Unique crafts | 0 | 5 | 15 | 30 | 50 | 75 | 100 | 125 | 150 | 175 | 200 | 225 | 250 | 275 | 300 | 350 | 400 | 450 | 500 | 550 | 600 | 650 | 700 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Placeable (crafts only) | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12 | 13 | 14 | 15 | 16 | 17 | 18 | 19 | 20 | 21 | 22 | 23 | 24 | 25 | 26 | 27 |

The crafted-minion list is the "Crafted Minions" menu (Recipe Book or `/craftedgenerators`); its entries show `✖ Tier I ... Tier XII` per minion in red until crafted.

- **Minion list (current):** Combat: Blaze, Cave Spider, Creeper, Enderman, Ghast, Magma Cube, Skeleton, Slime, Spider, Vampire, Zombie. Farming: Cactus, Carrot, Chicken, Cocoa Beans, Cow, Melon, Mushroom, Nether Wart, Pig, Potato, Pumpkin, Rabbit, Sheep, Sugar Cane, Wheat. Fishing: Clay, Cod (the Fishing Minion before 0.28), Salmon, Tropical Fish, Pufferfish, Squid, Sponge, Lily Pad (0.25). Mining: Coal, Cobblestone, Copper (0.28), Diamond, Emerald, End Stone, Glowstone, Gold, Gravel, Hard Stone, Ice, Iron, Lapis, Mithril, Mycelium, Obsidian, Quartz, Red Sand, Redstone, Sand, Snow. Slayer: Inferno, Revenant, Sven (0.28), Tarantula, Voidling. Farming also has Sunflower. Foraging: Acacia, Birch, Dark Oak, Flower, Jungle, Oak, Spruce. Voidling needs Enderman Slayer 4 and produces about 0.4 quartz + 2.42 obsidian per cycle; Flower Minion comes from the Dark Auction (2.5m) and does not gain storage with tier.
- **Tier XII status** (Crafted Minions/UI, 2024-05 snapshot; the six logs have had XII since 0.27, the current list with sellers is in [guides/minions.md](guides/minions.md#tier-xii)): XII listed for Cobblestone, Obsidian, Glowstone, Red Sand, Mycelium, Coal, Iron, Gold, Diamond, Lapis, Redstone, Emerald, Quartz, Mithril, Hard Stone, Wheat, Melon, Pumpkin, Carrot, Potato, Mushroom, Cactus, Cocoa Beans, Sugar Cane, Nether Wart, Flower, Revenant, Blaze, Magma Cube, Ghast, Cow, Pig, Chicken, Sheep, Rabbit; only XI listed for Gravel, Sand, Clay, Ice, Snow, End Stone, Fishing, Zombie, Voidling, Inferno, Vampire, Skeleton, Creeper, Spider, Tarantula, Cave Spider, Enderman, Slime and the six log minions. The main Minions text (2026-04) says Snow, Ice, Fishing, Clay, Tarantula also reach XII, so that menu list is stale; treat per-minion tier cap as data to read from the game.
- **Generation-time examples** (first pass, from general knowledge and not confirmed by the snapshot): Cobblestone 14 s at tier I (wiki confirms 14 s), Clay tier XI 16 s (wiki confirms). Other values (Cobblestone XI 7 s, Coal 15 to 7, Iron 17 to 8, Diamond 29 to 15) are [unverified]. A mod should read the actual "Time Between Actions" line from the minion's menu rather than ship a table.
- **Slots in the minion menu:** Skin (cosmetic, 1), Fuel (1), Automated Shipping (1), Upgrades (2), plus the storage chests placed next to the minion (not above).
- **Fuel** (table from the wiki; multiplier is a speed bonus except catalysts):

| Fuel | Duration | Effect | Source |
| --- | --- | --- | --- |
| Coal | 30 min | +5% | mine coal |
| Block of Coal | 5 h | +5% | craft (9 coal) |
| Enchanted Bread | 12 h | +5% | craft (Wheat V) |
| Enchanted Coal | 1 day | +10% | craft (Coal IV) |
| Enchanted Charcoal | 1.5 days | +20% | craft (Coal V) |
| Solar Panel | infinite (daytime only) | +25% | craft (Quartz IX) |
| Enchanted Lava Bucket | infinite | +25% | craft (Coal VII since 0.28) |
| Magma Bucket | infinite | +30% | Lava Bucket + Heat Core |
| Plasma Bucket | infinite | +35% | Magma Bucket + Heat Core |
| Everburning Flame | infinite | +40% | Plasma Bucket + Flames + Sulphur/Red Sand cubes |
| Hamster Wheel | 1 day | +50% | Sven Packmaster drop |
| Foul Flesh | 5 h | +90% | Revenant Horror tier II+ drop |
| Tasty Cheese | 1 h | x2 output | Rat drop / Rat pet |
| Catalyst | 3 h | x3 output | craft (End Stone IX) |
| Hyper Catalyst | 6 h | x4 output | craft with Hyper Catalyst Upgrade (300 Bits) |
| Inferno Minion Fuel Rare/Epic/Legendary | 1 day | x10 / x15 / x20, replaces 4/5 of the output with specialty items | craft from Gabagool + Inferno Fuel Blocks + distillates |

- **Automated shipping** (1 slot, sells once inventory and chests are full; collect coins by clicking the hopper): Golden Hopper (Gold Ingot IV; the Budget Hopper at Iron V before 0.28) sells at **50%** of NPC price; Enchanted Golden Hopper (Gold Ingot VIII; the Enchanted Hopper at Iron IX before 0.28) sells at **70%** (90% until 2025-10-15). A Perfect Hopper (100%) is unreleased. NPC price, not Bazaar.
- **Upgrades (2 slots):** Minion Expander (Quartz V, +5% speed, +1 range, two stack to 10.25% and 9x9), Flycatcher (+20%, Spider Slayer 6), Diamond Spreading (extra diamonds), Dayswitch / Nightswitch / Thorny Vines (Flower only: Sunflowers / Moonflowers / Wild Roses, +20% speed), Potato Spreading and Sleepy Hollow and Krampus Helmet (one minion per profile each), Enchanted Egg (Chicken), Flint Shovel (Gravel), Lesser Soulflow Engine / Soulflow Engine (halve output, generate Soulflow; Voidling +3% per tier), Corrupt Soil (mob minions spawn corrupted mobs, producing Sulphur and Corrupted Fragments), Auto Smelter (Cobblestone II), Compactor (Cobblestone V, to blocks), **Super Compactor 3000** (Cobblestone IX since 0.28, to enchanted forms), Dwarven Super Compactor (Mithril VI, smelts and compacts), Enchanted Shears (Sheep). For Lapis and Glowstone, check that the enchanted form is worth 160 of the plain one first.
- **Other speed sources:** Mithril Infusion (anvil, +10% speed permanent, Mithril VIII), Beacons I-V (+2% to +10%, radius 120-140, Scorched Power Crystal gives +1% for 48 h), Minion Crystals (Farm, Woodcutting and Mithril Crystal +10%, Winter Crystal +5% for Snow and Ice; whole island since 2026-04-28), level-100 pets (+30%, not Chicken or Mooshroom Cow any more: Rabbit for farming, Ocelot for foraging and Flower, Magma Cube for Slime/Magma Cube, Snail for Red Sand, Pigman for Pig, Spider for Spider/Cave Spider/Tarantula), Derpy's TURBO MINIONS.
- **Storage chests (next to the minion):** Small +3 slots (Oak Log IV), Medium +9 (Oak Log VI), Large +15 (Oak Log IX), X-Large +21 and XX-Large +27 (crafted with Minion Storage X-pender, 1,500 Bits each). Chests are used before the shipping item.
- **Dialogue (nametag text above the minion):** examples `Break's over, back to work!` (inventory freed after being full), `Long time no see` (player away over a day), `Hi <name>!`, `Sleep well!` at night, `I am Ironman!` (Iron), `This is fine` (on fire).
- **Profit notes:** minion profit tables assume a Super Compactor 3000 and Bazaar prices. Tier V is generally the best cost-effective tier for profit (Revenant/Tarantula IV); example Lapis payback time: tier I 0.69 h, V 37 h (1.6 d), VII 165 h, IX 709 h, XI 2,655 h (111 d), XII 4,787 h (199 d). Always craft each minion at least once for slots.

### Money-making by stage (summary)

- **Early:** minions (Cobblestone, wheat, carrot, potato), selling to NPCs, farming and mining basics, free upgrades (Coins Allowance), NPC-buy to Bazaar-sell flips from the Bazaar profit table, early bank interest.
- **Mid:** Bazaar order flipping (buy order + sell offer margins), Auction House BIN flipping and crafting, Dwarven Mines / Crystal Hollows mining, slayers (Foul Flesh, Hamster Wheel, Tasty Cheese for minion fuel), compactor-equipped minion farms, Garden visitors and Jacob's contests (also Bits).
- **Late:** Kuudra, high-tier dungeons and Master Mode, rare drops, Dark Auction artifacts, high-end Auction House flipping, 1B+ bank tiers (Premier/Luxurious/Palatial), fully upgraded minion fields (Tier XII, Mithril/Beacon boosts), Bits farming through the Booster Cookie and Bits Shop items.

## What the game shows

- **Scoreboard:** `Purse: <n>` or `Piggy: <n>`; a Bits line exists in the sidebar in practice but the wiki snapshot does not record it [unverified: wording `Bits: <n>`]. SkyBlock time appears in the sidebar.
- **Bank chat:** `You have just received [#] coins as interest in your personal bank account!` (green text, gold amount). Withdraw: `You have withdrawn [#] coins! You now have [#] coins in your account!` Deposit: `You have deposited [#] coins! You now have [#] coins in your account!` Co-op: `Withdrew [#] coins! There's now [#] coins left in the account!` and `Deposited [#] coins! There's now [#] coins in the account!`
- **Bank menus:** titles `Personal Bank Account`, `Bank Deposit`, `Bank Withdrawal`, `Bank Account Upgrades`. Slot layout of `Personal Bank Account` (4 rows): slot (2,3) Chest "Deposit Coins" (lore `Current balance: <n>`, `You will earn 2% interest every season for your first 10 million banked coins.`, `Until interest: 31h`); (2,5) Dropper "Withdraw Coins"; (2,7) Map "Recent transactions"; (4,6) Redstone Torch "Information" (shows `Balance limit` and `Interest in:`); (4,9) Block of Gold "Bank Upgrades" (shows `Current account: Starter`, `Bank limit`). Deposit menu: "Your whole purse", "Half your purse", "Specific amount". Withdraw: "Everything in the account", "Half the account", "Withdraw 20%", "Specific amount".
- **Bazaar menus** (from Bazaar/UI/General; row, column): item view title `<Category> ➜ <Item>`: (2,2) Gold Horse Armor "Buy Instantly" (`Price per unit`, `Stack price`); (2,3) Hopper "Sell Instantly" (`Inventory:`, `Amount:`, `Total:`, `Current tax: 1.1%`); (2,7) Map "Create Buy Order" (`Top Orders:` lines `- <n> coins each | <n>x from <n> offer`); (2,8) Empty Map "Create Sell Offer" (`Top Offers:`); (4,5) Bazaar Head "Go Back"; (4,6) Book "Manage Orders"; (4,7) Paper "View Graphs"; (4,8) Dropper "Instasell Ignore". Sold state: Green Stained Clay "Inventory sold!" `You sold #x of this item for # coins!`. Other titles: `<Item> ➜ Instant Buy` (Buy only one!, Buy a stack!, Fill my inventory!, Custom Amount), `How many do you want?` (Get me a stack! 64, A big stack! 160, One thousand! 1,024, Custom Amount up to 71,680), `How much do you want to pay?` (Same as Top Order, Top Order +0.1, 5% of Spread, Custom Price), `Confirm Buy Order`, `At what price are you selling?` (Same as Best Offer, Best Offer -0.1, 10% of Spread, Custom Price), `Confirm Sell Offer` (`You earn: # coins`, `Current tax: 1.1%`, `Orders are shared by co-op!`), `(Co-op) Bazaar Orders`, `Are you sure?` (Selling whole inventory, Items sold!), `Bazaar ➜ Settings` (Instasell Ignore List, Direct Mode / Advanced Mode toggle).
- **Bazaar chat:** order fill notification exists (wiki: "chat notification when one of the player's orders gets filled") but exact wording is not recorded; mods commonly match `[Bazaar] ...` lines [unverified].
- **Auction House menus** (2022 UI page, may differ now): `(Co-op) Auction House` (Auctions Browser Block of Gold, View Bids Golden Carrot, Create Auction Gold Horse Armor, Auction Stats Empty Map), `Auctions Browser` (category icons in column 1, `Search`, `Sort`, `Item Tier`, `BIN Filter`, `Reset Settings`, `Next Page (1/#)`), listing lore `Seller: #`, `Starting bid:`/`Buy it now:`, `Bids: # Bids`, `Top bid:`, `Bidder:`, `Ends in: ##h ##m ##s`, `Click to inspect!`; `Create Auction` / `Create BIN Auction` (`Extra fee:` shown on starting bid/price and duration), `Auction Duration` (1 Hour, 6 Hours, 12 Hours, 24 Hours, 2 Days, Custom Duration with right-click for minutes), `Auction View` (Submit Bid, Bid Amount, Bid History), `BIN Auction View` (Buy Item Right Now), `Confirm Purchase`, `Confirm Auction`, `Auction Stats`, `Your Bids`. Claim All hover text: "Wow that's a lot of coins!" (100k+) and "Wow that's TONS of coins!".
- **Booster Cookie menu** (`Booster Cookie`): (2,3) Diamond "Bits" (`Bits Purse:`, `Bits Available: 4,800/4,800`, `Bits Multiplier: 1x (New player)`); (2,5) Cookie "Booster Cookie" with `Cookie Buff:` list and `Duration: 4d`; (2,7) Golden Helmet "Fame Rank" (`Your rank:`, `Bits Multiplier`, `Election Votes`, `Your total: # Fame`, `Next rank:`); row 4 shortcuts The Hex, Enchantment Table, Anvil, Potion toggles, Auction House, Bazaar; (6,5) Hopper "Sell Item"; (6,6) Emerald "SkyBlock Gems" (`You have: # Gems`).
- **Community Shop menu** (`Community Shop`): row 1 City Projects, Account & Profile Upgrades, Booster Cookie, Bits Shop (Enchanted Diamond), FIRE Sales, Hypixel Ranks (Enchanted Emerald); Bits Shop items show `Cost` / `<n> Bits` and `Click to trade!`; Kat Items and Upgrade Components open sub-menus.
- **Elizabeth chat** (below level 3): `[NPC] Elizabeth: Hello! Welcome to SkyBlock!` ... `Until then, I suggest leveling up!`; new-profile Gems refusal: `Your profile is too new to make a gems purchase! Looking for something to do? Find and visit the Deep Caverns!`
- **Fire Sale chat:** `FIRE SALE STARTED` banner, `Selling [item] in limited quantity (#x)!`, `Visit the Community Shop to grab yours!`
- **Dark Auction chat:** Sirius lines with the `[NPC] Sirius:` prefix (no-bid line above); the event appears in the Calendar.
- **Minion UI:** titles read like `Cobblestone Minion I` (menu opens by right-clicking the minion armor stand); contains skin/fuel/shipping/upgrade slots, storage slots, "Collect All", pickup and the "quick craft diamond" for the next tier. Floating dialogue and nametags appear above the minion head; mob minions spawn mobs in the 5x5 area.
- **Crafted Minions menu:** per-minion lore `✖ Tier I ... ✖ Tier XII` / check marks, `Click to view recipes`.
- **Tab list:** account/profile widgets and "Cookie Buff" time are shown by the game, but the wiki snapshot has no tab widget text [unverified].

## Where a mod can help

All items below are information-only unless marked rules risk.

1. **Bazaar tooltip and flip overlay**: show instant-buy/sell, buy-order/sell-offer prices, margin after the user's actual tax (1.25 / 1.125 / 1%), 7-day average and over/under-priced warnings. Data: Bazaar API; tax level read from the account upgrade or the `Current tax:` line in sell menus.
2. **Order tracker HUD**: parse `(Co-op) Bazaar Orders` menu (items/coins to claim, % filled), 7-day expiry, filled-order chat; alert when an order is outbid vs `Top Orders:` lore; slot limit counter (14/21/28).
3. **Auction House helpers** (no risk): lowest-BIN tooltips from the Auctions API, auction expiry/sold reminders, fee calculator on `Create Auction` screens using the fee rules above, claim-tax preview, bid-limit display. A BIN-sniper that only highlights is information; an auto-buying macro is **rules risk**.
4. **Bank/purse HUD**: interest countdown (31 h, `Until interest:` lore), projected interest by bracket and tier, "idle coins" nudge, upgrade-cost helper (Gold collection, Enchanted Gold Blocks, milestone), death-loss warning (purse value x 10% vs protection), co-op vs personal balance.
5. **Booster Cookie and Bits HUD**: cookie time left (menu lore `Duration:`), warning before expiry, Bits Available (`x/4800` lore) and 30-minute tick timer, Fame progress, "coins per Bit" ranking of Bits Shop items against Bazaar/AH prices (value table above).
6. **Minion manager**: per-minion overlay on the armor stands (tier, fuel time left, storage fill, last collected), "storage full" / "fuel expired" HUD alert, minion slot count vs placeable limit, crafted-minions completion tracker toward the next slot threshold; profit per hour from fuel, compactor, Minion Expander, crystals, beacons, pets, hopper percentage (50/70%) and Bazaar vs NPC price. Data: the minion menu (read "Time Between Actions" instead of a hard-coded table), armor stand nametags, Bazaar API. Pickup/collect automation is **rules risk**.
7. **Dark Auction timer**: countdown to the next :55 mark, 400k purse check, item min-bid reminders.
8. **Coin session tracker**: profit per hour from purse delta, bank interest, minion collection and Bazaar claims; include fuel and fee costs.
9. **Account upgrade tracker**: Community Shop upgrade timers and gem costs (menu lore), Fire Sale alerts via the start message.
10. **Rules-risk list** (avoid): auto flipping/macro buy and sell, bulk auction sniping that clicks for you, AFK minion collection macros, auto-claim.

## Open questions

- A full minion generation-time and storage table per tier (wiki template data is not in the snapshot); exact tier-XII availability per minion today.
- Exact chat text for Bazaar order placed/filled/claimed/flipped, Auction sold/outbid/won/claimed, cookie expiry warnings, minion full/fuel messages.
- Exact scoreboard `Bits` line, tab-list widget names (Bank, Cookie Buff, Minion info), and Personal Bank cooldown text.
- Auction fee rules in the current game (auction 5% vs BIN tiers and duration fees from the 2022 UI), per-player bid limit table by SkyBlock Level, max active auctions.
- Whether Diaz still affects bank interest; Shopping Spree exact NPC list; Derpy's full perk list.
- Block Zapper Bits price (5,000 vs 15,000) and any 2026 Bits Shop changes beyond the listed items.
- Exact Bazaar price cap rules beyond 10x of 7-day average.
