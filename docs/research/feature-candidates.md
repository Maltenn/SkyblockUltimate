# Feature candidates

Questions players still answer with websites and forum threads. First pass 2026-12-30, second and third pass 2026-12-31 (the third played sessions on paper with our 50 guides). Take the next from the top of the open list; mark it here when it is done.

**How to read this**
- Order: (players helped x how much) against effort. S = up to a day, M = a few days (rough size, not measured).
- **The forum evidence is small.** Most threads have 1 to 12 people in them. They show that a question exists, not how many players want the answer. What a thread says is that player's claim.
- "Not in our code" means: searched by word in `features/`, `core/`, `api/` and the docs, not read line by line. "No other mod" means: not in our notes on SkyHanni, Skyblocker, SBO, Skysoft and Feesh ([mods](../mods/), [better-than.md](../better-than.md)); look at their current version before building.
- "Proven" means the text is in our recordings.

## Open list

| # | Candidate | Who | Effort | New game text |
| --- | --- | --- | --- | --- |
| 19 | RNG meter: which drop to choose | every slayer player from Tier III on | S to M | none for slayers |
| 20 | Staying alive: what makes you survive more | mid game, Blaze and Voidgloom | M | none |
| 13 | HotM tree for the job | everybody who mines, HotM 2 to 10 | M | none new, but no HotM page is recorded |
| 21 | Greenhouse: what to grow | Garden players with a Greenhouse | M to L | partly, not recorded |
| 15 | Harp practice | everybody on the way to 236 SkyBlock XP | M | yes, song layout not recorded |
| 17 | Fishing: the way to both caps, steps 1 to 4 | fishers from the first good rod on | M | the page with the sources is not proven |
| 6 | Cheapest next SkyBlock Levels | everybody | M | none; **waits for Lucas** |
| 12 | 0.28 leftovers | Slayer players | S | yes, not proven |
| 11 | Trade warnings | few cases, high loss | S to M | chat wording is by players; weak |
| 7 | What changed while you were away | returning players | S to M, plus upkeep | none; weak |

19 and 20 are the two worth starting today. 13, 15 and 21 wait for a recording. The [weak spots](#weak-spots-in-what-we-have) below are small and may be worth more than anything from 13 on.

**Built:** 19 for slayers (#1730; the other meters in its step 5 are open), 1 minion planner (#1710), 2 clean out (#1711), 3 what pays you best (#1709), 4 buy a skill (#1713; the Brewing Stand step waits for a recording), 5 your real drop chances (#1712), 9 crafts that pay (#1714), 10 where to get what is missing (#1719), 14 Autopet rule check (#1726), 16 two mods, one card (#1690, `/sbu doubles`, [how](../other-mods.md)), 18 what happened to my item (#1727), step 5 of 17 (#1728). From the wishes: translation (#1721), exotic armor colors (#1720), dyes and kits.
**Blocked:** 8, bought finished or upgraded yourself: the price data has no number of listings and no books for upgraded copies.

---

### 19. RNG meter: which drop to choose

- **Evidence:** our own guides, no thread found that asks. A target's chance rises from 1x to 3x while the meter fills, then the drop is certain ([guide](../game/guides/magic-find-pet-growth.md)). By [our sums](../game/guides/making-money.md) the meter adds about 36k coins per Revenant V, 61k per Sven V and 81k per Tarantula V, often as much as the boss itself, but only with the right target. The player has to compare every price with every XP goal by hand.
- **We have:** progress, price of the chosen drop, bosses left and a reminder when none is chosen (`SlayerRng`, `RngMeter`). Nothing compares the drops. In our notes no other mod does either.
- **Build:**
  1. Beside the open meter page, the drops by coins per meter XP: price after fees, divided by the XP goal.
  2. For the best few: bosses to a certain drop, at the XP your last boss gave.
  3. A drop without a price or a real market says so and is not ranked.
  4. On Ironman no coins: only the bosses to each drop.
  5. Later: Experimentation Table, Crystal Nucleus and Frozen Corpses. The Catacombs meter belongs to dungeons.
- **Text:** the slayer page is proven (title, `Slayer XP: x/y`, `Click to select!`, `SELECTED`), the title of the experiments page is seen in another mod, the pages for Nucleus and corpses are not recorded. The page is read as it stands, so drops it does not offer are never named.
- **Risk:** rules: none, it shows and the player clicks. How Magic Find and the meter work together is marked unsure in our guide: rank without it. The Wolf meter was off after 0.28 and is very likely back.

### 20. Staying alive

- **Evidence:** three threads in December 2026: [Voidgloom IV dies in 40 seconds, but Blaze IV is too risky](https://hypixel.net/threads/blaze-voidgloom-help-request.6185560/) with 250M to spend, [survivability and damage for Blaze](https://hypixel.net/threads/can-someone-hmo-with-survivability-and-dmg-on-blaze-im-trying-to-use-it-as-my-main-mmm-i-have-a-3-4b-budget-ignore-my-current-bank-and-purse.6184862/) (no reply), [mobs that kill them although they spent a lot](https://hypixel.net/threads/should-i-quit.6187155/). The answers are single items without a number.
- **We have:** the same question for damage (`/sbu damage`: `DamagePlan`, `DamageModel`). `DamageStats` already reads Health and Defense. `UpgradeWorth` gives them no value, so Missing upgrades never says what keeps you alive.
- **Build:**
  1. A second view on that page: the same steps, sorted by effective health per coin. Effective health is Health x (1 + Defense / 100).
  2. Each row also says what it costs in damage.
  3. Fix the "Health + Defense" focus of the reforge advice with the same formula (see weak spots).
- **Text:** Health and Defense in Stats & Equipment are proven.
- **Risk:** rules: none. True damage (Blaze pillars) ignores Defense, and healing is not counted: the page has to say both. Kuudra gear stays with the Crimson Isle thread.

### 21. Greenhouse: what to grow

- **Evidence:** our [Greenhouse guide](../game/guides/greenhouse.md) sends players to outside planners, and by its sums a good Greenhouse makes 22M to 42M a day. A [new farmer](https://hypixel.net/threads/looking-to-get-into-farming.6185620/) (Dec 2026) asks what pests, Greenhouse and crops earn; the only answer is links to a website. [SkyMutations](https://skymutations.eu/greenhouse) does costs and layouts.
- **We have:** 40 mutations with their recipes (`MutationTable`, `/sbu mutation`), pasted layouts (`GreenhouseLayout`), growth timers, Farming Fortune. `BestCrop` ranks plain crops only. Nothing ranks mutations.
- **Build:** coins per day for each mutation at your own fortune and at how often you visit; what to keep for the next recipe; the cheapest missing analyses to the next DNA milestone. No layout maker.
- **Text:** no recording shows a Greenhouse with crops, and the list of analyzed crops is not proven. Record first.
- **Risk:** rules: none. The outside planners state no licence: ideas only, no layouts or tables. Hypixel changes these numbers often, so coins per harvest belong in the live data.

### 13. HotM tree for the job

- **Evidence:** the same question three times in 2026: [May](https://hypixel.net/threads/hotm-help.6103931/) (two repliers; one gives an order by perk color, the other says it depends on what you do), [August](https://hypixel.net/threads/best-hotm-tree-for-gemstone-powder-grinding.6145538/) (the answer points to a Pastebin sheet for sharing out the powder), [September](https://hypixel.net/threads/i-dont-know-what-to-do-for-my-hotm-tree.6149140/) (three repliers, what to pick after a reset). A search shows at least four older ones. Resets are free, so the choice comes back with every new job.
- **We have:** levels, prices, what a reset gives back, the five cheapest next levels and one goal per powder (`Hotm`, `HotmCosts`, `PerkGoals`, `/sbu perk`). All of it is about price. Nothing says which perks belong to which job, and a goal does not check the path or the tokens. Our notes know of tree levels and powder reminders in other mods, not of a plan.
- **Build:**
  1. Beside `/hotm`, pick a job: Mithril Powder, Gemstone Powder, Glacite commissions, gemstones for coins, mineshafts.
  2. Mark the perks that job needs on the tree, within the tokens of your tier, and say which ones to take out.
  3. Name the next three levels to buy with the powder you hold, in the order of the plan, each with its price.
  4. "Reset pays": when the refund would buy the plan now and the present tree does not.
  5. One line when the activity you are doing and the job of the tree do not fit, only while the menu is open.
- **Text:** nothing new, but no HotM page is in our recordings: tokens, tier and prices follow other mods and sit in [unproven-text.md](../unproven-text.md). One walk through every page comes first.
- **Risk:** rules: none, nothing is clicked. Advice: our guide has the grid, the neighbour rule and one checked token plan ([guide](../game/guides/heart-of-the-mountain.md)); plans per job need a source each, or the formulas behind them. Say "a good order", never "the best". Ask Marc whether a plan at the tree counts as guidance or as progression.
- **Later:** the same for the Heart of the Forest.

### 15. Harp practice

- **Evidence:** two threads in the last two weeks: [stuck on the last four songs](https://hypixel.net/threads/the-last-4-harp-songs-for-very-early-game-are-so-hard-to-do-what-to-do-if-i-cant-do-them.6183685/) (ten repliers: other keys, more practice, better ping, or give up) and [worst SkyBlock XP in the game](https://hypixel.net/threads/the-harp-probably-the-worst-sbxp-in-the-game.6187243/) (twelve repliers, 19 agree, 4 disagree). Nobody named a mod or a practice site. The songs hold 236 SkyBlock XP and lasting Intelligence, and only one player at a time can use the harp.
- **We have:** numbers on the seven lanes (`items.harp`), and an offline practice for the F7 terminals with ping, attempts and best times (`TermPractice`, `PracticePing`) that can carry this. No other mod we studied has a practice.
- **Build:**
  1. Remember the notes of a song as they fall while the player plays it, also in a failed try. Nothing to download, and no song is shipped with the mod.
  2. `/sbu practice harp <song>`: our own screen with the same layout, away from the server, as often as you like.
  3. Slower speed (50 to 100%), a chosen part in a loop, and a delay as large as your ping.
  4. After each round: share hit, and whether the misses were early, late or in the wrong lane.
  5. A key check before the start, because the usual cause is a click that picks the note up.
- **Text:** the title and size of one song are proven. How the notes move, their materials and the lines for hit and miss are **not**: one recorded song settles it, so record before building.
- **Risk:** rules: it stays on our own screen. In the real menu no timing aid, no key that plays, no hint when to click. A lagging try gives gaps: mark a part as "not seen yet" until a later try fills it.

### 17. Fishing: the way to both caps

- **Evidence:** [July 2026](https://hypixel.net/threads/fishing-leveling.6128231/): how to reach 300 Fishing Speed and 100 Sea Creature Chance (replies could not be read). In a [thread of 30 December](https://hypixel.net/threads/anything-i-can-be-reccomended-to-do-pretty-lost.6187632/) the advice is to cap both first, for about 350M (their number). Thin.
- **We have:** a tip over the cap (`SpeedCap`) and no gain past a cap in Missing upgrades (#1728, [how](upgrade-value.md#how-it-is-worked-out)).
- **Left:** both stats by source, worn against the best stored set, the cheapest set of steps to each cap.
- **Text:** both totals are proven, the page with the sources of Sea Creature Chance is not.
- **Risk:** the stats of a stored set without its set bonus would be a guess, and a set of steps needs one search over all pieces. Bait, weather and hotspots count apart.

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

## Weak spots in what we have

Found by reading the code on 2026-12-31, none of it played or tested.

| Where | What goes wrong |
| --- | --- |
| `MinionPlans.search` (items) | Always plans without a storage chest (`new Setup(tier, "", upgrades, 0)`), though `MinionYield` can count one. With `/sbu minions 7d` full minions look worse than they need to, and nobody hears that a chest would pay. Leaving minions for a week or more was asked [this month](https://hypixel.net/threads/offline-help-v2.6187629/) |
| The same planner | The Inferno Minion is left out and the page does not say so. In that thread it is the first answer for large budgets |
| `ReforgeAdvice`, `ReforgeCard` (items) | The tank focus adds Health and Defense. At 1,000 Health and 500 Defense, 10 Defense are worth about 17 Health, not 10 |
| `DropOdds` (api), `RecipeBookOdds` | A chosen RNG meter drop only gets "not counted", though `RngMeter` knows XP and goal |
| The same odds | Drops that need a slayer level carry no such note: the catalogue has no field for it. A new player may be told a chance they do not have. Not checked on screen |
| `CropRanking.defaultRate` (garden) | Crops never farmed get a flat pace, also in the coin order, whatever your Farming Fortune is. They are marked `~`, but they can stand first |
| `ForgeAdvice` (mining) | Ranks by coins per hour of the job. Who looks in twice a day loses the hours between, so short jobs rank too high. The one line for a long run helps only in part |
| `SlayerTierWorth` (combat) | Says nothing before 10 bosses of your own. By our guide Revenant V loses money below about 145 Magic Find without the meter, which is what a new player should hear first |

## Watch, do not build yet

[Hypixel's recap and roadmap](https://hypixel.net/threads/hypixel-skyblock-2026-recap.6179248/) (2026-12-25) names for the first quarter of 2027: **Mobdoku** (daily puzzle, a solver would be a clear win), **Skeleton Slayer** and **Pale Citadel**. None is in our code and no text exists. Best preparation: a silent recording on the alpha network the day each one appears.

## Dropped, and why

- **Monthly recap ("Wrapped"):** fun, but it solves nothing. Earnings already has the month.
- **Loadout keys (press 1 for loadout 1):** asked [once](https://hypixel.net/threads/is-there-a-mod-with-loadout-keybinds.6121927/) (Jul 2026, 3 repliers). Number keys that click slots are excluded in docs/prices.md. Ask Marc before reopening it.
- **Autopet per loadout:** a game feature; a mod may not switch pets.
- **Travel scroll, Abiphone and unmet visitor checklists:** real gaps, but small. They fit as rows of number 6.
- **Bank risk, Cookie value, sound per island, Kat, accessories, Museum:** built already.
- **Golemforge:** its feedback thread asks for nothing that a mod can do.
- **Keep, sell or fuse a shard** ([asked in October 2026](https://hypixel.net/threads/website-skyfuse-%E2%80%94-shard-fusions-market-depth-profile-planning.6164535/)) and **cheapest attribute upgrades** ([October 2025](https://hypixel.net/threads/is-there-a-tool-to-find-your-cheapest-attribute-upgrades.5997724/)): the Hunting Box, Attribute levels, Shard goals and Shard fusion answer both.
- **Damage calculator:** [a site for it](https://hypixel.net/threads/how-to-do-more-damage-skydamage.6140647/) got 13 replies in August 2026, but the page about raising damage is another piece of work already.
- **Dead Man's Journal, riddle 6:** [two](https://hypixel.net/threads/dead-man-hunt-6-solved-spoiler-ahead.6187204/) [threads](https://hypixel.net/threads/option-to-disable-salts-for-dead-man-s-journal.6187166/) this week. A riddle hunt for few players, close to the quest tracker. One small thing could be folded in elsewhere: a word before drinking milk clears long salts and mixins.
- **Fastest skill XP at your own rate:** the skill card and skill goals have rate and time; no thread asked for a comparison.
- **Shen's auction in real time** ([thread](https://hypixel.net/threads/shens-sucks.6187782/)): the menu does not update by itself, and a mod may not refresh it.
- **More items in sacks, stackable effects, pet rules in loadouts, equipment wardrobe:** the largest group in the 2026 wish lists ([1](https://hypixel.net/threads/tons-of-qols-and-actual-new-ideas.6140571/), [2](https://hypixel.net/threads/every-simple-feature-that-should-be-in-skyblock-v1.6094534/), [3](https://hypixel.net/threads/qol-ideas.6087297/)), and all of it is Hypixel's to build.
- **Backup against a wiped profile:** repliers in [the thread](https://hypixel.net/threads/my-profile-is-wiped-and-i-dont-know-why.6165709/) think of a stolen account. A record brings nothing back.
- **Gambling helmet ledger:** `HelmetLedger` has it.

- **Magic Find or Tracking on the Beacon, tier lists of [rod parts](https://hypixel.net/threads/rod-part-tier-list.6185533/) and [shards](https://hypixel.net/threads/is-there-a-tierlist-of-shards.6185395/):** answered in one sentence, or opinions.
- **Overpriced BIN** ([200M lost](https://hypixel.net/threads/fell-for-the-oldest-trick-in-the-book-200mil-gone.6185264/), Dec 2026): the buy button says it (#1685).
- **Wishing Compass that "fails"** ([thread](https://hypixel.net/threads/wishing-compass-experience-is-worse-than-ancient-torture.6185672/)): `WishingCompass` already names Odawa or King Yolkar when the key or scent is missing.

## Worth knowing

A [thread of 22 December](https://hypixel.net/threads/can-we-finally-get-a-clear-ruleset-for-what-skyblock-mods-are-allowed-to-do.6185305/) (13 repliers, no staff answer) asks for clear mod rules. Named as doubtful: marking the hidden wolf of Sven Tier V, starred mobs through walls, spawn alerts for rare sea creatures behind walls. Our rule is that marks on mobs stay behind walls; this pass did not check each feature against the thread.

## Not checked

- Third pass: about 40 pages of hypixel.net from 20 to 31 December. Not readable: 6186585 (ghosts for powder), the community help forum. skylayouts.io refuses robots and was not read. Whether other mods rank meter drops today was not looked up, only our notes.
- Second pass: 45 pages opened, 41 readable, through a tool that summarizes. Lists of threads were stored copies of October and of the last days of December. A search result counts as "a thread exists", not as read.
- Not readable: the 0.28 patch thread (our guides have the patch), 6172525 (shards on Ironman), 6139763 (Hunting XP), the forum for suggestions, and the replies of 6128231. From the first pass: 6127931, 5645990, 6015295, 6098433.
- Not opened: 5958578, 6114630, 5523101, 6020611 (fishing help), 5954141 (shard wishes), 6175912 (sea creatures). Read now with no new wish: 6142300, 6152197, 6128157, 6125908.
- Reddit and Discord were not used.
