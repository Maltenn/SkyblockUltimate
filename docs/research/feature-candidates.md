# Feature candidates

Questions players still answer with websites and forum threads. First pass 2026-12-30, second pass 2026-12-31. Take the next from the top of the open list; mark it here when it is done.

**How to read this**
- Order: (players helped x how much) against effort. S = up to a day, M = a few days (rough size, not measured).
- **The forum evidence is small.** Most threads have 1 to 12 people in them. They show that a question exists, not how many players want the answer. What a thread says is that player's claim.
- "Not in our code" means: searched by word in `features/`, `core/`, `api/` and the docs, not read line by line. "No other mod" means: not in our notes on SkyHanni, Skyblocker, SBO, Skysoft and Feesh ([mods](../mods/), [better-than.md](../better-than.md)); look at their current version before building.
- "Proven" means the text is in our recordings.

## Open list

| # | Candidate | Who | Effort | New game text |
| --- | --- | --- | --- | --- |
| 13 | HotM tree for the job | everybody who mines, HotM 2 to 10 | M | none new, but no HotM page is recorded |
| 14 | Autopet rule check | everybody who bought rules | S to M | one page proven, exceptions not |
| 15 | Harp practice | everybody on the way to 236 SkyBlock XP | M | yes, song layout not recorded |
| 16 | Two mods, one card | everybody who tries us beside SkyHanni or Skyblocker | S to M | none |
| 17 | Fishing: the way to both caps | fishers from the first good rod on | M | one stat page proven, one not |
| 18 | What happened to my item | few cases, high loss | M | little, sources mostly read already |
| 6 | Cheapest next SkyBlock Levels | everybody | M | none; **waits for Lucas** |
| 12 | 0.28 leftovers | Slayer players | S | yes, not proven |
| 11 | Trade warnings | few cases, high loss | S to M | chat wording is by players; weak |
| 7 | What changed while you were away | returning players | S to M, plus upkeep | none; weak |

13 to 15 are worth a round now. 16 is an older wish (number 3 in [player-wishes.md](player-wishes.md)) that Marc approved and nobody has built. 17 and 18 have thinner evidence.

**Built:** 1 minion planner (#1710), 2 clean out (#1711), 3 what pays you best (#1709), 4 buy a skill (#1713; the Brewing Stand step waits for a recording), 5 your real drop chances (#1712), 9 crafts that pay (#1714), 10 where to get what is missing (#1719). From the wishes: translation (#1721), exotic armor colors (#1720), dyes and kits.
**Blocked:** 8, bought finished or upgraded yourself: the price data has no number of listings and no books for upgraded copies.

---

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

### 14. Autopet rule check

- **Evidence:** [August 2026](https://hypixel.net/threads/is-autopet-rule-even-useful-now-with-loadouts-pest-farming.6142631/): eight repliers, the asker bought rules before knowing how little they fit, a replier warns that rules conflict. [August 2025](https://hypixel.net/threads/how-do-yall-handle-pest-autopet-rules.5965763/): one rule keeps undoing another. [October 2025](https://hypixel.net/threads/fishing-pet-rule-help.5997927/): four repliers on a fishing rule. A search lists seven more threads of this kind since 2022. Two rules cost 21,000 Bits.
- **We have:** the level and pet on each rule in the menu (`SlotLabels`), a check of the Griffin rules for Diana only (`DianaPetRules`), and a line when the wrong pet stays out (`PetCheck`), which waits for Autopet but knows no rules. No other mod checks rules in general.
- **Build:**
  1. Read the rules from the Autopet page: trigger, pet, held item, exceptions, disabled or not. Keep them per profile.
  2. Beside that page, name only what is certain: a disabled rule, a pet you no longer own, two rules with the same trigger and different pets, exceptions that cancel each other out.
  3. Name gaps from your own habits (`PetHabits` already learns them): "You fish with a Flying Fish, no rule equips it".
  4. On the pet card's details: which rule swapped last, and "2 rules swapped 14 times in 5 minutes" when two of them fight.
  5. The wrong-pet line names the rule that should have done it.
- **Text:** the page with four rules is proven (hook thrown, area entered, slayer quest started, boss spawned, and the disabled line). Other triggers and the exceptions are not. An unknown trigger is shown as it is and never judged.
- **Risk:** rules: none; it must never edit a rule or swap a pet. Nobody has shown which rule wins when two fire at once: say that they clash, not who wins.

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

### 16. Two mods, one card

- **Evidence:** about five people in [December 2024](https://hypixel.net/threads/5812361/), and in [October 2026](https://hypixel.net/threads/6166799/) a player with two visitor lists who could not tell whose the second was. Most people who try us will already run SkyHanni or Skyblocker.
- **We have:** diagnostics list the installed mods (`DiagnosticsGather`), key conflicts are known (`AddonKeys`), and `/sbu settings` finds features under other mods' words. Nothing compares what is shown.
- **Build:**
  1. A table of ours: our feature, their mod, the name of their setting, and whether both draw or both hide.
  2. One chat line the first time such a mod is found, never again: "SkyHanni also shows 14 things we show. /sbu overlap".
  3. That page lists them; each row has **Ours**, **Both** and where to turn theirs off.
  4. "Turn ours off for all of these" in one press, with Undo.
  5. A short mark in the HUD editor on cards that have a twin.
- **Text:** none.
- **Risk:** whether their feature is on is only known if we read their settings file; without that say "can also show". Never change another mod's settings. The table needs a look at each of their releases, so keep it to the 20 to 30 visible ones, in the live data.

### 17. Fishing: the way to both caps

- **Evidence:** [July 2026](https://hypixel.net/threads/fishing-leveling.6128231/): how to reach 300 Fishing Speed and 100 Sea Creature Chance in reasonable time (replies could not be read). In a [thread of 30 December](https://hypixel.net/threads/anything-i-can-be-reccomended-to-do-pretty-lost.6187632/) the advice is to cap both first, for about 350M (their number). Thin, but both caps are the first goal in every fishing guide.
- **We have:** a tip when Fishing Speed is over the cap (`SpeedCap`), rod parts, and gain per coin for each piece in Missing upgrades (`UpgradeWorth`), which does not know the caps: speed past the cap still counts as gain. The Garden has the full answer for its stat (`garden.fortune`); fishing has nothing like it.
- **Build:**
  1. Both stats against the cap of this island, by source: skill, rod, parts, armor, pet, bait, accessories, shards.
  2. What you wear against what the best set in your wardrobe and storage would give.
  3. The cheapest steps to each cap through `UpgradeWorth`, as a set and not one by one.
  4. Where speed is over the cap: what to trade for Sea Creature Chance.
  5. Fix Missing upgrades on the way: no gain past the cap.
- **Text:** the Fishing Speed page with its caps per island is proven. The page for Sea Creature Chance is not in our recordings.
- **Built (2026-12-31, #1728):** step 5, for every capped stat ([how](upgrade-value.md#how-it-is-worked-out)). Correction to **Text** above: Stats & Equipment does show Sea Creature Chance (`27.8%`), so both
  totals are proven; only its own page with the sources is not. Steps 1 to 4 are left: there is no proven list by source, the stats of a stored set without its set bonus would be a guess, and a set of steps
  to a cap needs one search over all pieces. The tip of `SpeedCap` covers step 4 in one line.
- **Risk:** rules: none. Bait, weather and hotspots change the stat for minutes: count them apart. Step 5 is worth doing alone.

### 18. What happened to my item

- **Evidence:** the question comes back every year ([an older one](https://hypixel.net/threads/item-disappeared.5101608/) seen by title only, [2023](https://hypixel.net/threads/any-quick-way-to-find-lost-items.5431259/), [April 2026](https://hypixel.net/threads/stuff-missing.6092131/), where the player first said everything was gone and later named four things). [Hypixel restores nothing](https://support.hypixel.net/hc/en-us/articles/360019584000-Lost-SkyBlock-Items), but the last ten items sold to an NPC can be bought back for an hour. Nobody asked for this in these words.
- **We have:** where every item lies now (`StoragePlaces`, `/sbu find`), the last NPC trades (`NpcHistory`), pickups of the session (`PickupLog`) and a memory by the item's own id (`CleanDays`). Every one of them forgets an item once it is gone.
- **Build:**
  1. For gear with an id of its own and stacks of value, keep the last place and time, also after it is gone.
  2. Give the reason where the game said it: sold to an NPC, traded, listed, donated, salvaged, dropped. Otherwise "not seen since, last in Backpack 3".
  3. `/sbu find` also finds what is gone, in its own group below.
  4. A dear item sold to an NPC: one line with the time left to buy it back.
  5. In a co-op: "a partner may have moved it".
- **Text:** sales, trades and listings are read already; the menu that buys back is only partly proven.
- **Risk:** a wrong "gone" frightens people: only after the last place was opened again and the item was not in it. Stays on the PC and never names a person as a thief.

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

## Worth knowing

A [thread of 22 December](https://hypixel.net/threads/can-we-finally-get-a-clear-ruleset-for-what-skyblock-mods-are-allowed-to-do.6185305/) (13 repliers, no staff answer) asks for clear mod rules. Named as doubtful: marking the hidden wolf of Sven Tier V, starred mobs through walls, spawn alerts for rare sea creatures behind walls. Our rule is that marks on mobs stay behind walls; this pass did not check each feature against the thread.

## Not checked

- Second pass: 45 pages opened, 41 readable, through a tool that summarizes. Lists of threads were stored copies of October and of the last days of December. A search result counts as "a thread exists", not as read.
- Not readable: the 0.28 patch thread (our guides have the patch), 6172525 (shards on Ironman), 6139763 (Hunting XP), the forum for suggestions, and the replies of 6128231. From the first pass: 6127931, 5645990, 6015295, 6098433.
- Not opened: 5958578, 6114630, 5523101, 6020611 (fishing help), 5954141 (shard wishes), 6175912 (sea creatures). Read now with no new wish: 6142300, 6152197, 6128157, 6125908.
- Reddit and Discord were not used.
