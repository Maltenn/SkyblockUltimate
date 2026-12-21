# Feature parity: SkyHanni, Skyblocker and SBO, done better

The backlog for the always-on manager runs ([how they work](guides/manager.md)). Every useful
feature of SkyHanni 9.8.0 (SH), Skyblocker main (SB) and SkyblockOverhaul (SBO) has a row, and since
2026-12-17 also Coleweight (CW), Feesh, Odin, SkyOcean (SO) and Skysoft (SS): 133 rows from those five
(119 todo, 14 skip for Hypixel rules), studied in docs/mods/<mod>.md. A row's "Beyond this" note
points to a mod doc that shows how that mod already goes further than the row says: read it before
writing the brief. A row
is finished only when ours beats theirs (CLAUDE.md rule 11), and docs/better-than.md says how.

**Manager settings:** slots = 5 (Codex workers running at once, max 6). Lowered from 6 on 2026-12-18: Codex usage limit hit at 02:22, resets 2026-12-21 17:29. Start no workers before then.

States: `todo` (not started), `next` (in the queue below), `codex` (a worker is on it),
`review` (finished, manager reviewing or PR open), `done` (merged; PR linked in Notes),
`blocked` (reason in Notes), `lucas` / `marc` (a person took it by hand: the manager skips it),
`skip` (not worth doing or against Hypixel rules). **Ours** is the state the first audit found
(2026-12-16, Codex reading our code and theirs): done, partial or missing.
Value is for an everyday player (high, med, low); effort S, M, L.

Only the manager edits this file on main. A person who wants a row sets it to their name first.

## Queue

Taken from the top by each manager run; refilled with the best `todo` rows when short.

| # | ID | Feature | Issue | Started |
|---|---|---|---|---|
| 1 | item-modified-mark | Mark tooltip lines and items the mod changed |  |  |
| 2 | price-ironman | NPC-only valuation mode |  |  |
| 3 | bz-limit | Daily Bazaar purchase limit tracker |  |  |
| 4 | ah-history-link | Open external auction history |  |  |
| 5 | mine-fossil | Fossil Excavator probability solver | #418 | held: needs fossil shapes |
| 6 | kuudra-alignment | Cells Alignment time per party member |  |  |
| 7 | diana-lobby | Alert when many strangers join the lobby |  |  |
| 8 | farm-pest-warp | Key to teleport to the latest pest plot |  |  |
| 9 | combat-area-effects | Fire Veil and Gyro ability area previews |  |  |
| 10 | mine-efficient-miner | Efficient Miner heatmap for Umber and Tungsten |  |  |
| 11 | diana-magic-find | Magic Find history on drops |  |  |
| 12 | kuudra-records | Per-profile Kuudra run history |  |  |

## Milestones

- 2026-12-18 02:51: 273 parity features merged since the manager started (milestone 270 passed); since 267: teleport pads, recent servers, Composter upgrades, zone borders, Kuudra splits and Ultrasequencer (PR #671). All still need a live recording to verify their text patterns.
- 2026-12-18 02:04: 261 parity features merged since the manager started (milestone 260 passed); since 255: Chronomatron, visitor log, blessings, Glacite gem veins, Diana fight timers and Bestiary progress (PR #662). All still need a live recording to verify their text patterns.
- 2026-12-18 01:41: 255 parity features merged since the manager started (milestone 250 passed); since 240: Thunder Sparks, summons, Garden visitor markers (PR #641), Stats card, reforge advice, Arachne, Trophy Frogs, goblins, plants (PR #648), compactors, cocoons, Crop Fever and Harvest Feast, Excavator profit, puzzle status, Vermin and McGrubber (PR #655). All still need a live recording to verify their text patterns.
- 2026-12-18 00:36: 240 parity features merged since the manager started (milestone 240); since 237: Power Stones, armor stacks and Ferocity, fishing share keys (PR #636). All still need a live recording to verify their text patterns.
- 2026-12-18 00:30: 237 parity features merged since the manager started (milestone 235 passed); since 227: Ghosts, pest profit, Dwarven dailies, junk books, evolving progress, phantom sounds (PR #623), yaw and pitch, Floor Drops, the to-do list (PR #628).
- 2026-12-17 23:20: 227 parity features merged since the manager started (milestone 225 passed); since 215: Bloodfiend helper, Huntrap guard, charge bottles, Suspicious Scrap, pest bait guide, chat history, NPC shop profit, Puzzler, infested plots, Queen Ant, Anvil helper and rod part labels. All still need a live recording to verify their text patterns.
- 2026-12-17 22:15: 215 parity features merged since the manager started (milestone 215); since 211: compact chat, Worm and Scatha, stats tuning, Greenhouse (batch PR #599).
- 2026-12-17 21:45: 211 parity features merged since the manager started (milestone 205 passed); since 200: fishing consumables, Supercraft max, compact catch messages, quick navigation tabs, pet leveling profit, runic and corrupted mobs, fishing personal bests (with festival sharks), the Fetchur daily item, personalized rare drops, mob type names and honeyhive timers. All still need a live recording to verify their text patterns.
- 2026-12-17 20:35: 195 merged features passed (198 after batch PR #572: Broodmother, experiment profit, party roster, ready-to-fish check).
- 2026-12-17 19:12: 185 parity features merged since the manager started (milestone 185); since 177: the client game test fix, `/sbu diagnostics`, waypoint import and export, dungeon salvage marks, non-adjacent chat repeats, the Arrow Align solver, the Dance Room helper, Discord-bridge formatting and the Teleport Maze tracker. All still need a live recording to verify their text patterns.
- 2026-12-17 18:30: 177 parity features merged since the manager started (milestone 175 passed); since 166: the Boulder solver, ordered routes, minion storage estimates, the full inventory warning, Fire Freeze, the Golden Fish timer, sack watch alerts, Creeper Beams, the Ice Path solver, dungeon item quality and Diana sharing; all ten pattern audits landed in between. All still need a live recording to verify their text patterns.
- 2026-12-17 16:35: 166 parity features merged since the manager started (milestone 165 passed); since 157: Bonzo/Spirit/Phoenix savers, pinned sack items, Ragnarock alerts, the SkyBlock Level bar, F7 tick timers, manual timers, the Bazaar fill estimate, context-aware command keys and signed update notices. All still need a live recording to verify their text patterns.
- 2026-12-17 15:55: 157 parity features merged since the manager started (milestone 155 passed); since 147: Rift Motes, the Livid finder, Kuudra build progress, weather forecasts, the Barn fishing timer, the Minion helper, Color and Same Color terminals and Blood Effigies. All still need a live recording to verify their text patterns.
- 2026-12-17 15:14: 147 parity features merged since the manager started (milestones 135 and 145 passed); since 125: slot locks, Garden plot costs, Blood room timers, Vanquisher alerts, Diana boss info, distance limits, sea creature fights, Sky Mall, equipment beside the inventory, Simon Says, Rift Crux and Volt, Kuudra health, treasure chest timers, particle filtering, Lights On terminal, lootshare range, warp suggestions, upgraded item value, Kuudra danger and mining tick breakpoints. All still need a live recording to verify their text patterns.
- 2026-12-17 14:05: 125 parity features merged since the manager started (milestone 118 passed); since 108: Island Beacon, Nukekubi heads, Hunting Box, Bazaar order watch, Quiz answers, Diana burrows, terminal order, SkyBlock XP, rare Diana mobs, slayer records, auction comparison, specialized slot labels, confirmation prompts, Ice Fill, Totem of Corruption, Diana dry streaks and slayer rewards. All still need a live recording to verify their text patterns.
- 2026-12-17 12:32: 108 parity features merged since the manager started; this run added Birries, Invisibug and Hideonleaf assistance (new experimental visible-body api), starred dungeon mobs, the Griffin pet check and the Rift Guide checklist (batch PR #409, local gate 1592 tests and GitHub CI green). All still need a live recording to verify their text patterns.
- 2026-12-17 11:35: 95 parity features merged since the manager started; this run added consumable protection, dungeon doors and keys, Kuudra supply guidance, the lasso HUD, chat coordinates as temporary markers and Garden plot borders (batch PR #387, local gate and GitHub CI green). All still need a live recording to verify their text patterns.
- 2026-12-16 21:35: 83 parity features merged since the manager started; this run added player-trade value, the pickup log, real blocks per second, fishing-crowd render savings, compact damage numbers (new name-tag text api), personal dungeon secrets, the Blaze puzzle order, gemstone profit, mob health bars with a Target card, Sweep statistics, enchantment lore (new lore-rewrite api) and the connection monitor (ping, server TPS, stall diagnosis). All still need a live recording to verify their text patterns.
- 2026-12-16 20:20: 62 parity features merged since the manager started; this run added the auction listing price, ability cooldowns, next milestone crop, fishing clutter hiding, Crystal Nucleus, Kuudra arrow poison, item wiki, the Starts With terminal, wood rates, command autocomplete and the Yang Glyph marker. First run with batch PRs and a local build gate while GitHub Actions minutes are used up. All still need a live recording to verify their text patterns.
- 2026-12-16 19:40: 51 parity features merged since the manager started; this run added active effects, miniboss highlights, corpse profit, rarity backgrounds, rare sea creature highlights, the Time Tower, spray advice, foraging tree progress (new foraging module), the Tic-Tac-Toe solver and slayer levels. All still need a live recording to verify their text patterns.

- 2026-12-16 18:40: 37 parity features merged since the manager started; this run added per-species catches, Quick Craft confirmation, Blaze dagger guidance, Rift time, Magical Power and the wrong farming tool warning. All still need a live recording to verify their text patterns.
- 2026-12-16 17:55: 25 parity features merged since the manager started; this run added Bits, essence and stars, slayer kills left by mob, composter inputs, Mimic/Prince/Bat bonuses and the Wishing Compass solver. All still need a live recording to verify their text patterns.
- 2026-12-16 15:20: 11 parity features merged since the manager started (slayer RNG, fishing profit, active pet, Glacite cold, crop milestones, drill fuel, Croesus chests, slayer spawn-soon, HotM, visitor value, mayor and election); every one still needs a live recording to verify its text patterns.

## Log

- 2026-12-21 05:02: no workers to harvest; Codex still at its usage limit until 2026-12-21 17:29, so none started. Re-checked mine-fossil after the Glacite guide (#721) landed: the wiki gives the shapes only as images, so it stays held, and its row now says six fossils (Helix and Claw left the Excavator in 0.24.5).
- 2026-12-18 18:25: no workers to harvest; a live probe confirms Codex is at its usage limit until 2026-12-21 17:29, so none started. All 11 runnable queued rows have a brief (kuudra-alignment and mine-efficient-miner were written in the 18:04 run); mine-fossil stays held for its fossil shapes. Nothing more to prepare until the reset.
- 2026-12-18 17:44: no workers to harvest; Codex stays at its usage limit until 2026-12-21 17:29 (not re-probed), so none started. Briefs written and checked against our code for item-modified-mark and diana-lobby (nine ready in total), both from our mod docs, because neither needs the missing sources: the first reads no game text, the second only tab names, which SkyHanni reads. Still without a brief: kuudra-alignment and mine-efficient-miner (they need Coleweight's source for exact text and block rules).
- 2026-12-18 17:24: no workers to harvest; Codex stays at its usage limit until 2026-12-21 17:29 (not re-probed), so none started. Brief written and checked against our code for farm-pest-warp (seven ready in total): the local references send `/plottp`, not Skysoft's `/tptoplot`; command keys get values in braces, so one key press sends one filled-in command. Still without a brief: item-modified-mark, kuudra-alignment, diana-lobby and mine-efficient-miner (SkyOcean, Coleweight and Skysoft sources are missing locally; kuudra-alignment's chat text is in no local reference).
- 2026-12-18 17:06: no workers to harvest; Codex stays at its usage limit until 2026-12-21 17:29 (not re-probed), so none started. Briefs written and checked against our code for ah-history-link, kuudra-records and price-ironman (six ready in total). ah-history-link: Coflnet's addresses checked with real requests. kuudra-records: Skyblocker keeps no run history, so there is no rival version. price-ironman: loss guards must keep the market value, and it must not run beside workers on items, everyday, dungeons, garden or combat. Still without a brief: item-modified-mark, kuudra-alignment, diana-lobby, farm-pest-warp and mine-efficient-miner (SkyOcean, Coleweight and Skysoft sources are missing locally).
- 2026-12-18 16:45: no workers to harvest; Codex stays at its usage limit until 2026-12-21 17:29, so none started. Briefs written and checked against our code for combat-area-effects and diana-magic-find (with bz-limit: three ready, each in a different module). Study note: the Coleweight and Skysoft sources are not in the local `sources/` folder, so kuudra-alignment, diana-lobby, farm-pest-warp and mine-efficient-miner need them fetched first.

- 2026-12-18 02:51: landed nav-telepad #664, qol-server-history #665, farm-composter-upgrade #666, mine-area-walls #667, kuudra-splits #668 and item-experiment-ultra #669 in batch PR #671 (local gate: whole build 5385 JUnit tests, 0 failed or skipped, client game test 395/395, node 16/16, quest validator ok; CI green). Codex hit its usage limit at 02:22 (resets 2026-12-21 17:29) and cut off the composter, area walls and Kuudra workers before their last check; the manager reviewed and finished them (one composter test setup, the Kuudra docs). Slots 6 to 5; nothing started. 273 merged, next milestone 280.
- 2026-12-18 02:23: landed bz-reorder #656, farm-vacuum #657, dungeon-term-times #658, slayer-revenant #659, crimson-volcano #660 and mine-flowstate #661 in batch PR #670, with the island mode fix #663 (21 classes compared with our data ids, not the live mode, so they never ran on the real server) (local gate: 5298 tests, client game test 396/396, node 16/16; CI green). Started nav-telepad #664, qol-server-history #665, farm-composter-upgrade #666, mine-area-walls #667, kuudra-splits #668, item-experiment-ultra #669 (6 of 6; composter and area walls straight from todo, to keep garden and mining busy). Promoted farm-pest-warp, combat-area-effects, mine-efficient-miner, diana-magic-find, kuudra-records: small or medium, no missing data known. 267 merged, next milestone 270.
- 2026-12-18 02:04: landed item-experiment-chrono #649, farm-visitor-log #650, dungeon-blessings #651, mine-tunnel-gems #652, diana-kill-time #653 and combat-bestiary #654 in batch PR #662 (local gate: whole build without the build cache 5216 JUnit tests, 0 failed or skipped, client game test 394/394, node 16/16, quest validator ok; CI green). Started bz-reorder #656, farm-vacuum #657, dungeon-term-times #658, slayer-revenant #659, crimson-volcano #660, mine-flowstate #661 (6 of 6; mine-flowstate straight from todo, to keep mining busy). Promoted item-experiment-ultra, nav-telepad, qol-server-history, kuudra-alignment, diana-lobby: small, and no missing data known. 261 merged, next milestone 270.
- 2026-12-18 01:41: landed item-compactor #642, combat-cocoon #643, farm-events #644, mine-fossil-profit #645, dungeon-puzzle-status #646 and rift-vermin #647 in batch PR #655 (local gate: whole build 5124 JUnit tests, 0 failed or skipped, client game test 396/396, node 16/16, quest validator ok; CI green). Manager fixes: the puzzle panel cleared at boss entry because the brief took `SplitCues.ENTRY` for the run start (it is the boss entry line; the test that expected it now checks that results stay), and the client game test caught an empty Harvest Feast card on the Garden. Started item-experiment-chrono #649, farm-visitor-log #650, dungeon-blessings #651, mine-tunnel-gems #652, diana-kill-time #653, combat-bestiary #654 (6 of 6; combat-bestiary straight from todo, high value). Promoted dungeon-term-times, farm-vacuum, crimson-volcano, kuudra-splits, slayer-revenant. 255 merged, next milestone 260.
- 2026-12-18 01:18: landed hud-extra-stats #637, item-reforge #631, combat-arachne #639, fish-trophy-frogs #640, mine-goblin #634 and forage-plants #638 in batch PR #648 (local gate: whole build 5027 JUnit tests, 0 failed or skipped, client game test 394/394, node tests and quest validator ok; CI green). The client game test caught the Stats card showing permanently: speed alone no longer opens it. Manager also made a raid end after 30 s instead of 10 s without a signal (two timeout tests wait 30 s now) and an Arachne fight expire after 11 minutes. Started item-compactor #642, combat-cocoon #643, farm-events #644, mine-fossil-profit #645, dungeon-puzzle-status #646, rift-vermin #647 (6 of 6). Promoted dungeon-blessings, farm-visitor-log and diana-kill-time. 249 merged, next milestone 250.
- 2026-12-18 00:58: landed fish-thunder #633, combat-summons #632 and farm-visitor-world #635 in batch PR #641 (local gate: whole build 4915 JUnit tests, 0 failed or skipped, client game test 394/394, node 16/16, quest validator ok; CI green). Manager isolated RareHighlightTest from Thunder Sparks in its setup (setting off plus features().refresh(), no assertion changed) and redid a CombatPatternsTest conflict that had broken its UTF-8. Started fish-trophy-frogs #640, combat-arachne #639, hud-extra-stats #637, forage-plants #638 (6 of 6 with mine-goblin and item-reforge). Promoted farm-events and combat-cocoon. 243 merged, next milestone 245.
- 2026-12-18 00:36: landed item-power-stones #626, combat-ferocity #629 and fish-share-key #630 in batch PR #636 (local gate: whole build 4879 JUnit tests, client game test 395/395, node 16/16, quest validator ok; CI green). Started item-reforge #631, combat-summons #632, fish-thunder #633, mine-goblin #634, farm-visitor-world #635 (5 of 6). Promoted mine-goblin and farm-visitor-world from todo, and mine-tunnel-gems, forage-plants, hud-extra-stats to keep 10 queued.
- 2026-12-18 00:30: landed farm-direction #624, forage-floor-drop #625 and chat-todos #627 in batch PR #628 (local gate: whole build 4833 JUnit tests, client game test 390/390, node 16/16, quest validation; GitHub CI green). Relaunched item-power-stones #626 (its first launch never got a worktree); started combat-ferocity #629 (combat) and fish-share-key #630 (fishing, fill-only key with a game test) from two study agents' briefs; 3 of 6 running. Promoted fish-thunder, combat-summons, bz-reorder. Workers still cannot write the git index (manager committed their work). No usage limits. 237 merged.
- 2026-12-17 23:58: landed combat-ghost #619, farm-pest-profit #618, mine-dailies #617, fish-junk-books #616, item-evolving #615 and hunt-phantom #621 (adds experimental Sounds.quiet) in batch PR #623 (local gate: whole build with platform 4789 JUnit tests, 0 failed or skipped, client game test 390/390, node 16/16, quest validation; GitHub CI green; manager resolved one playtest.json conflict by hand). Game text spot-checked: Ghost drop, Kill Combo, Bag of Cash and Bestiary lines against SkyHanni GhostTracker.kt REGEX-TEST strings; pest loot against PestApi.kt. Started farm-direction #624 (garden), forage-floor-drop #625 (foraging), item-power-stones #626 (items) and chat-todos #627 (everyday, adds a platform /sbu todo command) from four study agents. Promoted fish-share-key and combat-ferocity. Workers still cannot write the git index (manager applied diffs). No usage limits. 234 merged; next milestone 235.
- 2026-12-17 23:40: landed chat-profile-icons #609 in batch PR #622 (local gate: whole build with platform 4677 JUnit tests, 0 failed or skipped, client game test 386/386, node 16/16, quest validation; GitHub CI green). Manager merged the worker files onto current main by three-way merge (its worktree was two batches old), resolved the playtest.json conflict by hand and put its better-than row in the usual column order. Game text spot-checked: chat and tab formats against SkyHanni PlayerChatManager.kt and AdvancedPlayerList.kt example strings; Stranded suffix UNVERIFIED with a playtest step. Started hunt-phantom #621 (foraging, small experimental Sounds.quiet api on the existing sound mixin) from a study agent; 6 of 6 running. Promoted item-power-stones and item-reforge (hud rows skipped: they touch the overhaul). Workers still cannot write the git index. No usage limits. 228 merged, next milestone 235.
- 2026-12-17 23:20: landed forage-queen-ant #611, item-anvil #610 and fish-rod-parts #612 in batch PR #614 (local gate: whole build with platform 4662 JUnit tests, 0 failed or skipped, node 16/16, quest validation; GitHub CI green; manager merged the npc_shop and anvil playtest steps by hand). Game text spot-checked: Queen Ant lines against the brief's Skysoft QueenAntWarning.kt check, XP levels against SkyHanni XPInInventories.kt REGEX-TEST, rod parts against Feesh RodPartUtils.kt. Started item-evolving #615 (items), fish-junk-books #616 (fishing; a wrong manager correction asking for a Tone instead of a packed slot tint stopped its first run, reverted and relaunched), mine-dailies #617 (mining), farm-pest-profit #618 (garden; manager kept invented loot-line variants out of catalogue examples) and combat-ghost #619 (combat) from five study agents; chat-profile-icons #609 finished at 23:05, harvest next run (needs the client game test). Promoted farm-direction, forage-floor-drop and hunt-phantom (med, S). Workers still cannot write the git index (manager committed). No usage limits. 227 merged; milestone 225 passed.
- 2026-12-17 22:55: landed chat-history #604, price-npc-shops #603, mine-puzzler #607 and farm-desk-pests #606 in batch PR #613 (local gate: whole build with platform 4613 JUnit tests, client game test 386/386, node 16/16, quest validation; GitHub CI green). Workers still cannot write the git index (manager committed). Manager isolated PlotCostsTest from the new default-on desk pest overlay (setting off in setup; the combined case is tested in DeskPestsTest). Started forage-queen-ant #611, chat-profile-icons #609 (experimental ChatFilter.Insert), item-anvil #610, fish-rod-parts #612 with briefs from four study agents; 4 of 6 running (other queued rows are in items). Promoted chat-todos, item-compactor, item-experiment-chrono, ah-history-link. No usage limits. 224 merged, next milestone 225.
- 2026-12-17 22:45: landed slayer-vampire #597, hunt-trap #598, fish-thunder-bottle #600 and mine-scrap #601 in batch PR #605 (local gate: whole build with platform 4538 JUnit tests, client game test 334/334, node 16/16, quest validation; CI green; no merge conflicts). Manager fixed ItemsTest to exclude the new ItemGuard.Action.MENU from the item-lock loop (it belongs to the Huntrap guard). Spot-checked game text: Bloodfiend Steak/Twinclaws/Mania against SkyHanni VampireSlayerFeatures.kt and Skyblocker vampire indicators, Huntrap toolkit title and Status: EMPTY against SkyHanni HuntrapMisclickPrevention.kt; bottle charge lore UNVERIFIED with a playtest step. Started farm-pest-bait #602, price-npc-shops #603, chat-history #604 (6 of 6 running). Promoted price-ironman and fish-rod-parts to keep 10 queued. Then landed farm-pest-bait #602 in batch PR #608 (4551 JUnit tests, node 16/16, CI green) and started farm-desk-pests #606 and mine-puzzler #607 (4 of 6 running at the end: price-npc-shops, chat-history, farm-desk-pests, mine-puzzler); promoted chat-profile-icons. No usage limits. 220 merged, next milestone 225.
- 2026-12-17 22:15: landed chat-compact #594, mine-scatha #593, item-tuning #587 and farm-greenhouse #596 in batch PR #599 (local gate: whole build with platform 4474 JUnit tests, node 16/16, quest validation; CI green; manager merged two playtest.json steps by hand). Spot-checked coin lines against SkyHanni ShortenCoins.kt, pet drop against RareDropMessages.kt, next stage against GrowthCycle.kt. Started farm-greenhouse #596 (landed same run), slayer-vampire #597 (first pass stopped on a wrong test expectation: HeadStand.texture() is the bare hash; manager fixed the test and relaunched for docs and full build), hunt-trap #598 (adds ItemGuard.Action.MENU plus platform hook and client game test: check :platform:build and runClientGameTest at harvest), fish-thunder-bottle #600, mine-scrap #601. Briefs from five study agents. Promoted farm-pest-bait, farm-desk-pests, mine-puzzler. Workers still cannot write the git index (manager committed). No usage limits. Milestone 215.
- 2026-12-17 21:45: landed price-pet-leveling #580 and combat-special #583 in batch PR #590 (local gate: whole build with platform 4294 JUnit tests, node 16/16, quest validation; CI green; manager merged two playtest.json steps by hand and deleted a stray result.md.java the worker left in the items sources), fish-records #581 in PR #591 (4315 tests, CI green; also closes the fish-sharks row), mine-fetchur #582 and chat-drop-custom #576 in PR #592 (4345 tests, client game test 326/326 for the !drop chat draft, node 16/16, CI green). Spot-checked game text: pet level-up against SkyHanni PetXpEstimateApi.kt, rune drops against SkyHanni ChatFilter.kt, festival end against SkyHanni SharkFishCounter.kt, Fetchur riddles against Skyblocker Fetchur.java. Started item-tuning #587 (items; builds on everyday.magical_power values), forage-honey #589 (foraging; timer-based, no block-state read for full hives), combat-mob-icons #588 (combat; display rewrite through NameTagText, skips corrupted tags because spans have no obfuscated flag) with briefs from three study agents; Then mine-scatha #593 (mining) and chat-compact #594 (everyday) started from two more study agents, and combat-mob-icons #588 and forage-honey #589 finished and landed in batch PR #595 (4385 JUnit tests, node 16/16, CI green; honeyhive lines checked against SkyHanni HoneyhiveReminder.kt). 3 of 6 running at the end (item-tuning, mine-scatha, chat-compact). Promoted fish-thunder-bottle, fish-junk-books, item-modified-mark, forage-queen-ant (med, S). Workers still cannot write the git index (manager committed). No usage limits. 211 merged; milestone 205 passed (push not delivered, Remote Control inactive).
- 2026-12-17 21:20: landed item-supercraft-max #574 and fish-compact-catch #578 in batch PR #584 (local gate: whole build with platform 4245 JUnit tests, node 16/16, quest validation; GitHub CI green; Supercraft patterns compared with SkyHanni SuperCraftingInventory.kt and Skyblocker SupercraftReminder.java), then qol-quicknav #577 in batch PR #586 (gate 4259 JUnit tests, client game test 326/326, node 16/16, CI green; manager removed a duplicated import and merged the playtest.json steps by hand). Started price-pet-leveling #580 (items), mine-fetchur #582 (mining), combat-special #583 (combat), fish-records #581 (fishing) with briefs from four study agents, and chat-drop-custom #576 (everyday, brief from the last run); 5 of 6 running. Opened #585 (level-split pet prices in the data repo, needed for pet leveling profit). Promoted mine-scatha, mine-scrap, combat-mob-icons (med, S). Workers still cannot write the git index (manager committed). No usage limits. 204 merged; next milestone 205.
- 2026-12-17 21:05: landed fish-consumables #573 in batch PR #579 (local gate: whole build with platform 4211 JUnit tests, node 16/16, quest validation; GitHub CI green). item-supercraft-max #574 stopped on catalogue registration (it used the session catalogue for feature-local keys); the manager switched it to TextPattern::compiled like SuperpairsPatterns and relaunched it to finish tests and docs. Started fish-compact-catch #578 (small experimental styled ChatFilter decision) and qol-quicknav #577 (experimental api.item.MenuButtons plus a platform host, one command per click; needs the client game test in its batch). chat-drop-custom #576 brief ready, held while everyday is busy. Feesh, Odin, Coleweight, SkyOcean and Skysoft sources are no longer in sources/ (their docs/mods notes still work). Promoted item-evolving, chat-compact and bz-limit to keep 10 queued.
- 2026-12-17 20:35: landed combat-broodmother #567, item-experiment-profit #566, hud-party #565 and fish-ready-check #568 in batch PR #572 (local gate: whole build with platform 4145 JUnit tests, node 16/16, quest validation; GitHub CI green; no merge conflicts). Spot-checked game text: Broodmother sidebar against SkyHanni SpidersDenApi.kt and TabWidget.kt, party joins against SkyHanni PartyApi.kt. Started mine-nucleus-profit #571 (mining), slayer-wrong #570 (combat, launched after the merge so it starts from the Broodmother change), fish-consumables #573 (fishing) and item-supercraft-max #574 (items) with briefs from four study agents; 4 of 6 running. Promoted item-tuning, item-anvil, chat-drop-custom (med, M). Removed two empty leftover worktree folders (fish-health, mine-nucleus). Workers still cannot write the git index (manager committed). No usage limits. Both mine-nucleus-profit and slayer-wrong finished within the run and landed in a second batch PR #575 (gate 4190 JUnit tests, node 16/16, quest validation, CI green); 2 of 6 now running (fish-consumables #573, item-supercraft-max #574). 200 merged; milestone 195 reached.
- 2026-12-17 20:10: landed rift-mirror #561, hud-legion #560, item-experiment-pairs #559 and combat-protector #562 in batch PR #569 (local gate: whole build with platform 4026 JUnit tests, node 16/16, quest validation; GitHub CI green); doc conflicts with #564 resolved by union. Started combat-broodmother #567 (combat; extends AreaBosses, learns stage durations), item-experiment-profit #566 (items; reuses Superpairs patterns), hud-party #565 (everyday; experimental party api from the official Mod API party packet, rate-gated, never sends chat) and fish-ready-check #568 (fishing; Feesh alerts read from its public repo) with briefs from four study agents; 4 of 6 running. Promoted fish-ready-check, fish-consumables, fish-compact-catch, fish-records, mine-nucleus-profit (med, S/M; the high todo rows are L or need the overhaul). Workers still cannot write the git index (manager committed). No usage limits. 194 merged; next milestone 195.
- 2026-12-17 19:35: landed price-george #552, qol-sounds #551, combat-superior #558, fish-treasure #557 and nav-share #556 in batch PR #564 (local gate: whole build with platform 3942 JUnit tests, client game test 317/317, node 16/16, quest validation; GitHub CI green). Started rift-mirror #561 (world), hud-legion #560 (everyday; small experimental api for armor, real players and bobbers), item-experiment-pairs #559 (items), combat-protector #562 (combat, after #564 merged) with briefs from four study agents; 4 of 6 running. Promoted slayer-wrong, combat-broodmother, hud-party (med, M). Workers still cannot write the git index (manager committed). No usage limits. 190 merged; next milestone 195.
- 2026-12-17 19:12: landed rift-dance #548, chat-bridge #553 and dungeon-teleport #550 in batch PR #555 (local gate: whole build with platform 3870 JUnit tests, node 16/16, quest validation; GitHub CI green). price-george #552 stopped correctly (MenuItem has no pet data; Menu.slots() already excludes the player inventory); relaunched to read pets through the panel's MenuContents. Started qol-sounds #551 (everyday, brief from last run), nav-share #556 (world; fill-then-send in chat, never sends itself, game test required), fish-treasure #557 (fishing; grades and Treasure Dye, profit untouched), combat-superior #558 (combat; extends the area boss dragon reads) with briefs from three study agents; 5 of 6 running. Promoted item-experiment-pairs, chat-history, hud-legion, item-experiment-profit (med; the high todo rows need the overhaul). Workers still cannot write the git index (manager committed). No usage limits. Milestone 185 reached.
- 2026-12-17 18:55: fix-gametest #544 made the client game test green (stale test inputs after #520 and #525; checks stricter, none skipped), which released qol-diagnostics #536 and nav-import #537. Landed those two plus dungeon-salvage #546, chat-repeat #547 and dungeon-arrow #545 in batch PR #554 (local gate: whole build with platform 3822 JUnit tests, client game test 312/312, node 16/16, quest validation; GitHub CI green). rift-dance #548 stopped correctly on its api stop condition; relaunched with the title fact sink and api pattern declarations (MetalPatterns precedent) approved. Started price-george #552 (items), chat-bridge #553 (everyday), dungeon-teleport #550 (dungeons) with briefs from two study agents; 4 of 6 running. qol-sounds #551 brief ready but held (it adds an everyday feature while chat-bridge runs). Promoted price-npc-shops, fish-treasure, combat-superior (med, S). Workers still cannot write the git index (manager committed). No usage limits. 182 merged; next milestone 185.
- 2026-12-17 18:30: landed dungeon-silverfish #540, item-dungeon-quality #541, diana-share #542 in batch PR #549 (local gate: whole build with platform 3757 JUnit tests, node 16/16, quest validation; GitHub CI green); doc and playtest.json conflicts with #543 resolved by union. nav-import #537 finished (its own 6 game-test checks pass) but held with qol-diagnostics #536 until #544 is fixed; started fix-gametest (#544, Codex, platform game test only, no skipping checks). Started dungeon-salvage #546 (items), chat-repeat #547 (everyday; overhaul ChatStyle already merges adjacent repeats, so this covers non-adjacent ones through the filter api), dungeon-arrow #545 (dungeons), rift-dance #548 (world); arrow and dance add small experimental apis (item frames, titles) with platform capture, so they land behind the game-test fix; 5 of 6 running. Workers still cannot write the git index (manager committed). Promoted qol-sounds (high, M), chat-bridge, price-george and price-pet-leveling (med, S; the other high rows need the overhaul or arena coordinates). No usage limits. Milestone 175 passed (177 merged).
- 2026-12-17 18:35: landed chat-sack-watch #538 and dungeon-creeper #539 in batch PR #543 (local gate: whole build with platform 3724 JUnit tests, node 16/16, quest validation; GitHub CI green). qol-diagnostics #536 reviewed and its own game-test checks pass, but `:platform:runClientGameTest` fails on settings-screen typing and HUD checks even without it, so it is held until #544 is fixed (input changes need a green game test). Workers again left work uncommitted (manager committed). Started dungeon-silverfish #540 (dungeons), item-dungeon-quality #541 (items), diana-share #542 (world; no automatic chat, the player sends) with briefs from three study agents; 4 of 6 running. Promoted chat-repeat and item-supercraft-max (med, S) to keep 10 queued. 174 merged; next milestone 175.
- 2026-12-17 17:58: landed the domain-reader pattern audit #525 (port onto main) in batch PR #535: 198 catalogue keys (72 verified, 108 observed, 18 awaiting recordings with playtest steps), 169 reference fixtures; local gate (whole build 3692 JUnit tests, node 16/16, quest validation) and CI green. All ten pattern audits are now merged, so new features resume: started chat-sack-watch #538 (items), dungeon-creeper #539 (dungeons), qol-diagnostics #536 (core + platform `/sbu diagnostics`), nav-import #537 (world). Slots 5 and 6 left free: every other queued row is in dungeons or world, one worker per module. Promoted rift-mirror and qol-quicknav (high, M) to keep 10 queued. No usage limits.
- 2026-12-17 17:28: landed four pattern audits in batch PR #534: everyday #528 (132 feature-local patterns, 110 observed, 22 with playtest steps), items #529 (159: 82 matched, 40 fixed, 37 unverified), fishing #530 (147: 136 observed, 11 unverified; 20 sea creatures added, 89 total), world #531 (59 checked); local gate (whole build, node 16/16, quest validation) and GitHub CI green. Branches started before #532/#533, so shared-file conflicts (SackPatterns, ActionBarState, MenuTypes, GameSession, ChatPatterns, TabPatterns, playtest.json) were resolved by union, keeping the stronger confidence. audit-domain (#525) conflicted too heavily to hand-merge; started audit-domain-port to re-apply it on top. Promoted chat-sack-watch and item-dungeon-quality (S, keeps 12 rows next).
- 2026-12-17 17:12: landed the first five pattern audits: garden #521 (51 patterns, 27 fixed), mining #522 (75, 18 groups fixed), foraging #523 (62, 25 fixed), dungeons #527 (191, 160 with a reference, 31 playtest steps) in batch PR #532 (local gate 2880 JUnit tests, CI green), and combat #526 (96, 36 fixed, 27 playtest steps) in PR #533 (gate 2985 tests, CI green). Manager fixes: Three Weirdos clue examples now all six Skyblocker lines; merge resolutions kept the greedy sack hover row (`Duplex I` books) and both mining and End tab headers. Started audit-everyday #528, audit-items #529, audit-fishing #530, audit-world #531 (all ten audits now started; audit-domain #525 still running). Slot 6 left free on purpose: new features wait for the audits. No usage limits.
- 2026-12-17 16:52: landed dungeon-boulder #512, nav-ordered #513, qol-minion-storage #514, hud-full-inv #515, combat-fire-freeze #516, fish-golden #517 (batch PR #524, local gate 2477 JUnit tests + 16 node tests + quest validation, CI green; game text spot-checked against SkyHanni, Skyblocker and SBO per rule 14). Started the pattern audits ahead of new features: audit-garden #521, audit-mining #522, audit-foraging #523, then audit-domain #525, audit-combat #526, audit-dungeons #527 once the batch merged (6 of 6 slots). Audit briefs add one manager note: feature modules record the source as a Javadoc line on each TextPattern constant and in docs/game-state.md, no new confidence api from parallel workers. Still to run: audit-everyday, audit-items, audit-fishing, audit-world. 172 merged; next milestone 175.
- 2026-12-17 16:35: landed dungeon-tick-timers #496, hud-timer #497, bz-fill-estimate #498, qol-hotkey-context #499, qol-update #500 (batch PR #518, local gate 2386 JUnit tests + 16 node tests + quest validation, CI green; no merge conflicts); started dungeon-boulder #512 (adds experimental wide block reads in api/platform), nav-ordered #513, qol-minion-storage #514, hud-full-inv #515, combat-fire-freeze #516, fish-golden #517 (6 of 6 slots, one per module); promoted dungeon-arrow, rift-dance, nav-share, qol-diagnostics (high value, M) to keep 10 queued. 166 merged; milestone 165 passed.
- 2026-12-17 16:10: landed dungeon-invincibility #488, hud-sack-pins #490, combat-ragnarock #491, hud-sb-level #492 (batch PR #495, local gate 2298 tests + 16 node tests + CI green); started dungeon-tick-timers #496, hud-timer #497, bz-fill-estimate #498, qol-hotkey-context #499, qol-update #500 (5 of 6 slots: hud-full-inv and qol-minion-storage share busy modules); promoted nav-ordered, nav-import, diana-share. Api gaps opened as issues: Bazaar order-book depth, feature /sbu commands, server heartbeat event.
- 2026-12-17 15:55: landed fish-barn #480, qol-minion #481, dungeon-terminal-color #482 and rift-effigy #483 (batch PR #493, local gate 1787 feature tests + CI green; Color terminals added to the playtest Terminals step); started dungeon-invincibility #488, hud-sack-pins #490, combat-ragnarock #491 and hud-sb-level #492 (4 running); nav-etherwarp #489 blocked on a block-ray api; opened #494 (worn armour api); promoted bz-fill-estimate, qol-minion-storage, dungeon-creeper, dungeon-salvage, qol-hotkey-context, qol-update and dungeon-silverfish (high value, M) to keep 10+ queued. 157 merged; milestone 155 passed.
- 2026-12-17 15:27: landed fish-area-trackers #475 and ah-search #472 (batch PR #479, local gate 2139 tests + CI green); started kuudra-build #477, hud-weather #478, fish-barn #480 and qol-minion #481 (6 running); promoted nav-etherwarp, hud-sack-pins and hud-full-inv to keep 10 queued. 149 merged.
- 2026-12-17 15:40: landed rift-motes #474, dungeon-livid #473, kuudra-build #477 (batch PR #485, local gate 2185 tests + CI green) and hud-weather #478 (PR #486, 2201 tests + CI green); started dungeon-terminal-color #482 and rift-effigy #483 (4 running, fish-barn and qol-minion still going); promoted combat-ragnarock, hud-sb-level and hud-timer (cheap, free modules) to keep 10 queued. 153 merged.
- 2026-12-17 15:14: landed item-equipment #445, dungeon-simon #446, rift-crux #447, kuudra-health #448 (batch PR #461, local gate 2000 tests + CI green); mine-treasure #458, perf-particles #457 (PR #466, 2032 tests); dungeon-terminal-lights #463, fish-lootshare #465, nav-warp #464 (PR #470, 2070 tests); price-estimate #462 (PR #471, 2085 tests); kuudra-danger #468, mine-breakpoints #467 (PR #476, 2116 tests); all CI green. Started fish-area-trackers #475, rift-motes #474, dungeon-livid #473, ah-search #472 (4 running; all six slots were used during the run). Promoted fish-area-trackers, dungeon-invincibility, mine-breakpoints, dungeon-boulder, rift-effigy, dungeon-teleport, kuudra-build, dungeon-tick-timers (high value, effort M) to keep 10+ next; removed a stale duplicate perf-particles row. 147 merged; milestones 135 and 145 passed, next at 155.
- 2026-12-17 19:50: (study thread, not a manager run) added 133 rows from Coleweight, Feesh, Odin, SkyOcean and Skysoft; 14 are `skip` (automatic chat, menu clicks, auto sprint, ESP, auto requeue). Mod docs in docs/mods/.
- 2026-12-17 14:48: nothing to harvest (item-equipment #445, dungeon-simon #446, rift-crux #447, kuudra-health #448 still running). Filled the two idle slots: mine-treasure (#458; chat lines plus the existing chest block scan, no api or platform change) and perf-particles (#457; additive `RenderLimits.ParticleRules`, optional `BlockEffectsMixin` for block bursts and cracks, off by default; the study brief's conditional test against sources/ was removed before launch). Promoted rift-motes, kuudra-danger, dungeon-terminal-color to keep 10 next. 133 merged; next milestone at 135.
- 2026-12-17 14:50: batch PR #454 merged (slot locks #436 with additive slot-aware ItemGuard, player-slot overlays and an optional hotbar inject, manager fix forwarding the swap button; Garden plot costs #437; Blood room #438; Vanquisher #439; Diana boss info #440; distance limits #441 with additive RenderLimits.Distances; local gate 1922 JUnit tests + node tools + quest validation, GitHub CI green), then batch PR #455 (sea creature fights #449, Sky Mall #450; 1951 tests, CI green); 133 merged in all. Workers again left work uncommitted (manager committed); one customization.md conflict, both rows kept. Started item-equipment #445, dungeon-simon #446 (experimental BlockChanges/BlockUsed plus an optional ClientLevel mixin; worker must confirm the 26.4 method), rift-crux #447, kuudra-health #448 (4 running; two slots left for the next run, whose briefs were not studied in time). rift-crux and kuudra-health both edit platform EntityCapture (different methods): watch for a merge conflict. Promoted perf-particles, mine-treasure, fish-lootshare, fish-barn to keep 10 queued. Opened #452 (Sky Mall chat filter).
- 2026-12-17 14:05: batch PR #435 merged (slot labels #432, confirmation prompts #422, Ice Fill #423 with experimental read-only `Mobs.blockAbove`, Totem of Corruption #424, Diana counts and streaks #429, slayer rewards #430; local gate 1834 JUnit tests + node tools + quest validation, GitHub CI green); 125 merged in all. Workers again left work uncommitted (manager committed); four customization.md conflicts, both rows kept. Started item-slot-lock #436, farm-plot-cost #437, dungeon-blood #438, crimson-vanquisher #439, diana-mob-info #440, perf-distance #441 (6 running, one per module; briefs from six study agents). Promoted dungeon-simon, dungeon-terminal-lights, dungeon-livid, rift-crux, kuudra-health, qol-minion, nav-warp (high, M) to keep 10 queued.
- 2026-12-17 13:16: batch PR #426 merged (terminal order #414, SkyBlock XP #415, Diana rare #417, slayer records #416, auction comparison #413; 1749 tests + CI green). Started six workers: chat-confirm #422, dungeon-ice #423 (small read-only Mobs/BlockScan change), fish-totem #424, diana-mobs #429, slayer-rewards #430, item-slot-advanced #432. Queue table not refilled this run (usage limit).
One line per manager run: date and time (Marc's time), what landed, what started.

- 2026-12-17 13:10: landed hud-beacon (#408), slayer-void-heads (#407), hunt-box (#406; manager fixed the feature-local pattern compile, slot-mark refresh and its docs section), bz-order-history (#403), dungeon-trivia (#404), diana-markers (#405) in batch PR #419: local gate (full build with platform, 1679 JUnit tests, node tools, quest validation) and GitHub CI green; 114 merged in all. Started ah-compare #413, dungeon-terminal-order #414, chat-xp #415, slayer-personal-best #416, diana-rare #417 (5 running, one per module); mine-fossil #418 held because no public source for the fossil shapes could be fetched. Promoted diana-mobs, dungeon-ice, fish-totem, farm-plot-cost to keep 11 queued.
- 2026-12-17 12:32: landed hunt-critters (#395; experimental `Mobs.watchBodies`/`BodySeen` plus platform body capture), dungeon-starred (#399), diana-griffin (#400), rift-guide (#401) in batch PR #409: local gate (full build with platform, 1592 JUnit tests, node tools, quest validation) and GitHub CI green; 108 merged in all. Started hud-beacon #408, slayer-void-heads #407, hunt-box #406, bz-order-history #403, dungeon-trivia #404, diana-markers #405 (6 running, one per module). Diana brief changed by the manager to keep through-wall drawing off by default. Promoted item-slot-lock, ah-search, chat-xp, chat-confirm, slayer-personal-best, slayer-rewards to keep 11 queued.
- 2026-12-17 12:15: landed batch #396 (Spirit Leap, Crimson minibosses, storage previews, shards, Enigma Souls; merged this run), batch #398 (calculator, dungeon teammates, Voidgloom laser) and #402 (sack contents); 104 merged in all. Started hunt-critters #395, dungeon-starred #399, diana-griffin #400, rift-guide #401 (4 running; items rows wait one run so no two workers share a module).

- 2026-12-17 11:58: harvested dungeon-leap (#380), crimson-miniboss (#381), item-storage-preview (#379; experimental `MenuPanels.addHover` plus platform/item hover card), hunt-shards (#384) and rift-enigma (#382) into batch PR #396: local gate (full build with platform, 1481 JUnit tests, node tools 16, quest validation) and GitHub CI green (build, tools, link). **Not merged:** the merge command was refused by this session's permission check, so #396 waits for Marc to merge; issues stay open and worktrees stay until it is MERGED. Workers again left work uncommitted (manager committed); two customization.md conflicts, both rows kept. Started dungeon-teammates (#392) and item-sacks (#394) on worktrees branched from the #396 branch (they build on Spirit Leap and the hover api), slayer-void-laser (#393; small api/domain/platform riding read) from main; qol-calculator still running. hunt-critters (#395) brief written, held: it changes the same EntityCapture/MobState as the laser worker. Promoted hunt-box, dungeon-trivia, item-equipment to keep 10+ next. 95 merged (100 once #396 lands); next milestone at 103.
- 2026-12-17 11:35: landed item-protect-use (#371; `ItemsTest` lock loop now excludes the new `USE` action, which belongs to the consumable guard), dungeon-keys (#372), kuudra-supplies (#373), hunt-lasso (#374), nav-chat (#375), farm-plot (#376) in batch PR #387: local gate (full build with platform, 1414 JUnit tests, node tools 16, quest validation) and GitHub CI green (build, tools, link). Workers again left work uncommitted (manager committed). Started item-storage-preview (#379; experimental `MenuPanels.addHover` plus a hover card in platform/item MenuExtras: check `:platform:build`), dungeon-leap (#380; display only, no clicks), crimson-miniboss (#381), rift-enigma (#382; ships an empty own-data soul list, learns finds, no coordinates from other mods), qol-calculator (#383; experimental `api.text.TextInputs` plus Fabric screen-event hints in platform/chat, no mixin: check `:platform:build`), hunt-shards (#384): briefs from six study agents. Promoted item-slot-advanced, price-estimate, slayer-void-laser, dungeon-starred, diana-markers, rift-guide, hunt-critters (high, M) to keep 12 rows next. 95 merged; milestone; next at 103.
- 2026-12-17 11:15: landed mine-commission-route (#362), farm-speed (#360; experimental `Look`, `look()` and `walkSpeed()` reads), slayer-blaze-fire (#363), forage-beacon (#361; experimental api.world `Sounds`/`SoundHeard` on the existing sound mixin), item-cooldown (#365), chat-routing (#366; `ChatFilterCountsTest` expectation 24 to 48 for the new per-category destination options) in batch PR #377: local gate (full build with platform, 1319 JUnit tests, node tools 16, quest validation) and, for the first time since the billing block, GitHub CI green (build, tools, link). Workers again left work uncommitted (manager committed; a PowerShell BOM in one test file broke the first gate and was stripped). Started item-protect-use (#371; one api `ItemGuard.Action.USE` plus use callbacks in platform: check `:platform:build` at harvest), dungeon-keys (#372), kuudra-supplies (#373; two exact platform edits for invisible Giants: check `:platform:build`), hunt-lasso (#374), nav-chat (#375), farm-plot (#376): briefs from six study agents. Promoted nav-chat, farm-plot, qol-calculator, diana-griffin, crimson-miniboss, rift-enigma to keep 10 rows next. 89 merged; next milestone at 93.
- 2026-12-16 21:45: landed dungeon-blaze (#350), mine-gem-profit (#348), combat-health (#347), forage-sweep (#349), item-enchant (#345; adds experimental `Tooltips.rewriteLore` in api/core plus a tooltip splice in platform/item) in batch PR #356 (1161 JUnit tests), and hud-ping (#346; two optional read-only packet mixins with HookWatch, sends no packets) in batch PR #357 (1173 JUnit tests); both merged on the local gate (full build with platform, node tools 16, quest validation) because GitHub Actions still refuses every job for billing (checked: zero steps ran). Workers again left work uncommitted (manager committed; a stray platform/logs/latest.log was kept out). Started price-trade (#351), farm-bps (#352), dungeon-secret-personal (#353), perf-fishing (#354; additive api.render OtherHooks, no mixin), combat-damage (#355; new experimental api.world NameTagText plus an optional name-tag mixin): briefs from five study agents. Then landed farm-bps (#352), perf-fishing (#354; additive api.render OtherHooks, no mixin), combat-damage (#355; experimental api.world NameTagText plus one optional fail-open name-tag mixin), dungeon-secret-personal (#353) in batch PR #359 (1230 JUnit tests; one customization.md conflict, both rows kept), same local gate and same billing block. Then landed price-trade (#351) and hud-pickup-log (#358; InventoryWatch netting moved into a tested SlotNetting, additive ItemLost/InventoryShifted events) in batch PR #364 (1250 JUnit tests), same gate and billing block. Started farm-speed (#360; additive look/walk-speed reads on PlayerPosition), forage-beacon (#361; small api.world Sounds service on the existing sound mixin), mine-commission-route (#362), slayer-blaze-fire (#363), item-cooldown (#365), chat-routing (#366). 6 workers running at the end. Started hud-pickup-log (#358; splits InventoryWatch netting into a tested SlotNetting class and adds ItemLost/InventoryShifted events: check the six inventory-based features at harvest). Promoted forage-beacon, mine-commission-route, slayer-blaze-fire, ah-compare, chat-routing plus dungeon-keys, dungeon-leap, bz-order-history, kuudra-supplies, hunt-lasso, dungeon-teammates to keep 10 rows next. Merged the duplicated Dungeons rows in better-than.md into one.
- 2026-12-16 20:53: landed item-loadouts (#337), slayer-profit (#338), chat-categories (#339), fish-trophy-collection (#340), forage-hotf (#341) in batch PR #344, merged on the local gate (full build with platform; items 106, combat 123, everyday 125, fishing 75, foraging 37 tests, node tools 16, quest validation) because GitHub Actions still refuses every job for billing (no step ran). Workers again left work uncommitted (manager committed); one docs/customization.md conflict resolved by hand; removed a duplicated Foraging row in better-than.md. Started item-enchant (#345; additive api/core/platform tooltip lore-rewrite hook), hud-ping (#346; new network fact plus two optional platform mixins with HookWatch; sends nothing to the server, so exact ping without F3 waits on Marc's call about sending our own ping requests), combat-health (#347), mine-gem-profit (#348), forage-sweep (#349), dungeon-blaze (#350): 6 workers, briefs from study subagents. Promoted farm-bps, farm-speed, dungeon-secret-personal, perf-fishing (high, M) to keep 10+ queued. 71 merged; next milestone at 72.
- 2026-12-16 20:30: landed event-jerry (#332), mine-pity (#334), bz-quantity (#331; additive sign-suggestion list in api/core/platform item) in batch PR #342, and farm-pest-waypoints (#333) in batch PR #343; both merged on the local gate (full build with platform, 1024 and 1038 JUnit tests, node tools tests, quest validation) because GitHub Actions still refuses every job for billing (no step ran). Workers again left work uncommitted (manager committed). Started item-loadouts (#337; menu clicks and keybinds need an api change, listed as not in this run), slayer-profit (#338), chat-categories (#339), fish-trophy-collection (#340; brief notes a possible FishingProfit trophy id bug), forage-hotf (#341): 5 workers, briefs from study subagents. Promoted combat-health, mine-gem-profit, forage-sweep (high, M) to keep 10+ queued. 66 merged; next milestone at 72.
- 2026-12-16 20:20: landed ah-undercut (#302), hud-cooldowns (#308), farm-best-crop (#313), fish-clutter (#312), mine-nucleus (#314), kuudra-poison (#319), item-wiki (#318), dungeon-terminal-text (#324), forage-rate (#323), chat-autocomplete (#325) in batch PR #335 (one conflict in prices.md, both sides kept), and slayer-void-glyph (#329) in batch PR #336 after a clean rebase. First run under the batch-PR playbook: GitHub Actions still refuses every job (billing), so each batch merged on the local gate (full build with platform, 971 and 984 JUnit tests, node tools tests, quest validation); the refused GitHub checks ran no step. Old single PRs #317 #320 #321 #322 #326 #327 #328 closed as superseded. Started bz-quantity (#331; small additive sign-suggestion change in platform/item), event-jerry (#332), farm-pest-waypoints (#333; through-walls plot markers default off), mine-pity (#334). Workers again left work uncommitted (manager committed). Promoted item-cooldown, hud-pickup-log, item-protect-use, item-storage-preview, chat-categories, item-sacks (high, M) to keep 10+ queued.
- 2026-12-16 19:52: nothing landed: GitHub Actions still refuses every job (billing/spending limit). Harvested item-wiki (PR #328; full build with platform green locally). Started slayer-void-glyph (#329; brief from a study agent, adds a polling block read in platform, no mixin, and folds in Nukekubi skulls). 4 workers running; 7 PRs (#317 #320 #321 #322 #326 #327 #328) wait for CI. Queue still has 10+ rows.
- 2026-12-16 19:45: nothing landed: GitHub Actions still refuses every job (billing/spending limit), so no PR can get green CI. Harvested mine-nucleus (PR #326) and kuudra-poison (PR #327; docs conflict in combat-fishing.md, both sides kept), both built green locally and wait for CI with #317, #320, #321, #322. Started dungeon-terminal-text (#324; small glint flag in platform capture), forage-rate (#323), chat-autocomplete (#325; optional chat suggestion mixin); item-wiki still running. Kept to 4 workers so the pile of unmerged PRs stays small. Promoted slayer-profit, price-trade, hud-ping.

- 2026-12-16 19:40: landed hud-effects (#296), slayer-mini-highlight (#297), mine-corpse-profit (#298; CI caught the missing game-state.md rows for the corpse patterns, fixed), item-rarity (#299), fish-highlight (#300), hoppity-tower (#307), farm-spray (#309), forage-tree (#310, new features/foraging module), dungeon-tictactoe (#311), slayer-level (#316): ten merges, each after a rebase and fresh green CI. Started hoppity-tower, farm-spray, forage-tree, dungeon-tictactoe, slayer-level, ah-undercut, hud-cooldowns, fish-clutter, farm-best-crop, mine-nucleus, kuudra-poison, item-wiki (briefs studied by subagents). **Blocked:** from about 19:33 GitHub Actions refuses to start jobs ("recent account payments have failed or your spending limit needs to be increased"), so PRs #317, #320, #321 and #322 wait for CI; nothing merged without it. Workers again left work uncommitted (manager committed). Promoted farm-pest-waypoints, mine-pity, dungeon-terminal-text, slayer-void-glyph.

- 2026-12-16 18:58: landed bz-sell-method (#288), mine-commission-target (#289), chat-copy (#290), combat-boss-timers (#291), one at a time with a rebase and fresh CI before each merge (all rebases clean). Workers again left work uncommitted (manager committed). Started slayer-mini-highlight (#293), fish-highlight (#294), mine-corpse-profit (#295), item-rarity (#292; brief amended: no edits under platform/ui, overlap with the menu look decided from the `appearance.style.rarity_tint` setting); hud-effects (#283) still running, so 5 workers (hoppity-tower waits, shares everyday). fish-highlight's first launch failed at once when started in the same second as another worker; relaunched alone. Promoted forage-tree, item-enchant, chat-autocomplete (high, M) to keep 10 queued.
- 2026-12-16 18:22: landed fish-species (#277), item-quick-craft (#278), slayer-blaze-attune (#279), rift-time (#280), hud-magical-power (#281), farm-tool (#282), one at a time with a rebase and fresh CI before each merge; conflicts in prices.md, architecture.md and ActionBarState (both sides kept). Workers again left work uncommitted (manager committed). Started bz-sell-method (#284), mine-commission-target (#285), chat-copy (#286, platform/chat, not platform/ui), combat-boss-timers (#287), hud-effects (#283, after #281 merged); 5 workers, since the sixth brief (hoppity-tower, written, in everyday) would share a module with hud-effects. Promoted hud-cooldowns, fish-highlight, slayer-mini-highlight, forage-rate (high, M) to keep 10 queued.
- 2026-12-16 18:02: landed dungeon-three-weirdos (#265), chat-channel (#266, adds a one-line chat-open signal in HudHost, no styling), fish-bite-sound (#267), chat-sacks (#268); combat-deployables (#269) and mine-metal (#270) after rebases that hit GameSession, SkyblockUltimateClient and FactCodecTest conflicts (both sides kept; one botched resolution caught by CI and fixed). Workers again left work uncommitted (manager committed). Started fish-species (#276), item-quick-craft (#272), slayer-blaze-attune (#275), rift-time (#274), hud-magical-power (#271), farm-tool (#273), one per module; briefs from six parallel study agents. Promoted mine-commission-target, bz-quantity, item-loadouts (high, S/M) to keep 10 queued.
- 2026-12-16 17:42: landed slayer-kills-left (#253), dungeon-special (#254), hud-bits (#255), price-essence (#257), farm-composter-cost (#256), mine-compass (#258); workers left work uncommitted (manager committed). Doc conflicts now auto-merged with a local union driver for better-than.md and game-state.md, then duplicate rows removed by hand (Slayers, Fishing, Mining, Dungeons). Started chat-channel (#259), chat-sacks (#260), combat-deployables (#261), fish-bite-sound (#262), dungeon-three-weirdos (#263), mine-metal (#264), one per module. Promoted farm-tool, rift-time, hoppity-tower, item-wiki, chat-copy (high, S/M, own modules or small) to keep 11 queued.
- 2026-12-16 17:22: landed ah-outbid (#242), item-protect-sell (#243), mine-hotm-cost (#245); fish-bait (#252; first PR #244 closed when its branch was removed before a game-state.md conflict was fixed). Doc conflicts on every rebase resolved by hand (everyday, game-state, better-than). Slots now 6: started hud-bits (#246), price-essence (#247), slayer-kills-left (#248), farm-composter-cost (#249), dungeon-special (#250), mine-compass (#251), one per feature module; briefs from six parallel study agents. Promoted fish-bite-sound, item-rarity, ah-undercut (high, S) to keep 10 queued.
- 2026-12-16 16:09: landed hud-quiver (#238), item-pet-xp (#239), dungeon-splits (#240); combat-zealots (#241, rebased after a better-than.md conflict). Workers again left work uncommitted (manager committed). Started ah-outbid (#234), item-protect-sell (#235), fish-bait (#236), mine-hotm-cost (#237): one per feature module, so hud-bits and chat-channel (everyday) wait. Promoted slayer-kills-left and combat-deployables (high, S/M, outside everyday/items) to keep 10+ queued.
- 2026-12-16 15:10: landed slayer-spawn-soon (#230), mine-hotm (#231), farm-visitor-value (#232), hud-mayor (#233); workers again left work uncommitted (manager committed and rebased; better-than.md conflicts merged by hand). Started hud-quiver (#226), item-pet-xp (#227, kept out of features/everyday), dungeon-splits (#228), combat-zealots (#229). Promoted hud-magical-power, price-essence, item-quick-craft, bz-sell-method (high value, S/M, no overhaul work) to keep 10 rows queued; ah-outbid waits so two workers never share features/everyday.
- 2026-12-16 14:10: landed mine-cold (#222), farm-milestones (#223), item-fuel (#224), dungeon-croesus (#225); workers again left changes uncommitted, manager committed them; review builds needed --no-daemon (a Gradle daemon started in the Codex sandbox cannot write the worktrees). Started hud-mayor (#218), slayer-spawn-soon (#219), mine-hotm (#221), farm-visitor-value (#220). Promoted hud-bits, chat-channel, chat-sacks (high value, S/M, no overhaul or platform UI work) to keep 10 rows queued.
- 2026-12-16 13:10: landed slayer-rng (#211), hud-pet (#213), fish-profit (#212); value ids renamed to snake_case on review. farm-milestones conflicted with round 5 Garden changes: fix run started. Started mine-cold (#214), item-fuel (#215), dungeon-croesus (#216). hud-effects moved to the end of the queue (round 5 overhaul just touched potion effects).
- 2026-12-16 12:55: started Codex on hud-pet (#202), fish-profit (#203), slayer-rng (#204), farm-milestones (#205).
- 2026-12-16: backlog written from the first audit: 67 done, 63 partial, 354 missing.

## Backlog by area


### Everyday/HUD

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| hud-clock | SkyBlock date and time | SH/SB | done | high | S | done | Calculated locally without relying on scoreboard updates. |
| hud-event-timers | Upcoming event countdowns | SH/SB | done | high | S | done | Configurable reminders and event triggers. |
| hud-coin-rate | Session coins and coins per hour | SH | done | high | S | done | Tracks purse changes separately per profile. |
| hud-skill-xp | Skill XP rates and level ETA | SH/SB | done | high | S | done | Tracks individual skills from action-bar gains. |
| hud-stat-bars | Health, mana and defence bars | SB | done | high | S | done | Falls back to vanilla when readings expire. |
| hud-extra-stats | Speed, oxygen, vitality and absorption bars | SB | done | med | M | done | PR #648 (#637). Card stays away for speed alone (`speed_always`). |
| hud-scoreboard | Fully customizable scoreboard | SH | partial | high | M | todo | Existing sidebar styling lacks complete content selection and reordering. |
| hud-tab-widgets | Turn tab sections into HUD widgets | SH/SB | partial | high | L | todo | Several dedicated readers exist. Arbitrary tab sections remain unsupported. |
| hud-tab-layout | Compact customizable player list | SH/SB | partial | high | M | todo | Styled tab list lacks SB's configurable widget layout. |
| hud-tab-secondary | Secondary HUD layer on key hold | SB | partial | med | M | todo | Existing expanded HUD reveals details without a separate configurable layout. |
| hud-island-layout | Different HUD layouts per island | SB | done | high | S | done | Existing layout system supports island-specific arrangements. |
| hud-vanilla-position | Reposition vanilla HUD elements | SH/SB | partial | med | M | todo | Custom widget placement exceeds current vanilla element controls. |
| hud-pet | Active pet, level and XP | SH/SB | missing | high | M | done | PR #213 (#202). Needs a levelling and Autopet recording. Beyond this: docs/mods/Skysoft.md. |
| hud-effects | Active potion effects and expiry warnings | SH/SB | missing | high | M | done | PR #296 (#283). everyday.effects; needs recording. Beyond this: docs/mods/CW.md. |
| hud-cookie | Booster Cookie remaining time | SH/SB | done | high | S | done | Existing Cookie and Bits panel reads tab information. |
| hud-bits | Available Bits and earning status | SH/SB | partial | high | S | done | PR #255 (#246). Labelled estimates, self-calibrating Bits per Cookie, play-hours left. Needs recording. |
| hud-quiver | Arrow quantity and low-quiver warnings | SH/SB | missing | high | M | done | PR #238 (#226). Slot 9 lore as truth, rolling rate, minutes left, refill hysteresis, quiver.low trigger. Needs recording. |
| hud-legion | Nearby Legion and Bobbin' Time bonuses | SH/SBO | missing | med | M | done | #560, PR #569; needs recording (NPC filter, Bobbin' Time rate). Adds experimental armor values, real/NPC body variant and bobber capture. |
| hud-pickup-log | Recent item pickups and quantities | SB/SBO | missing | high | M | done | #358, PR #364; needs recording. Requires reliable inventory-difference tracking. |
| hud-cooldowns | Item ability cooldown panel | SH/SB | partial | high | M | done | #308, PR #335 (batch, local gate). Needs recording. |
| hud-mayor | Mayor perks and election progress | SH/SB | missing | high | M | done | PR #233 (#218). Needs a recording of the Election tab and the Jerry Calendar. |
| hud-fire-sale | Upcoming Fire Sale information | SB | missing | low | S | todo | Dedicated tab widget. |
| hud-beacon | Beacon power and fuel remaining | SH | missing | med | S | done | #408, merged in batch PR #419 (2026-12-17). Needs recording. |
| hud-ping | Connection ping and server TPS | SH/SBO | missing | high | M | done | #346, PR #357; needs recording. Distinguish network delay from server slowdown. |
| hud-restart | Server restart warning | SH | done | high | S | done | Built-in title, sound and rule trigger. |
| hud-magical-power | Current Magical Power display | SH/SB | missing | high | M | done | #271, PR #281. Needs recording. Combine with accessory and tuning information. |
| hud-weather | Weather forecast, timers and alerts per island | Feesh/SO | missing | med | M | done | PR #486 (#478). `everyday.weather`: forecast by source, alerts, warp as chat-field hint. Needs recording. |
| hud-sack-pins | Pinned sack item counts | SO/SS | missing | med | S | done | #490, PR #495. Done 2026-12-17. Needs recording. `items.sack_pins`; pins via text setting. Player picks items from item-sacks data; live counts, flash on [Sacks] changes. Promoted 2026-12-17 15:27 to keep 10 queued. |
| hud-queue | Server queue position and wait estimate | SO | missing | low | S | todo | Estimate from the rate of position changes in the queue title. |
| hud-timer | Manual stopwatch and countdown widgets | CW | missing | med | S | done | #497, PR #518; needs recording. `everyday.timers`; three slots, card click, settings and trigger control (features cannot register /sbu commands yet). Command-driven start, pause, reset; title at zero; optional personal best per named timer. Promoted 2026-12-17 15:40 to keep 10 queued. |
| hud-sb-level | SkyBlock Level progress on the vanilla XP bar | SS | missing | med | S | done | #492, PR #495. Done 2026-12-17. Needs recording. `everyday.skyblock_level_bar`, widget docked by the XP bar (no vanilla-bar override api). Reuse the chat-xp reader; fall back to vanilla XP when unknown. Promoted 2026-12-17 15:40 to keep 10 queued. |
| hud-party | Party roster HUD with lootshare marks | SS | missing | med | M | done | #565, PR #572 (batch; experimental party api from the Mod API packet). Needs recording. |
| hud-full-inv | Full inventory warning at a chosen empty-slot count | SS | missing | med | S | done | PR #524 (#515), merged 2026-12-17. Title and sound with hysteresis; ignore sack-bound pickups. Promoted 2026-12-17 15:27 to keep 10 queued. |
| hud-inventory | Inventory, armor and equipment as a HUD element | SS | missing | low | M | todo | Read-only display through the Hud service. |
| hud-real-time | Local real-time clock | SS | missing | low | S | todo | Simple widget. |

### Chat

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| chat-rules | Custom message matching and conditions | SB | done | high | S | done | Existing rules can use additional tracked values as conditions. |
| chat-hide | Hide matching messages | SH/SB/SBO | done | high | S | done | Hidden messages still reach other feature readers. |
| chat-replace | Replace matching chat messages | SB | done | high | S | done | User-defined replacement rules exist. |
| chat-categories | Preset spam filter categories | SH/SB/SBO | partial | high | M | done | #339, PR #344. Needs recording. Seven categories implemented. Rivals cover substantially more message types. Beyond this: docs/mods/SkyOcean.md. |
| chat-routing | Redirect messages to action bar or toast | SB | partial | high | M | done | PR #377. Existing announcements and sounds lack all SB output destinations. |
| chat-format | Customize rank, emblem and name formatting | SH | missing | med | M | todo | Reorder or hide individual player-message components. |
| chat-copy | Copy messages with right-click | SH | missing | high | S | done | PR #290. Right-click copy with Shift/Ctrl/Alt variants (platform/chat, optional mixin); needs live check. |
| chat-channel | Show current chat channel | SH | missing | high | S | done | PR #266 (#259); needs recording. Reduce accidental messages in the wrong channel. |
| chat-compact | Compact potion, bestiary and currency messages | SH | partial | med | M | done | #594, merged in batch PR #599 (2026-12-17). Needs recording (bestiary milestone and player line UNVERIFIED). Promoted 2026-12-17 21:00 to keep 10 queued. Replacement rules exist without dedicated formatting presets. |
| chat-sacks | Compact sack changes and show value | SH/SB/SBO | missing | high | M | done | PR #268 (#260); needs recording. Aggregate additions and removals with market prices. |
| chat-xp | Show SkyBlock XP gains in chat | SH/SB | missing | med | S | done | PR #426. #415. Worker started 2026-12-17 13:10. |
| chat-bits | Report Bits gained | SH | missing | low | S | todo | Existing balance reader could supply changes. |
| chat-rare-drop | Rare-drop titles and sounds | SH/SBO | done | high | S | done | Built-in alerts expose triggers for custom behavior. |
| chat-drop-custom | Personalized rare-drop announcements | SBO | partial | med | M | done | PR #592 (#576). #576, started 2026-12-17 21:18. Promoted 2026-12-17 20:30 to keep 10 queued. Rules exist; add drop placeholders and historical statistics. |
| drops-collection-log | Collection log of every rare drop with kill counts and unlock banners | RDT (Rare Drops Tracker) | missing | high | L | marc | Built by hand for Marc (2026-12-19, docs/collection-log.md): 542 slots in 39 sources from the NEU drop tables, kill counts from our triggers, reward-chest loot, a Discovered tab for everything else, banner, `/sbu log` screen. Needs a live recording. |
| chat-translate | Translate incoming chat | SH | missing | low | M | todo | Requires optional external translation service and privacy controls. |
| chat-autocomplete | SkyBlock command autocomplete | SB | missing | high | M | done | #325, PR #335 (batch, local gate). Needs recording. |
| chat-confirm | Highlight confirmation prompts | SB | missing | med | S | done | PR #435 (#422). |
| chat-todos | Personal SkyBlock task list | SH | missing | med | M | done | #627, PR #628; needs recording. Persistent checklists with reusable task templates. |
| chat-profile-icons | Ironman, Bingo and Stranded icons beside player names | SO/SS | missing | med | S | done | #609, PR #622 (adds experimental ChatFilter.Insert; needs recording: Stranded tab look, Bingo colours). Promoted 2026-12-17 22:35 to keep 10 queued. From tab or name data the client already has; local display only. |
| chat-bridge | Guild Discord-bridge message formatting | SO | missing | med | S | done | #553, PR #555. Default style keeps the Guild > prefix so chat tabs still sort it. |
| chat-sack-watch | Alert when chosen sack items are gained | SO | partial | med | S | done | PR #543 (#538). Chosen-item alerts, milestones, stored-total thresholds, stall warning. |
| chat-prefix-icons | Compact icon prefixes for Party, Guild, Friend, Co-op and NPC | SO | missing | low | S | todo | Keep the original text for copying. |
| chat-markdown | Markdown styling in chat | SO | missing | low | S | todo | Bold, italic, strike in displayed messages only. |
| chat-timestamps | Timestamps beside chat messages | SS | missing | low | S | todo | Format choice; off by default. |
| chat-peek | Expand chat while a key is held | SS | missing | low | S | todo | Full history height without opening chat. |
| chat-history | Longer chat history kept across restarts | SS | missing | med | S | done | #604, PR #613 (2026-12-17 22:55; needs recording). #604, started 2026-12-17 22:21 (domain chat history store + optional platform mixin, client game test). Configurable limit; persisted locally. Promoted 2026-12-17 19:10 to keep 10 queued. |
| chat-repeat | Merge repeated messages into one line with a count | SS | missing | med | S | done | #547, PR #554 (2026-12-17). Non-adjacent repeats through the filter api; overhaul ChatStyle keeps the adjacent merge. |
| chat-smooth | Animated new messages and chat opening | SS | missing | low | S | todo | Fits the UI rule "animate instead of jump"; check the overhaul chat first. |

### Items & inventory

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| item-search | Search inventory and open menus | SB | done | high | S | done | Supports exclusions, item IDs, reforges and price comparisons. Beyond this: docs/mods/SkyOcean.md. |
| item-slot-basic | Stars, pets, books, potions and minion labels | SH/SB | done | high | S | done | Existing slot overlay covers common item types. |
| item-slot-advanced | Specialized slot labels | SH/SB | partial | high | M | done | PR #435 (#432). |
| item-rarity | Rarity-colored item backgrounds | SB | missing | high | S | done | PR #299 (#292). Slot background layer with optional platform hooks; needs recording. |
| item-protect-drop | Protect valuable items from dropping | SH/SB | done | high | S | done | Value and rarity thresholds with deliberate second-drop confirmation. Beyond this: docs/mods/Skysoft.md. |
| item-protect-sell | Prevent accidental NPC sales | SH/SB | missing | high | M | done | PR #243. Value and rarity auto-protection, slot locks, sell-all and salvage, priced confirm. Needs recording. |
| item-protect-use | Protect valuable consumables | SB | missing | high | M | done | #371, PR #387; needs recording. Separate safeguards for expensive single-use items. |
| item-slot-lock | Lock inventory and hotbar slots | SB | missing | high | M | done | #436, PR #454. Needs recording. |
| item-enchant | Colored and compact enchantment lore | SH/SB | missing | high | M | done | #345, PR #356; needs recording. Distinguish ultimate, maximum and underleveled enchants. |
| item-anvil | Anvil combining assistant | SH/SB | missing | med | M | done | PR #614. #610, started 2026-12-17 22:52. Promoted 2026-12-17 20:30 to keep 10 queued. Show compatible books and resulting enchantment levels. Beyond this: docs/mods/SkyOcean.md. |
| item-reforge | Reforge recommendations and requirements | SH | done | med | M | done | PR #648 (#631). Fandom reforge table, no NEU data. |
| item-power-stones | Power Stone guide and favorites | SH/SB | missing | med | M | done | PR #636 (#626). Maxwell power comparison, focus ranking, guide prices; needs recording. |
| item-tuning | Accessory tuning point overview | SH/SB | missing | med | M | done | #587, merged in batch PR #599 (2026-12-17). Two Thaumaturgy lore lines UNVERIFIED, needs recording. Promoted 2026-12-17 20:30 to keep 10 queued. Show assigned and unspent tuning points. |
| item-accessories | Missing accessory and upgrade helper | SB | missing | high | L | todo | Prioritize affordable Magical Power improvements. Beyond this: docs/mods/SkyOcean.md. |
| item-pet-xp | Pet XP and level progress tooltip | SH | missing | high | S | done | PR #239 (#227). Shared api PetLeveling; next level, to max, overflow, active-pet XP/h and ETA. Needs in-game check. |
| item-dungeon-quality | Dungeon item quality percentage | SH/SB | missing | med | S | done | #541, PR #549 (batch, local gate + CI). Needs recording (Croesus/AH data, starring). |
| item-obtained | Obtained date and item age | SB | missing | low | S | todo | Convert item timestamps into readable dates. |
| item-exotic | Original and exotic armor colors | SH/SB | missing | low | M | todo | Detect unusual colors and display exact hex values. |
| item-evolving | Evolving item and stacking enchant progress | SH/SB | missing | med | M | done | #615, merged in PR #623 (2026-12-17 23:58), started 2026-12-17 23:13. Promoted 2026-12-17 21:00 to keep 10 queued. Show remaining actions and expected completion. |
| item-cooldown | Ability cooldown directly on item slots | SH/SB | missing | high | M | done | PR #377. Uses item-specific ability timings. Beyond this: docs/mods/CW.md. |
| item-fuel | Drill fuel and Pickonimbus durability | SB | missing | high | S | done | PR #224 (#215). Vanilla bars through an optional ItemStack hook, separate switches, warnings. Needs recording. |
| item-storage | Unified storage browser | SB | missing | high | L | todo | Cached backpack and Ender Chest pages with cross-page search. Beyond this: docs/mods/SkyOcean.md, docs/mods/Skysoft.md. |
| item-storage-preview | Backpack and Ender Chest hover previews | SB | missing | high | M | done | PR #396. Experimental MenuPanels.addHover; needs recording. |
| item-compactor | Compactor and deletor content previews | SB | missing | med | M | done | PR #655 (#642). Compactor on/off flag shows as unknown until recorded. Needs recording. |
| item-equipment | Equipment slots alongside inventory | SB | missing | high | M | done | #445. Done 2026-12-17, PR #461. Needs recording. |
| item-wardrobe | Improved wardrobe interface | SH/SB | missing | high | L | todo | Clear set previews, active state and page navigation. |
| item-loadouts | Wardrobe and loadout shortcuts | SH/SB/SBO | missing | high | S | done | #337, PR #344. Needs recording. User-initiated shortcuts to relevant menus. |
| item-crafting | Improved crafting interface | SB | missing | med | L | todo | Clear ingredient requirements and recipe selection. |
| item-recipes | Searchable SkyBlock recipe book | SB | missing | high | L | todo | Includes forging, NPC purchases and Kat upgrades. Beyond this: docs/mods/Skysoft.md. |
| item-recipe-integration | REI and JEI recipe integration | SB | missing | med | M | todo | Depends on normalized recipe data. |
| item-wand-preview | Builder's Wand placement preview | SB | missing | med | M | todo | Show intended placement area before use. |
| item-sacks | Sack contents and capacity overview | SH/SB | partial | high | M | done | PR #402. Needs recording (menus, capacity). |
| item-supercraft | Supercraft ingredient reminders and presets | SH/SB | missing | med | M | todo | Show saved recipes, missing materials and prerequisites. Beyond this: docs/mods/Skysoft.md. |
| item-quick-craft | Quick Craft confirmation | SH | missing | high | S | done | #272, PR #278. Needs recording. Prevent expensive accidental crafting selections. |
| item-menu-focus | Dim irrelevant or unavailable menu items | SH | partial | med | M | todo | Search dims nonmatches. Missing context-aware menu rules. |
| item-museum | Museum donation status and missing items | SH/SB | missing | high | L | todo | Cache donated items and identify eligible inventory contents. |
| item-experiment-pairs | Superpairs memory display | SH/SB | missing | med | M | done | #559, PR #569; needs recording. Letters on hidden cards (no slot item-substitution api yet). |
| item-experiment-chrono | Chronomatron sequence display | SH/SB | missing | med | M | done | PR #662 (#649). `items.chronomatron`. Needs recording. |
| item-experiment-ultra | Ultrasequencer number display | SH/SB | missing | med | M | done | #669, [PR #671](https://github.com/Maltenn/SkyblockUltimate/pull/671), merged 2026-12-18 02:51. Needs recording. |
| item-experiment-profit | Experiment profits and dry streaks | SH | missing | med | M | done | #566, PR #572 (batch). Needs recording. |
| item-custom-look | Local item names, models and glint | SB | missing | low | L | todo | Per-item cosmetic overrides. |
| item-dyes | Custom armor dyes, trims and head textures | SB | missing | low | L | todo | Includes animated cosmetic options. Beyond this: docs/mods/SkyOcean.md. |
| item-wiki | Open hovered item on a wiki | SB | missing | high | S | done | #318, PR #335 (batch, local gate). Needs recording. |
| item-modified-mark | Mark tooltip lines and items the mod changed | SO | missing | med | S | next | Promoted 2026-12-17 21:40 to keep 10 queued. Subtle marker plus hover note; builds trust and helps bug reports. Brief ready (G:\sbu-manager\briefs\item-modified-mark.md); touches core `TooltipRegistry` and platform `ItemHooks`, so do not run it beside ah-history-link or price-ironman. |
| item-lore-drill | Compact drill part lines in lore | SO | missing | low | S | todo | Engine, fuel tank and upgrade module on one line each. |
| item-midas | Midas weapon bid breakdown | SO | missing | low | S | todo | Original bid and added coins in the tooltip. |
| item-pet-candy | Pet candy used on max-level pets | SO | missing | low | S | todo | Hypixel hides the line at level 100; matters for value. |
| item-egg-walk | Prehistoric Egg blocks walked | SO | missing | low | S | todo | Progress toward hatching in the tooltip. |
| item-supercraft-max | Maximum Supercraft amount in recipe menus | CW | missing | med | S | done | PR #584 (2026-12-17). Max crafts, limit, shortfall and Bazaar cost before clicking; needs recording. |
| item-tooltip-scroll | Scroll and move oversized tooltips | SS | missing | med | S | todo | Wheel and keys; start at top; reset on unhover. |
| item-gui-scale | Separate inventory and tooltip GUI scale | SS | missing | med | S | todo | Optional. |
| item-smooth-swap | Animate item movement inside menus | SS | missing | low | M | todo | Visual only; must never delay the real slot state. |
| item-head-size | Resize player-head item icons | SS | missing | low | S | todo | Cosmetic slot render option. |
| item-slot-bind | Bound slot pairs swapped by shift-click | SS | missing | med | M | skip | Replaces a vanilla shift-click with a synthetic swap: changes a vanilla inventory interaction (Hypixel 2021 QoL post). |

### Prices & bazaar/AH

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| price-npc | NPC sell price | SH/SB/SBO | done | high | S | done | Includes individual and full-stack values. |
| price-bazaar | Bazaar instant-buy and instant-sell values | SH/SB/SBO | done | high | S | done | Existing market tooltips support stack totals. |
| price-bin | Lowest auction BIN | SH/SB/SBO | done | high | S | done | Available in item tooltips and valuation services. |
| price-history | One-day and three-day BIN reference | SB | done | high | S | done | Uses historical medians to reduce manipulation impact. |
| price-estimate | Estimated upgraded item value | SH/SB | partial | high | M | done | #462. Done 2026-12-17, PR #471. Upgrades, enchant pricing and Shift breakdown (stars and essence were #257). Needs recording. |
| price-craft | Recipe-based crafting cost | SH/SB | missing | high | L | todo | Requires complete recipe graph and reliable ingredient pricing. Beyond this: docs/mods/SkyOcean.md. |
| price-essence | Essence costs and upgrade valuation | SH/SB | missing | high | M | done | PR #257 (#247). Official upgrade and prestige costs, next-star and shortage tooltips, essence shop panel. Needs recording. |
| price-george | George pet sale price | SB | missing | med | S | done | PR #564 (#552), merged 2026-12-17. Needs a live recording for its unverified text. |
| price-chest | Chest and storage value totals | SH/SB | done | high | S | done | Combines duplicate items and lists largest contributors. |
| price-sack | Sack contents value | SH | done | high | S | done | Supported through menu valuation. |
| price-trade | Compare both sides of a player trade | SH | missing | high | M | done | #351, PR #364; needs recording. Include unknown-price warnings and upgraded item valuation. |
| price-bits | Coins earned per Bit | SH/SB | done | high | S | done | Existing Bits shop tooltips compare market values. |
| price-ironman | NPC-only valuation mode | SBO | partial | med | S | next | Promoted 2026-12-17 22:25 to keep 10 queued. NPC prices exist without a unified Ironman valuation preference. Brief ready (G:\sbu-manager\briefs\price-ironman.md); touches api, core and five feature modules, so start it without workers on items, everyday, dungeons, garden or combat. |
| bz-orders | Filled, outbid and undercut order highlights | SH/SB | done | high | S | done | Existing order menu colors and explanation tooltips. |
| bz-order-history | Persistent Bazaar order monitoring | SB | partial | high | M | done | #403, merged in batch PR #419 (2026-12-17). Needs recording. Beyond this: docs/mods/Skysoft.md. |
| bz-sell-method | Compare instant sale, offer and NPC sale | SH | partial | high | M | done | PR #288. Tooltip and Bazaar panel recommend instant sale, offer or NPC after tax; needs recording. |
| bz-quantity | Quick quantities and affordable maximum | SB | missing | high | S | done | PR #342 (#331). Needs recording. Calculate valid amounts using available purse and inventory space. |
| bz-reorder | Recover canceled order details | SH/SB | missing | med | M | done | PR #670 (#656). `items.bazaar_reorder`. Needs recording. |
| bz-limit | Daily Bazaar purchase limit tracker | SH | missing | med | M | next | Promoted 2026-12-17 21:00 to keep 10 queued. Track observed spending and reset time. Brief ready (G:\sbu-manager\briefs\bz-limit.md). |
| bz-materials | Shopping list for crafting materials | SH | missing | high | L | todo | Expand recipes into purchasable ingredients and quantities. Beyond this: docs/mods/SkyOcean.md, docs/mods/Skysoft.md. |
| bz-refresh | Bazaar price refresh countdown | SH | missing | low | S | todo | Show age and expected next refresh. |
| ah-browser | Improved auction browser and filters | SB | missing | high | L | todo | Rich listing cards with sorting and market comparisons. |
| ah-search | Search overlay and saved searches | SB | partial | high | M | done | PR #479 (#472). Saved and recent searches, shorthand, lowest BIN hints; vanilla sign kept. Needs recording. |
| ah-compare | Highlight overpriced and underpriced listings | SH | partial | high | M | done | PR #426. #413. Worker started 2026-12-17 13:10. |
| ah-outbid | Auction outbid notifications | SH | missing | high | S | done | PR #242. Item, bidder and increase, estimated top bid vs lowest BIN, dedupe, leading reminders, Bids card. Needs recording. |
| ah-undercut | Suggested listing price and copy button | SH/SB | missing | high | S | done | #302, PR #335 (batch, local gate). Needs recording. |
| ah-history-link | Open external auction history | SH | missing | med | S | next | Promoted 2026-12-17 22:55 to keep 10 queued. Direct Coflnet lookup for selected item. Brief ready (G:\sbu-manager\briefs\ah-history-link.md); adds a key in platform `ItemKeys`, needs the client game test. |
| ah-dark | Dark Auction results and winning bids | SH | missing | low | S | todo | Record winning items and prices. |
| price-pet-leveling | Pet leveling profit (level 1 to 100) | Feesh | missing | med | S | done | PR #590 (#580). #580, started 2026-12-17 21:10; shows no profit until level-split pet prices land in the data repo (#585). Buy price of a level 1 pet, value at 100, difference per pet; reuse pet XP tables. Promoted 2026-12-17 18:30 to keep 10 queued. |
| price-npc-shops | NPC shop resale profit (Fear Mongerer, Junker Joel, Terry) | Feesh | missing | med | S | done | #603, PR #613 (2026-12-17 22:55; needs recording). #603, started 2026-12-17 22:24. Promoted 2026-12-17 18:55 to keep 10 queued. Shop price against Bazaar/BIN per item, in the shop menu. |
| bz-fill-estimate | Estimate order fill without opening the Bazaar | SS | missing | high | M | done | #498, PR #518; needs recording. `items.bazaar_fill`; built on order watch data and top price (Prices has no order-book depth yet). Promoted 2026-12-17 15:55 to keep 10 queued. Keyless Bazaar summary depth, not a third-party server; show range and age; correct from the real order menu. |
| bz-flip | Bazaar flipping invested coins and profit | SS | missing | med | M | todo | Session and total, built on bz-order-history, tax included. |
| bz-graph | Bazaar price history and order depth charts | SS | missing | med | M | todo | Depth from the keyless summary; history from our own data repo sampling. |

### Slayers

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| slayer-quest | Current boss, tier and spawn progress | SH/SB | done | high | S | done | Sidebar-based quest tracking needs live confirmation. |
| slayer-level | XP remaining to next Slayer level | SB | missing | high | M | done | PR #316 (#306). combat.slayer_level; needs recording. |
| slayer-kills-left | Kills remaining before boss spawn | SH | partial | high | S | done | PR #253 (#248). Per-mob XP learned from own kills, persisted per profile, feeds ETA and spawn-soon. Needs recording. |
| slayer-spawn-soon | Warn shortly before spawning | SH | missing | high | S | done | PR #230 (#219). Needs a recording of the slayer sidebar progress. |
| slayer-spawn | Boss spawn title and sound | SH/SB | done | high | S | done | Dedicated alert and trigger. |
| slayer-boss | Highlight own active boss | SH/SB | done | high | S | done | Visible-only outline avoids confusing nearby bosses. |
| slayer-health | Boss HP and remaining fight time | SH/SB | done | high | S | done | Reads visible boss information. |
| slayer-dps | Boss DPS and estimated kill time | SH | done | high | S | done | Resets damage estimates after healing or phase changes. |
| slayer-miniboss | Named miniboss spawn alerts | SH/SB | done | high | S | done | Dedicated title and sound per detected miniboss. |
| slayer-mini-highlight | Highlight active minibosses | SH/SB | partial | high | M | done | PR #297 (#293). Quest/tier-aware miniboss boxes; needs recording. |
| slayer-kill-rate | Completed bosses and average quest time | SH/SB | done | high | S | done | Per-profile totals, bosses per hour and average duration. |
| slayer-personal-best | Fight-only timer and personal records | SH/SB | partial | med | S | done | PR #426. #416. Worker started 2026-12-17 13:10. |
| slayer-profit | Net profit and profit per hour | SH | partial | high | M | done | #338, PR #344. Needs recording. Priced chat drops minus quest fees. Sack tokens remain uncounted. Beyond this: docs/mods/Skysoft.md. |
| slayer-drop | Valuable drop notifications with price | SH | done | high | S | done | Existing Slayer profit feature prices detected drops. |
| slayer-rng | RNG Meter progress and selected reward | SH | missing | high | M | done | PR #211 (#204). Menu and chat wording need a recording. |
| slayer-rewards | Unclaimed rewards and Maddox reminders | SB | missing | med | S | done | PR #435 (#430). |
| slayer-wrong | Wrong quest and missing requirement warnings | SH | missing | med | M | done | #570, PR #575 (batch). Needs recording (live area spellings). |
| slayer-revenant | Revenant explosive attack countdown | SH | missing | med | M | done | PR #670 (#659). `combat.revenant`; charge length and radius unproven. Needs recording. |
| slayer-spider | Tarantula egg sacs and invulnerability | SH | missing | med | M | todo | Needs Spider Slayer encounter recordings. |
| slayer-void-hits | Voidgloom hit shield counter | SH/SB | done | high | S | done | Current phase reader exposes remaining hits. |
| slayer-void-glyph | Yang Glyph warning and beacon marker | SH/SB | missing | high | M | done | #329, PR #336 (batch, local gate); also covers Nukekubi skulls (slayer-void-heads). Needs recording. |
| slayer-void-heads | Nukekubi head warnings | SH/SB | missing | high | M | done | #407, merged in batch PR #419 (2026-12-17). Needs recording. |
| slayer-void-laser | Voidgloom laser phase countdown | SH/SB | missing | high | M | done | PR #398. Experimental Mobs.riding and api.world.Ride; needs recording. |
| slayer-blaze-attune | Inferno attunement and dagger guidance | SH/SB | partial | high | S | done | #275, PR #279. Needs recording. Attunement exists. Matching dagger recommendation remains missing. |
| slayer-blaze-fire | Fire pillar and fire pit warnings | SH/SB | missing | high | M | done | PR #377. Include countdown and urgent audio cue. |
| slayer-vampire | Riftstalker mania, stake and Twinclaws | SH/SB | missing | high | L | done | #597, PR #605 (2026-12-17 22:45; needs recording). #597, started 2026-12-17 21:56; second pass 22:07 (docs and full build; manager fixed a wrong texture-hash test expectation). Follow-up: MobReader should flag Bloodfiend tags (no skull glyph) as a boss. Requires separate Rift encounter state tracking. |
| slayer-cleanup | Boss-specific sound and visual cleanup | SH/SB | missing | med | M | todo | Suppress irrelevant particles, sounds and distracting labels. |

### Combat & mobs

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| combat-highlight | Highlight selected visible mobs | SH/SB | done | high | S | done | Configurable name matching and visible-only boxes. |
| combat-health | General mob health bars | SH/SB | partial | high | M | done | #347, PR #356; needs recording. Dedicated damage display currently focuses on Slayer bosses. |
| combat-boss-timers | Area boss spawn and respawn timers | SH | missing | high | M | done | PR #291. One card for Broodmother, Protector, Dragon, Arachne with spawn windows; needs recording. |
| combat-damage | Compact outgoing damage numbers | SH/SB | partial | high | M | done | #355, PR #359; needs recording. Performance limits cap numbers without compacting individual values. |
| combat-ferocity | Ferocity and armor stack display | SH | missing | med | M | done | PR #636 (#629). `combat.stacks`: stack meter, decay estimate, Ferocity gain; needs recording. |
| combat-deployables | Deployable duration and replacement reminders | SH | missing | high | M | done | PR #269 (#261); needs recording. Include flares, orbs and overlapping effects. |
| combat-fire-freeze | Fire Freeze duration indicator | SH/SB/SBO | missing | med | M | done | PR #524 (#516), merged 2026-12-17. Display observed freeze duration and expiry. Beyond this: docs/mods/CW.md. |
| combat-area-effects | Fire Veil and Gyro ability area previews | SH/SB | missing | med | M | next | Promoted 2026-12-18 02:23 to keep 10 queued. Show effective radius in the visible world. Brief ready (G:\sbu-manager\briefs\combat-area-effects.md), adds the experimental `PlayerPosition.aim`. |
| combat-bestiary | Bestiary progress and milestones | SH/SB | missing | high | L | done | PR #662 (#654). Run 1: progress, memory, pace; mob picker, highlights and area route left for a second run. Needs recording. |
| combat-summons | Summoned mob health and soul details | SH | missing | med | M | done | PR #641 (#632). Summon tag UNVERIFIED; needs recording. |
| combat-zealots | Zealot kills and special Zealot counter | SH/SB | missing | high | M | done | PR #241 (#229). api.world.MobDied, eyes only on real drop, rates and odds, Bestiary separate. Needs recording. |
| combat-protector | Endstone Protector stage and location | SH/SB | missing | med | M | done | #562, PR #569; needs recording (tab phase words, six spots). Extends the AreaBosses Protector row. |
| combat-nodes | Ender Node indicators | SB | missing | med | M | todo | Recognize visible node effects. |
| combat-dragon | Dragon contribution and profit tracker | SH | missing | med | L | todo | Include eye costs, placement and priced rewards. |
| combat-superior | Superior Dragon notification | SH | missing | med | S | done | PR #564 (#558), merged 2026-12-17. Needs a live recording for its unverified text. |
| combat-ghost | Ghost kills and loot tracker | SH | missing | med | M | done | #619, merged in PR #623 (2026-12-17 23:58). Track kills, drops and hourly returns. |
| combat-arachne | Arachne and Keeper encounter helper | SH | done | med | M | done | PR #648 (#639). |
| combat-broodmother | Broodmother stages and alerts | SH | missing | med | M | done | #567, PR #572 (batch). Needs recording: learns stage durations from live changes. |
| combat-special | Runic and corrupted mob identification | SH | partial | med | S | done | PR #590 (#583). #583, started 2026-12-17 21:10; Runic from Mobs.tagColor, Corrupted key UNVERIFIED. Generic name matching exists without dedicated classification. |
| combat-cocoon | Cocoon warnings | SH/SBO | missing | med | M | done | PR #655 (#643). Head texture learned at runtime. Needs recording. |
| combat-carry | Carry completion tracker | SH | missing | low | M | todo | Track completed runs or bosses per participant. |
| combat-sacrifice | Draconic sacrifice reward history | SH | missing | low | M | todo | Summarize sacrificed items and rewards. |
| combat-ragnarock | Ragnarock cast and cancel alerts with Strength gained | Odin | missing | med | S | done | #491, PR #495. Done 2026-12-17. Needs recording. `combat.ragnarock`. Local title and sound only; no party announce. Promoted 2026-12-17 15:40 to keep 10 queued. |
| combat-mob-icons | Spell out mob type icons in name tags | SO | missing | med | S | done | PR #595 (#588). Promoted 2026-12-17 21:20 to keep 10 queued. Readable type names with custom colours. |
| combat-saved-anim | Totem animation when an item saves you | SO | missing | low | S | todo | Bonzo Mask, Spirit Mask, Phoenix, Remnant of the Eye; pairs with dungeon-invincibility. |
| combat-shuriken | Shuriken applied status on mobs | SS | missing | low | S | todo | Visible mobs only. |
| combat-healing-pool | Wisp healing pool marker | SS | missing | low | S | todo | From visible particles; line plus label. |

### Fishing

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| fish-bobber | Time since casting into water or lava | SH/SB/SBO | done | high | S | done | Reads the player's own fishing bobber. |
| fish-bite | Bite indicator | SH/SB | done | high | S | done | Detects Hypixel's visible bite marker. |
| fish-bite-sound | Custom bite sound and notification | SB | partial | high | S | done | PR #267 (#262); needs recording. Bite state exists. Dedicated sound customization remains limited. |
| fish-catches | Sea creatures caught and catches per hour | SH/SB | done | high | S | done | Persistent per-profile fishing statistics. Beyond this: docs/mods/Feesh.md. |
| fish-species | Per-species and category catch breakdown | SH/SB | partial | high | M | done | #276, PR #277. Needs recording. Rare creature counts exist without complete species coverage. Beyond this: docs/mods/Feesh.md. |
| fish-rare | Rare sea creature alerts | SH | done | high | S | done | Creature-specific titles, sounds and counters. Beyond this: docs/mods/Feesh.md. |
| fish-rare-streak | Catches since last rare creature | SH | done | high | S | done | Displays the most recent rare catch. |
| fish-highlight | Highlight rare sea creatures | SH | partial | high | M | done | PR #300 (#294). fishing.rare_highlight; needs recording. |
| fish-health | Sea creature health and kill times | SH | missing | med | M | done | #449, PR #455. Needs recording. Beyond this: docs/mods/Feesh.md. |
| fish-lootshare | Lootshare radius indicator | SH | missing | med | S | done | #465. Done 2026-12-17, PR #470. Radius learned from LOOT SHARE lines. Needs recording. |
| fish-trophy-tracker | Trophy fish totals and first-tier alerts | SH | done | high | S | done | Tracks first catches and Diamond notifications. |
| fish-trophy-collection | Complete trophy fish collection and Odger helper | SH | partial | high | M | done | #340, PR #344. Needs recording. Missing collection grid, duplicate handling and reward guidance. |
| fish-profit | Fishing loot value and hourly profit | SH | missing | high | M | done | PR #212 (#203). Catch wording and pickup timing need a recording. Beyond this: docs/mods/Feesh.md, docs/mods/Skysoft.md. |
| fish-bait | Active bait, quantity and low-bait warning | SH | missing | high | M | done | PR #252. All stacks and storage counted, time left, hysteresis warnings, wrong-liquid check. |
| fish-barn | Barn fishing creature timer | SH | missing | med | S | done | PR #493. Done 2026-12-17. Needs recording. #480. Started 2026-12-17 15:29. `fishing.barn_timer`: clearing-cycle timer, own cap warning and alarm, despawn countdown; no api change. |
| fish-sharks | Fishing Festival shark counter | SH | missing | med | S | done | Covered by fish-records, PR #591 (#581). Separate shark species and event totals. Beyond this: docs/mods/Feesh.md. |
| fish-golden | Golden Fish timer | SH | missing | med | M | done | PR #524 (#517), merged 2026-12-17. Track relevant fishing activity and eligibility. |
| fish-hotspots | Fishing hotspot location guidance | SH | missing | med | L | todo | Interpret radar hints and visible hotspot effects. Beyond this: docs/mods/Feesh.md, docs/mods/SkyOcean.md, docs/mods/Skysoft.md. |
| fish-wormholes | Wormhole location helper | SH | missing | low | M | todo | Requires verified environmental signals. Beyond this: docs/mods/Feesh.md, docs/mods/SkyOcean.md. |
| fish-totem | Fishing totem duration | SH | missing | med | S | done | PR #435 (#424). |
| fish-thunder | Thunder Sparks identification | SH | missing | med | M | done | PR #641 (#633). Adds experimental `Mobs.heldHeads()`; needs recording. |
| fish-clutter | Hide other rods and distracting fishing effects | SH/SB | missing | high | M | done | #312, PR #335 (batch, local gate). Needs recording. Beyond this: docs/mods/Feesh.md. |
| fish-area-trackers | Per-area rare catch and drop tracker | Feesh | partial | high | M | done | PR #479 (#475). One card per fishing area; Torrhus and Lotus Atoll generic until recorded. Needs recording. |
| fish-treasure | Treasure fishing tracker | Feesh | missing | med | S | done | PR #564 (#557), merged 2026-12-17. Needs a live recording for its unverified text. |
| fish-ready-check | "Ready to fish" check: bag, bait, armor and rod | Feesh | missing | med | S | done | #568, PR #572 (batch). Needs recording. |
| fish-consumables | Moby-Duck and Salt timers and progress | Feesh | missing | med | S | done | PR #579 (2026-12-17). Expiry in the active-effects panel, Moby-Duck evolution % in the slot. |
| fish-thunder-bottle | Thunder/Storm/Hurricane Bottle charge | Feesh | missing | med | S | done | #600, PR #605 (2026-12-17 22:45; needs recording). #600, started 2026-12-17 22:11; charge lore UNVERIFIED. Promoted 2026-12-17 21:40 to keep 10 queued. Charge % as slot text, alert when full. |
| fish-rod-parts | Rod part labels and compact rod tooltip | Feesh | missing | med | S | done | PR #614. #612, started 2026-12-17 22:54. Promoted 2026-12-17 22:25 to keep 10 queued. Hook/Line/Sinker abbreviations in the slot, compacted part lines, Expertise kills. |
| fish-junk-books | Highlight junk enchanted books from fishing | Feesh | missing | med | S | done | #616, merged in PR #623 (2026-12-17 23:58), started 2026-12-17 23:14. Promoted 2026-12-17 21:40 to keep 10 queued. Slot background for cheap books to sell or drop; configurable list. |
| fish-compact-catch | Compact sea creature and double hook messages | Feesh/SS | missing | med | S | done | PR #584 (2026-12-17). Styled one-line catches with originals on hover (experimental styled ChatFilter decision); needs recording. |
| fish-creature-routes | Nessie destination and Puddle Jumper arrival alerts | Feesh | missing | low | M | todo | From name tags; needs a Moonglade/Lotus Atoll recording. |
| fish-trophy-frogs | Trophy Frog discoveries and collection | Feesh | done | med | M | done | PR #648 (#640). All frog text UNVERIFIED, needs recording. |
| fish-records | Fishing personal bests | Feesh | missing | med | S | done | PR #591 (#581). #581, started 2026-12-17 21:16; also covers fish-sharks (live shark count per festival). Double hook streak, treasure streaks, sharks and Great Whites per festival. Promoted 2026-12-17 20:10 to keep 10 queued. |
| fish-lava-view | Clear lava view while lava fishing | Feesh/SO | missing | med | M | todo | Lava as tinted transparent liquid (or water look), no lava fog; visual only, off by default. |
| fish-mute | Mute loud fishing sounds | Feesh | missing | low | S | todo | Jade Dragon, Reindrake gift pickups, Dolphin pet stun. |
| fish-crowd | Nearby players, hooks and Chumcap buckets count | Feesh | missing | low | S | todo | Counts within 30 blocks for spot choice; grey (player counts), off by default. |
| fish-share-key | Share last catch or location to party on a key press | Feesh | missing | med | S | done | PR #636 (#630). Fill-only `!catch`/`!spot` drafts, client game test; needs recording. |
| fish-auto-share | Automatic party/all chat sharing of catches, drops and deaths | Feesh/SO/SS | missing | low | S | skip | Hypixel rules: chat sent on a game event, not a deliberate input. Use fish-share-key. |
| fish-party-commands | Party chat `!feesh` style commands | Feesh/Odin | missing | low | M | skip | Hypixel rules: the mod answers in chat on its own when others type. |

### Mining

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| mine-commissions | Commission progress and completion ETA | SH/SB | done | high | S | done | Uses personal progress rate to estimate completion. |
| mine-commission-target | Commission mob and block identification | SH/SB | partial | high | M | done | PR #289. Commission-aware mob outlines and block names; needs recording. |
| mine-commission-route | Commission location labels and waypoints | SB | missing | high | M | done | PR #377. Requires commission-to-location data. |
| mine-powder | Powder balances, gains and hourly rates | SH/SB | done | high | S | done | Spending does not reduce earned powder totals. |
| mine-forge | Persistent Forge timers and completion alerts | SB | done | high | S | done | Continues counting across islands and restarts. |
| mine-ability | Pickaxe ability cooldown | SB | done | high | S | done | Learns cooldown from observed usage cycles. Beyond this: docs/mods/CW.md. |
| mine-pickobulus | Pickobulus affected-block preview | SB | missing | med | M | todo | Show expected ability coverage. |
| mine-events | Mining event tracking and early alerts | SH | done | high | S | done | Handles active and upcoming local events. |
| mine-event-network | Shared mining event reports | SH | missing | med | L | todo | Requires external event reporting infrastructure. Beyond this: docs/mods/CW.md. |
| mine-hotm | Heart of the Mountain perk levels and state | SH/SB | missing | high | M | done | PR #231 (#221). Needs a recording of the HotM menu and reset chat. Beyond this: docs/mods/SkyOcean.md. |
| mine-hotm-cost | Powder invested and upgrade cost per perk | SH | missing | high | M | done | PR #245. Lore-first costs with mismatch report, batches, affordable now, cross-page ranking, reset preview. Needs recording. |
| mine-sky-mall | Current Sky Mall buff | SH | missing | med | S | done | #450, PR #455. Needs recording; see #452 for the chat filter. |
| mine-hollows-map | Crystal Hollows map and region boundaries | SH/SB | missing | high | L | todo | Requires instance-specific map state and location detection. |
| mine-hollows-locations | Discover and share Crystal Hollows locations | SB | missing | high | L | todo | Preserve locations separately for each server instance. |
| mine-compass | Wishing Compass triangulation | SB | missing | high | M | done | PR #258 (#251). Multi-charge triangulation, error radius, temporary waypoint, /sbu compass reset. Needs recording. |
| mine-metal | Metal Detector distance solver | SH/SB | missing | high | M | done | PR #270 (#264); needs recording. Narrow candidate positions using displayed distance changes. Beyond this: docs/mods/CW.md. |
| mine-treasure | Treasure and powder chest timers | SH/SB | missing | med | M | done | #458. Done 2026-12-17, PR #466. Needs recording. |
| mine-nucleus | Crystal Nucleus locations and progress | SB | missing | high | M | done | #314, PR #335 (batch, local gate). Needs recording. |
| mine-nucleus-profit | Crystal Nucleus run profit | SH | missing | med | M | done | #571, PR #575 (batch). Needs recording (Professor apparatus lines are inferred). |
| mine-gem-profit | Gemstone mining money per hour | SH | missing | high | M | done | #348, PR #356; needs recording. Requires sack-aware gemstone acquisition tracking. |
| mine-fossil | Fossil Excavator probability solver | SH/SB | missing | high | L | next | #418. Brief ready (G:\sbu-manager\briefs\mine-fossil.md); held until docs/game/mining.md has a 'Fossil shapes' section from the wiki (fetch refused 2026-12-17). Checked 2026-12-21: the minecraft.wiki pages (Fossil Excavator, its UI page, Fossils) load but show the shapes only as images, with no grid size, tile counts or rotations in text, so still held; the shapes need a recording or a person reading them off the wiki images. Since 0.24.5 only six fossils come from the Excavator (Helix and Claw are Nucleus only, docs/game/guides/glacite-tunnels.md): the brief must say six, not eight, before the worker starts. |
| mine-fossil-profit | Fossil excavation costs and returns | SH | missing | med | M | done | PR #655 (#645). Charges, scrap and profit per dig. Needs recording. |
| mine-muncher | Fossil Muncher helper | SB | missing | low | M | todo | Dedicated fossil interaction guidance. |
| mine-cold | Glacite cold and freezing warning | SH/SB | missing | high | S | done | PR #222 (#214). Escalating re-arming warnings, measured time to freeze. Needs recording. |
| mine-glacite-map | Glacite Tunnels map | SH | missing | high | L | todo | Requires region data and custom map rendering. |
| mine-mineshaft | Mineshaft entrance and discovered corpse markers | SH/SB | missing | high | L | todo | Track observed locations within temporary instances. Beyond this: docs/mods/SkyOcean.md. |
| mine-corpse-profit | Corpse loot and profit tracker | SH/SB | missing | high | M | done | PR #298 (#295). mining.corpse_profit; needs recording. |
| mine-pity | Mineshaft pity and cave-in timer | SH | missing | high | M | done | PR #342 (#334). Needs recording. Requires verified mining and instance signals. |
| mine-precision | Precision Mining target indicator | SH | missing | med | M | todo | Enhance visible server-provided target effects. |
| mine-flowstate | Flowstate progress and personal best | SH | missing | med | M | done | PR #670 (#661). `mining.flowstate`; bonus is an estimate. Needs recording. |
| mine-fetchur | Fetchur daily requested item | SB | missing | med | S | done | PR #592 (#582). #582, started 2026-12-17 21:10; predicts the item from the date before talking to Fetchur. Match daily clues to known items. Beyond this: docs/mods/SkyOcean.md. |
| mine-puzzler | Puzzler directional clue helper | SB | missing | med | S | done | #607, PR #613 (2026-12-17 22:55; needs recording). #607, started 2026-12-17 22:34. Promoted 2026-12-17 22:15 to keep 10 queued. Translate displayed directions into a destination. |
| mine-goblin | Golden Goblin and Goblin Raid information | SH | done | med | M | done | PR #648 (#634). |
| mine-monolith | Dark Monolith location checklist | SH | missing | low | M | todo | Track checked candidate locations. |
| mine-dailies | King, Don Expresso and Fallen Star reminders | SH | missing | med | M | done | #617, merged in PR #623 (2026-12-17 23:58), started 2026-12-17 23:14. Combine recurring mining tasks and timers. |
| mine-breakpoints | Mining speed tick breakpoints per block | CW | missing | high | M | done | #467. Done 2026-12-17, PR #476. Adds experimental PlayerPosition.target(). Needs recording. |
| mine-efficient-miner | Efficient Miner heatmap for Umber and Tungsten | CW | missing | med | M | next | Promoted 2026-12-18 02:23 to keep 10 queued. Colour visible blocks by how many neighbours one break clears; line of sight only. Brief ready (G:\sbu-manager\briefs\mine-efficient-miner.md), adds the experimental `VisibleBlocks` api; do not run it beside combat-area-effects. |
| mine-scrap | Suspicious Scrap rate and time to scrap | CW | missing | med | S | done | #601, PR #605 (2026-12-17 22:45; needs recording). #601, started 2026-12-17 22:13. Promoted 2026-12-17 21:20 to keep 10 queued. Scrap per hour and seconds from Mineshaft entry to scrap, best and average. |
| mine-tunnel-gems | Glacite Tunnels gemstone vein markers | CW | missing | med | S | done | PR #662 (#652). Learns veins; behind on day-one coverage and paths. Needs recording. |
| mine-hollows-spots | Crystal Hollows known spots and natural veins | CW | missing | low | M | todo | Toggleable packs from our own data; through-wall off by default. |
| mine-creepers | Gunpowder Mines Sneaky Creeper spawn markers | CW | missing | low | S | todo | Static spawn points from our data repo. |
| mine-weight | Mining weight score and ranking | CW | missing | med | L | todo | Only from client-seen powder, HotM and collection menus (no API key); leaderboard later through our backend. |
| mine-scatha | Worm and Scatha alerts, spawn cooldown and pet drop titles | SO | missing | med | S | done | #593, merged in batch PR #599 (2026-12-17). mob.mining.worm UNVERIFIED, needs recording. Promoted 2026-12-17 21:20 to keep 10 queued. Crystal Hollows worm type, cooldown timer, rarity-coloured pet drop title. |
| mine-area-walls | Crystal Hollows zone borders | SO | missing | med | M | done | #667, [PR #671](https://github.com/Maltenn/SkyblockUltimate/pull/671), merged 2026-12-18 02:51. Needs recording. |
| mine-carpets | Recolour Dwarven Mines carpets | SO | missing | low | S | todo | Easier to see while mining. |
| mine-pass-renew | Auto-renew Crystal Hollows Pass | CW | missing | low | S | skip | Sends a command on a chat trigger (macro). A reminder title with a one-key command is allowed instead. |
| mine-quickswitch | HotM ability quickswitch | CW | missing | low | S | skip | Redirects clicks inside the HotM menu: automatic menu interaction. |
| mine-corpse-esp | Through-wall Mineshaft corpse boxes | CW | missing | med | S | skip | ESP on unseen entities; mine-mineshaft marks only corpses the player has seen. |

### Foraging & hunting

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| forage-quests | Foraging quest guidance | SH | missing | med | L | todo | Requires quest stages, item requirements and locations. |
| forage-rate | Wood collection and foraging rates | SH | partial | high | M | done | #323, PR #335 (batch, local gate). Needs recording. |
| forage-tree | Tree breaking progress and completion alert | SH/SB | missing | high | M | done | PR #310 (#303). New module features/foraging (foraging.tree_progress); needs recording. |
| forage-sweep | Sweep area and detailed statistics | SB | missing | high | M | done | #349, PR #356; needs recording. Show expected coverage and sweep results. |
| forage-clean | Reduce tree visual obstruction | SH | missing | med | M | todo | Improve visibility during active foraging. |
| forage-beacon | Moonglade beacon tuning solver | SH/SB | missing | high | M | done | PR #377. Interpret observed tuning clues. |
| forage-hotf | Heart of the Forest perk information | SH/SB | missing | high | M | done | #341, PR #344. Needs recording. Include perk levels, active state and upgrade costs. Beyond this: docs/mods/SkyOcean.md. |
| forage-lottery | Forest lottery information | SH | missing | low | S | todo | Track eligibility and relevant timing. |
| forage-terracotta | Terracotta puzzle guidance | SB | missing | med | M | todo | Requires puzzle recordings and solution logic. |
| forage-temple | Desert Temple puzzle guidance | SB | missing | med | M | todo | Dedicated Torrhus Canyon puzzle support. |
| forage-plants | Lushlilac, Sea Lumies and Veilshroom identification | SB | done | med | M | done | PR #648 (#638). Adds experimental `Mobs.blockCount`. |
| forage-honey | Honeyhive indicators and reminders | SH/SB | missing | med | M | done | PR #595 (#589). Track harvest opportunities and relevant locations. Beyond this: docs/mods/Skysoft.md. |
| hunt-lasso | Lasso progress HUD | SH/SB | missing | high | M | done | #374, PR #387; needs recording. Show current capture progress and target. |
| hunt-critters | Birries, Invisibug and Hideonleaf assistance | SH/SB | missing | high | M | done | #395, merged in batch PR #409 (2026-12-17). Needs recording. |
| hunt-capsule | Critter capsule helper | SB | missing | med | M | todo | Show capsule requirements and current progress. Beyond this: docs/mods/Skysoft.md. |
| hunt-attributes | Attribute levels and shard collection overview | SH/SB | missing | high | L | todo | Track owned shards, missing levels and upgrade requirements. |
| hunt-shards | Shard drops and acquisition tracker | SH/SB | missing | high | M | done | PR #396. Needs recording; seven Bazaar ids unresolved. |
| hunt-fusion | Attribute fusion preview and requirements | SH | missing | med | M | todo | Show potential results and required ingredients. |
| hunt-box | Hunting box contents and value | SH/SB | missing | high | M | done | #406, merged in batch PR #419 (2026-12-17). Manager fixed local pattern compile and slot-mark refresh. Needs recording. |
| hunt-trap | Huntrap misclick protection | SH | missing | med | S | done | #598, PR #605 (2026-12-17 22:45; needs recording). #598, started 2026-12-17 22:10. Brief G:\sbu-manager\briefs\hunt-trap.md (adds ItemGuard.Action.MENU, cases in ItemProtection and SlotLock, platform hook and a client game test). Warn before unintended interactions. |
| hunt-safari | Safari creature and Hideyho helper | SH/SB | missing | med | M | todo | Track event targets and visible creature indicators. |
| hunt-phantom | Mute repetitive phantom sounds | SH/SB | missing | med | S | done | #621, merged in PR #623 (2026-12-17 23:58), started 2026-12-17 23:28 (features/foraging; adds experimental Sounds.quiet + platform hook, needs client game test). Promoted 2026-12-17 23:15 to keep 10 queued. Context-specific sound filtering. |
| hunt-coupon | Agatha coupon profit comparison | SH | missing | low | S | todo | Compare available rewards using market prices. |
| forage-shulker | Recolour Galatea shulkers for visibility | SO | missing | low | S | todo | Colour change on visible mobs only. |
| forage-axe | Throwing Axe predicted and thrown log highlights | SS | missing | med | M | todo | Visible logs only; red for overlap with a recent throw. |
| forage-axe-clean | Hide Throwing Axe particles and ghost log animations | SS | missing | low | S | todo | Render cleanup. |
| forage-floor-drop | Floor Drop highlights | SS | missing | med | S | done | #625, PR #628; needs recording. Visible blocks only. |
| forage-queen-ant | Queen Ant spawn title and direction | SS | missing | med | S | done | PR #614. #611, started 2026-12-17 22:50. Promoted 2026-12-17 21:40 to keep 10 queued. On the anthill-destroyed message; visible target. |
| hunt-lotum | Lotum highlight and line on Lotus Atoll | SS | missing | low | S | todo | Visible only. |

### Garden & farming

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| farm-rate | Crop collection per second and hour | SH/SB | done | high | S | done | Uses held farming tool counters. |
| farm-profit | Farming coins per hour | SH/SB | done | high | S | done | Chooses the better NPC or Bazaar value. |
| farm-bps | Actual blocks broken per second | SH/SB | partial | high | M | done | #352, PR #359; needs recording. Crop counter rates do not establish physical blocks broken. |
| farm-skill | Farming XP and leveling speed | SH/SB | done | high | S | done | Covered by general skill tracking. |
| farm-milestones | Crop milestone progress and ETA | SH/SB | missing | high | M | done | PR #223 (#205). Tier, meter, crops left, ETA, fastest-crop hint with labelled estimates. Needs recording. |
| farm-best-crop | Recommend next milestone crop | SH | missing | high | M | done | #313, PR #335 (batch, local gate). Needs recording. |
| farm-fortune | True Farming Fortune and per-crop breakdown | SH | missing | high | L | todo | Requires detailed equipment, pet, tool and upgrade calculations. |
| farm-speed | Recommended farming speed and angles | SH/SB | missing | high | M | done | PR #377. Crop-specific speed, yaw and pitch guidance. |
| farm-direction | Live yaw and pitch display | SH/SB | missing | med | S | done | #624, PR #628; needs recording. Expose player rotation as reusable HUD values. |
| farm-lane | Lane-end and direction reminders | SH | missing | med | M | todo | Use movement observations for informational alerts only. |
| farm-tool | Wrong farming tool warning | SH | missing | high | M | done | #273, PR #282. Needs recording. Compare targeted crop with equipped tool. |
| farm-plot | Plot borders, numbers and locations | SH/SB | missing | high | M | done | #376, PR #387; needs recording. Requires Garden coordinate mapping. |
| farm-plot-cost | Plot prices and unlock status | SH | missing | med | S | done | #437, PR #454. Needs recording. |
| farm-start | Last farming position and crop start markers | SH | partial | med | M | todo | Manual waypoints exist without automatic activity history. |
| farm-visitors | Visitor queue and next arrival | SH/SB | done | high | S | done | Shows waiting visitors and arrival time. |
| farm-visitor-alert | New visitor and full queue alerts | SH | done | high | S | done | Configurable arrival notifications and queue warnings. |
| farm-visitor-value | Visitor offer cost and profitability | SH/SB | missing | high | M | done | PR #232 (#220). Needs a recording of visitor offer lore. |
| farm-visitor-stock | Visitor sack counts and shopping list | SH/SB | missing | high | L | todo | Requires persistent inventory and sack knowledge. |
| farm-visitor-craft | Visitor craftability and ingredient hints | SH | missing | high | L | todo | Depends on recipe graph and available materials. |
| farm-visitor-world | Visitor markers and rare reward warnings | SH | missing | med | M | done | PR #641 (#635). Rune prefix UNVERIFIED; needs recording. |
| farm-visitor-log | Visitor history and logbook statistics | SH | missing | med | M | done | PR #662 (#650). HUD card hidden by default; refusals are inferred. Needs recording. |
| farm-contest | Upcoming Jacob contest crops and reminders | SH/SB | done | high | S | done | Includes configurable preferred crops and warning time. |
| farm-medal | Medal thresholds and required farming pace | SH | missing | high | L | todo | Needs trustworthy historical contest results and current rates. |
| farm-contest-rewards | Unclaimed contest rewards and history | SH | missing | med | M | todo | Track personal performance and available medals. |
| farm-pests | Pest count, affected plots and cooldown | SH/SB | done | high | S | done | Existing panel shows plot numbers and remaining cooldown. Beyond this: docs/mods/Skysoft.md. |
| farm-pest-alert | Pest threshold notification | SH | done | high | S | done | Configurable count-based title. |
| farm-pest-waypoints | Infested plot and pest location markers | SH/SB | partial | high | M | done | PR #343 (#333). Needs recording. Plot numbers exist without dedicated world markers. |
| farm-pest-profit | Pest drops and profit | SH | missing | med | M | done | #618, merged in PR #623 (2026-12-17 23:58), started 2026-12-17 23:15. Track vacuum loot and hourly returns. |
| farm-pest-traps | Full and empty pest trap warnings | SH | done | high | S | done | Existing trap status reader and alerts. |
| farm-spray | Spray, repellent and attractant details | SH | partial | high | S | done | PR #309 (#305). garden.sprays with spray advice; needs recording. |
| farm-vacuum | Vacuum contents and capacity | SH/SB | missing | med | M | done | PR #670 (#657). `garden.vacuum`; calling Phillip and shop value left out. Needs recording. |
| farm-composter | Composter fuel, organic matter and time | SH/SB | done | high | S | done | Includes inactive warning and stored compost. |
| farm-composter-cost | Cheapest composter inputs and profit | SH | missing | high | M | done | PR #256 (#249). Ranked inputs, buy and sell prices, waste-free fills, profit alerts. Needs recording. |
| farm-composter-upgrade | Composter upgrade cost and payback | SH | missing | med | M | done | #666, [PR #671](https://github.com/Maltenn/SkyblockUltimate/pull/671), merged 2026-12-18 02:51. Needs recording. |
| farm-greenhouse | Greenhouse growth and harvest indicators | SH/SB | missing | high | L | done | #596, merged in batch PR #599 (2026-12-17); needs recording. Scope: Crop Diagnostics menu, stage timer, ready alert; paste preview, DNA and Phantomleaf solvers are api follow-ups. Include watering, harvest readiness and paste previews. |
| farm-dna | DNA Analyzer and Phantomleaf puzzle guidance | SH | missing | med | L | todo | Requires dedicated puzzle state and recordings. |
| farm-events | Crop Fever and Harvest Feast tracking | SH | missing | med | M | done | PR #655 (#644). `garden.crop_fever` and `garden.harvest_feast`. Needs recording. |
| farm-dicer | Dicer RNG and farming armor drop statistics | SH | missing | med | M | todo | Track rare drops and time between successes. |
| farm-shops | Anita, SkyMart and Pesthunter reward values | SH | missing | med | M | todo | Compare medal, copper and pest reward efficiency. |
| farm-weight | Farming weight and collection rankings | SH | missing | med | L | todo | Requires external ranking data and weight calculations. |
| farm-pest-bait | Which bait attracts which pest in the Trap menu | SO | missing | med | S | done | #602, PR #608 (2026-12-17 22:33; needs recording). #602, started 2026-12-17 22:19. Promoted 2026-12-17 22:15 to keep 10 queued. Shown next to each bait. |
| farm-desk-pests | Highlight infested plots in Configure Plots | SO | missing | med | S | done | #606, PR #613 (2026-12-17 22:55; needs recording). #606, started 2026-12-17 22:34. Promoted 2026-12-17 22:15 to keep 10 queued. Reuse the farm-pests plot data. |
| farm-fever-fx | Crop Fever visual and sound effects | SO | missing | low | M | todo | Cosmetic; tracking stays in farm-events. |
| farm-pest-warp | Key to teleport to the latest pest plot | SS | missing | med | S | next | Promoted 2026-12-18 02:23 to keep 10 queued. Exactly one teleport per key press; no /setspawn chain (Skysoft chains them). Brief ready (G:\sbu-manager\briefs\farm-pest-warp.md); touches command keys in core and platform, needs the client game test, so do not run it beside ah-history-link. |
| farm-mouse-lock | Lock mouse rotation while farming | SS | missing | med | S | todo | Input suppression only, no movement; off by default. |
| farm-crop-rotation | Render crops without random offset or rotation | SS | missing | low | S | todo | Visual only, Garden scope. |
| farm-pest-esp | Through-wall pest boxes | CW | missing | med | S | skip | ESP on entities; farm-pest-waypoints gives plot-level guidance instead. |

### Dungeons

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| dungeon-score | Live dungeon score and projected rank | SB | done | high | S | done | Existing calculation needs validation against recorded runs. |
| dungeon-threshold | S and S+ score alerts | SB | done | high | S | done | Dedicated 270 and 300 score triggers. |
| dungeon-secrets | Secrets needed, crypts and death counts | SH/SB | done | high | S | done | Includes projected remaining secret requirements. |
| dungeon-time | Run duration and speed score estimate | SB | done | high | S | done | Shows remaining full-speed scoring time. |
| dungeon-splits | Blood, clear, boss and phase splits | SB | partial | high | M | done | PR #240 (#228). Segment and cumulative PBs, sidebar correction, sum of best, last 10 runs per floor. Needs recording. Beyond this: docs/mods/Odin.md. |
| dungeon-records | Floor statistics and personal bests | SB | done | high | S | done | Existing end-of-run statistics track floor records. |
| dungeon-milestone | Class milestone and contribution display | SH | missing | med | M | todo | Show class-specific eligibility and progress. |
| dungeon-callouts | Death, key, puzzle and blood alerts | SH/SB | done | high | S | done | Existing chat-driven callouts require real-run confirmation. |
| dungeon-special | Mimic, Prince and Bat notifications | SB | missing | high | M | done | PR #254 (#250). Mimic, Prince and Bat in the score, inferred Mimic, late missing-Mimic hint. Needs recording. |
| dungeon-map | Custom dungeon map | SB | missing | high | L | todo | Needs map decoding, room geometry and live state. Beyond this: docs/mods/Odin.md. |
| dungeon-rooms | Automatic room identification | SB | missing | high | L | todo | Requires independently sourced room templates and rotation matching. |
| dungeon-secret-waypoints | Room-specific secret waypoints | SB | missing | high | L | todo | Depends on accurate room identification and secret data. |
| dungeon-secret-sync | Party room and secret synchronization | SB | missing | high | L | todo | Requires optional network service and validated shared state. Beyond this: docs/mods/Odin.md. |
| dungeon-secret-personal | Per-player secrets found | SB | missing | high | M | done | #353, PR #359; needs recording. Track individual discoveries separately from team totals. |
| dungeon-secret-chime | Secret discovery sound | SH | missing | med | S | todo | Needs reliable secret collection signals. Beyond this: docs/mods/Odin.md. |
| dungeon-room-preview | Room browser and practice previews | SB | missing | med | L | todo | Depends on reusable room model and secret data. |
| dungeon-rare-room | Rare room alerts | SB | missing | med | S | todo | Depends on room recognition. |
| dungeon-copilot | Contextual next-step guidance | SH | missing | high | L | todo | Combine room, objective and encounter state. |
| dungeon-three-weirdos | Three Weirdos clue solver | SB | missing | high | M | done | PR #265 (#263); needs recording. Infer correct chest from NPC statements. |
| dungeon-blaze | Blaze puzzle order | SB | missing | high | M | done | #350, PR #356; needs recording. Sort observed health values by required order. |
| dungeon-creeper | Creeper Beams matching guidance | SB | missing | high | M | done | PR #543 (#539). Geometry and exact matching; tab name UNVERIFIED with a playtest step; 12-block vertical reach limit. |
| dungeon-trivia | Quiz answers | SB | missing | high | M | done | #404, merged in batch PR #419 (2026-12-17). Needs recording. |
| dungeon-tictactoe | Tic-Tac-Toe next move | SB | missing | high | M | done | PR #311 (#304). map_frame/button entity kinds, minimax solver; needs recording. |
| dungeon-water | Water Board solution | SB | missing | high | L | todo | Requires board parsing and timed flow simulation. Beyond this: docs/mods/Odin.md. |
| dungeon-silverfish | Silverfish movement solution | SB | missing | high | M | done | #540, PR #549 (batch, local gate + CI). Needs recording (tab name UNVERIFIED, board geometry). |
| dungeon-ice | Ice Fill route | SB | missing | high | M | done | PR #435 (#423). |
| dungeon-boulder | Boulder puzzle solution | SB | missing | high | M | done | PR #524 (#512), merged 2026-12-17. Show valid push order and directions. Beyond this: docs/mods/Odin.md. Promoted 2026-12-17 15:00 to keep 10 queued. |
| dungeon-teleport | Teleport Maze destination tracking | SB | missing | high | M | done | #550, PR #555. Needs recording (tab name, pads). |
| dungeon-terminal-order | Terminal number order display | SB | missing | high | M | done | PR #426. #414. Worker started 2026-12-17 13:10. |
| dungeon-terminal-color | Color and same-color terminal guidance | SB | missing | high | M | done | PR #493. Done 2026-12-17. Needs recording. #482. Started 2026-12-17 15:33. `dungeons.terminal_color` and `dungeons.terminal_same_color`; fewest-clicks target; no api change. |
| dungeon-terminal-text | Starts With terminal guidance | SB | missing | high | S | done | #324, PR #335 (batch, local gate). Needs recording. |
| dungeon-terminal-lights | Lights On terminal solution | SB | missing | high | M | done | #463. Done 2026-12-17, PR #470. Panes chest terminal; learns one-pane vs cross clicks. Needs recording. |
| dungeon-terminal-hud | F7 terminal progress and locations | SH/SB | missing | high | L | todo | Track phases, devices and remaining terminals. Beyond this: docs/mods/Odin.md. |
| dungeon-simon | Simon Says sequence display | SB | missing | high | M | done | #446. Done 2026-12-17, PR #461. Adds experimental BlockChanged/BlockUsed/BlockChanges and an optional ClientLevel hook. Needs recording. |
| dungeon-arrow | Arrow Align device guidance | SB | missing | high | M | done | #545, PR #554 (2026-12-17). Adds experimental item-frame reads (`Mobs.watchFrames`). |
| dungeon-target | Target Practice and Lights On device guidance | SB | missing | med | M | todo | Requires device-specific world observations. |
| dungeon-leap | Improved Spirit Leap player selector | SH/SB | missing | high | M | done | PR #396. Display only; needs recording. |
| dungeon-party | Improved dungeon party finder | SH/SB | missing | high | L | todo | Compare classes, levels and party requirements. |
| dungeon-teammates | Party class and health indicators | SH/SB | missing | high | M | done | PR #398. Needs recording (sidebar, revives). |
| dungeon-starred | Starred mob and dangerous enemy identification | SH/SB | partial | high | M | done | #399, merged in batch PR #409 (2026-12-17). Needs recording. |
| dungeon-keys | Wither doors, Blood doors and key guidance | SB | partial | high | M | done | #372, PR #387; needs recording. Key pickup alerts exist without location guidance. |
| dungeon-blood | Blood room spawn and camp timers | SH/SB | partial | high | M | done | #438, PR #454. Needs recording. |
| dungeon-guardian | F3 Guardian health display | SB | missing | med | M | todo | Combine individual Guardian health into one panel. |
| dungeon-livid | Correct Livid identification | SH/SB | missing | high | M | done | PR #485 (#473). Ceiling block change cross-checked with tag colour; adds experimental Mobs.tagColor. Needs recording. |
| dungeon-terracotta | F6 Terracotta phase timer | SH | missing | med | S | todo | Requires reliable phase boundaries. |
| dungeon-shadow | Shadow Assassin jump warning | SH | missing | med | M | todo | Detect attack cues and notify immediately. |
| dungeon-boots | Spring Boots charge and F7 timing | SH | missing | med | M | todo | Track charge and encounter-specific timing. |
| dungeon-croesus | Croesus unopened chests and capacity | SH/SB | missing | high | M | done | PR #225 (#216). Per-profile pages, capacity, expiry, chest profit. Needs recording. Beyond this: docs/mods/Odin.md. |
| dungeon-profit | Chest profit and best reward selection | SH/SB | missing | high | L | todo | Include opening cost, item pricing and Kismet usage. Beyond this: docs/mods/Odin.md. |
| dungeon-salvage | Salvage and sellable item identification | SB | missing | high | M | done | #546, PR #554 (2026-12-17). Museum donation status scoped out (follow-up). |
| dungeon-cleanup | Reduce dungeon clutter and ending effects | SH | partial | med | M | todo | General render limits exist without encounter-specific cleanup. |
| dungeon-rare-drop | Special dungeon reward notifications | SB | partial | med | M | todo | General rare-drop alerts lack chest-specific reward detection. |
| dungeon-invincibility | Bonzo Mask, Spirit Mask and Phoenix procs and cooldowns | Odin | missing | high | M | done | #488, PR #495. Done 2026-12-17. Needs recording. `dungeons.invincibility`; worn mask inferred (worn-armour api is #494). Proc alert, cooldowns on HUD and item, equipped-mask marker. No party announce. Promoted 2026-12-17 15:00 to keep 10 queued. |
| dungeon-blessings | Active dungeon blessings display | Odin | missing | med | S | done | PR #662 (#651). Wizard line unverified. Needs recording. |
| dungeon-breaker | Dungeonbreaker charges display | Odin | missing | low | S | todo | Charges from lore, on HUD and slot. |
| dungeon-puzzle-status | Puzzle status panel with solver names | Odin | missing | med | S | done | PR #655 (#646). Tab and chat, with solver names. Needs recording. |
| dungeon-room-clear | Room cleared notification | Odin | missing | low | S | todo | Title or sound when a room turns green or white; needs dungeon-map state. |
| dungeon-room-waypoints | Player-placed room waypoints and shareable packs | Odin | missing | med | L | todo | Room-relative, survive rotation; import preview. Depends on dungeon-rooms. |
| dungeon-warp-cooldown | Dungeon warp cooldown timer | Odin | missing | low | S | todo | Display only; never requeue automatically. |
| dungeon-tick-timers | F7 Storm, Goldor and Necron tick timers | Odin | missing | high | M | done | #496, PR #518; needs recording. `dungeons.tick_timers`; tick counts from world-time projection (no per-heartbeat api event yet). Server-tick phase timers, start countdowns, time lost to lag. Promoted 2026-12-17 15:14 to keep 10 queued. |
| dungeon-dragons | M7 dragon spawn timers, priority and health | Odin | missing | high | L | todo | Spawn timer, spawn boxes, priority marker, health; kept local. |
| dungeon-relics | M7 relic cauldron guidance and placement time | Odin | missing | med | M | todo | Marker at the right cauldron, placement personal best. |
| dungeon-term-times | Per-terminal times and personal bests | Odin | missing | med | S | done | PR #670 (#658). Melody title unverified. Needs recording. |
| dungeon-term-practice | Client-only terminal practice simulator | Odin | missing | med | M | todo | All six terminals, simulated ping; our solvers as checker. |
| dungeon-spirit-bear | F4 Spirit Bear spawn countdown | Odin | missing | low | S | todo | Needs a Thorn recording. |
| dungeon-chest-reveal | Reveal animation for Obsidian and Bedrock chests | SO | missing | low | M | todo | Cosmetic case-opening animation, also in Croesus. |
| dungeon-requeue | Automatic dungeon and Kuudra requeue | Odin | missing | low | S | skip | Sends a command on a timer without a key press (Hypixel automation rule). |
| dungeon-party-kick | Automatic party kick by stats | Odin | missing | low | S | skip | Sends /p kick automatically; dungeon-party shows joiners' stats instead. |

### Kuudra & Crimson Isle

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| kuudra-phase | Kuudra phase and objective HUD | SB | missing | high | L | todo | Requires tier-specific encounter state. |
| kuudra-supplies | Supply and fuel cell location guidance | SB | missing | high | M | done | #373, PR #387; needs recording. Include supply piles and delivery locations. |
| kuudra-safe | Safe position and pearl destination markers | SB | missing | high | M | todo | Requires verified arena coordinates. |
| kuudra-poison | Low or missing arrow poison warnings | SB | missing | high | S | done | #319, PR #335 (batch, local gate). Needs recording. |
| kuudra-danger | Kuudra danger and attack warnings | SB | missing | high | M | done | #468. Done 2026-12-17, PR #476. Floor tiles through BlockChanges; colour ladder unverified. Needs recording. |
| kuudra-health | Kuudra health and visible boss identification | SH/SB | partial | high | M | done | #448. Done 2026-12-17, PR #461. Adds optional body health to BodySeen and far huge-body reads. Needs recording. |
| kuudra-profit | Vesuvius chest profit and key costs | SH/SB | missing | high | L | todo | Share reward valuation architecture with dungeon chests. Beyond this: docs/mods/Odin.md. |
| kuudra-records | Per-profile Kuudra run history | SB | missing | med | M | next | Promoted 2026-12-18 02:23 to keep 10 queued. Track tier, duration and rewards. Brief ready (G:\sbu-manager\briefs\kuudra-records.md); Skyblocker keeps no runs, only faction, pet and key prices. |
| crimson-reputation | Faction reputation and daily quests | SH/SB | missing | high | L | todo | Include quest requirements and remaining reputation. |
| crimson-keys | Kuudra key and material requirements | SH | missing | med | M | todo | Show missing resources and faction prerequisites. |
| crimson-npcs | Pablo, Sirih and Avorius quest guidance | SH | missing | med | M | todo | Track requested items and quest phases. |
| crimson-dojo | Dojo rank and test-specific guidance | SH/SB | missing | med | L | todo | SB supports all seven tests. Keep assistance informational. |
| crimson-volcano | Volcano explosivity and eruption information | SH | missing | med | S | done | PR #670 (#660). `fishing.volcano`; Gusher window is an estimate. Needs recording. |
| crimson-sulphur | Sulphur Skitter and geyser indicators | SH | missing | low | M | todo | Recognize visible environmental effects. |
| crimson-matriarch | Matriarch encounter helper | SH | missing | med | M | todo | Track relevant encounter timing and objectives. |
| crimson-miniboss | Crimson miniboss respawn timers | SH | missing | high | M | done | PR #396. Learned respawn windows; needs recording. |
| crimson-rescue | Rescue mission waypoints | SH | missing | med | M | todo | Requires mission-specific location data. |
| crimson-vanquisher | Vanquisher alerts and coordinate sharing | SH | missing | high | M | done | #439, PR #454. Kill estimates wait on mob hit attribution. Needs recording. |
| crimson-ashfang | Ashfang orbs, souls and underling timers | SH | missing | high | L | todo | Distinguish blaze types and active mechanics. |
| crimson-hitboxes | Exe, Wai and Zee target indicators | SH | missing | low | M | todo | Improve identification of visible targets. |
| kuudra-build | Ballista build progress and unfinished piles | Odin | missing | high | M | done | PR #485 (#477). Per-pile %, Ballista card with rate and ETA, stun and loss alerts. Needs recording. |
| kuudra-crate-priority | Supply crate priority by pre spot | Odin | missing | med | M | todo | Display only; Odin's automatic party alert excluded. |
| kuudra-splits | Kuudra phase splits and personal bests | Odin | missing | med | M | done | #668, [PR #671](https://github.com/Maltenn/SkyblockUltimate/pull/671), merged 2026-12-18 02:51. Needs recording. |
| kuudra-fresh | Party Fresh Tools timers | Odin | missing | low | S | todo | From party messages; never send our own automatically. |
| kuudra-perks | Dim other roles' perks in the Perk Menu | Odin | missing | low | S | todo | Dims only (Odin blocks clicks). |
| kuudra-alignment | Cells Alignment time per party member | CW | missing | med | S | next | Promoted 2026-12-18 02:04 to keep 10 queued. Remaining Gyrokinetic alignment for you and each player who aligned you, from chat. Brief ready (G:\sbu-manager\briefs\kuudra-alignment.md); same module as combat-area-effects, one at a time. |
| crimson-sky | Darker Crimson Isle sky with Night Vision | SO | missing | low | S | todo | Adjustable brightness. |

### Rift

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| rift-time | Remaining Rift time and warnings | SH | missing | high | S | done | #274, PR #280. Needs recording. Prioritize low-time alerts and readable real-time conversion. |
| rift-motes | Motes item prices and earning rate | SH/SB | missing | high | M | done | PR #485 (#474). Adds experimental Prices.motesSell; tooltips, menu totals, earnings card. Needs recording. |
| rift-enigma | Enigma Soul waypoints and checklist | SH/SB | missing | high | M | done | PR #396. Soul position list ships empty (#397); needs recording. |
| rift-guide | Rift Guide objective highlights | SH | missing | high | M | done | #401, merged in batch PR #409 (2026-12-17). Needs recording. |
| rift-shy | Shy encounter warning | SH | missing | med | M | todo | Detect relevant encounter cues. |
| rift-creatures | Larva, Odonata and Blobbercyst identification | SH | partial | med | M | todo | Generic mob selection lacks Rift-specific recognition. |
| rift-crux | Crux Talisman progress and Volt warnings | SH | missing | high | M | done | #447. Done 2026-12-17, PR #461. Needs a Dreadfarm recording. Needs recording. |
| rift-kloon | Kloon hacking puzzle guidance | SH | missing | med | M | todo | Interpret visible puzzle information. |
| rift-mirror | Mirrorverse and laser parkour routes | SH/SB | missing | high | M | done | #561, PR #569; needs recording. Routes learned from own runs; bundled route file empty until playtest. |
| rift-dance | Dance Room timing and action prompts | SH | missing | high | M | done | #548, PR #555 (adds experimental TitleShown); titles need recording; title fact sink and api pattern declarations approved. |
| rift-maze | Upside-down and lava maze routes | SH | missing | med | M | todo | Requires verified route coordinates. |
| rift-metal | Living Metal and defense-block guidance | SH | missing | med | M | todo | Identify visible targets and relevant directions. |
| rift-orbs | Flying Motes orb indicators | SH | missing | low | M | todo | Track visible collectible effects. |
| rift-effigy | Blood Effigy locations and status | SH/SB | missing | high | M | done | PR #493. Done 2026-12-17. Needs recording. #483. Started 2026-12-17 15:33. `world.rift_effigies`: state from name tags, positions learned; no api change. |
| rift-melon | Healing melon indicator | SB | missing | med | S | todo | Provide contextual healing availability. |
| rift-berberis | Wilted Berberis gathering helper | SH | missing | med | M | todo | Track relevant gathering signals. |
| rift-vermin | Vermin and McGrubber progression | SH/SB | missing | med | M | done | PR #655 (#647). `world.rift_vermin` and `world.mcgrubber`. Needs recording. |
| rift-crafting | Punchcard and crafting room helper | SH | missing | med | M | todo | Show recipe steps and current ingredient needs. |
| rift-bacte | Bacte phases, tentacles and danger zones | SH | missing | high | L | todo | Requires verified phase transitions and arena geometry. |
| rift-snake | Rift Snake puzzle guidance | SH | missing | med | M | todo | Track puzzle state and suggested route. |
| rift-gecko | Sun Gecko encounter guidance | SH | missing | low | M | todo | Dedicated encounter signals required. |
| rift-timite | Timite collection and activity tracker | SH | missing | med | M | todo | Track progress and relevant environmental cues. |
| rift-race | Gunther race route | SH | missing | low | S | todo | Ordered checkpoint data. |
| rift-ubik | Ubik cube timer | SH | missing | low | S | todo | Parse activation and remaining duration. |

### Events (Diana/mythological, Jerry, Spooky, etc.)

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| diana-burrow | Detect nearby Griffin Burrows | SH/SB/SBO | missing | high | L | todo | Classify observed particles into start, creature and treasure burrows. |
| diana-arrow | Predict next burrow from arrow direction | SH/SB/SBO | missing | high | L | todo | SBO validates candidate grass blocks against Hub geometry. |
| diana-spade | Predict burrow from spade particle trail | SH/SB/SBO | missing | high | L | todo | SBO fits particle curves and rejects disproven guesses. |
| diana-chains | Track concurrent burrow chains and steps | SBO | missing | high | L | todo | Associate detected burrows with active chain progress. |
| diana-routing | Recommend efficient burrow order | SH/SBO | missing | high | L | todo | SBO groups nearby burrows and stabilizes route changes. |
| diana-travel | Recommend nearest useful warp | SH/SBO | missing | high | L | todo | SBO learns travel costs from previous trips. |
| diana-markers | Distinct burrow markers, beams and direction lines | SH/SB/SBO | partial | high | M | done | #405, merged in batch PR #419 (2026-12-17). Needs recording. |
| diana-faces | Identify unobstructed burrow surfaces | SBO | missing | med | L | todo | Show accessible visible surfaces around dying mobs. |
| diana-spade-sound | Suppress bugged spade sounds | SH/SBO | missing | low | S | todo | Filter specific repetitive sound events. |
| diana-rare | Inquisitor and rare mythological mob alerts | SH/SBO | partial | high | M | done | PR #426. #417. Worker started 2026-12-17 13:10. |
| diana-share | Share rare mythological mob coordinates | SH/SBO | missing | high | M | done | #542, PR #549 (batch, local gate + CI). No automatic chat; one-key share is a follow-up. |
| diana-lootshare | Personal lootshare damage progress | SBO | missing | high | L | todo | Estimate contribution from observed personal damage. |
| diana-mob-info | Mythological boss health and phase details | SBO | missing | high | M | done | #440, PR #454. Needs recording. |
| diana-kill-time | Rare mob fight timers | SBO | missing | med | M | done | PR #662 (#653). `world.diana_times`. Needs recording. |
| diana-sphinx | Sphinx question answer suggestions | SBO | missing | med | M | todo | Display answers for manual selection. |
| diana-griffin | Incorrect Griffin pet warning | SH | missing | high | S | done | #400, merged in batch PR #409 (2026-12-17). Needs recording. |
| diana-loot | Mythological loot and profit tracker | SH/SBO | missing | high | L | todo | Combine sack, chat and pickup data with prices. Beyond this: docs/mods/Skysoft.md. |
| diana-mobs | Mythological mob counts and dry streaks | SH/SBO | missing | high | M | done | PR #435 (#429). |
| diana-magic-find | Magic Find history on drops | SBO | missing | med | M | next | Promoted 2026-12-18 02:23 to keep 10 queued. Show best observed Magic Find per reward. Brief ready (G:\sbu-manager\briefs\diana-magic-find.md). |
| diana-crown | Crown of Avarice event statistics | SBO | missing | med | M | todo | Track session and mayor-wide progress. |
| diana-history | Archived Diana events and profit charts | SBO | missing | med | L | todo | Compare previous mayor periods and earnings. |
| diana-rates | Drop and spawn chance calculators | SBO | missing | med | M | todo | Estimate rates using supplied player statistics. |
| diana-gear | Personalized Diana gear and upgrade guide | SBO | missing | high | L | todo | Compare equipment, shards, pets and upgrade prices. |
| diana-achievements | Diana-specific achievement collection | SBO | missing | low | L | todo | Progression design belongs to Lucas. |
| hoppity-eggs | Hoppity egg locations and timers | SH/SB | missing | high | L | todo | Combine known locations, event state and collection status. |
| hoppity-collection | Rabbit collection and event statistics | SH | missing | med | L | todo | Track duplicate rabbits, rarity and collection progress. |
| hoppity-factory | Chocolate Factory upgrade efficiency | SH/SB | missing | high | L | todo | Compare upgrade price against production gain. |
| hoppity-tower | Time Tower availability reminders | SH/SB | missing | high | S | done | PR #307 (#301). everyday.time_tower; needs recording. |
| hoppity-rabbits | Stray rabbit and Hitman progress | SH | missing | med | M | todo | Track available catches and collection milestones. |
| hoppity-shop | Chocolate shop value and purchase safeguards | SH | missing | med | M | todo | Compare rewards and flag expensive mistakes. |
| event-carnival | Carnival game and ticket helpers | SH/SB | missing | med | L | todo | Include fruit, fishing, zombie games and objectives. |
| event-spook | Great Spook Primal Fear guidance | SH/SB | missing | med | L | todo | Include Math Teacher questions and encounter timers. |
| event-spooky | Spooky chest and trick-or-treat alerts | SH | missing | med | S | todo | Identify time-sensitive Halloween rewards. |
| event-jerry | Hidden Jerry spawn cooldown | SB | missing | high | S | done | PR #342 (#332). Needs recording. Track Jerrypocalypse spawn messages and next eligibility. |
| event-jerry-marker | Visible Jerry identification and direction | SH | partial | med | M | todo | Generic mob boxes exist without dedicated Jerry tracking. |
| event-winter | Jerry's Workshop and Reindrake reminders | SH | partial | med | M | todo | Calendar timers exist without encounter-specific assistance. Beyond this: docs/mods/Feesh.md. |
| event-frozen | Frozen Treasure identification and statistics | SH | missing | med | M | todo | Track discovered treasures and rewards. |
| event-raffle | Raffle task and unclaimed reward highlights | SB | missing | med | M | todo | Surface incomplete tasks and pending rewards. |
| event-anniversary | Anniversary tasks and cake tracking | SH | missing | med | M | todo | Include annual objectives and collected cakes. |
| event-gifts | Gift profit and unique gifting opportunities | SH | missing | med | M | todo | Track gifts exchanged, rewards and net value. |
| event-lobby | Seasonal lobby collectible waypoints | SH | missing | low | M | todo | Baskets, presents and event eggs require seasonal data. |
| event-stocks | Stock exchange and Stonks information | SH | missing | low | M | todo | Dedicated exchange prices and progression information. |
| event-bingo | Bingo objective tracking and guidance | SH | missing | med | L | todo | Requires current objective data and progression coordination. |
| diana-lobby | Alert when many strangers join the lobby | SS | missing | med | S | next | Promoted 2026-12-18 02:04 to keep 10 queued. Local title only; never posts to party chat (Skysoft does). Brief ready (G:\sbu-manager\briefs\diana-lobby.md); same module as diana-magic-find, one at a time. |

### Waypoints & navigation

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| nav-waypoints | Personal island-specific waypoints | SH/SB/SBO | done | high | S | done | Existing markers show beam, block outline, label and distance. Beyond this: docs/mods/Odin.md. |
| nav-style | Advanced waypoint appearance controls | SH/SB/SBO | partial | med | M | todo | Missing several distance, opacity and category-specific controls. |
| nav-ordered | Ordered route waypoints | SH/SB | partial | high | M | done | PR #524 (#513), merged 2026-12-17. Promoted 2026-12-17 16:20 to keep 10 queued. Existing guide infrastructure needs full ordered route management. Beyond this: docs/mods/CW.md, docs/mods/Skysoft.md. |
| nav-import | Import and export waypoint formats | SH/SB | missing | high | M | done | #537, PR #554 (2026-12-17). |
| nav-share | Share personal waypoints and coordinates | SH/SB/SBO | missing | high | M | done | PR #564 (#556), merged 2026-12-17. Needs a live recording for its unverified text. |
| nav-chat | Convert chat coordinates into temporary markers | SH/SB/SBO | missing | high | M | done | #375, PR #387; needs recording. Recognize common coordinate formats and expire old markers. |
| nav-fairy | Fairy Soul locations and completion tracking | SH/SB | missing | high | L | todo | Needs location dataset and reliable collection-state detection. |
| nav-relics | Spider's Den relic checklist | SB | missing | med | M | todo | Known locations plus collected-state tracking. |
| nav-area | Island and area navigation guide | SH | missing | high | L | todo | Build destination directory and connections between areas. |
| nav-warp | Suggest closest unlocked warp | SH/SBO | missing | high | M | done | #464. Done 2026-12-17, PR #470. Landings learned from the player's own warps; no mod coordinates. Needs recording. |
| nav-telepad | Named teleport pad destinations | SH | missing | med | S | done | #664, [PR #671](https://github.com/Maltenn/SkyblockUltimate/pull/671), merged 2026-12-18 02:51. Needs recording. |
| nav-races | Race and parkour waypoint routes | SH | missing | med | M | todo | Include Dungeon Hub races and Deep Caverns routes. |
| nav-tia | Tia relay waypoint guidance | SH | missing | low | S | todo | Display known relay positions and completion order. |
| nav-trevor | Trevor hunt and pelt animal guidance | SH/SB | partial | med | M | todo | Generic mob selection exists without active hunt state. |
| nav-barn | Treasure Hunter and Hungry Hiker clues | SB | missing | med | M | todo | Map daily hints to destinations or requested items. |
| nav-mushrooms | Glowing Mushroom identification | SB | missing | low | M | todo | Highlight visible collectible mushrooms. |
| nav-etherwarp | Etherwarp landing preview | Odin | missing | high | M | blocked | #489. Needs api: platform block ray (~60 blocks) or blockAt, plus sneaking and eye position on PlayerPosition; brief ready at the manager. Target block outline, fail colour when the warp would fail. Visual only. Promoted 2026-12-17 15:27 to keep 10 queued. |
| nav-route-tools | Route optimiser and structure-check route | CW | missing | low | M | todo | Nearest-neighbour reorder of an imported route and a structure-check route, on our own route format. |
| nav-line | Guide line to typed coordinates | CW | missing | med | S | todo | Command draws a line to x [y] z; clears on arrival. |

### Misc QoL

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| qol-settings | Searchable feature configuration | SH/SB/SBO | done | high | S | done | Existing searchable settings apply changes immediately. |
| qol-themes | Configurable visual themes | SH/SB/SBO | done | high | S | done | Shared styling across HUD and menus. |
| qol-hud-editor | Drag-and-drop HUD positioning | SH/SB/SBO | done | high | S | done | Existing editor supports contextual actions and stacked widgets. |
| qol-sounds | Custom event sound library | SH/SB/SBO | partial | high | M | done | PR #564 (#551), merged 2026-12-17. Needs a live recording for its unverified text. |
| qol-disable | Temporarily disable all features | SBO | partial | med | S | todo | Individual feature switches exist. Dedicated global control needs verification. |
| qol-calculator | Chat and sign calculator | SH/SB | missing | high | M | done | PR #398. Experimental api.text.TextInputs; needs recording (sign prompts). |
| qol-radial | Radial menu for common destinations | SB | missing | high | M | todo | User-selected menu and command shortcuts. |
| qol-quicknav | Quick navigation buttons in inventories | SB | missing | high | M | done | PR #586 (2026-12-17). Experimental api.item.MenuButtons, one command per click through the shared platform CommandSend; client game test 326/326; needs recording. |
| qol-profile | Player profile viewer | SB/SBO | missing | high | L | todo | Include skills, equipment, inventory and profile selection. |
| qol-networth | Profile net worth breakdown | SB/SBO | missing | high | L | todo | Requires profile data and comprehensive item valuation. |
| qol-party-finder | Activity-specific party discovery | SBO | missing | high | L | todo | Requires backend, listing requirements and manual party joining. |
| qol-party-check | Party requirement comparison | SBO | missing | med | L | todo | Compare available profile statistics against listed requirements. |
| qol-player-tags | Personal player markers and name tags | SH/SBO | missing | med | M | todo | Local identification preferences and optional cosmetic tags. |
| qol-discord | Discord Rich Presence | SH/SB | missing | med | M | todo | Configurable activity, island and privacy settings. |
| qol-cloud | Cloud settings and profile-data sync | SBO | missing | med | L | todo | SBO includes conflict review and three-way merging. |
| qol-alpha | Separate Alpha network data | SBO | missing | med | M | todo | Prevent test-server progress contaminating normal profile statistics. |
| qol-clips | Rare-drop video clip integration | SBO | missing | low | M | todo | Optional local Medal.tv integration. |
| qol-update | New mod version notification | SH/SB/SBO | missing | high | M | done | #500, PR #518; needs recording. `sbu.update_check`; new signed `releases` data set, SemVer compare, no download; needs releases entries in the data repo to do anything. Promoted 2026-12-17 15:55 to keep 10 queued. Check signed release metadata and show available versions. |
| qol-diagnostics | User-facing status and diagnostics report | SH/SBO | partial | high | M | done | #536, PR #554 (2026-12-17). |
| qol-minion | Minion status and upgrade requirements | SH/SB | partial | high | M | done | PR #493. Done 2026-12-17. Needs recording. #481. Started 2026-12-17 15:29. `items.minion_helper`: next-tier panel, costs learned from the player's own menus, Crafted Minions labels, Minions card; no api change. |
| qol-minion-storage | Minion storage XP and production estimates | SH | partial | high | M | done | PR #524 (#514), merged 2026-12-17. Promoted 2026-12-17 15:55 to keep 10 queued. Menu value exists without XP or production calculations. |
| qol-inferno | Inferno minion profit and fuel safeguards | SH | missing | med | L | todo | Requires specialized fuel costs and expected output data. |
| qol-fann | Fann pet training cost | SH | missing | low | S | todo | Compare training cost and expected XP. |
| qol-fame | Fame rank progression | SH | missing | med | M | todo | Show next rank requirements and relevant benefits. |
| qol-server-history | Recent servers and lobby history | SH | missing | med | S | done | #665, [PR #671](https://github.com/Maltenn/SkyblockUltimate/pull/671), merged 2026-12-18 02:51. Needs recording. |
| qol-limbo | Limbo and disconnect duration | SH | missing | low | S | todo | Record elapsed time and occurrence counts. |
| qol-menu-switch | Close stale menus after switching islands | SB | missing | med | S | todo | Prevent outdated screens lingering after transfer. |
| qol-fire | Adjustable fire overlay height | SB | missing | med | S | todo | Improve visibility while burning. |
| qol-night-vision | Adjustable night vision strength | SB | missing | med | M | todo | Configurable brightness effect. |
| qol-status-icons | Hide redundant status-effect icons | SB | missing | med | S | todo | Keep important temporary effects visible. |
| qol-teleport | Smooth teleport camera movement | SB | missing | med | L | todo | Visual smoothing requires careful position reconciliation. |
| qol-animations | Configurable item swing animations | SB | missing | low | M | todo | Local visual preference only. |
| qol-social | Hide fake players from social screens | SB | missing | low | S | todo | Filter NPC entries from player lists. |
| qol-hotkey-context | Context-aware command keys and shared presets | SO | partial | high | M | done | #499, PR #518; needs recording. `core.keys` plus CommandKeys/SbuCommands; reuses the rule expression parser, SBU-KEYS1 share strings, migration of old keys. Promoted 2026-12-17 15:55 to keep 10 queued. /sbu key has flat keys. Add conditions (island, area, class, mayor, plot, and/or/not) and share strings. Still one command per press. |
| qol-streamer | Streamer mode against stream sniping | CW | missing | med | M | todo | One switch: scramble lobby id, hide tab list, F3 and route markers and chat coordinates; a chip shows it is on. Useful for Lucas's videos. |
| qol-cursor | Keep cursor position when menus open | Odin/SS | missing | med | S | todo | Restore only when a menu reopens within a short window; no clicks. |
| qol-camera | Skip front-facing third-person view | Odin | missing | low | S | todo | Local camera preference. |
| qol-zoom | Camera zoom key | SS | missing | med | S | todo | Hold or toggle, scroll adjust, smooth transition. |
| qol-warp-alias | Short warp commands such as /garden | SS | missing | med | S | todo | Typed client command maps to one /warp; skip names Hypixel already owns. |
| qol-resource-pack | Keep the SkyBlock resource pack between servers | SS | missing | med | S | todo | Avoid repeated pack reloads on lobby changes. |
| qol-hud-fixes | Vanilla HUD fixes for hearts and crosshair | SS | missing | low | S | todo | Merged absorption hearts, no heart bobbing, centered crosshair. Check the overhaul bars first. |
| qol-hide-recipe | Hide recipe book and 2x2 crafting grid on SkyBlock | SS | missing | low | S | todo | Inventory cleanup. |
| qol-screenshots | Screenshot manager and clipboard copy | SS | missing | low | M | todo | Local only; no upload service. |
| qol-dropped-scale | Dropped item size by rarity | SS | missing | low | S | todo | Cosmetic. |
| qol-block-overlay | Custom targeted block outline | SS | missing | low | S | todo | Colour and fill; optional held-item condition. |
| qol-island-clouds | Hide clouds on chosen islands | SO | missing | low | S | todo | Default on for Dwarven Mines and Crystal Hollows. |
| qol-mute-stereo | Mute Stereo Pants music from other players | SO | missing | low | S | todo | Sound filter. |
| qol-text-replace | Replace text anywhere on screen | SO | missing | low | M | todo | chat-replace covers chat only. |
| qol-player-animals | Render players as animals | SO | missing | low | L | todo | Cosmetic; fits the client cosmetics track. |
| qol-auto-announce | Automatic party or chat announcements on game events | Odin/SO/SS | missing | low | S | skip | Hypixel rules: chat sent with no input (Odin ~15 announces, SO Mineshaft/Hotspot auto modes, Skysoft rare drops). Offer click or key to share only. |
| qol-party-transfer | Automatic party transfer on chat request | CW | missing | low | S | skip | Sends /p transfer in reaction to another player's chat. |
| qol-griefers | Shared griefer list check per lobby | CW | missing | low | M | skip | Tracks named players from a third-party list (harassment risk). |
| qol-auto-sprint | Auto Sprint | Odin/SS | missing | low | S | skip | Named as disallowed on Hypixel's Allowed Modifications page. |
| qol-menu-keys | Keys that click wardrobe, pet, loadout or leap slots | Odin/SS | missing | low | S | skip | Automatic menu interaction (Hypixel 2021 QoL post); item-loadouts shows the info instead. |

### Performance

| ID | Feature | Who has it | Ours | Value | Effort | State | Notes |
|---|---|---|---|---|---|---|---|
| perf-particles | Reduce excessive particle rendering | SH/SBO | partial | high | M | done | #457. Done 2026-12-17, PR #466. Off by default; FPS unmeasured in game. Needs recording. |
| perf-distance | Limit distant entity rendering | SH | partial | high | M | done | #441, PR #454. Off by default; needs FPS measurement. |
| perf-dead | Suppress dead entity rendering | SH | missing | med | S | todo | Avoid rendering entities during unnecessary death frames. |
| perf-damage | Limit damage-number clutter | SH/SB | done | high | S | done | Existing render budget caps visible damage numbers. |
| perf-stands | Reduce unnecessary armor stand rendering | SH | done | high | S | done | Decorative stand suppression exists. Performance impact remains unmeasured. |
| perf-players | Reduce crowd rendering in busy areas | SH | done | high | S | done | Strong preset supports busy-island player suppression. |
| perf-armor | Hide unnecessary player armor layers | SH | missing | med | M | todo | Reduce equipment rendering while preserving player visibility. Beyond this: docs/mods/SkyOcean.md. |
| perf-ghost | Clean up stale visual entities | SH | missing | med | M | todo | Requires safe identification of obsolete client-side entities. |
| perf-fishing | Reduce other players' fishing effects | SH/SB | missing | high | M | done | #354, PR #359; needs recording. Context-aware rod, bobber and particle suppression. |
| perf-dungeon | Suppress excess post-boss dungeon effects | SH | partial | med | M | todo | General limits exist without dungeon completion detection for rendering. |
| perf-chunks | Cache previously observed Hub terrain | SBO | missing | med | L | todo | SBO maintains terrain data for distant burrow calculations. Beyond this: docs/mods/Skysoft.md. |
| perf-shaders | Explicit Iris shader compatibility | SB | missing | med | L | todo | Requires shader-specific testing of custom HUD and world rendering. |
| perf-world-clutter | Hide falling blocks, lightning, sky flash and XP orbs | Odin/SO | missing | med | S | todo | Separate toggles; complements perf-particles and perf-dead. |
| perf-sludge | Hide mass Sludges in the Crystal Hollows | CW | missing | low | S | todo | Hide once a crowd is present; hiding only. |
