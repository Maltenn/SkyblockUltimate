# Feature candidates

Research of 2026-12-30: questions players still answer with websites. **Built:** 1 (#1710), 2 (#1711) and 3 (#1709). Take the next from the top; mark it here when it is done.

**How to read this**
- Order: (players helped x how much) against effort. S = up to a day, M = a few days, L = a week or more (rough size, not measured).
- **The forum evidence is small.** Most threads have 3 to 6 people in them. They show that a question exists and that people send each other to websites, not how many players want it. The only larger numbers are the scam poll (119 voters) and Modrinth downloads, which modpacks inflate.
- "Not in our code" means: searched in `features/`, `core/`, `api/` and the docs. Paths without a folder are in `features/items/src/main/java/.../features/items/`.
- "Proven" means the text is in our recordings. "Computed" means the feature needs no game text beyond what we already read.
- Common thread: the mod is strong at "what about the thing in front of me" and weak at "which of all my options". Numbers 1 to 5 are all of that kind, and they are what players still open websites for.

## The list

| # | Candidate | Who | Effort | New game text |
| --- | --- | --- | --- | --- |
| 1 | Minion planner | nearly everybody, from day one | M | none needed for the first version |
| 2 | Clean out: best use of everything you own | returning, mid, late | M | none |
| 3 | What pays you best: your own coins per hour | everybody who earns coins | S to M | none |
| 4 | Buy a skill: Alchemy and Carpentry | mid game, level hunters | M | little, Brewing Stand open |
| 5 | Your real drop chances | everybody who grinds a drop | M | **built** (PR #TBD), [drop-chances.md](../drop-chances.md) |
| 6 | Cheapest next SkyBlock Levels | everybody | M | none |
| 7 | What changed while you were away | returning players | S to M, plus upkeep | none |
| 8 | Buy it finished or upgrade it yourself | mid, late | M | none |
| 9 | Crafts that pay | traders | S to M | none |
| 10 | How an Ironman gets what is missing | Ironman, Stranded | M | none |
| 11 | Trade warnings for common scams | few cases, high loss | S to M | chat wording is by players |
| 12 | 0.28 leftovers: Slayer Fragments, Hidden Caverns | Slayer players | S | yes, not proven |

---

### 1. Minion planner

- **Evidence:** in [this thread](https://hypixel.net/threads/what-to-do-next-in-account-also-what-minions-are-currently-best.6044782/) (Jan 2026) four people give different answers to "which minions are best" and point to three outside calculators. Again in [Nov 2026](https://hypixel.net/threads/skyblock-minions-money-making.6172634/) (5 repliers) and [Apr 2026](https://hypixel.net/threads/snow-minion-setup-question.6091453/). The wiki keeps a [profit table](https://hypixelskyblock.minecraft.wiki/w/Calculator:MinionFullProfitTable). Our own `docs/game/guides/minions.md` found that the wiki and SkyCofl differ by up to four times, so a list on a website is a poor answer.
- **We have:** `MinionTable` and `data/items/minions.tsv` (speed, storage and harvest of every minion), `MinionCosts`, `MinionPayback`, `MinionStorage`, `CraftedMinions`, `InfernoMinion`, `minion_xp.tsv`. All of it answers only for the minion that is open. docs/parity.md (2026-12-27) left "the best next minion" waiting because second drops are missing.
- **Build:**
  1. A `RankedPage`, `/sbu minions`: every minion by coins a day after tax, NPC prices on Ironman.
  2. Inputs: free slots, budget, how often you empty them, home or away. The tier is the best one the budget pays for.
  3. Each row: cost, days to pay back, when it is full, how much of the market it would fill ("split it" on thin items).
  4. Details: fuel, Super Compactor, Diamond Spreading, hopper or chest, each with its own payback.
  5. A second sort: next minion slot, skill XP, collection.
- **Text:** none for the ranking. Crafted Minions menus are recorded. The open minion's `Time Between Actions` and `Max Storage` are **not** in our recordings, so "my current minions against the best" is a second step.
- **Risk:** second drops and compactor math need a data table with a source for each row; without it mob minions rank wrong, so leave those out or mark them, never guess. New items (fish) crash in price: use sales volume.

### 2. Clean out: best use of everything you own

- **Evidence:** returning players are told to sell what they no longer need and to share their profile so others can look ([Feb 2026](https://hypixel.net/threads/returning-skyblock-player-need-some-tips.6066623/), [Jul 2026](https://hypixel.net/threads/how-to-progress-now-just-came-back-to-skyblock.6117468/)). ["Sell or keep"](https://hypixel.net/threads/sell-or-keep.6147225/) is a thin thread. This one rests more on our reasoning than on requests.
- **We have the parts:** `StorageStore`, `StoragePlaces`, `StorageBrowser`, `IslandChests`, `ListingPrice`, `MuseumRanking`, `SalvageVerdict`, `BulkSell`, plus `NetWorth` in `features/everyday/.../profile`. Nothing puts them into one list.
- **Build:**
  1. `/sbu clean`, a `RankedPage`: every remembered stack by value, with where it lies.
  2. One verdict each: list it (price), sell to Bazaar or NPC, donate first (Museum), salvage, or keep, with a reason in a few words.
  3. Keep: in a loadout or wardrobe set, on a goal or shopping list, locked, soulbound, or worth more as a part of a listed goal.
  4. Totals on top: "38M in 41 items you do not use", and how many slots that frees.
  5. A click shows the item in the storage browser. Nothing is sold or moved for the player.
- **Text:** none, everything is already read.
- **Risk:** a wrong "sell" costs a player gear, so unsure means "keep", and never the word "useless". Contents are as old as the last visit: say so. In a co-op, say it may belong to a partner.

### 3. What pays you best

- **Evidence:** ["best way to make money"](https://hypixel.net/threads/best-way-to-make-a-lot-of-money-in-hypixel-skyblock.6136573/) (Aug 2026, 5 repliers): estimates run from 30M to 110M an hour. Same question in [Jan](https://hypixel.net/threads/early-mid-game-money-making-method.6052782/) and [Mar 2026](https://hypixel.net/threads/best-money-making-method-in-2026.6075147/). [Coflnet's guide](https://sky.coflnet.com/guides/money-making-methods-by-stage) says your own tracked rate is what decides. An [Ironman thread](https://hypixel.net/threads/coin-gain-on-ironman-doesnt-need-to-be-wildly-buffed-but-it-does-need-change.6143052/) (12 users) works out hours to a goal by hand. Mod: [ironman-profit-tracker](https://modrinth.com/mod/ironman-profit-tracker) (323 downloads).
- **We have:** `features/everyday/.../Earnings.java` adds up 23 counters by day, week, month and mayor, but never divides by time. `Tracker.activeTime(period)` is there and kept per period (`core/.../TrackerStore.java`). Many features show their own rate on their own card.
- **Build:**
  1. In Earnings: coins per active hour for each activity, best first, for the chosen period.
  2. Show the hours behind each rate; under about 30 minutes it says "too short to compare".
  3. Costs counted where we know them (Kuudra keys, bait, sprays), otherwise "before costs".
  4. A savings goal: "Hyperion: about 14 h of fishing, 22 h of mining at your own rate".
  5. No figures from guides for things you never did.
- **Text:** none.
- **Risk:** the smallest build of the first five, but only as good as each tracker's active time; check first that all 23 counters are trackers with a sensible active time. It cannot help on day one. A lucky drop skews a rate: show the median day once there are enough days.

### 4. Buy a skill: Alchemy and Carpentry

- **Evidence:** ["best way to level up Alchemy"](https://hypixel.net/threads/what-is-the-best-way-to-level-up-alchemy-skill.6134391/) (Aug 2026): four repliers, different answers. Outside pages for exactly this: [skykings.net/guides/alchemy](https://skykings.net/guides/alchemy), [Carpentry calculator](https://skyblocktools.dev/carpentry-xp-calculator). Carpentry also comes up in the minion thread of number 1.
- **We have:** both skills only as progress (`SkillTracker`, `ProfilePatterns`). `docs/game/guides/skills.md` has checked numbers: 1,227 Enchanted Sugar Cane (3,681 bottles) to Alchemy 50, about 26M coins net on 2026-12-24, 17.3M of it back as level rewards. Carpentry gives 3% of the ingredients' NPC value.
- **Build:**
  1. `/sbu skill alchemy 50`: bottles, ingredients, coins, minus potion sales and level rewards.
  2. Ranks the brews by coins per XP at live prices, with your Wisdom.
  3. `/sbu skill carpentry <level>`: recipes by coins lost per XP (buy, craft, sell again).
  4. "Add to shopping list" for the materials.
  5. Later: the next ingredient at the Brewing Stand, with the trap of using the block before the lamp.
- **Text:** Carpentry and the Alchemy skill menu are recorded. The Brewing Stand is **not**, so step 5 waits for a recording.
- **Built** as `items.skill_buyer` (#1713), without step 5: [prices.md](../prices.md#buying-skill-levels-sbu-skill-alchemy-50).
- **Risk:** the NPC price of Adrenaline brewed from an Enchanted Cookie is unconfirmed. Thin sales on Carpentry crafts: limit by volume. A one-time job for each player, which is why it is not higher.

### 5. Your real drop chances

- **Evidence:** patch 0.27.3 (2026-11-17) changed Magic Find: it now touches all drops, caps at 500, and overflow can double. Calculators for it: [skykings](https://skykings.net/tools/drop-chance), [pixelstats](https://www.pixelstats.net/calculators/drop-chance), and since November one on the wiki's drop tables.
- **We have:** chances for 516 mobs in `sources.tsv` through `ItemSources`, shown in `RecipeBookDetails` before Magic Find. Only Diana applies it (`DianaMagicCard`, `DianaRateMath`).
- **Build:**
  1. In the recipe book: "1 in 640 with your 156 Magic Find (base 1 in 1,639)" (made-up example).
  2. Kills for a 50% and a 90% chance, and hours at your own kill rate if we have one.
  3. The same line for Slayer bosses, with coins per kill.
  4. In the collection log: "412 kills, 48% would have it by now".
  5. A small what-if: +25 Magic Find saves how many kills.
- **Text:** the words Magic Find are in our recordings, but which line gives the **live total** still has to be settled; without it, ask the player for the number.
- **Risk:** Magic Find against one mob type (Bestiary, Shark accessories) is not in the total. Pet Luck and Slayer RNG meters follow other rules. Leave those out rather than give a wrong exact number.

### 6. Cheapest next SkyBlock Levels

- **Evidence:** ["level up as fast as possible"](https://hypixel.net/threads/how-to-level-up-as-fast-as-possible.6156592/) (Sep 2026; best answer: skills and collections). This is Hypixel's own level, not our mod level.
- **We have:** the costs one by one: `AccessoryStore`, `MuseumRanking`, `PetScorePlan`, `CraftedMinions`, `BestiaryPlan`, and `everyday.level_tasks` (XP left, without a price).
- **Build:**
  1. One `RankedPage` over those plans: coins per SkyBlock XP.
  2. A second sort for what costs time and no coins.
  3. "I have 20M": the set that gives the most XP.
  4. Each row opens the page that already explains it.
  5. Minion crafts, book tiers and Museum pieces that share materials count once.
- **Text:** none new.
- **Risk:** close to Lucas's progression area; ask him before building. Overlap with the page about raising damage (#1658, #1670): share the engine, not the page. SkyBlock XP amounts need a source each.

### 7. What changed while you were away

- **Evidence:** five returning-player threads in 2026; [one](https://hypixel.net/threads/returning-skyblock-player-need-some-tips.6066623/) asks for a summary of what is new, [another](https://hypixel.net/threads/returning-again.6084087/) runs to 20 posts.
- **We have:** `EverydayWaiting` covers news since the last login (minions, auctions, Kat), not patches.
- **Build:**
  1. A data set `changes`: date, area, one plain sentence of ours, and the item ids it touches.
  2. After 30 days away: one chat line, "6 changes touch things you own".
  3. `/sbu changes`: those first (accessory, collection or gear you have), then the rest by area.
  4. Each line links to our guide or feature for it.
  5. Never shown to someone who plays every week.
- **Text:** none.
- **Risk:** upkeep after every patch, by hand; without it the feature is worse than none. A player who installs us only on return has no "last played" with us: ask "when did you last play?" on the page.

### 8. Buy it finished or upgrade it yourself

**Left out (#1714, 2026-12-31):** the price data has no number of listings and no books for upgraded copies ([evidence](../prices.md#missing-upgrades-itemsupgrade_audit)).

- **Evidence:** indirect: nobody was found asking in these words. Marc's decision that copies like yours cost far more than the bare one (2026-12-30) is the same problem from the buying side.
- **We have:** `ListingPrice`, `Prices.upgradedKey`, `ItemUpgrades` (in `api`), `FairPrice`, `AuctionCompare`, `UpgradeWorth`. No comparison of the two ways.
- **Build:**
  1. On Missing upgrades: "these six cost 84M. A finished one is listed at 71M".
  2. The other way too: "bare copy + upgrades is 12M cheaper than this one".
  3. Counts what your own sells for, after fees.
  4. Only when the copies really match in Recombobulator, stars and the dear books.
  5. A line on existing pages, no page of its own.
- **Text:** none.
- **Risk:** overlaps "overpriced BIN before buying" in #1694: build it there or right after. Rare combinations have one listing, which is no market.

### 9. Crafts that pay

**Built (#1714):** [how](../prices.md#crafts-that-pay).

- **Evidence:** [SkyBlock Companion](https://modrinth.com/mod/skyblock-companion) (602 downloads) has a planner for crafts worth unlocking; Coflnet has the same online. Little demand seen in threads.
- **We have:** `CraftCosts`, `RecipePlan`, and `RecipeBookNow` (`@now`), which ranks only what you can make from what you hold.
- **Build:** a filter `@profit` in the recipe book: all recipes by profit after tax; limited by sales a day; coins needed; locked ones with the collection tier that opens them; Forge crafts by profit an hour.
- **Text:** none.
- **Risk:** every trader sees the same list, so margins vanish and listed ones are often wrong prices. Require several sales a day and prices from more than one day.

### 10. How an Ironman gets what is missing

- **Evidence:** ["what next" on Ironman](https://hypixel.net/threads/ironman-progression.6065577/) (Feb 2026) and the [2026 guide](https://hypixel.net/threads/in-depth-ironman-guide-2026-wip.6100868/), which sends readers to three wikis and several videos.
- **We have:** the shopping list (`items.shopping_list`, with Forge steps) and `ItemSources`. The list says how many are missing, not where they come from.
- **Build:** on Ironman and Stranded, each missing material gets its best source: minion, mob (kills), gathering or NPC shop; hours at your own rate where known; steps sorted so that one trip covers several; "a minion would have it in 3 days"; the way there through `/sbu area`.
- **Text:** none.
- **Risk:** a smaller group. "Best source" needs number 5's chances and number 3's rates, so it comes after them.

### 11. Trade warnings for common scams

- **Evidence:** a [forum poll](https://hypixel.net/threads/were-you-a-scam-victim.5901854/) (Apr 2025): 75 of 119 voters were scammed at least once; voters pick themselves. [ScamScreener](https://modrinth.com/mod/scamscreener) has 1.15M downloads, probably mostly through modpacks.
- **We have:** `TradeValue`, `TradeSwitch`, `TradeWatch` (an item swapped in the trade window is already caught) and `ListingGuard`. No code mentions scams.
- **Build:** when a trade opens with an uneven value, one line; a warning when an item is handed over for nothing after talk of lending, collateral or crafting; "coins do not match what was said in chat" when a number was agreed; a page listing the usual tricks; off by one switch.
- **Text:** the trade window is covered. The rest reads what players write.
- **Risk:** the highest here. Gifts between friends look the same as a scam. Never call a person a scammer, never keep or share a list of names. Start with the value line only.

### 12. 0.28 leftovers

- **Evidence:** patch 0.28 (2026-12-08) added Slayer Fragments, wolf Tier V and the Hidden Caverns. No thread found that asks for help with them.
- **We have:** fragments only in the recipe data, the caverns only in `area_places.csv` and `bestiary.csv`.
- **Build:** count fragments in Slayer profit and records; what a Tier V costs and brings; show the caverns' places while a matching mob is still open in the Bestiary. Nothing more.
- **Text:** fragment drop lines are **not proven**; one recorded Tier V run settles it.
- **Risk:** small. Fold it into the next batch instead of a round of its own.

---

## Watch, do not build yet

[Hypixel's recap and roadmap](https://hypixel.net/threads/hypixel-skyblock-2026-recap.6179248/) (2026-12-25) names for the first quarter of 2027: **Mobdoku** (daily puzzle, a solver would be a clear win), **Skeleton Slayer** and **Pale Citadel**. None is in our code and no text exists. Best preparation: a silent recording on the alpha network the day each one appears.

## Dropped, and why

- **Monthly recap ("Wrapped"):** fun, but it solves nothing. Earnings already has the month.
- **Loadout keys (press 1 for loadout 1):** asked [once](https://hypixel.net/threads/is-there-a-mod-with-loadout-keybinds.6121927/) (Jul 2026, 3 repliers). Number keys that click slots are excluded in docs/prices.md. Ask Marc before reopening it.
- **Autopet per loadout:** a game feature; a mod may not switch pets.
- **Travel scroll, Abiphone and unmet visitor checklists:** real gaps, but small. They fit as rows of number 6.
- **Bank risk, Cookie value, sound per island, Kat, accessories, Museum:** built already.
- **Golemforge:** its feedback thread asks for nothing that a mod can do.

## Not checked

- Four threads could not be opened (6127931, 5645990, 6015295, 6098433). The last 15,000 characters of the 2026 beginner guide were not read.
- About 31 pages of hypixel.net were read. Reddit and Discord were not used, so their wishes are missing here.
- Prices and rates quoted from threads and guides are their claims, not measured by us.
