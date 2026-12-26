# Trading: Bazaar, Auction House, player trades and the Dark Auction

> **Topic:** where to sell what, every fee and limit, how to price an item, which flips are worth trying, how scams work, and the Dark Auction · **Area file:** [economy-minions.md](../economy-minions.md) · Related guides: [making-money.md](making-money.md) (income by stage, NPC prices), [minions.md](minions.md), [pets.md](pets.md) (Kat), [events-calendar.md](events-calendar.md), [accessories.md](accessories.md)
> **Checked:** 2026-12-26 (open questions; the rest 2026-12-25) · **Current as of:** patch 0.28 (2026-12-08; the fixes of 2026-12-15 do not mention trading). The last big changes: **2026-12-07** (Darker Auctions gone, their items spread out), **0.27.2** (2026-10-06: Dark Auction books, cheaper Seal of the Family).
> **Fact-checked:** 2026-12-24, second reader
> **Sources:**
> - Patch notes on the Minecraft Wiki: [0.28](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/December_8) (rev 902630), [2026-12-07](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/December_7/0) (rev 895231), [2026-12-15](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/December_15) (rev 900593), [0.27.3](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/November_17) (rev 878636), [0.27.2](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/October_6) (rev 864524), [2024-10-21](https://hypixelskyblock.minecraft.wiki/w/Changelog/2024/October_21) (rev 803239), [0.23.5](https://hypixelskyblock.minecraft.wiki/w/Changelog/2025/October_15) (rev 844907), [0.19.1](https://hypixelskyblock.minecraft.wiki/w/Changelog/2023/July_12) (rev 836715). The long ones were searched for trading words, not read whole.
> - [Minecraft Wiki](https://hypixelskyblock.minecraft.wiki/), page (revision): Bazaar (871925), Auction House (854639), Trading (831514), Dark Auction (904657), Scams (877830), Derpy (895735), Diaz (884865), Coins (904285), Account & Profile Upgrades (896810), Kat (901455), Attribute Fusion (864825), Anvil (902030), Lucius (896917), Seal of the Family (902818), Midas' Sword (882480), Midas Staff (903335), Hegemony Artifact (899797), Zarina (899988), Stonks Auction (889016), Shen's Auction (869571), Stock of Stonks (898457), Mayor Election (894531).
> - Fandom: [Bazaar](https://hypixel-skyblock.fandom.com/wiki/Bazaar) (rev 625233, 2026-09-17), [Auction House](https://hypixel-skyblock.fandom.com/wiki/Auction_House) (561918, 2025-01), its [menu page](https://hypixel-skyblock.fandom.com/wiki/Auction_House/UI) (391491, 2022-12), [Dark Auction](https://hypixel-skyblock.fandom.com/wiki/Dark_Auction) (624138, 2026-04), [Trading](https://hypixel-skyblock.fandom.com/wiki/Trading) (437507, 2023) and [AH flipping](https://hypixel-skyblock.fandom.com/wiki/Tutorial:AH_Flipping) (448508, 2023).
> - Advice and prices: SkyCofl [fees and losses](https://sky.coflnet.com/guides/avoid-taxes-and-losses), [how to flip](https://sky.coflnet.com/guides/how-to-flip) and [NPC flips](https://sky.coflnet.com/guides/npc-flipping-guide) (all updated 2026-12-20), its [Kat](https://sky.coflnet.com/kat) and [fusion](https://sky.coflnet.com/fusion) lists and Bazaar snapshots (dated below); NotEnoughCoins on [AH](https://notenoughcoins.pages.dev/guides/ah-flipping-guide-2026), [craft](https://notenoughcoins.pages.dev/guides/craft-flipping-guide-2026) and [BIN](https://notenoughcoins.pages.dev/guides/bin-sniping-guide-2026) flips (2026-10-29).
> - Players on hypixel.net, read 2026-12-26: [auction fee maths](https://hypixel.net/threads/maths-auction-fee-optimization.4622542/) (2021-10-24), the Bazaar limit in [2023](https://hypixel.net/threads/bazaar-you-reached-the-daily-limit-of-coins-you-may-create-orders-for-on-the-bazaar.5323049/) and [2024](https://hypixel.net/threads/question-about-bazaar-daily-coin-limit.5670864/), Dark Auction [prices](https://hypixel.net/threads/dark-auction-prices.5742728/) and [overpaying](https://hypixel.net/threads/why-do-people-overpay-at-the-dark-auction.5738065/) (both 2024-08), its [main problem](https://hypixel.net/threads/the-fundamental-problem-with-the-dark-auction.5927484/) (2025-06-10) and [Ironman players there](https://hypixel.net/threads/please-make-separate-dark-auctions-for-ironman-players.5870537/) (2025-03). Hypixel's own posts: [0.18.5](https://hypixel.net/threads/5380870) (BIN fees) and the [smaller lobbies](https://hypixel.net/threads/dark-auction-server-patch.6049389/) (2026-01-19).
> - Limit rules in mod data: [SkyHanni-REPO](https://github.com/hannibal002/SkyHanni-REPO) `constants/Bazaar.json` (MIT, since 2025-07-20).
> - Video `[v]`: ["The Lazy Way to Bazaar Flip"](https://www.youtube.com/watch?v=SyJvIZL5lLM) (2026-10-31). It advertises its maker's own mod, so its profit claims are not used here.
>
> This is about coins in a game. Lines marked *(ours)* are our own sums or advice. Prices move every hour: use them as examples of the method, not as a shopping list.

## The short version

1. **Know which market an item belongs to.** Stackable goods, books, shards, Essence and reforge stones go to the **Bazaar**. Gear, pets and most accessories go to the **Auction House**. No item is in both.
2. **Reach SkyBlock Level 7** for the Bazaar. The Auction House needs no level.
3. **Start the free Bazaar Flipper upgrade today** (Elizabeth, Community Center). It takes 5 days and gives 21 orders instead of 14 and a lower tax.
4. **Use orders, not the instant buttons,** when you can wait. Always look at the NPC price too before you sell.
5. **Search the Auction House before you list.** Compare with the same rarity, stars, enchantments and pet level, then list a little below the cheapest match.
6. **Sell as BIN** (Buy It Now) in most cases. Use a bidding auction for things without a known price.
7. **First flip:** one fast Bazaar item, a small amount, buy order then sell offer. Look for items that leave about 3% **after** tax, so a gap of about 4.3% *(SkyCofl's advice, our sum)*. With a gap below 1.3% you lose.
8. **Never trade in two steps,** never lend, and read every item again if a trade is reopened. Hypixel does not give scammed items back.
9. **Leave the Dark Auction** (an hourly auction of rare items in the Hub) until you have millions to spare. The door asks for 400,000 coins in your purse, but most items start between 500,000 and 20M.

## Where to sell what

| You have | Sell it here | Why |
| --- | --- | --- |
| Drops, crops, ores, Essence, shards, books | Bazaar sell offer | Best price if you can wait |
| The same, but you need room now | Bazaar instant sell, or an NPC if he pays more | NPC sales have no tax. All NPCs pay the same for an item |
| Weapons, armor, pets, accessories, skins | Auction House, BIN | Each item is different, so buyers compare |
| A very rare or odd item | Auction House, bidding | The bidders find the price for you |
| Minions, and other items the Auction House refuses | Player trade | Some items can only change hands this way |
| Soulbound items | Nowhere | Co-op Soulbound items can still move inside your co-op |

**Special profiles:** Ironman and Stranded can only buy Booster Cookies at the Bazaar, and Bingo cannot use it at all. All three are kept out of normal player trades.

## The Bazaar

**Access:** the Bazaar NPC in Bazaar Alley (Hub), or `/bazaar` and `/bz` anywhere with an active Booster Cookie. Sell offers and buy orders keep running while you are offline.

### Four ways to trade

| Button | What happens | Use it when |
| --- | --- | --- |
| **Buy Instantly** | You take the cheapest sell offers. The menu quotes 4% more as a buffer and gives the rest back | You need it now |
| **Sell Instantly** | You take the best buy orders. Right-click to choose an amount | You need room or coins now |
| **Create Buy Order** | You name a price and wait. Up to 71,680 of an item, or 256 that do not stack | You can wait |
| **Create Sell Offer** | You name a price and wait. Right-click to choose an amount | You can wait |

- **Price buttons:** same as the best order, 0.1 coins better, or a step into the gap (5% for buying, 10% for selling). Being 0.1 better puts you first until somebody does the same.
- **Instant buying is limited by your inventory:** 2,240 of most items, 560 of items that stack to 16, 35 that do not stack.
- **Orders last 7 days.** After that you collect what is left. Orders are shared with your co-op.
- **A filled buy order** can be turned into a sell offer directly in Manage Orders.
- **New in 0.28:** Shift-click an order to move its items straight into your Sacks. Minion upgrades are split into several groups, and the items that upgrade an enchantment now sit in that enchantment's tab.
- **Protect items** you keep: every product page has a switch that leaves it out of Sell Inventory Now and Sell Sacks Now.
- **Advanced Mode** shows order counts, the weekly traded amounts and the 7-day average price. Turn it on before you flip anything.

### Tax and limits

| Rule | Start | Flipper I | Flipper II |
| --- | --- | --- | --- |
| Open orders and offers | 14 | 21 | 28 |
| Tax on sales | 1.25% | 1.125% | 1% |
| Upgrade cost | | free, 5 days | 100 SkyBlock Gems, 10 days |
| Sell price needed per 1,000 coins paid *(ours)* | 1,012.7 | 1,011.4 | 1,010.2 |
| Same under mayor Derpy *(ours)* | 1,052.7 | 1,047.2 | 1,041.7 |

- Tax falls on **sales** only, instant ones too. For a sell offer it is taken **when you claim**, not when you list.
- **Highest price:** 500 million coins per item, and never above 10 times the 7-day average.
- **Up to 1 billion coins** of items on sell offer at once.
- **15 billion coins of orders a day,** reset at midnight GMT. Only very rich flippers meet it. How it counts, as players report it:
  - An order counts **when you place it**, filled or not. Cancelling gives nothing back (tested by a player in 2024).
  - **Both sides count.** Buying for 30M and offering the same items for 40M uses 70M. So a day holds about 7.5B of flips *(ours)*.
  - One huge order counts only up to a cap: 1B on the wiki, about 2.15B in SkyHanni's data.
- **Warnings:** the menu asks again if you buy above twice the 7-day average or instantly sell below half. It does **not** ask for Sell Inventory Now and Sell Sacks Now.

## The Auction House

**Access:** the Auction Agents in the Hub, west of spawn (-18 71 -90), or `/ah` with an active Booster Cookie, except in places like Dungeons. `/auctionsearch` jumps to a search.

### BIN or bidding

| | BIN | Bidding auction |
| --- | --- | --- |
| Price | You fix it | Bidders decide, you fix the start |
| Fee to list | 1% to 2.5% of the price | 5% of the **starting** price |
| Speed | Sells the moment a buyer agrees | Always waits for the clock |
| Best for | Anything with matching listings | Unique items, rare skins, odd combinations |
| Danger | A typing mistake is bought within seconds | Few bidders look, and it sells for the start price |

- A new BIN stays hidden and cannot be bought for **20 seconds**. You can cancel any auction **without bids**, so check your price at once.
- **Bids:** each must be 2.5% above the last. Your coins leave the purse and come back when you are outbid. A bid in the last 2 minutes sets the clock to 2 minutes.
- A bidding auction disappears from the browser at 4 minutes 45 seconds left. Early bidders only see it in their own list.
- **Longest time:** 14 days. The time fee does not depend on the price, and each extra hour costs more until 84 hours. From there it is **200 coins per hour minus 12,000**:

| Time | 1 hour | 6 hours | 12 hours | 1 day | 2 days | 3 days | 84 hours | 5 days | 7 days | 14 days |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Fee | 20 | 45 | 100 | 350 | 1,200 | 2,400 to 3,600 *(ours)* | 4,800 | 12,000 | 21,600 | 55,200 |

Up to 2 days from a 2022 menu; the 45 coins for 6 hours also stood in our live menu on 2026-12-17 (**recorded**). From 84 hours on by a player's formula of 2021. It gives exactly the 55,200 that the wiki still lists for 14 days, so it most likely holds today.
**For cheap items take 2 days** *(ours)*: on a 500,000 coin item 14 days cost 11% of the price, 2 days 0.2%. Above 10M the time fee hardly matters.

- **Common items** cannot start above five times their NPC price.

### What you pay

| Listing price (BIN) | Fee when you list | Tax when you collect | You keep *(ours, before the time fee)* |
| --- | --- | --- | --- |
| Below 1M | 1% | none | 99% |
| 1M to 10M | 1% | up to 1% | about 98% |
| 10M to 100M | 2% | 1% | 97% |
| Above 100M | 2.5% | 1% | 96.5% |

At **exactly 10M** the fee is already 2%: Hypixel's note gives 1% only to items *below* 10M. Exactly 100M is not named there, so stay one coin under it.

Two things follow *(ours)*:

- **Do not list just over a step.** The fee counts for the whole price. A BIN at 9,999,999 leaves you with **9.80M**, one at 10,000,000 with **9.70M**.
  Between 10M and 10.1M you earn less than just below 10M. The same happens from 100M to about 100.5M.
- **Every new listing costs the fee again.** Price it right the first time. Two tries on a 50M item cost 2M in fees.

The collect tax never pushes your payout below 1M. For a bidding auction, 5% of a low start is small, but a low start can also be the final price.

### Slots and highest bids

- **Slots:** 14 auctions alone, 3 more per co-op member, 35 with eight players. **Ended auctions count until you claim them.**
- **Highest price:** 50 billion coins. Your highest bid depends on your level:

| SkyBlock Level | 0 to 24 | 25 to 49 | 50 to 99 | 100 to 199 | 200+ |
| --- | --- | --- | --- | --- | --- |
| Bid limit | 1B | 5B | 10B | 25B | 50B |

### How to price an item

1. **Search the exact item** with BIN only and sort by the lowest price. That is the "lowest BIN".
2. **Match what matters:** rarity (and whether a Recombobulator raised it), stars, enchantments, gems, reforge, Hot Potato Books. For pets: level, held item, skin, candy used.
3. **Look at sales, not only at offers.** One silly cheap or dear listing means nothing. Sales sites show the middle price of the last days and how many were sold.
4. **Do not add up upgrades.** A buyer rarely pays full price for books and stars. When you want to buy, a finished item is often the bargain. When you sell, a clean item may sell faster *(ours)*.
5. **List a little below** the cheapest honest match. If the next one is far above, you need not go lower than one step under it.
6. **Subtract the fees** from the table, and look at the price again before you pay a second listing fee.

**After a patch, wait.** Prices jump for days. 0.28 moved many pets to Common drops, and 0.27.3 changed accessories and drop chances, so older price charts mislead for those items *(ours)*.

## Mayors and taxes

| Mayor | Perk | What to do |
| --- | --- | --- |
| **Derpy** | All taxes four times as high: Bazaar 5% (4% with Flipper II), Auction collect tax 4%. Listing and time fees stay | Claim sales **before** his term or **after** it. Bazaar tax is taken at the claim. Pause order flips |
| **Diaz** | Shopping Spree: NPC daily stock 10 times as high | The best time for buying from NPCs. Not at Kiara |
| **Diaz** | Stock Exchange: a Stonks Auction every SkyBlock month, bids from 2M, Trade Center (-32.5 70 -80.5) | The top 100 bidders get 25 Stocks of Stonks, everybody at least 1. Compare the cost per Stock with the Bazaar first: 3.5M to 3.7M on 2026-12-24, but expect less while the auctions supply more *(ours)* |

Derpy last ran in the Year 512 election (2026-09-05). The wiki expects him again on the ballot of Year 536. Voting opens on **2027-01-07**, and if he wins his term starts on
**2027-01-11 07:15 UTC** and lasts five days and four hours *(dates ours)*. So claim your sales before 01-11.
He no longer closes the Auction House. That was his perk before July 2024.

## Trading with a player

- Send it with `/trade <player>`, by sneaking and right-clicking, or from the profile menu. You must be within **9 blocks**. There is room for 16 stacks, and coins go in as an amount.
- No fee and no tax.
- **Coins per day:** 50 million below SkyBlock Level 50, 1 billion from Level 50, 10 billion from Level 100. The trade menu shows your number. (One wiki page says 100 million for the first step; patch 0.19.1 says 50.)
- Players using a nickname cannot trade.
- In the Rift, accepting a trade request swaps your places instead, unless you share a co-op.

**Use the Auction House instead of a trade whenever the item can go there** *(ours)*. The fee is small compared with a scam, and the item is checked by the game.

## Scams and how to stay safe

Hypixel punishes scammers but **never returns the items**. Nearly every trick is one of these:

| Trick | How it goes | Your answer |
| --- | --- | --- |
| **The switch** | The trade is cancelled ("lag"), reopened, and a look-alike is inside: Enchanted Snow Block for Quartz Block | Hover over every item again, every time |
| **Two-step trade** | "You first, then I give you the rest" | A fair deal fits in one trade |
| **Craft or reforge help** | You hand over materials, or take "materials" against a deposit | Do it yourself later, or ask a real friend |
| **Lending** | Your item, or your deposit, never comes back | Do not lend what you would miss |
| **"Bid on my dirt"** | A prize is promised to the winner of a worthless auction | No |
| **"I listed it too cheap, help!"** | The BIN is a similar, cheaper item, or one lifted by a Recombobulator | Search the item yourself and read the full text |
| **The cheap series** | Several cheap BINs, then one with the same first digits and more zeros | Read the whole number, keep the purse small |
| **"Show me your item"** | You put it in the trade to show it, he adds coins, you accept | Never put in what you do not sell |
| **Pumped price** | A cheap collectible was bought up, then "sold under lowest BIN" to you | Look at last week's sales, not today's offers |
| **Ghost stacks** | A stack of blocks turns into one after the trade | Take coins only |
| **Paid carries, ranks, "secret methods"** | Money first, then nothing | Do not pay strangers in advance |
| **Co-op invitation** | "Type `/coopadd ...` to cancel my invite" gives him your island | Never type `/coopadd` for a stranger |
| **Links, mods, "verify" pages** | They steal your account | No passwords, codes or e-mail. Mods only from sources you trust |

Coins for real money, gambling between players, and programs that click or trade for you break the rules.

## Flips: buy, improve or wait, sell

Do them in this order. **Coins you cannot afford to have stuck for a week do not belong in a flip** *(ours)*.

| Flip | You need | Time | Risk | In one line |
| --- | --- | --- | --- | --- |
| **NPC to Bazaar** | Bazaar access | minutes | low | Buy a shop's daily stock, usually 640 of each item, and sell it |
| **Bazaar to NPC** | coins | an hour | low | A buy order below the NPC price, then sell to any NPC. Cap: 500M a day |
| **Bazaar orders** | free order slots | hours | low to middle | Buy order, then sell offer, on goods that trade fast |
| **Craft** | the recipe, sometimes a collection or slayer level | hours | middle | Parts by buy order, sell the finished item |
| **Books** | an Anvil | hours | middle | Two equal books make one a level higher |
| **Forge** | Heart of the Mountain, a slot | hours to days | middle | Like a craft, but the slot is the limit |
| **Shard fusion** | Fusion House in Tangleburg | hours | middle | Shards in, two better ones out |
| **Kat** | Taming 20 for Legendary, a free Kat | days | middle to high | Buy an Epic pet, sell the Legendary |
| **Auction House resale** | coins and good price knowledge | days | high | Buy under the usual price, list at it |

### Bazaar orders, step by step

1. Pick an item with **high weekly numbers on both sides** and a gap above 4%. SkyCofl asks for about 10,000 traded a day.
2. **Do the sum:** sell price x 0.9875 minus buy price. The gap shown on a website is usually before tax.
3. Place a **small** buy order, just above the best one.
4. Look again after 10 to 30 minutes. If you were outbid, move only while the sum still works.
5. When it is filled, claim it and place the sell offer.
6. Do not hold the item to wait for a better day. Prices also fall.

Why the sum matters, with real prices *(ours, tax 1.25%)*:

| Item | Buy order | Sell offer | Gap | Left per item | When |
| --- | --- | --- | --- | --- | --- |
| Recombobulator 3000 | 9,906,007 | 9,982,132 | 0.8% | **48,652 lost** | 2026-12-24 23:37 UTC |
| Enchanted Diamond Block | 202,114 | 204,896 | 1.4% | 221 (0.1%) | 2026-12-24 05:03 UTC |
| Booster Cookie | 13,744,162 | 14,101,143 | 2.6% | 180,716 (1.3%) | 2026-12-23 21:48 UTC |

Famous, busy items often pay almost nothing. A big gap on a quiet item is a trap too: your order may never fill.
A price far above its 7-day average may be **pumped**: do not buy into it.
The video suggests short visits between other activities, and the free order slots first `[v 1:27-1:45]`.

### NPC flips

- **Buying:** most shops sell 640 of an item per day, new at midnight GMT. Two different shops can both have the item. Builder has no limit on most blocks.
- Examples with a fixed price: Packed Ice 9 coins (Builder; SkyCofl saw 12 at the Bazaar), Grand Experience Bottle 5,000 (Mage Emissary), Viper Shard 100,000 (Kiara, 10 a day).
- **Selling:** Enchanted Snow Block had a best buy order of 565.6 on 2026-12-24 and an NPC pays 600. That is 34 coins each, about 2.5M for a full order of 71,680 *(ours)*. SkyCofl's older example left only 8 each.
- **500 million coins a day** is the most NPCs pay you. NPC prices never move, so only the buying side can surprise you.

### Craft, book and forge flips

- Price **every** part, and check that you own the recipe. NotEnoughCoins shows the difference that patience makes: 160 Diamonds into one Enchanted Diamond lost about 26 coins with instant trades and gained about 270 with orders (2026-10-29, before a check of fees).
- **Books:** an Anvil joins two equal books for no experience. It takes 2 books for one level up, 4 for two, 16 for four. Many books of level VI and higher cannot be made this way. Few people buy each book, so make one or two and wait.
- Check how many of the finished item were sold this week before you buy parts. An easy recipe leaves little profit.

### Shard fusion

- Most shards need **5** of each input, reptiles, amphibians and elementals only **2**. A special fusion gives 2 shards, an ID fusion gives 1.
- Shards are on the Bazaar, so both ends move while you work. On 2026-12-24 SkyCofl's list showed 20,000 to 33,000 coins per fusion for the best ones, for example 2 Toad and 5 Solar into 2 Tide (36,606 in, 68,660 out). That is before tax.
- Look at the amount sold, not only at the profit.

### Kat flips

Kat takes one pet at a time, for days. Read the median price yourself, because a list's "profit" can hide a loss. Prices are from SkyCofl on 2026-12-24, days and materials from the wiki and the item data *(net is ours: median minus all costs, 2% or 2.5% listing fee and 1% tax)*:

| Epic to Legendary | Pet and upgrade cost | Middle price | Left after fees | Days | Per day |
| --- | --- | --- | --- | --- | --- |
| Squid, level 1 | 7.4M | 20.0M | 12.0M | 7 | 1.7M |
| Hound, level 1 | 3.4M | 14.5M | 10.7M | 7 | 1.5M |
| Parrot, level 1 | 33.0M | 47.8M | 13.4M | 10 | 1.3M |
| Scatha, level 100 | 280.6M | 294.0M | 3.1M | 7 | 0.4M |
| Glacite Golem, level 100 | 41.2M | 40.0M | **2.4M lost** | 5 | loss |

**Do not trust SkyCofl's days and Squid recipe.** It lists 14 days for Parrot, 10 for Hound and 5 for Squid, and 64 Enchanted Ink Sacs where Kat now wants one Enchanted Ink Puddle (1.9M).
The middle price mixes levels, so check your exact pet. A higher pet level lowers Kat's coins by up to 30%. Costs of all pets are in [pets.md](pets.md).

### Auction House resale

- Learn **one group of items** and nothing else at first: one pet, one armor set.
- Work out your highest price before you look: the usual sale price minus the fees from the table above (x 0.97 between 10M and 100M), minus the profit you want. Then do not go above it.
- Cheap BINs are gone within seconds, so clicking first is no plan.
- Bidding auctions that end at quiet hours are calmer. Set a limit and leave.
- Never put your whole purse into one item. SkyCofl suggests 5 to 10 different ones.

## The Dark Auction

**When:** every 3 SkyBlock days, which is **every real hour at :55**. **Where:** Sirius's shack in the Hub wilderness, 91 75 176, or `/warp da` with its Travel Scroll (needs MVP+).
**Entry:** no level, but **400,000 coins in your purse**. Lobbies hold 5 to 12 players and the richest get in first. Bingo profiles cannot join. **Ironman players can** (players met them there in 2024 and 2025), but they cannot sell what they win.

**How it runs:** five items. Each is shown for 5 seconds, then bidding is open, and the clock goes back to 10 seconds after every bid. You can only bid the steps on offer. Coins are taken at the bid and returned when you are outbid.
Bank, Bazaar and Auction House are closed inside, so **bring all your coins**. If you win and lose your connection, the item waits at Jerry's Lost & Found. `/claimdarewards` fetches unclaimed items.

### What can appear

| Round | Item | Lowest bid | Chance per auction |
| --- | --- | --- | --- |
| 1, 3, 4 | Wither or Nether Artifact | 10M | 32% each |
| | Ender Artifact | 20M | 32% |
| | Midas' Sword | 100,000 | 22% |
| | Epic Turtle / Parrot / Jellyfish Pet | 500,000 / 1M / 10M | 22% each |
| | Midas Staff | 100,000 | 17% |
| | Sirius' Personal Phone Number | 1M | 17% |
| | Hocus-Pocus Cipher | 10M | 17% |
| | Magic 8 Ball | 20M | 17% |
| | Travel Scroll to Dark Auction | 1M | 12% |
| | Eccentric Painting Bundle | 20M | 12% |
| | Legendary Turtle or Parrot / Jellyfish Pet | 1M / 10M | 6% each |
| | **Hegemony Artifact** (since 2026-12-07) | 100M | 3% |
| | Dark Purple Dye | 20M | 0.7% |
| 2 | One book: Prosecute, Giant Killer, Execute, Growth or Power VI, or Vicious V | 500,000 (Vicious 10M) | 17% each |
| 5 | Flower Minion | 2.5M | always |

An item appears at most once per auction. The chances are the wiki's.

### What is worth your bid *(ours)*

1. **Know the price first.** Look the item up at the Auction House before :55, write down your limit and stop there.
2. **Collect cheap wins for the Seal of the Family.** Lucius counts every item you win. Since 0.27.2 you need far fewer:

| From Lucius | Wins needed | Price | Shop discount | Accessory Power |
| --- | --- | --- | --- | --- |
| Shady Ring | 1 | 500,000 | 1% | 5 |
| Crooked Artifact | 3 | 2M | 2% | 8 |
| Seal of the Family | 7 | 10M | 3% | 12 |

   They are Soulbound. Each one becomes the next, so the whole line costs 12.5M plus your seven wins. The discount works in most NPC shops, not at the Bazaar, the Auction House or Kat.
3. **The lowest starting bids** are the Midas weapons (100,000), five of the six books and the Epic Turtle (500,000), then the Phone Number, the Travel Scroll, the Parrots and the Legendary Turtle (1M). Look there for cheap wins. A low start does not mean a low end, see the next part.
4. **Midas weapons grow with the bid.** The Sword reaches its highest bonus at 50M, the Staff at 100M. With Golden Fragments the limits are 250M and 500M. A Midas weapon bought for the lowest bid is weak.
   Zarina can raise the paid price later for the difference plus 3 Stocks of Stonks (about 11M on 2026-12-24). Since 0.28 she stands in the Mint, 58 101 -297.
5. **Sirius' Phone Number** makes later wins 1% cheaper. It is only worth it if you come often.

### What winners paid

Only **old** numbers exist, from before the smaller lobbies (January 2026) and the cheaper Seal (0.27.2). Use the pattern, not the prices:

| Item | Lowest bid today | What players reported |
| --- | --- | --- |
| Flower Minion | 2.5M | 33M to 50M (2024-08), never under 44M for one player (2025-06) |
| Epic Turtle, most books | 500,000 | 10M to 20M (2024-08), though the Turtle cost 5M to 6M at the Auction House |
| Midas' Sword | 100,000 | about 250M (2024-08) |
| Midas Staff | 100,000 | 500M to 530M (2024-08, in the Darker Auction) |

- **Valuable items end near the lowest BIN,** by one report 3% to 5% below it. After the 2% to 2.5% listing fee and 1% tax, little or nothing is left for a reseller *(ours)*.
- **Cheap items end far above their value,** because people collect wins for the Seal. Seven wins instead of fifteen should have cooled that, but nobody has measured it.
- **For your own seven wins** set a limit on what you *overpay*, not on the price. Players in 2024 named 8M to 10M per item. An item you can sell again costs you only the difference.
- If it goes over your limit, wait: the next auction is an hour away.

### Where the Darker Auction items went

Mayor Scorpius is gone since 2026-12-07 and will not run again. His eight-item auctions ended with him:

| Item | Now from |
| --- | --- |
| Midas Staff, Hegemony Artifact | normal Dark Auction |
| Sharpness VII | Blaze Slayer Tier IV and up, 0.05% |
| Protection VII | End Stone Protector, 1% at 240 quality |
| Growth VII | Safari Essence Shop, 10,000 Safari Essence and 16 Helixis |
| Power VII | Superior Dragon, 1% at 450 quality |
| Giant Killer VII | Master Mode Floor 6, Bedrock Chest |
| Counter-Strike V | Mage Outlaw, 0.5% |
| Big Brain III | Enderman Slayer Tier III and IV, 0.25% |
| Vicious III | Barbarian Duke X, 2% |
| Plasma Nucleus | Wolf Slayer Tier V, 0.02% (its Power Orb recipe needs Wolf Slayer 8), since 0.28 |

There is also **Shen's Auction**, once per SkyBlock year in the Auction House basement. It opens at Museum milestone 10 ([museum.md](museum.md)).

## What changed when

| Date | Patch | Change |
| --- | --- | --- |
| 2023-05-31 | 0.18.5 | BIN listing fees depend on the price |
| 2023-07-12 | 0.19.1 | Trade limit down to 50M a day, more at higher levels; `/auctionsearch` |
| 2024-04-24 | 0.20.1 | Five Dark Auction rounds instead of four |
| 2024-07-02 | 0.20.3 | Derpy: four times the taxes instead of a closed Auction House. Diaz: Stonks Auction, 10 times the NPC stock |
| 2024-07-09 | 0.20.4 | Bazaar warnings, 7-day average, sell offers capped at 10 times the average |
| 2024-10-21 | | Highest listing 50B; bid limits follow SkyBlock Level |
| 2025-10-15 | 0.23.5 | NPC sales cap up from 200M to 500M a day |
| 2026-01-19 to 27 | 0.24.1 | Dark Auction: lobbies of 5 to 12, about three times the servers, lowest bids per item |
| 2026-02-24 | 0.24.2 | Auction House moved with the new Hub; Spirit Mask left the Dark Auction; new BINs hidden for their first 20 seconds |
| 2026-10-06 | 0.27.2 | Seal of the Family for 1, 3 and 7 wins instead of 5, 10 and 15. Prosecute VI and Execute VI replace Sharpness VI and Protection VI |
| 2026-11-09 | | Looting VI and VII and Smoldering VI on the Bazaar |
| 2026-12-07 | | Scorpius and Darker Auctions gone, items moved |
| 2026-12-08 | 0.28 | Orders go into Sacks with Shift-click, new Bazaar groups, Plasma Nucleus to Wolf Slayer, Zarina to the Mint |

## For the mod

We already have the order watch, fill estimate, daily Bazaar limit, flips, sell method, listing price, Dark Auction and trade value ([prices.md](../../prices.md)). Ideas from this guide:

- **Fee steps:** the listing price panel should never suggest 10M to 10.1M or 100M to 100.5M, and say why ("9.99M leaves you more").
- **Derpy reminder:** one line before his term starts when filled sell offers or sold auctions wait to be claimed, and the four times higher tax in every net figure while he rules.
- **Trade switched:** when a trade with the same player is reopened within a minute and an item changed, mark the changed slot. That is the most common scam and we can see it.
- **Digit check:** a warning when a BIN costs many times the lowest BIN, before the player confirms.
- **Time fee:** the listing price panel says "Duration fee not included". The table above can fill it in when the chosen time is 2 days or less, or 84 hours or more.
- **Seal counter:** wins at the Dark Auction toward 1, 3 and 7.
- **Kat and craft lists:** show net after fees and per day, with days from the item data: SkyCofl's are out of date.
- **Quest steps** (Lucas's design): first Bazaar order, first BIN, Bazaar Flipper started, first Dark Auction.
- Only show and warn. Never buy, bid or list by itself.

## Open questions

None of these changes what you should do.

1. **The cap for one huge Bazaar order:** 1B (Minecraft Wiki, marked for confirmation) or 2,147,483,647 (SkyHanni's data, which [our limit card](../../prices.md) follows)?
   And do instant buys and sales count? SkyHanni and we count them, but the game's own message speaks only of coins "you may create orders for".
2. **The time fee today:** one look at the Create Auction menu with 1 day, 3 days and 7 days (we expect 350, 2,400 to 3,600, and 21,600) confirms the table. A blog of May 2026
   lists 1,200 for 6 hours and 28,000 for 7 days, but the second breaks the formula it quotes itself, so its numbers are not used.
3. **Winning bids since January 2026.** Our Dark Auction card keeps the last 20 per item: a few evenings with it answer this.

For the organizer: [economy-minions.md](../economy-minions.md) still says that the side of exactly 10M is not written down, and lacks the time fee formula.
