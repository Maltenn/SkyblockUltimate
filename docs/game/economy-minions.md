# Economy, Trading and Minions

> **Brought up to date 2026-12-25 to patch 0.28.** The guides are newer and win where they differ: [trading](guides/trading.md) (Bazaar, auctions, Dark Auction), [making-money](guides/making-money.md), [minions](guides/minions.md), [cookies-bits-potions](guides/cookies-bits-potions.md), [private-island](guides/private-island.md). Not checked again: the slot layout of the auction menus (a 2022 page).

> Sources: our own live recordings of 2026-12-14 (patch 0.28; marked **recorded**, they beat every wiki); the Minecraft Wiki, page (revision): Bank (899341), Personal Bank (899279), Coins (904285), Account & Profile Upgrades (896810), Elizabeth (898893), Sacks (892571), Diaz (884865), Derpy (895735), Minions (901212), Minion Upgrades (863685), Bits (839215), Fame Ranks (863724), SkyBlock Gems (885917), Dark Auction (904657), Auction House (854639, searched), the 0.28 notes (902630, searched); the guides. Older base: community Fandom wiki (hypixel-skyblock.fandom.com), full-text snapshot 2026-12-14. Main pages: Bazaar, Bazaar/UI/General, Auction House, Auction House/UI, Bank, Bank/UI, Personal Bank, Purse, Coins, Piggy Bank, Booster Cookie, Booster Cookie/UI, Bits, Bits Shop, Bits Shop/UI, Fame Ranks/Table, SkyBlock Gems, Elizabeth, Account & Profile Upgrades, Fire Sale, Trading, Trades, Dark Auction, Sacks, Diaz, Derpy, Minions, Minions/Modifiers, Minion Fuel/Table, Minion Upgrades/Table, Minion Storage/Table, Minion Crystal/Table, Automated Shipping (+ Table), Enchanted Hopper, Minion Expander, Crafted Minions/UI, Minions/Minion List, Time Systems, Changelog/2024/July 2 and July 9.
>
> Coverage notes: speeds, storage and recipes per minion tier are in NotEnoughUpdates-REPO (our copy: `minions.tsv` in `features/items`). Chat patterns with their proof are in [game-state.md](../game-state.md). Prices are left out on purpose: they are in the guides, with dates.

## Overview

SkyBlock has these main currencies (Gems cost real money):

| Currency | Earned by | Spent on |
| --- | --- | --- |
| **Coins** | everything (selling, mobs, flipping, minions, interest) | Bazaar, Auction House, NPC shops, trading |
| **Bits** | only while a **Booster Cookie** is active, plus boss/event tasks that drain the cookie's pool | Elizabeth's Bits Shop, extra Experimentation Table charges, Dimensional Infusion, tuning templates, dyes, Pet Menu slots |
| **SkyBlock Gems** | real money (Hypixel Store); 75 free on first talk with Elizabeth; MVP++ gets 500/month (since 2025-11-21) | Booster Cookie, Account & Profile Upgrades, Fire Sales, Taylor's seasonal bundles, Barn and Greenhouse skins |
| **Fame** | spending Bits (1 per Bit) and Gems (200 per Gem) with Elizabeth, plus 200 or more per City Project contribution | determines Fame Rank, which sets the Bits multiplier and election votes |

Coins live in the **purse** (carried, partly lost on death), the **bank** (safe, pays interest), the Bazaar (instant commodity market), the Auction House (unique items), NPC shops (fixed prices), player trades and the Dark Auction. **Minions** are placeable, passive item generators on the Private Island and the main early/mid-game coin and collection source. Items listed on the Bazaar cannot be sold on the Auction House.

Mod relevance: price tooltips, profit trackers, order trackers, bank/cookie timers and minion overlays are among the most common features of existing SkyBlock mods; almost all of it is "information only" and safe.

## Mechanics

### Time units used below

1 SkyBlock day = 20 real minutes; 1 SkyBlock month = 31 days = 10 h 20 min; 1 season (3 months) = 31 real hours (bank interest period); 1 SkyBlock year = 372 days = 124 h = 5 d 4 h. SkyBlock days start at :55, :15 or :35 real minutes (epoch 2019-06-11 17:55 UTC).

### Coins and purse

- Coins appear as `Purse: <n>` in the scoreboard, or `Piggy: <n>` while carrying a Piggy Bank. A gain shows for a moment behind it: `Purse: 23,056,953 (+5)` (**recorded**). Coins can be fractional: one decimal shows below 10,000, above that none, but the rest is still stored.
- **Death:** you lose 10% of the purse since 0.28 (half before; fractions are kept, no rounding). No loss: in Dungeons, Kuudra, the Rift, Glacite Mineshafts, the Safari and the Trials of Fire; drowning on Galatea; falling into the void on the Private Island or the Garden without having been hit. The Glacite **Tunnels** do take coins, also when Cold kills. Reductions:

| Protection | Reduction | Notes |
| --- | --- | --- |
| Phoenix pet, Very Special | 100% | the Special one can prevent the death itself |
| Booster Cookie (active) | 100% | |
| Emerald Armor, full set (0.28) | 100% | Emerald IX |
| Piggy Bank (accessory, Raw Porkchop V) | 100% | only triggers if you would lose over 20,000, so with 200,000 or more in the purse since 0.28; becomes Cracked Piggy Bank |
| Cracked Piggy Bank | 95% (75% before 0.28) | same threshold; becomes Broken Piggy Bank (no effect) |
| Bank enchantment (ultimate) | 10% per level | levels add up over the armor: ten in all, such as two pieces with Bank V, keep everything |

- Piggy Bank can no longer be used to deposit (since 2019-12-03). It works from inventory or accessory bag. The old Wolf Slayer VIII protection is gone since 0.28.
- Dropped coins and coin icons change their look with the amount. 0.28 made the steps the same everywhere: a new texture at 1, 10, 100, 1,000 and so on up to 100,000,000. Older colour lists (Iron to Lapis) no longer hold.
- **Passive sources:** Coins Allowance profile upgrade (10k-50k coins per daily login, see upgrades), bank interest, Golden and Enchanted Golden Hopper on minions, Talisman/Ring/Artifact/Relic of Coins (coins spawn around you on public islands), Emerald Talisman (+1 coin per minute), Ring (+5) and Emerald Artifact (+20), Gold Golem pet (up to +60 per minute).
- **Mob coin modifiers:** Bestiary (+2% per bestiary level of the mob), Grandma Wolf pet (combo kills at 10 and 30), Scavenger Talisman/Ring/Artifact (+0.5-0.75 per monster level), Scavenger enchantment (+0.3-1.8 per level), Bank enchantment (+0.5-2.5), Raider Sword (+20 on level 10+ mobs), Mercenary Armor (+5 on level 10+), Eleanor's armor (Scavenger coins x1.1 to 1.3 since 0.27.3), Champion (+1.4-5 on the second hit), Hound pet (+100, Epic and up), Golden Dragon pet, Midas Touch attribute (+1-10).
- **Other sources:** skill level-up rewards (up to 1M), selling to merchants, Auction House, player trading, fishing, quests, Spooky Festival brackets, gifts, Mythological Ritual burrows (a rarer Spade gives more), Gilded reforge (Midas Jewel), Bountiful reforge (+0.2 per crop), Gift Talismans (+5-25% gift coins).
- Merchants: stackable goods that also trade on the Bazaar have a stock of 640 per item and day, reset at 00:00 UTC; mayor **Diaz** makes it 6,400. Most Builder blocks and unstackable items have no limit. Some shops keep their own stock that Diaz does not raise (Kiara, Lukas and others).
- **Selling to NPCs:** every NPC pays the same price. The cap is **500M coins a day**, reset at midnight GMT (200M before 2025-10-15). Selling and buying back cancels out. The last 10 sold items can be bought back, for an hour ([Hypixel support](https://support.hypixel.net/hc/en-us/articles/360019584000-Lost-SkyBlock-Items)).

### Bank

Banker NPCs: the Village (Hub), Golemforge (John), Dwarven Village (Broadjaw), Tangleburg (Bonsai), Jerry's Workshop (Barry), Scarleton (Belanor), Dragontail (Bruto), and the Piglin's Den in the Deep Caverns since 0.28. The **Personal Bank** entry in the SkyBlock Menu opens the same interface anywhere. It unlocks at **Emerald VII** (10,000 emeralds, **recorded**; VI before 0.28). A deposit or withdrawal starts a cooldown of 1 hour; only opening it does not, and talking to a Banker resets it. Guy (Slimehold, Deep Caverns, since 0.28) shortens it for Enchanted Emerald Blocks: 2 (Emerald VIII) for 20 minutes, 16 (Emerald IX) for 5 minutes, 128 for none. `/bank` needs the same unlock and an active Booster Cookie. Bingo profiles have it with no cooldown.

- Menu actions: Deposit (whole purse / half / specific amount), Withdraw (everything / half / 20% / specific), Recent transactions (last 10, includes co-op members, with time since), Bank Upgrades button (appears once you have held 10M coins at once; the upgrade screen needs 10M in purse + bank combined). K/M suffixes and decimals are accepted. First ever deposit gives 10 free coins. Coins in the bank survive death.
- **Interest:** paid once every SkyBlock season (31 real hours) in tranches by balance (marginal brackets, not flat). Example from the wiki: 15M on a Starter account = 2% of 10M (200,000) + 1% of the next 5M (50,000). Each Museum milestone adds 2% to the interest, up to +72% at milestone 36, the highest reachable now. The menu shows it as `First 10M coins yields 2% 2.8% interest.`: the plain rate, then yours. Payments stack only twice, so nothing more comes after 62 hours away. A co-op has a shared bank plus one Personal account per player. Its limit and its brackets are one fifth of the co-op account (Luxurious: 1.2B and 2% on the first 2M, **recorded**), and so is its interest. Its Information item still lists the full co-op brackets, so do not compute from those.
- **Account tiers** (each requires the previous one; upgrading also gives SkyBlock XP: 20, 25, 30, 35, 40, 50):

| Tier | Max balance | Cost (coins + Enchanted Gold Blocks) | Gold collection | Museum milestone | Brackets (rate up to balance) | Max interest per season |
| --- | --- | --- | --- | --- | --- | --- |
| Starter | 50M | free | - | - | 2% to 10M, 1% to 15M | 250,000 |
| Gold | 100M | 5M + 1 | 100k | - | 2% to 10M, 1% to 20M | 300,000 |
| Deluxe | 250M | 10M + 5 | 250k | milestone 3 | + 0.5% to 30M | 350,000 |
| Super Deluxe | 500M | 25M + 20 | 500k | milestone 6 | + 0.2% to 50M | 390,000 |
| Premier | 1B | 50M + 50 | 1M | milestone 10 | + 0.1% to 160M | 500,000 |
| Luxurious | 6B | 100M + 100 | 2M | milestone 14 | + 0.01% to 5.16B | 1,000,000 |
| Palatial | 60B | 200M + 200 | 3M | milestone 18 | + 0.001% to 55.16B | 1,500,000 |

Total to max: 390M coins + 376 Enchanted Gold Blocks. The game rounds 5.16B and 55.16B to `5.2B` and `55.2B` in the bracket lines. `Max interest:` in the upgrade menu already contains your Museum bonus (Starter showed 350,000 at +40%, **recorded**).

### Bazaar

- **Unlock:** SkyBlock Level 7. Reached via the Bazaar NPC in Bazaar Alley or `/bazaar` (alias `/bz`) with an active Booster Cookie. Not accessible inside the Dark Auction. Ironman/Stranded: only instantly buying Booster Cookies ("Special Bazaar"); Bingo profiles cannot use it at all.
- **Categories:** Farming, Mining, Combat, Woods & Fishes, Oddities (with sub-pages such as Enchantments, Essence, Power Stones, Modifiers and Minion Upgrades, which 0.28 split into Fuel, Automated Shipping, Upgrade Slot, Upgrade Stones and Inferno Minion). Items are grouped under umbrella icons when there are many variants (for example Gemstones, Dwarven Materials). Settings toggle **Direct Mode** (only buy/sell prices) and **Advanced Mode** (order counts, volumes, 7-day instant-buy/sell counts, 7-day average price, "front page data accounts for enchanted recipes").
- **Four actions per product:**
  - *Buy Instantly*: fills from the cheapest sell offers; quote is 4% above the cheapest offer so small moves do not restart it; the excess is refunded; fails and refunds if offers move too much. Max per instant buy is what the inventory can hold (2,240 for normal stacks of 64, 560 for 16-stacks like Ender Pearls, 35 for unstackables, 71,680 for Essence).
  - *Sell Instantly*: sells the whole inventory count to the best buy orders; right-click picks an amount.
  - *Create Buy Order*: amount presets 64 / 160 / 1,024 (unstackable: 1 / 4 / 64), custom up to 71,680 (256 unstackable). Price presets: "Same as Top Order", "Top Order +0.1", "5% of Spread" (5% of lowest sell minus highest buy), or custom.
  - *Create Sell Offer*: puts all of that item in your inventory up; presets "Same as Best Offer", "Best Offer -0.1", "10% of Spread", custom; right-click picks an amount.
- **Bulk tools:** "Sell Inventory Now" (not Essence) and "Sell Sacks Now" in the main menu; per-product **Instasell Ignore** toggle (an ignore list exists since 0.19.3).
- **Limits:** 14 open orders/offers by default; the **Bazaar Flipper** account upgrade adds +7 orders and -0.125% tax per level (2 levels: 28 orders, 1% tax; level I is free, level II costs 100 Gems). Max 1B coins' worth on sell offer at once, 500M per item, and 15B of orders placed per day, reset at midnight GMT (the last one needs confirming). Orders expire after 7 days (unused coins/items can be reclaimed). Orders are shared by co-op members.
- **Tax:** 1.25% on sales, taken from a sell offer at the claim; 1.125% at Flipper I; 1% at Flipper II. The product menu shows `Current tax: 1.1%` style lines (rounded). Under Derpy all of it is four times as high.
- **Anti-scam (patch 0.20.4, 2024-07-09):** a confirmation appears when buying above 2x the 7-day average price or instant-selling below half of it (suppressed for 5 minutes after confirming; not shown for bulk "sell all"); sell offer value is capped at 10x the 7-day average.
- **Order management:** `Manage Orders` shows the co-op's open orders with items/coins to collect, % filled and top vendors; left click claims, right click cancels only when nothing is left to claim; a fully filled buy order can be flipped into a sell offer. Since 0.28 Shift-click moves an order's items straight into your sacks. Chat notification when an order is filled (added 2020-03-11).
- **Graphs:** "View Graphs" shows buy/sell price, order volumes, instant volumes and moving averages over 24 h / 7 d / 31 d; the data lags about one day.
- **Profit tables:** NPC-buy-then-Bazaar-sell items are listed on the wiki (Bazaar/Profits); the Bazaar warns when you sell inventory for less than the NPC merchant price ("You are selling your items for less than the NPC merchants sell price!").
- **Public API** (general knowledge, not on the wiki; stays [unverified] but widely used by mods): `https://api.hypixel.net/v2/skyblock/bazaar`, no key needed, per product `sell_summary`, `buy_summary`, `quick_status` (buy/sell price, volumes, moving week). Note naming is inverted: the "buy" side lists sell offers.

### Auction House

- **Location:** Hub, west of the Village spawn; Auction Master NPC (Gold Horse Armor entry) and Auction Agents (-18 71 -90 since the new Hub of 2026-02-24). No SkyBlock Level needed. `/ah` works anywhere with an active Booster Cookie (except in places like Dungeons); `/auctionsearch` exists since 0.19.1; durations accept d/h/m suffixes.
- **Types:** classic auctions and **BIN** (Buy It Now, since 2020-05-19). New BINs have a 20 second grace period before they can be bought, and stay hidden for that time. Cancel is possible only for auctions with 0 bids.
- **Browser:** categories Weapons, Armor, Accessories, Consumables, Blocks, Tools & Misc; bottom row: Search (Sign), Sort (Hopper: Highest Bid, Lowest Bid, Ending soon, Most Bids), Item Tier (Eye of Ender: No filter, Common through Very Special, Unobtainable), BIN Filter (Powered Rail: Show All / BIN Only / Auctions Only; the only setting that persists), Reset Settings (Anvil), page arrow. Default view: Weapons, all tiers, Highest Bid. Items disappear from the browser at 4 min 45 s remaining. Sorting by Ending soon puts items with under 5 minutes on the last page.
- **Bidding:** minimum is the starting bid or 2.5% above the top bid; coins leave the purse at bid time and are refunded when outbid. A bid in the last 2 minutes resets the timer to 2 minutes. A warning appears when bidding far over item value. Per-player bid limit scales with SkyBlock Level (below 25: 1B, 25: 5B, 50: 10B, 100: 25B, 200: 50B).
- **Listing limits:** max price 50B (25B before 2024-10-21, 10B before). Max duration 336 h (14 days). Minimum start bid 1 coin. **Slots:** 14 auctions alone, 3 more per co-op member, 35 with eight; ended ones count until claimed. Full: `Reached the active auctions limit!` Common items cannot start at more than 5x NPC sell price (the Uncommon limit was removed 2023-06-21).
- **Fees** (worked examples in [trading.md](guides/trading.md#what-you-pay)):
  - Listing a bidding auction: 5% of the starting price.
  - Listing a BIN: 1% below 10M, 2% from 10M to 100M, 2.5% above, on the whole price (since 0.18.5). Exactly 10M already pays 2%: Hypixel gives 1% only below it. Exactly 100M is not written down.
  - Time: 55,200 coins for 14 days. A 2022 menu showed 20 coins for 1 hour, 45 for 6, 100 for 12, 350 for 24 and 1,200 for 2 days. From 84 hours on it is 200 coins per hour minus 12,000 (a player's formula of 2021 that gives the 55,200 exactly).
  - Collecting: 1% above 1M, never pushing the payout below 1M; 4% under Derpy, who changes none of the listing or time fees.
- **Auction Stats menu:** seller stats (created, completed with/without bids, highest auction, gold earned, gold spent on fees, per rarity sold) and buyer stats (won, bids, highest bid, gold spent, per rarity bought).
- Chat: you are told in chat when you are outbid or someone buys your BIN, and the line is clickable to open the auction (`[Auction] ... bought ... for ... coins CLICK`, `[Auction] ... outbid you by ...`; see [game-state.md](../game-state.md#auctions)).
- Mayors: **Derpy** quadruples the collection tax. He no longer closes the Auction House (since 0.20.3). Dante came once and is gone.
- Community concept: **lowest BIN** is the standard price reference; mods compute it from the Auctions API (`/v2/skyblock/auctions`, `/v2/skyblock/auctions_ended`) [unverified: API names not on the wiki].

### Trading and NPC shops

- **Player trade:** `/trade <player>`, sneak + right click, or profile menu emerald "Send Trade Request". Same server, within 9 blocks. No fee and no tax; nicked players cannot trade. Menu holds 16 stacks plus coins; coin icon tiers: iron 1-99,999, gold 100k-9.99M, blue 10M+. Daily coin limit by SkyBlock Level: 50M (below 50), 1B (50+), 10B (100+). Ironman/Stranded can trade only inside their co-op. First trade gives the "Businessman" achievement. Minions and some untradable-at-AH items can be traded; **Sacks and Catalysts can be neither traded nor auctioned**; dropping items to players was removed 2021-08-13.
- **Trades menu** (Recipe Book emerald "Trades"): server-supplied item swaps unlocked by collections; stock as for the merchants above. With an active Booster Cookie you can sell items directly from it.
- **NPC merchants** buy at fixed sell prices; Bazaar items can be worth less than the NPC price (the Bazaar warns). Remote selling from the Booster Cookie menu ("Sell Item" hopper).

### Dark Auction

- Every 3 SkyBlock days, which is every real hour at :55 (midnight SkyBlock time). Sirius' shack in the Hub wilderness, 91 75 176, or `/warp da` with its Travel Scroll. No level needed, but 400,000 coins in the purse. Lobbies hold 5 to 12 players since January 2026 and the richest are taken first. Bazaar, Auction House and Personal Bank are closed inside; Bingo profiles cannot join.
- **Five rounds.** Each item is shown 5 s, then 10 s of bidding, set back to 10 s by every bid; only preset steps; coins leave at the bid and return when outbid. A winner who disconnects finds the item in Jerry's Lost & Found; `/claimdarewards` fetches unclaimed ones.
- Round 2 is always a book, round 5 always a Flower Minion (2.5M). The full item list with lowest bids and chances is in [trading.md](guides/trading.md#what-can-appear). Books since 0.27.2: Prosecute, Giant Killer, Execute, Growth or Power VI, or Vicious V.
- **No more eight-item auctions.** Mayor Scorpius and his Darker Auctions ended on 2026-12-07. Midas Staff and Hegemony Artifact joined the normal auction, the rest moved to other sources ([list](guides/trading.md#where-the-darker-auction-items-went)). Spirit Mask left on 2026-02-24.
- No-bid message: `[NPC] Sirius: No one made any bids! Let's move on to the next item.`; without the second sentence after the last item.
- First visit adds the days to the Calendar and gives 1,000 coins; "Sirius Business" achievement for a full run.

### Booster Cookie

- Item: 4 days duration per cookie (stackable; timer runs offline). Price 325 Gems; 6 for 1,950 and 12 for 3,900, so no discount. Also buyable on the Bazaar (the only item allowed for Ironman/Stranded). Free and untradable: one per account in Elizabeth's menu, one per profile for Brigette's security quest (SkyBlock Level 10, since 0.26); compensation cookies are also untradable.
- Effects (**recorded** lore): ability to gain Bits; +25 on all Wisdom stats; **+10 Magic Find** (15 before 0.27.3); keep coins on death; permafly and AFK immunity on Private Island and Garden; commands `/ah` `/bazaar` (bz) `/bank` `/accessorybag` (ab) `/timepocket` `/anvil` (av) `/hex` `/etable` (et) `/potionbag` (pb) `/quiver` `/compactor` `/deletor`; `/show` items in chat; `/call` Abiphone contacts; sell items from the cookie and trades menu; toggle potion effects (disabled potions keep ticking); insta-sell the Material Stash to the Bazaar; +0.25x Chocolate Factory production; consume Mixins directly from the inventory. The lore still lists `/fishingbag`, which 0.27.2 removed; `/rngmeter` and `/pity` need no cookie since then.
- Chat: `You consumed a Booster Cookie!` followed by one of Sweet!/Delicious!/Savory!/Yummy!/Tasty!/Delectable!/Scrumptious!/Delightful!/Divine!. Cookie expiry warnings exist (added 0.19.2; exact text not on the wiki). Errors: `You may not drop this Booster Cookie!`, `This cookie was given to another player! You may not consume it!`.

### Bits, Fame and the Bits Shop

- **Pool mechanics:** eating a cookie adds 4,800 x Bits Multiplier to the pool "Bits Available". Every 30 minutes online you gain 5.2083% of one cookie's worth (250 x multiplier), so a pool lasts 9.6 hours. After 30 minutes away one tick comes at login, never more. Bits Talisman doubles 10% of the gains. Bosses/events drain the same pool (so they only speed it up).
- **Multiplier** = Fame Rank x (1 + 1% per Museum milestone). **Recorded:** Councilor showed `Bits Multiplier: 2.592x` and `Per Cookie: +12,442 bits available`, which is 2.16 x 1.20 with the 4,800 base. The second number of `Bits Available: 0/995,328` is that figure times all cookies ever eaten, 80 there *(ours)*, so a new Fame Rank also adds Bits for old cookies.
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

The table leaves out the Museum bonus. The game writes `Attaché` with the accent.

- **Bits income per event** (drains the pool, times multiplier): Dungeons floors E 3, F1 5, F2 7, F3 9, F4 12, F5 15, F6 20, F7 25; Master Mode M1 10, M2 14, M3 18, M4 22, M5 26, M6 36, M7 100; Kuudra Basic 20, Hot 40, Burning 60, Fiery 80, Infernal 100; Slayer tiers I-V 2/5/8/12/15; Jacob's contest Bronze 40, Silver 50, Gold 60, Platinum 70, Diamond 80; Spooky Festival 100; Crystal Nucleus 20; Mithril Gourmand 20; Commissions 5; Fetchur 10; Puzzler 10; Griffin burrow chain 4 (Diana); Garden visitors 5; Garden pests 5; Trophy fish gold 15 / diamond 30; Faction quests D 20 up to S 60; Starlyn contests 15 (Common) to 120 (Special); Arachne 5/10; Ender Dragon, End Stone Protector, Magma Cube Boss, Ashfang, Bacte 30 each; Bal, Bladesoul, Mage Outlaw, Barbarian Duke X, Leech Supreme 10; Headless Horseman 5; Goblin Raid 10/25; Raffle 10/30; Jerry gift attacks 10.
- **Spending Bits:** Elizabeth's Bits Shop (menu Community Shop); three extra Experimentation Table charges a day for 150, 300 and 500; Wizard Dimensional Infusion 200; Maxwell tuning templates (first free, later ones 10,000 each, up to 8); Fann Turbo training 500; applying a Dye 100; two Pet Menu upgrades 5,000 each; City Projects at higher tiers.
- **Bits Shop prices** (MCW Elizabeth, 2026-12-12; what they sell for is in [cookies-bits-potions.md](guides/cookies-bits-potions.md#what-to-spend-them-on)): God Potion 1,500; Kismet Feather 1,350; Matriarch's Perfume 1,200; Hologram 2,000; Ditto Blob 600; Builder's Wand 12,000; Block Zapper 5,000; Bits Talisman 15,000; Portalizer 4,800; Autopet Rules 2-Pack 21,000; Inferno Fuel Block 75, or 64 for 3,600 (65 and 3,120 with Blaze Slayer IX); Bitbug Shard 5,000; Kat Flower 500; Kat Bouquet 2,500; Heat Core 3,000; Hyper Catalyst Upgrade 300; Ultimate Carrot Candy Upgrade 8,000; Colossal Experience Bottle Upgrade 1,200; Jumbo Backpack Upgrade 4,000; Minion Storage X-pender 1,500; Pocket Sack-in-a-Sack 8,000; Dungeon/Rune/Flower/Dwarven/Crystal Hollows Sack 14,000 (untradable); Abiphone Contacts Trio 6,450 and Abicases (Sumsung G3 5,000, its GG upgrade 25,000, the five Blue ones 17,000, Rezar 26,000); Pure White/Black Dye 250,000; stacking enchants Expertise/Compact/Cultivating/Absorb/Champion/Toxophilite 4,000, Hecatomb 6,000; one Accessory Enrichment 5,000 (+1 Tuning Point since 0.27.3; the ten separate stat Enrichments and their swapper are gone from the shop).
- Mods can compute "coins per Bit" per item from live prices minus fees. Use the best item you can really sell, not one fixed reference.

### Community Shop (Elizabeth, Community Center)

Requires SkyBlock Level 3 (Elizabeth moved on 2026-01-30 to -6.25, 79, 19.25 after the Hub redesign). Menu "Community Shop" entries: City Projects, Account & Profile Upgrades, Booster Cookie, Bits Shop, FIRE Sales, Hypixel Ranks; the Bits Shop sub-menu lists Kat Items and Upgrade Components. Since 2026-03-23 Elizabeth is an Abiphone contact by default and calls you when an upgrade finishes or a Fire Sale starts. A Gems purchase on a profile with under 2.5 hours of playtime is refused.

**Gem packs (Hypixel Store):** 700, 1,800, 3,750, 7,600 and 17,000. Prices went up about 15% on 2026-04-08; the two wiki pages disagree on the new ones, so read them in the store.

**Fire Sales:** limited-stock cosmetics for Gems (pet skins, helmet skins, runes, dyes, barn skins). The tab list shows them: `Fire Sales: (2)`, then `Sled Penguin: 1256/3k` (**recorded**). Chat on start: `FIRE SALE STARTED  Selling [item] in limited quantity (#x)!` then `Visit the Community Shop to grab yours!`. Taylor's seasonal bundles (Lunar New Year, Valentine, Spring, Summer, Fall, Winter) sell skins/runes/dyes for Gems.

**Account & Profile Upgrades** (permanent; skipping time costs 144 Gems per real day, i.e. 6 per hour; some skip costs are cheaper):

| Scope | Upgrade | Levels | Free part | Paid part |
| --- | --- | --- | --- | --- |
| Profile (shared with co-op) | Island Size | 161 to 241 | I free (169) | II-VI 175 Gems, VII-X 200 Gems |
| | Minion Slots | +1 per level, +5 in all | all free (1, 4, 8, 16, 24 days) | none |
| | Guests Limit | +1 to +5 | I free | II-V 50 Gems each |
| | Co-op Slots | +3 | none | 600 Gems each (instant) |
| | Coins Allowance | 10k to 50k per login | all free (5, 10, 15, 20, 25 days) | none |
| Account | Armor Wardrobe Slots | up to +9 | I free | II 250, III-IX 500 each |
| | Equipment Wardrobe Slots (0.26) | up to +9 | none | 250 each |
| | Loadout Slots (0.26) | up to +9 | none | 500 each |
| | HotM and HotF tree slots (0.26) | +3 each | none | 150 each |
| | Ender Chest Pages | +8, 9 pages in all | I free | II 75, III-VIII 150 each |
| | Accessory Bag | up to +12 slots | all free | none |
| | Sack of Sacks | up to +16 slots | I-II free | III-IV 100, V-VI 200, VII-VIII 300 |
| | Magic Find | +1 to +5 | all free | none |
| | Bazaar Flipper | +7 orders / -0.125% tax per level | I free | II 100 Gems |
| | Garden Farming Fortune | +4 to +40 on the Garden | all free (146 days) | none |

Everything paid together costs 17,350 Gems. A running upgrade shows in the tab list footer under `Upgrades`: `Ender Chest Pages IV 5 Days` (**recorded**).

### Sacks

Sacks add storage space for specific item sets while in your inventory or the **Sack of Sacks** (account upgrades add its slots). Tiers: Beginner 640 per item (vanilla items only), Small 2,240 (35 stacks), Medium 6,720, Large 20,160. A sack with one size mostly holds the Large amount. Exceptions: Gemstone Sack 128,000 / 512,000 / 2,560,000 per gemstone type, Mutations Sack 64 / 256 / 1,024, Rune Sack 64, Trophy Fishing and Trophy Frog Sacks 512. The **Sack Size attribute** adds up to 10%, so the game shows `Capacity: 22,176 of each item` for a Large sack (**recorded**): read the lore, do not assume the table. Same-type sacks add up; two different sacks holding the same item do not. Pocket Sack-in-a-Sack (up to 3 times) raises capacity. Types: Agronomy, Husbandry, Mining, Combat, Foraging, Fishing, Lava Fishing, Gemstone, Nether, Dragon, Slayer, Garden, Mutations, Winter, Spooky, Witch's, Trophy Fishing, Trophy Frog, and more; Large Enchanted sacks (work with Personal Compactor 4000 and up); Bits Shop sacks (Dungeon, Rune, Flower, Dwarven, Crystal Hollows, 14,000 each). Since 0.28 the Mining Sacks come at Coal IV, VI, VIII and IX (enchanted). Take items with a click or `/gfs`. Sack contents can be instantly sold to the Bazaar ("Sell Sacks Now"). Sacks cannot be traded or auctioned. The items belong to the player, not to the sack item: with the sack in a chest they stay, but no more go in above the capacity you carry.

### Mayors that affect the economy

- **Diaz** (revamped 2024-06/07): Volume Trading (double item quantity in Shen's Auctions, the Rift one too, extra Shen's Special auctions), Stock Exchange (Stock of Stonks, Trade Center behind the Bazaar, `/warp stonks`), Long Term Investment (the elected Minister reappears next election with all perks; void when there is no real Minister), Shopping Spree (NPC daily stock x10, 640 to 6,400; not at Kiara). None of his perks touches bank interest.
- **Derpy** (special mayor, 4 perks): TURBO MINIONS (double output; early in the term offline time is halved first, see [minions.md](guides/minions.md#derpy)), QUAD TAXES (Bazaar tax and Auction House collection tax x4), DOUBLE MOBS HP and MOAR SKILLZ (skill XP). His next chance is the ballot of Year 536, January 2027.
- **Cole:** Prospection makes mining minions 25% faster. **Scorpius** (Darker Auctions, Bribe) is gone for good since 2026-12-07. All perks: [mayors.md](guides/mayors.md).

### Minions

- **Basics:** a minion works a 5x5 area on your Private Island (7x7 / 9x9 with 1 or 2 Minion Expanders). You start with a Cobblestone Minion I. Tiers I-XI are craftable; 50 of the 68 minions also have **Tier XII**, which is bought, dropped or made with an Upgrade Stone but still counts as a unique craft. Sellers, prices and the seasonal ones: [minions.md](guides/minions.md#tier-xii). Head patch colours: none at I, light green II-IV, purple V-VII, red and gold VIII-X, diamond and gold XI, diamond and obsidian XII. Minions cannot be sold to NPCs or the Auction House but can be traded player to player; a bought one is not a unique craft. Co-op members share minions and slots. Crafting a new unique tier gives SkyBlock XP: 1 each for I to VI, then 2, 3, 4, 6, 12 and 24, **3,443** in all (**recorded**).
- **Action cycle:** minions alternate "action" and "wait", so a minion described as "Time Between Actions: Xs" produces one item set every 2X seconds (Tier I Cobblestone: action every 14 s, 1 cobblestone per 28 s). Speed bonuses are **additive**: `time = base / (1 + sum of bonuses)`. Example: Tier XI Clay base 16 s with +10% fuel is 14.55 s. Mob minions spawn mobs in a 5x5 area (vertical 6 blocks: 3 below, 2 above, 1 at eye level), kill them and collect loot; mobs outside the range are not collected. All six log minions collect 3 logs instead of 4, and Melon works at half speed, while nobody is home.
- **Slots to place:** start with 5, more from unique crafts (new type or new tier), plus 5 from the free profile upgrade. **The maximum is 33:** a player with 668 of 798 crafts and all 5 upgrades saw `Minion limit: 31/33` and `Craft 32 more unique minions to unlock your 32nd slot.` (**recorded** 2026-12-14). So 700 crafts give slot 32, and one more step above 700 gives slot 33. It is probably at 750, but nobody has shown that yet:

| Unique crafts | 0 | 5 | 15 | 30 | 50 | 75 | 100 | 125 | 150 | 175 | 200 | 225 | 250 | 275 | 300 | 350 | 400 | 450 | 500 | 550 | 600 | 650 | 700 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Placeable (crafts only) | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12 | 13 | 14 | 15 | 16 | 17 | 18 | 19 | 20 | 21 | 22 | 23 | 24 | 25 | 26 | 27 |

The crafted-minion list is the "Crafted Minions" menu, three pages titled `(1/3) Crafted Minions` (Collections menu, `/craftedminions` or `/craftedgenerators`). Its head item shows `Crafted minions: 668/798`, the limit line and the next slot. Each entry lists `✔ Tier I` or `✖ Tier XII`, and ends at XI when the minion has no Tier XII; an unknown minion says `You haven't crafted this minion.` (**recorded**).

- **Minion list (current):** Combat: Blaze, Cave Spider, Creeper, Enderman, Ghast, Magma Cube, Skeleton, Slime, Spider, Vampire, Zombie. Farming: Cactus, Carrot, Chicken, Cocoa Beans, Cow, Melon, Mushroom, Nether Wart, Pig, Potato, Pumpkin, Rabbit, Sheep, Sugar Cane, Wheat. Fishing: Clay, Cod (the Fishing Minion before 0.28), Salmon, Tropical Fish, Pufferfish, Squid, Sponge, Lily Pad (0.25). Mining: Coal, Cobblestone, Copper (0.28), Diamond, Emerald, End Stone, Glowstone, Gold, Gravel, Hard Stone, Ice, Iron, Lapis, Mithril, Mycelium, Obsidian, Quartz, Red Sand, Redstone, Sand, Snow. Slayer: Inferno, Revenant, Sven (0.28), Tarantula, Voidling. Farming also has Sunflower. Foraging: Acacia, Birch, Dark Oak, Flower, Jungle, Oak, Spruce. Voidling needs Enderman Slayer 4 and produces about 0.4 quartz + 2.42 obsidian per cycle; Flower Minion comes from the Dark Auction (2.5M).
- **No Tier XII** (18): Cave Spider, Creeper, Enderman, End Stone, Gravel, Inferno, Pufferfish, Salmon, Sand, Skeleton, Slime, Spider, Sponge, Squid, Tropical Fish, Vampire, Voidling, Zombie. The recorded menu agrees for every one of them that the player had crafted. A mod can read the cap from the last `Tier` line.
- **Seconds between actions, lowest to highest tier** (MCW Minions): Cobblestone, Ice, Hard Stone 14 to 6; Coal 15 to 6; Iron, Copper 17 to 7; Gold 22 to 9; Emerald 28 to 12; Diamond 29 to 12; Lapis 29 to 16; Clay 32 to 14; Slime 26 to 12; Blaze 33 to 15; Ghast 50 to 30; Cod 38 to 15; the other fish and Squid 38 to 18; logs 48 to 23; Sponge 75 to 35; Vampire 190 to 95. Storage grows from 64 (some 128 or 192) to 960 items. The whole table per tier is in our `minions.tsv`. The "Time Between Actions" line in the minion's menu already contains every bonus, so prefer it when the menu is open.
- **Minion menu:** Skin (cosmetic, 1), Fuel (1, orange pane), Automated Shipping (1, blue pane), Upgrades (2, yellow panes), up to 15 storage slots. Redstone Torch: best layout. Minion head: speed and storage. Gold Ingot: next tier. Chest: Collect All. Diamond: quick upgrade. Bedrock: pick up. The storage chest stands next to the minion, not above it.
- **Fuel** (table from the wiki; multiplier is a speed bonus except catalysts):

| Fuel | Duration | Effect | Source |
| --- | --- | --- | --- |
| Coal | 30 min | +5% | mine coal |
| Block of Coal | 5 h | +5% | craft (9 coal) |
| Enchanted Bread | 12 h | +5% | craft (Wheat V) |
| Enchanted Coal | 1 day | +10% | craft (Coal III) |
| Enchanted Charcoal | 1.5 days | +20% | craft (160 Charcoal, no collection) |
| Solar Panel | infinite (by day, only while the island is loaded) | +25% | craft (Quartz IX) |
| Enchanted Lava Bucket | infinite | +25% | craft (Coal VII since 0.28) |
| Magma Bucket | infinite | +30% | Lava Bucket + Heat Core |
| Plasma Bucket | infinite | +35% | Magma Bucket + Heat Core |
| Everburning Flame | infinite | +35%, +40% on combat minions except Spider | Red Sand VIII; Plasma Bucket and Crimson Isle materials |
| Hamster Wheel | 1 day | +50% | Sven Packmaster drop |
| Foul Flesh | 5 h | +90% | Revenant Horror tier II+ drop |
| Tasty Cheese | 1 h | x2 output | Rat drop / Rat pet |
| Catalyst | 3 h | x3 output | craft (End Stone IX) |
| Hyper Catalyst | 6 h | x4 output | End Stone IX plus a Hyper Catalyst Upgrade (300 Bits) |
| Inferno Minion Fuel Rare/Epic/Legendary | 1 day | x10 / x15 / x20, replaces 4/5 of the output with specialty items | craft from Gabagool + Inferno Fuel Blocks + distillates |

- **Automated shipping** (1 slot, sells once inventory and chests are full; collect coins by clicking the hopper, a second click takes it out): Golden Hopper (Gold Ingot IV; the Budget Hopper at Iron V before 0.28) sells at **50%** of the NPC price; Enchanted Golden Hopper (Gold Ingot VIII; the Enchanted Hopper at Iron IX before 0.28) at **70%** (90% until 2025-10-15). NPC price, not Bazaar. Sold items give no Skill XP and no collection.
- **Upgrades (2 slots):** Minion Expander (Quartz V, +5% speed, +1 range; two give +10% and 9x9), Flycatcher (+20%, Spider Slayer 6), Diamond Spreading (Diamond III since 0.28; 10% chance of a diamond per drop), Potato Spreading (5% potato), Sleepy Hollow (Purple Candy) and Krampus Helmet (Red Gift), one minion each, Berberis Fuel Injector (farming minions, +15%, Lush Berberis every 5 minutes), Super Jacob Entertainment System (one farming minion, a Jacob's Ticket every 3 hours), Hunter Knife (Potato to French Fries), Enchanted Egg (Chicken), Flint Shovel (Gravel), Lesser Soulflow Engine / Soulflow Engine (halve output, generate Soulflow; Voidling +3% per tier), Corrupt Soil (mob minions spawn corrupted mobs, producing Sulphur and Corrupted Fragments), Auto Smelter (Cobblestone II), Compactor (Cobblestone V, to blocks), **Super Compactor 3000** (Cobblestone IX since 0.28, to enchanted forms), Dwarven Super Compactor (Mithril VI, smelts and compacts), Enchanted Shears (Sheep). New in 0.28: **Lazulian Brain** (Lapis VI; half the drops become twice their Skill XP, two Brains take all drops for triple XP) and **Slayer Promotion** (Wolf Slayer VI; 1% slayer token per harvest, 2% on Voidling). Dayswitch, Nightswitch and Thorny Vines go in the **fuel** slot: one flower only, +20% speed, forever. For Lapis and Glowstone, check that the enchanted form is worth 160 of the plain one first.
- **Other speed sources:** Mithril Infusion (+10%, once per minion, Mithril VIII; free in the minion's menu, 20 levels in an anvil), Free Will (+10%, can lose the minion), Postcard (+5% for the whole island), Beacon I-V (+2% to +10%, Scorched Power Crystal gives +1% for 48 h), Minion Crystals (Farm, Woodcutting and Mithril Crystal +10%, Winter Crystal +5% for Snow and Ice; Cornucopia Crystal +10% and 1% more per different farming minion; whole island since 2026-04-28), level-100 pets (+30%, not Chicken or Mooshroom Cow any more: Rabbit for farming, Ocelot for foraging and Flower, Magma Cube for Slime/Magma Cube, Snail for Red Sand, Pigman for Pig, Spider for Spider/Cave Spider/Tarantula), all only while you are home. Mayor Cole gives mining minions +25%, Derpy doubles the output.
- **Storage chests (next to the minion):** Small +3 slots (Oak Log IV), Medium +9 (Oak Log VI), Large +15 (Oak Log IX), X-Large +21 and XX-Large +27 (crafted with Minion Storage X-pender, 1,500 Bits each). Chests are used before the shipping item.
- **Dialogue (nametag text above the minion):** examples `Break's over, back to work!` (inventory freed after being full), `Long time no see` (player away over a day), `Hi <name>!`, `Sleep well!` at night, `I am Ironman!` (Iron), `This is fine` (on fire), `EEEEEEK! NOT A SPIDER!` (a spider is near).
- **Profit notes:** Tier V is the first sensible stop, crops earlier; an empty slot beats any upgrade. Payback days, the cheapest path to every slot and the best sellers are in [minions.md](guides/minions.md#how-far-to-upgrade).

### Money-making by stage (summary)

Full order, rates and warnings: [making-money.md](guides/making-money.md). In one line each:

- **Early:** one Tier I minion in every slot, free upgrades (Coins Allowance), The Park's log quests to Foraging XII, then Agatha's contests on Galatea. Bazaar from SkyBlock Level 7. NPC-buy to Bazaar-sell flips.
- **Mid:** Critter Safari, Fig foraging, Tarantula Slayer, Garden pests (the crops themselves pay little since 0.27.3), Glacite Mineshafts, Bazaar order flips, Forge, Greenhouse, minions at Tier V and up.
- **Late:** Kuudra Fiery and Infernal, Master Mode 5 and M7, finished mining or foraging setups. Bank upgrades are for space, not for profit.

## What the game shows

- **Scoreboard:** `Purse: <n>` or `Piggy: <n>`, and `Bits: 16,278` (**recorded**). In the Dark Auction `Current Item:` with the item on the next line. SkyBlock time appears in the sidebar.
- **Bank chat:** `You have just received [#] coins as interest in your personal bank account!` (green text, gold amount). Withdraw: `You have withdrawn [#] coins! You now have [#] coins in your account!` Deposit: `You have deposited [#] coins! You now have [#] coins in your account!` Co-op: `Withdrew [#] coins! There's now [#] coins left in the account!` and `Deposited [#] coins! There's now [#] coins in the account!`
- **Bank menus** (**recorded** in a co-op, slot numbers from 0): `Bank` opens first with 11 `Co-op Bank Account`, 15 `Personal Bank Account` (lore `Stores up to 20% of your co-op account.`), 32 `Personal Vault`, 35 `Bank Upgrades` (`Current account: Luxurious`, `Co-op bank limit: 6,000,000,000`). Then `Co-op Bank Account` or `Personal Bank Account`: 11 "Deposit Coins" (`Current balance: <n>`, `You will earn 2% interest every season for your first 10 million banked coins.`, `Until interest: 14 Hours`), 13 "Withdraw Coins", 15 "Recent transactions" (`+ 500,000, 15 hours ago by Bank Interest`), 32 "Information" (`Balance limit: 6 Billion`, `Interest in: 14h`, `Last interest: 500,000.4 coins`, `Projected: 500,100.9 coins (0.05%)`, the bracket lines, `Max interest: 1,400,000`), 33 "Personal Vault". `Bank Deposit`: 11 "Your whole purse", 13 "Half your purse", 15 "Specific amount" (`Amount to deposit: <n>`). `Bank Withdrawal`: 10 "Everything in the account", 12 "Half the account", 14 "Withdraw 20%", 16 "Specific amount". `Bank Account Upgrades`: 10 to 16, Starter to Palatial (`Max balance:`, `Cost`, `You have a better account!`, `Not enough coins!`). A solo profile was not recorded; the wiki shows it opening `Personal Bank Account` directly, with Bank Upgrades in the last row.
- **Personal Bank entry in the SkyBlock Menu** (**recorded**): `No cooldown!`, `Interest in: 15 Hours`, `Co-op Projection:`, `Last Co-op Interest:`, `Solo Projection:`, `Last Solo Interest:`, `Also accessible via /bank`. While locked: `You haven't unlocked the Personal Bank!`; on cooldown `Remaining cooldown: ...` (wiki).
- **Bank in the tab list** (**recorded**): `Bank: 100.5M / 20.3M` (co-op / personal, `...` while loading) and `Interest: 15 Hours (600.1k)`, both accounts together.
- **Bazaar menus** (from Bazaar/UI/General; row, column): item view title `<Category> ➜ <Item>`: (2,2) Gold Horse Armor "Buy Instantly" (`Price per unit`, `Stack price`); (2,3) Hopper "Sell Instantly" (`Inventory:`, `Amount:`, `Total:`, `Current tax: 1.1%`); (2,7) Map "Create Buy Order" (`Top Orders:` lines `- <n> coins each | <n>x from <n> offer`); (2,8) Empty Map "Create Sell Offer" (`Top Offers:`); (4,5) Bazaar Head "Go Back"; (4,6) Book "Manage Orders"; (4,7) Paper "View Graphs"; (4,8) Dropper "Instasell Ignore". Sold state: Green Stained Clay "Inventory sold!" `You sold #x of this item for # coins!`. Other titles: `<Item> ➜ Instant Buy` (Buy only one!, Buy a stack!, Fill my inventory!, Custom Amount), `How many do you want?` (Get me a stack! 64, A big stack! 160, One thousand! 1,024, Custom Amount up to 71,680), `How much do you want to pay?` (Same as Top Order, Top Order +0.1, 5% of Spread, Custom Price), `Confirm Buy Order`, `At what price are you selling?` (Same as Best Offer, Best Offer -0.1, 10% of Spread, Custom Price), `Confirm Sell Offer` (`You earn: # coins`, `Current tax: 1.1%`, `Orders are shared by co-op!`), `Co-op Bazaar Orders` (**recorded**, with `Claim All Coins`; alone `Your Bazaar Orders`), `Are you sure?` (Selling whole inventory, Items sold!), `Bazaar ➜ Settings` (Instasell Ignore List, Direct Mode / Advanced Mode toggle).
- **Bazaar pages, recorded 2026-12-14** (slots from 0): `Bazaar ➜ <Category>` with 45 "Search", 47 "Sell Inventory Now", 48 "Sell Sacks Now", 50 "Manage Orders", 51 "Bazaar History" (`14h ago Created Buy Order for 20,000x Enchanted String at 757.2 coins each (total 15.1M) by ...`), 52 "Bazaar Settings". Single products in Advanced Mode: `Buy price: 3.0 coins`, `6M in 106 offers`, `3.4M insta-buys in 7d`, `Sell price:`, `6.8M in 100 orders`, `83.7M insta-sells in 7d`, `7d Avg. price: 3.2 coins`. Groups: `5 products` and lines like `▶ Hamster Wheel 19.1k | 20.1k` (sell and buy price). Text reads `Loading...` or `Data is loading...` first, so wait for the refill. Product page: 10 "Buy Instantly", 11 "Sell Instantly", 15 "Create Buy Order", 16 "Create Sell Offer" (`- 13,535,048.2 coins each | 3x from 1 offer`, orders say `in 1 order`), 32 "Manage Orders", 33 "View Graphs", 34 "Instasell Ignore" (`Bulk Instasell: Allowed!`).
- **Bazaar chat** (from reference mods, see [game-state.md](../game-state.md)): `[Bazaar] Buy Order Setup! 64x Wheat for 320 coins!`, `[Bazaar] Bought 1x Small Storage for 3,999.5 coins!`, `[Bazaar] Sold 1x Coal for 4.2 coins!`, `[Bazaar] Your Buy Order for 64x Wheat was filled!`, `[Bazaar] Claimed 64x Wheat worth 320 coins bought at 5 coins each!`, `[Bazaar] Claimed 150 coins from selling 5x Clay at 30 each!`, `[Bazaar] Buy Order Cancelled! Refunded 320 coins!`, `[Bazaar] Flipped 64x Wheat for an expected profit of 12.8 coins!`
- **Auction House menus** (2022 UI page, may differ now): `Co-op Auction House` (**recorded**; `Auction House` alone) (Auctions Browser Block of Gold, View Bids Golden Carrot, Create Auction Gold Horse Armor, Auction Stats Empty Map), `Auctions Browser` (category icons in column 1, `Search`, `Sort`, `Item Tier`, `BIN Filter`, `Reset Settings`, `Next Page (1/#)`), listing lore `Seller: #`, `Starting bid:`/`Buy it now:`, `Bids: # Bids`, `Top bid:`, `Bidder:`, `Ends in: ##h ##m ##s`, `Click to inspect!`; `Create Auction` / `Create BIN Auction` (`Extra fee:` shown on starting bid/price and duration), `Auction Duration` (1 Hour, 6 Hours, 12 Hours, 24 Hours, 2 Days, Custom Duration with right-click for minutes), `Auction View` (Submit Bid, Bid Amount, Bid History), `BIN Auction View` (Buy Item Right Now), `Confirm Purchase`, `Confirm Auction`, `Auction Stats`, `Your Bids`. Claim All hover text: "Wow that's a lot of coins!" (100k+) and "Wow that's TONS of coins!".
- **Booster Cookie menu** (`Booster Cookie`): (2,3) Diamond "Bits" (`Bits Purse:`, `Bits Available: 0/995,328`, `Bits Multiplier: 2.592x`, `Per Cookie: +12,442 bits available`); (2,5) Cookie "Booster Cookie" with `Cookie Buff:` list and `Duration: 12d 9h 5m ...`; (2,7) Golden Helmet "Fame Rank" (`Your rank:`, `Bits Multiplier`, `Election Votes`, `Your total: 86,820,000 Fame`, `Next rank:`); row 4 shortcuts The Hex, Enchantment Table, Anvil, Potion toggles, Auction House, Bazaar; (6,5) Hopper "Sell Item"; (6,6) Emerald "SkyBlock Gems" (`You have: # Gems`).
- **Community Shop menu** (`Community Shop`): row 1 City Projects, Account & Profile Upgrades, Booster Cookie, Bits Shop (Enchanted Diamond), FIRE Sales, Hypixel Ranks (Enchanted Emerald); Bits Shop items show `Cost` / `<n> Bits` and `Click to trade!`; Kat Items and Upgrade Components open sub-menus.
- **Elizabeth chat** (below level 3): `[NPC] Elizabeth: Hello! Welcome to SkyBlock!` ... `Until then, I suggest leveling up!`; new-profile Gems refusal: `Your profile is too new to make a gems purchase! Looking for something to do? Find and visit the Deep Caverns!`
- **Fire Sale chat:** `FIRE SALE STARTED` banner, `Selling [item] in limited quantity (#x)!`, `Visit the Community Shop to grab yours!`
- **Dark Auction chat:** Sirius lines with the `[NPC] Sirius:` prefix (no-bid line above); the event appears in the Calendar. Sirius also announces each item with its starting bid and the winning bid.
- **Minion UI:** titles read like `Cobblestone Minion I` (`Revenant Minion XII` recorded; opens by right-clicking the minion); contains skin/fuel/shipping/upgrade slots, storage slots, "Collect All", pickup and the "quick craft diamond" for the next tier. Floating dialogue and nametags appear above the minion head; mob minions spawn mobs in the 5x5 area. Over the limit: `You can only place a maximum of # minions!` with a clickable second line `Click here to view your Minion progress...`.
- **Crafted Minions menu:** see [Minions](#minions) above; entries end with `Click to view recipes!`.
- **Tab list** (**recorded**): `Gems: 298`, the bank lines above, `Fire Sales: (2)`, `Minions: 31/31` (placed / your limit) followed by `14x Gold XI [ACTIVE]`, `5x Slime XI [FULL]`, `1x Lily Pad XI [SLOW]`; `[BLOCKED]` is known from a reference mod. The footer holds `Cookie Buff` with `12 days, 10 hours` on the next line, and `Upgrades`.

## Where a mod can help

All items below are information-only unless marked rules risk.

1. **Bazaar tooltip and flip overlay**: show instant-buy/sell, buy-order/sell-offer prices, margin after the user's actual tax (1.25 / 1.125 / 1%), 7-day average and over/under-priced warnings. Data: Bazaar API; tax level read from the account upgrade or the `Current tax:` line in sell menus.
2. **Order tracker HUD**: parse `Co-op Bazaar Orders` menu (items/coins to claim, % filled), 7-day expiry, filled-order chat; alert when an order is outbid vs `Top Orders:` lore; slot limit counter (14/21/28).
3. **Auction House helpers** (no risk): lowest-BIN tooltips from the Auctions API, auction expiry/sold reminders, fee calculator on `Create Auction` screens using the fee rules above, claim-tax preview, bid-limit display. A BIN-sniper that only highlights is information; an auto-buying macro is **rules risk**.
4. **Bank/purse HUD**: interest countdown (31 h, tab `Interest:` or `Until interest:` lore), projected interest by bracket and tier, "idle coins" nudge, upgrade-cost helper (Gold collection, Enchanted Gold Blocks, milestone), death-loss warning (purse value x 10% vs protection), co-op vs personal balance.
5. **Booster Cookie and Bits HUD**: cookie time left (tab footer or menu lore `Duration:`), warning before expiry, Bits Available (`0/995,328` lore) and 30-minute tick timer, Fame progress, "coins per Bit" ranking of Bits Shop items against Bazaar/AH prices (prices above).
6. **Minion manager**: per-minion overlay on the armor stands (tier, fuel time left, storage fill, last collected), "storage full" (tab `[FULL]`) and "fuel expired" HUD alert, minion slot count vs placeable limit, crafted-minions completion tracker toward the next slot threshold; profit per hour from fuel, compactor, Minion Expander, crystals, beacons, pets, hopper percentage (50/70%) and Bazaar vs NPC price. Data: the minion menu (read "Time Between Actions" instead of a hard-coded table), armor stand nametags, Bazaar API. Pickup/collect automation is **rules risk**.
7. **Dark Auction timer**: countdown to the next :55 mark, 400k purse check, item min-bid reminders.
8. **Coin session tracker**: profit per hour from purse delta, bank interest, minion collection and Bazaar claims; include fuel and fee costs.
9. **Account upgrade tracker**: Community Shop upgrade timers and gem costs (menu lore), Fire Sale alerts via the start message.
10. **Rules-risk list** (avoid): auto flipping/macro buy and sell, bulk auction sniping that clicks for you, AFK minion collection macros, auto-claim.

## Open questions

- Minion slot 33: which craft count above 700 gives it (750 is likely)?
- Exact chat text for cookie expiry warnings, minion fuel running out and a bid placed; the Bank menus of a solo profile.
- Create Auction menus today: the time fees under 14 days and the fee at exactly 100M (the known numbers are from 2022).
- The 15B daily Bazaar limit is marked for confirmation on the wiki.
- How early Fire Sales and their stock show in the tab list; the gem pack prices since 2026-04-08.
