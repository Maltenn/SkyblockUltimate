# Skyblock Ultimate

One all-encompassing, cohesive and efficient client mod for Hypixel SkyBlock. Two people work on it
(Marc, GitHub `Maltenn`, and a friend), each with their own AI assistant. This file is the shared
context for every assistant and every person working here. **The newest notes are in [docs/notes/](docs/notes/README.md): read them too
(`cat docs/notes/2*.md`), and write yours there, one file per piece of work, not here.** Lines added here put every open pull request in
conflict; a review round moves notes into this file.

## Start here (every session, every assistant)

Whoever opens this repo, Marc, Lucas, or an assistant (Claude Code, Codex, ChatGPT), starts the same way:

1. `git pull --rebase` (or clone `https://github.com/Maltenn/SkyblockUltimate`).
2. **What to do first:** `node tools/todo.mjs next` (or `next lucas` / `next marc`) prints that
   person's list in order, each with its first step, from [docs/next.json](docs/next.json); Discord
   shows the same with `/next` and at the top of `#board`. Keep `docs/next.json` current when you
   open, finish or re-order an item for a person. **Whole to-do list:** `node tools/todo.mjs`. It shows what you have claimed, what is free to
   claim (items meant for you first, then by priority) and what someone else is on. `--all` adds
   ideas; `show <n>` prints one item with its comments. Needs Node 22+ and a GitHub login:
   `gh auth login` once, or a `GITHUB_TOKEN` with Issues read/write on this repo. Without Node:
   `gh issue list --label todo --search "no:assignee -label:doing"`.
3. **Claim before you start:** `node tools/todo.mjs claim <n> --agent "<your assistant>"`. A claim =
   you are assigned, the issue is labelled `doing`, and a comment says so. The script refuses an
   item someone else has, and one labelled for the other person unless you pass `--force` after
   asking them. **Never work on an issue assigned to someone else.** Only claim what you will start
   now; one or two items at a time.
4. **Work it:** branch from main (`<name>/<short-topic>`), follow the rules below, write what you
   learn into `docs/`, commit and push as you go. For a long item, leave progress on the issue:
   `node tools/todo.mjs note <n> "done X, left Y"` (it shows in Discord `#activity`).
5. **Finish:** open a PR, merge it once CI is green, then `node tools/todo.mjs done <n> "PR #<pr>"`.
   Cannot finish? `node tools/todo.mjs release <n> "why"` gives it back with the reason.
   Found more work? `node tools/todo.mjs new "Title" --body "..." [--for lucas|marc] [--priority high]`
   (`--idea` for something not decided yet).

Owner labels: `for-lucas` (GitHub `v1dd7`) and `for-marc` (`Maltenn`) say who an item is meant
for; no label means anyone. Ideas (`idea`) are not decided: talk them through with the other person
(Discord `#ideas`) before building. Lucas owns progression design (quests, achievements, mod
levels): do not build it without Lucas. The Discord `#board` and `#activity` follow the issues on
their own; `/start` and `/done` in Discord do the same as `claim` and `done`.

Guides (also pinned as threads in Discord `#plans`): [setup for Lucas](docs/guides/lucas-setup.md),
[guided recording](docs/guides/recording.md), and **[how both assistants work
together](docs/guides/working-together.md)** (handoffs, and the steps for processing a recording).
Read the last one before picking up anything the other side started.

## Working rules (for people and assistants)

1. **Pull before you start**: `git pull --rebase`.
2. **Write findings down as you go**, in `docs/`, not only in a chat or a private memory.
   Decisions go in `docs/decisions.md`, research in `docs/research/` or `docs/mods/`, and what the next session
   must know in a new file in `docs/notes/`.
3. **Commit and push between tasks**, so the other person can always pull the latest:
   small commits, clear messages. Work that changes code goes on a branch and through a pull request.
4. **Other authors' mod code.** The reference mods are studied locally in `sources/`
   (git-ignored) and never committed wholesale. Default: re-implement the idea in our own code.
   We are LGPL-3.0-or-later ([why](docs/research/license.md)), so a file may be adapted from an
   MIT, Apache-2.0 or LGPL-3.0(-or-later) project if it keeps the original notice and the commit
   message names the source. SkyHanni (LGPL-2.1) and anything unclear: ideas only.
   **Data too (Marc, 2026-12-24):** lists and positions from MIT, BSD, Apache-2.0 or LGPL-3.0 projects are welcome, with
   project, commit, licence and notice beside the file. SkyHanni-REPO (its data) is MIT. Never GPL or AGPL data
   (Skyblocker's dungeon rooms come from a GPL project). Say what is not checked live; never claim a list is complete.
   **Credits stay minimal (Marc, 2026-12-24):** new work adds only the notices a licence requires, in the licence file
   beside the data or code, never on in-game screens. Keep every required notice; never claim we collected others' data.
5. No secrets in the repo: API keys go in `.env` (git-ignored).
6. **Keep the GitHub issues in sync with the work** (they are the to-do board in Discord). When you
   start something, find its issue (or open one) and claim it (`node tools/todo.mjs claim <n>`:
   assigned to you plus `doing`, see "Start here"); when it is done, merged or
   approved, close it with a comment linking the PR or decision. Open follow-up issues for what is
   left. Check the open issues at the end of every task so the board never shows finished work.
7. **Every big plan gets a Discord thread** (Marc). Write the plan as a doc in `docs/` and add an
   entry to [docs/plans.json](docs/plans.json). When it lands on main, a workflow posts it as its
   own thread in the `#plans` forum and posts an update there every time the doc changes.
8. **This repo goes public at the first beta.** Keep private terms between Marc and Lucas (time,
   money split, contracts) and personal details out of it, in code, docs, issues and commits.
9. **Pull requests:** one per piece of work, its body says who asked for it and links the issue
   (`Closes #<n>`, `Part of #<n>` or `No issue: <why>`; the template has it, and the "Linked
   issue" check fails without it and claims the issue for the PR's author). Merge once CI is green; ask the other person first when it changes something
   they own or a decision they made. **Lucas's pull requests (Marc, 2026-12-15):** docs and data
   merge on green; anything that changes code (Java, JavaScript, Rust, Python, workflows, build
   files) needs one approving review, from Marc or from Marc's assistant on Marc's behalf, before
   it merges. Never merge red CI, and never skip or disable a test to get green.
10. **Decompiled or downloaded code from other mods** stays in `sources/` (git-ignored), never in a
   commit, a doc or an issue. That goes for data tables too: adapt them (rule 4) from the project's published
   source, never from its jar, and name the commit in the file.
11. **Better, not equal (Marc, 2026-12-14).** The goal is to own this market. A feature ships only
   when it beats the best version in SkyHanni, Skyblocker and SBO, not when it matches it: check
   their version first (docs/mods/), name in the PR what ours does better, and list what is still
   behind in [docs/better-than.md](docs/better-than.md). Matching is a step, not the finish.
12. **UI style (Marc, 2026-12-14):** really clean, smooth, minimal wording, responsive, blue
   (the `modern` theme). Short labels, the accent colour for titles, animate instead of jump.
13. **Codex for mechanical work (Marc, 2026-12-15):** sessions on Marc's PC hand mechanical jobs
   (tests, ports, renames, boilerplate) to Codex by default, and review what comes back.
14. **Game text from proven sources (Marc, 2026-12-17, after his live playtest).** Every pattern for
   chat, action bar, sidebar, tab list, menus, lore or name tags is checked against a reference mod
   that reads the same text live (SkyHanni, Skyblocker, SBO and the others in docs/mods/): their
   example strings become our examples, every variant they handle is covered, and the catalogue
   entry is `OBSERVED` with the source named. Game text never gets a feature-local regex. Text no
   reference mod reads stays `UNVERIFIED` ("no reference") with a playtest step. Input handling
   (key binds, text fields, signs, screen clicks) is covered by the client game test.

## Status

- **Always-on feature work (Marc, 2026-12-16):** an hourly manager run on Marc's PC (scheduled task
  `sbu-feature-manager`) keeps up to 4 Codex workers building features from SkyHanni, Skyblocker and
  SBO, then reviews and merges them. Backlog and state: [docs/parity.md](docs/parity.md) (484
  features); playbook: [docs/guides/manager.md](docs/guides/manager.md). To take a row by hand, set
  it to `lucas` or `marc` first so the manager skips it. The manager batches one PR per run and
  merges when its local build and test gate and GitHub CI are green (the repo is public since 2026-12-17,
  so Actions are free).
  **The repository is public since 2026-12-17** (issue #17; audit and after-steps in
  [docs/guides/going-public.md](docs/guides/going-public.md)), so CI runs free on GitHub's runners again.
  Landed so far: slayer RNG meter (#211), fishing profit (#212), active pet panel (#213), Glacite
  cold (#222), crop milestones (#223), drill fuel bars (#224), Croesus chests (#225), slayer spawn-soon (#230), HotM perks (#231), visitor
  offer value (#232), mayor and election (#233), quiver (#238), pet XP tooltip (#239), dungeon splits (#240), Zealots (#241), auction outbid (#242), NPC sale protection (#243), HotM costs (#245), fishing bait (#252), slayer kills
  left (#253), dungeon Mimic/Prince/Bat (#254), Bits (#255), composter inputs (#256), essence and stars
  (#257), Wishing Compass (#258), Three Weirdos (#265), chat channel (#266), bite alerts (#267), sack changes (#268), deployables (#269), Metal Detector (#270), sea creature species (#277), Quick Craft guard (#278), Blaze daggers (#279), Rift time (#280), Magical Power (#281), wrong farming tool (#282), sell method (#288), commission targets (#289), chat copy (#290), area boss timers (#291), active effects (#296), miniboss highlights (#297), corpse profit (#298), rarity backgrounds (#299), rare sea creatures (#300), Time Tower (#307), spray advice (#309), foraging tree progress (#310, new `features/foraging`), Tic-Tac-Toe (#311), slayer levels (#316), auction listing price, ability cooldowns, next milestone crop, fishing clutter, Crystal Nucleus, Kuudra arrow poison, item wiki, Starts With terminal, wood rates, command autocomplete (batch #335), Yang Glyph and Nukekubi markers (#336), Hidden Jerry, Mineshaft pity and Bazaar quantities (batch #342), pest plot markers (#343), wardrobe loadouts, slayer profit, chat filter categories, trophy fish collection and Heart of the Forest (batch #344), Blaze puzzle order, gemstone profit, mob health and Target card, Sweep and enchantment lore (batch #356, adds the experimental `Tooltips.rewriteLore` api), connection ping and server TPS (#357), blocks per second, fishing-crowd render savings, compact damage numbers (adds the experimental `NameTagText` api) and personal dungeon secrets (batch #359), player-trade value and the pickup log (batch #364), commission route, farming speed and angles, Blaze fire pillars, Moonglade beacon tuning, slot cooldowns and chat routing (batch #377), consumable protection, dungeon doors and keys, Kuudra supplies, the lasso HUD, chat coordinates and Garden plot borders (batch #387), Spirit Leap selector, Crimson miniboss timers, Backpack and Ender Chest previews, shards and Enigma Souls (batch #396), chat and sign calculator, dungeon teammates and the Voidgloom laser countdown (batch #398), sack contents (#402), critters, starred dungeon mobs, the Griffin pet check and the Rift Guide (batch #409), Island Beacon, Nukekubi heads, Hunting Box, Bazaar order watch, Quiz answers and Diana burrows (batch #419), terminal order, SkyBlock XP in chat, rare Diana mobs, slayer records and auction comparison (batch #426), specialized slot labels, confirmation prompts, Ice Fill (adds the experimental read-only `Mobs.blockAbove`), Totem of Corruption, Diana dry streaks and slayer rewards (batch #435), slot locks, Garden plot costs, Blood room timers, Vanquisher alerts, Diana boss info and distance limits (batch #454), sea creature fights and Sky Mall (batch #455), equipment beside the inventory, Simon Says (adds the experimental `BlockChanges` api), Rift Crux and Volt and Kuudra health (batch #461), treasure chest timers and particle filtering (batch #466), Lights On terminal, lootshare range and warp suggestions (batch #470), upgraded item value (#471), Kuudra danger and mining tick breakpoints (adds the experimental crosshair `PlayerPosition.target()`, batch #476), fishing area trackers and Auction House search (batch #479), Rift Motes (adds the experimental `Prices.motesSell`), the Livid finder (adds the experimental `Mobs.tagColor`) and Kuudra build progress (batch #485), weather forecasts (#486), the Barn fishing timer, the Minion helper, Color and Same Color terminals and Blood Effigies (batch #493), Bonzo/Spirit/Phoenix savers, pinned sack items, Ragnarock alerts and the SkyBlock Level bar (batch #495), F7 tick timers, manual timers, the Bazaar fill estimate, context-aware command keys and signed update notices (`/sbu update`, batch #518), the Boulder solver, ordered routes, minion storage estimates, the full inventory warning, Fire Freeze and the Golden Fish timer (batch #524), sack watch alerts and Creeper Beams (batch #543), the Ice Path solver, dungeon item quality and Diana sharing (batch #549), `/sbu diagnostics`, waypoint import and export, dungeon salvage marks, non-adjacent chat repeats and the Arrow Align solver (adds the experimental item-frame reads `Mobs.watchFrames`, batch #554), the Dance Room helper (adds the experimental `TitleShown` title facts), Discord-bridge formatting and the Teleport Maze tracker (batch #555), George pet sale advice, the custom sound library (adds the experimental `SoundChoice`/`SoundLibrary`), the Superior Dragon alert, the treasure fishing tracker and coordinate sharing (batch #564), Mirrorverse parkour routes, Nearby Legion and Bobbin' Time (adds the experimental worn-armor values and bobber capture), Superpairs memory and the End Stone Protector (batch #569), Broodmother stages, experiment profit, the party roster (adds the experimental `Party` api from the Mod API party packet) and the ready-to-fish check (batch #572), Crystal Nucleus profit and wrong slayer quest warnings (batch #575), Moby-Duck and Salt timers (#579), Supercraft max and compact catch messages (adds an experimental styled `ChatFilter` decision, batch #584), quick navigation tabs (adds the experimental `MenuButtons` api and one shared platform command send, #586), pet leveling profit and runic/corrupted mobs (batch #590), fishing personal bests (#591), the Fetchur daily item and personalized rare drops (batch #592), mob type names and honeyhive timers (batch #595), compact potion, bestiary and coin messages, Worm and Scatha alerts, the stats tuning overview and Greenhouse growth timers (batch #599), the Bloodfiend helper, the Huntrap guard (adds the experimental `ItemGuard.Action.MENU`), charge bottles and the Suspicious Scrap tracker (batch #605), the pest bait guide (#608), longer chat history kept across restarts, NPC shop resale profit, the Puzzler solver and infested plots in Configure Plots (batch #613), the Queen Ant warning, the Anvil helper and rod part labels (batch #614), profile icons in chat (adds the experimental `ChatFilter.Insert`, #622), Ghosts, pest profit, Dwarven dailies, junk books, evolving and stacking progress and phantom sounds (adds the experimental `Sounds.quiet`, batch #623), live yaw and pitch, Floor Drops and the personal to-do list (`/sbu todo`, batch #628), Power Stones, armor stacks and Ferocity and fishing share keys (batch #636), Thunder Sparks (adds the experimental `Mobs.heldHeads`), summons and Garden visitor markers (batch #641), Galatea and Torrhus plants (adds the experimental `Mobs.blockCount`), the Stats card (adds the experimental `PlayerPosition.vitals()`), reforge advice, the Arachne helper, Trophy Frogs and goblins (batch #648), compactor and deletor contents, cocoons, Crop Fever and Harvest Feast, Excavator profit, dungeon puzzle status, Vermin and McGrubber (batch #655), Chronomatron, the visitor log, dungeon blessings, Glacite gem veins, Diana fight timers and Bestiary progress (batch #662), Bazaar reorder, the Vacuum Bag, F7 terminal times, the Revenant explosion, the volcano and Flowstate (batch #670, also fixes features scoped to our island ids instead of the live mode: compare through the experimental `Islands.id`), teleport pads, recent servers, Composter upgrades, Crystal Hollows zone borders, Kuudra splits and Ultrasequencer (batch #671), changed-line marks in tooltips, the Cells Alignment timer, the Diana lobby alert and the Efficient Miner spread map (adds the experimental `VisibleBlocks` api, batch #733), Diana Magic Find, Catacombs chest profit, the visitor shopping list (adds the experimental `SackStock`) and dying mobs (`performance.dead`, adds the experimental `RenderLimits.Dying`, batch #739), the daily Bazaar limit (#742), Kuudra run history and world clutter (`performance.clutter`, adds the experimental `RenderLimits.Clutter`, batch #744), item values that follow the profile (`prices.valuation`: NPC prices on Ironman, Stranded and Bingo; adds the experimental `api.price.Valuation` and `Prices.worth`, #746), the fire overlay (`performance.fire`, adds the experimental `RenderLimits.Fire`) and the Healing Melon indicator (batch #751), the F6 Terracotta timer and rare crop drops (batch #752), the Pickobulus preview (visible blocks only; adds the experimental `VisibleBlocks.aimed`/`cube` and `BlockCube`, #760), the status icon filter (`performance.status_icons`, off by default, adds the experimental `RenderLimits.StatusIcons`), Spooky Festival chests and Kuudra pearl throws and safe spots (`combat.kuudra_spots`, batch #765), Goldor tasks (`dungeons.terminal_hud`, the F7 phase 3 overview, #766), Bazaar flips (`items.bazaar_flip`: invested coins, realised profit and tax from the Bazaar chat lines), Garden shops (`garden.shops`: coins per Brass, medal and pest at Anita, SkyMart and Phillip) Kuudra keys (`combat.kuudra_keys`, batch #775), F3 Guardians (`dungeons.guardians`, one panel for all four with Hold/Kill calls, #778), Pablo, Sirih and Avorius guidance, Critter Capsules, a session-only feature pause and unclaimed contest rewards (batch #781), Sphinx answers, the chocolate shop value and Attribute fusion (batch #784), class milestones, farm start markers, Supercraft presets and Ender Nodes (adds the experimental `Particles.watchSent`, batch #791), Shadow Assassin jumps, the guide line to typed coordinates, external auction history, Fire Veil and Gyro areas and the pest warp key (batch #818), the Throwing Axe, the Matriarch, Shy warnings, the secret chime, gift profit and Hoppity strays and Hitman (batch #822), Spring Boots charge and heights, Rift Larva and Odonata marks and Frozen Treasure statistics (batch #826), the Desert Temple helper (#830), Tarantula egg sacs and short warp commands (`/crypt`, `/sbu alias`, batch #832), M7 relic timing and Rift Living Metal (batch #838), the Builder's Wand preview (adds the experimental `FacePlane`), Crown of Avarice statistics and Kuudra crate priority (batch #842), the lava view for lava fishing (`fishing.lava_view`, adds an experimental lava entry in `RenderLimits`) and dungeon rare rewards (`dungeons.rare_rewards`, batch #849), clean trees on Galatea (`foraging.clean_trees`, adds the experimental `RenderLimits.TreeDebris`) and menu focus (`items.menu_focus`, adds the experimental `SlotOverlays.addPlayerSlotTints`, batch #854), dungeon clutter and a clean end (`dungeons.cleanup`, adds the experimental `RenderLimits.Props`/`EndScene`) and Jerry's Workshop and Reindrake reminders (`everyday.winter`, batch #864), Terracotta guidance on Galatea (`foraging.terracotta`, adds the experimental `Mobs.blockFacing`), Crimson Isle rescue missions and Rift Kloon hacking (batch #868), Bazaar price history and order depth beside the product page (`items.bazaar_graph`, adds core `BazaarHistory`), rare room alerts and Jerry markers (batch #869), the player armor filter (`performance.armor`, off by default, adds the experimental `RenderLimits.Armor`, #872), the Trevor hunt guide (`combat.trevor`, Theodolite readings intersected into one spot) and the Rift Berberis helper (`world.rift_berberis`, batch #875), F7 Target Practice and Lights On guidance (`dungeons.devices`, adds the experimental `Mobs.blockPowered`) and Century Raffle highlights (`everyday.raffle`, batch #876), Rift Timite timers (`world.rift_timite`) and Fame Rank guidance (`items.fame`, batch #880), Glacite Mineshaft marks (adds the experimental worn-item reads), New Year Cakes and Jacob contest medal pace (batch #884), Diana odds (`world.diana_rates`), fishing hotspots (`fishing.hotspots`) and dragon profit (`combat.dragon_profit`, batch #887), the Rift Living Metal Snake guide (`world.rift_snake`, #891), the post-boss dungeon clean end, Alpha network data kept apart (`alpha-` profile keys, `SkyblockValues.ALPHA`), the Rift Punchcard and Craft Room helper (`world.rift_crafting`), Park foraging quests (`foraging.quests`) and scrolling tall tooltips (`items.tooltip_scroll`, batch #897), Treasure Hunter and Hungry Hiker clues (`world.barn_clues`, #902), adjustable Night Vision strength (`performance.night_vision`, adds the experimental `RenderLimits.NightVision`, #903), chat format (`everyday.chat_format`, off by default, adds the experimental `ChatFilter` layout decision) and F7 terminal practice (`/sbu practice`, `dungeons.term_practice`, batch #907), stale visual entities (`performance.stale`, off by default), the farming mouse lock (`garden.mouse_lock`), race and parkour routes (`world.races`) and personal player tags (`combat.player_tags`, `/sbu tag`, batch #909), the camera zoom key (`everyday.zoom`, `/sbu zoom`, adds the experimental `api.render.CameraZoom`, #916), the waypoint look (`world.waypoint_style`, adds the experimental `api.world.MarkerLooks`), Discord status (`social.discord`, new `features/social`) and menu and tooltip size (`items.gui_scale`, batch #922), and the collection log (`/sbu log`, every rare drop by source with kill counts and unlock banners, [docs/collection-log.md](docs/collection-log.md)), M7 dragon timers and priority (`dungeons.m7_dragons`, adds the experimental `BodyDeath`) and Crystal Hollows locations (`mining.hollows_locations`, batch #923), Farming Fortune per crop (`garden.fortune`, adds the experimental `api.item.StatPatterns`), Kuudra chest profit (`combat.kuudra_profit`, takes over the Kuudra marks from Croesus), streamer mode (`everyday.streamer_mode`, off by default, adds the experimental `api.text.DisplayMasks`) and REI/JEI recipe viewers (`items.recipes`, recipes from NotEnoughUpdates-REPO, MIT, batch #925), Attribute levels and shard costs (`foraging.attributes`, #929), and the radial command wheel (`everyday.radial`), the Crystal Hollows map (`mining.hollows_map`) and the accessory helper (`items.accessories`, adds the experimental `api.item.CatalogFacts`, batch #931), the Water Board solver (`dungeons.water_board`, adds the experimental `Mobs.watchArea`) and the Kuudra overview (`combat.kuudra_overview`, batch #934), crafting cost and profit (`items.craft_cost`, adds the experimental `api.price.CraftCosts`; recipes load in core without REI/JEI) and the held HUD layer (`everyday.hud_layer`, adds the experimental `api.hud.HudLayer`, batch #940), and the Glacite Tunnels map (`mining.tunnels_map`, learned from the player's own walk) with own-cost reviews of foraging and performance (batch #941), the Ashfang fight helper (`combat.ashfang`, #945), and Faction reputation and quests (`combat.crimson_quests`), Diana loot (`world.diana_loot`), the dungeon Party Finder (`dungeons.party_finder`) and visitor craftability (in `garden.visitor_stock`, adds the experimental `api.item.RecipePlan`, batch #947), and Hoppity egg timers and learned spots (`world.hoppity_eggs`) and tab sections as HUD cards (`everyday.tab_widgets`, `/sbu tab`, adds the experimental `Hud.add(widget, visibility)`, batch #953), the Dojo guides and scores (`combat.dojo`), the Diana spade guess (in `world.diana_burrows`, adds the experimental `ParticleSent.speed`) the mining weight (`mining.weight`, an offline Coleweight score, batch #957), Carnival helpers (`everyday.carnival`), Chocolate Factory upgrade advice (`items.chocolate_factory`) and the dungeon map (`dungeons.map`, a redraw of the Magical Map only; adds the experimental `api.world.DungeonMaps`, batch #964), and the farming weight (`garden.weight`, an offline Elite score) and the Diana arrow guess (in `world.diana_burrows`, adds the experimental `Mobs.watchColumn`, batch #965), the Wardrobe overview (`items.wardrobe`, takes over the Loadouts set list) and Great Spook Primal Fears (`everyday.great_spook`, batch #970), concurrent Diana burrow chains (in `world.diana_burrows`) and the Hoppity rabbit collection (`everyday.hoppity_collection`, batch #975), the dungeon copilot (`dungeons.copilot`, patterns in the experimental `api.skyblock.DungeonCopilotPatterns`), the crafting shopping list (`items.shopping_list`) and quiet fishing sounds (`fishing.mute`, off by default, batch #979), the DNA Analyzer and Phantomleaf finder (`garden.dna_analyzer`, `garden.phantomleaf`, #982), Museum donations (`items.museum`), Kuudra Fresh Tools timers (`combat.kuudra_fresh`) and the planned Diana burrow route (in `world.diana_burrows`, batch #983), the auction browser (`items.ah_browser`), the profile viewer (`everyday.profile`, `/sbu pv`) and learned Diana travel times (in `world.diana_burrows`, batch #998), dungeon room identification (`dungeons.rooms`, room cores from Odin, BSD-3) and the recipe book (`items.recipe_book`, `/sbu recipe`, batch #1003), profile net worth (in `everyday.profile`), Diana loot share progress (in `world.diana_rare`, adds the experimental `EntityAttacked`), the Inferno minion (`items.inferno_minion`), Dungeonbreaker charges (`dungeons.breaker`) and Sludge crowds (`performance.sludge`, off by default, batch #1008), Starlyn coupon shops (`foraging.coupons`), Dark Auction results (`items.dark_auction`) and Dark Monoliths (`mining.monolith`, spots learned by the player, batch #1018), Diana gear upgrades (`world.diana_gear`, adds the experimental `api.skyblock.AttributeLevels`), the Room done line (in `dungeons.map`), the Bazaar refresh countdown (in `items.bazaar_graph`, adds the experimental `Prices.bazaarRefresh`) and time away in Limbo or kicked (`everyday.away`, adds the value `hypixel.limbo`, batch #1023), Bits gained and a local clock, Wisp healing pools (in `combat.ability_areas`), the forest lottery (`foraging.lottery`), the next dungeon cooldown and F4 Spirit Bear (`dungeons.next_run`, `dungeons.spirit_bear`), item details in tooltips (`items.details`), Chumcap buckets, clouds and Night Vision sky per island (`performance.sky`, off by default, adds the experimental `RenderLimits.Sky`) and Bacte (`world.rift_bacte`, batch #1039), and the Fossil Muncher (`mining.fossil_muncher`), chat channel icons and timestamps (in `everyday.chat_format`, adds the experimental `api.text.ChatDisplay`), dungeon room marks (`dungeons.room_marks`, `/sbu room`, adds the experimental `ClipboardText`), Fann pet training (in `items.pet_leveling`), Glowing Mushrooms and Ubik's Cube (`world.glowing_mushrooms`, `world.rift_ubik`), Lotum frogs (in `foraging.critters`) and Kuudra perk dimming (`combat.kuudra_perks`, off by default, batch #1050), and areas learned from your own walk (`world.areas`, `/sbu area`), trophy fishing spots (`fishing.trophy_spots`), Dwarven Mines carpet colours (`mining.carpets`, off by default, adds the experimental `BlockLooks`), the Throwing Axe trail (in `foraging.clean_trees`), chat peek (`everyday.chat_peek`, adds the experimental `ChatPeek`), the Obsidian and Bedrock chest reveal (`dungeons.chest_reveal`, off by default), the Sun Gecko (`world.rift_gecko`, adds the experimental event `ComboBar`), Mystic Marsh atoms (`combat.atoms`, adds the experimental `Mobs.headBox`), Nessie and Puddle Jumper routes (`fishing.creature_routes`), straight crops (`garden.steady_crops`, off by default, adds the experimental `SteadyBlocks`), shulker colours (`foraging.shulker_colors`, off by default, adds the experimental `ShulkerLooks`), shuriken marks (`combat.shuriken`), exotic armour colours (`items.armor_color`, adds the experimental `Tooltips.rewriteColored`) and the server queue estimate (`everyday.queue`, batch #1062), and Diana history (`world.diana_history`, `/sbu diana`), the Stereo Pants mute (`performance.stereo`, off by default, adds the experimental `Sounds.quietWorn`) and the spade music fix (`world.diana_spade_sound`, batch #1071), and dropped item size by rarity (`performance.drop_size`, off by default, adds the experimental `DropSizes`), the tidy inventory (`items.inventory_tidy`, off by default, hides the recipe book, adds the experimental `InventoryParts`), Fire Sales (`everyday.fire_sale`), fishing wormholes (`fishing.wormholes`) and visible burrow parts behind a dying mob (in `world.diana_burrows`, adds the experimental `VisibleBlocks.clickFaces`, batch #1079), and the totem animation when an item saves you (`dungeons.save_animation`, off by default, adds the experimental `ItemFlourish`), Crop Fever effects (`garden.fever_fx`, off by default, adds the experimental `ScreenEffects`), skipping a camera view (`everyday.camera_views`, off by default, adds the experimental `CameraViews`), the Stonks Auction (`items.stonks`) and flying Motes orbs (`world.rift_orbs`, batch #1091), and Draconic Altar results (`combat.sacrifice`), real players only on the Social Interactions screen (`social.real_players`, adds the experimental `SocialPlayers`), the block outline (`world.block_outline`, off by default, adds the experimental `BlockOutlines`) and head icon size (`items.head_size`, off by default, adds the experimental `HeadSizes`, batch #1098), and chat Markdown (`everyday.chat_markdown`), route tools (`/sbu route optimize` and `structure`), the held item (`performance.held_item`, off by default, adds the experimental `HeldItems`), items gliding between slots (`items.smooth_swap`, off by default, adds the experimental `SmoothSwaps`) and copied screenshots (`everyday.screenshots`, off by default, adds the experimental `Screenshots`, batch #1109), and smooth teleports (`performance.smooth_teleport`, off by default, adds the experimental `CameraGlides`), local item names, glint and models (`items.custom_look`, `/sbu look`, adds the experimental `ItemLooks`), the inventory, armor and equipment cards (`everyday.inventory_hud`, off by default, adds the experimental `WornSnapshot` and `EquipmentSnapshot`) and Hollows gemstone veins learned from your own mining (`mining.hollows_veins`, `/sbu veins`, off by default, batch #1121), and command key combinations with an editor (`/sbu key edit`), a waypoint editor (`/sbu waypoint edit`), the level inside the XP bar and Trevor and lasso ownership (adds the experimental `Mobs.leashed`, `Mobs.tagPosition` and `PlayerPosition.blinded`, #1047, #1048), and hidden wrong Livids, class outlines, in-place Quiz colours and confirmed rare rooms (#1083), marked Frozen Treasure, textured wand previews and stored items in net worth (adds the experimental `Shape.Ghost`, `Shape.Guide` and `api.item.StorageStock`, #1084), and guide lines along ground you have walked (`world.walked_paths`, `/sbu paths`, adds the experimental `api.world.WalkedPaths`, #1102), and Smart skip (`performance.smart_skip`, on by default because it hides nothing: skips preparing, posing and ticking work of invisible armor stands that draw nothing, item faces that point away and head and sign blocks outside the view (#1002), model parts that are fully see-through or hidden behind their own near side (#1022), placing the letters of unchanged names (#1156), checked pixel for pixel with `-PsbuCrowd`, #987), and Tia's relays (`world.tia_relays`, adds the experimental `MenuClick` and `Sounds.watchAll`), the crafting helper (`items.crafting_helper`, adds the experimental `SlotOverlays.addGuides` and `PanelPart.local`), your own text replacements (`everyday.text_replace`, `/sbu replace`, adds the experimental `TextRewrites`), vanilla HUD fixes (`performance.hud_fixes`, off by default, adds the experimental `HudFixes`), smooth chat (`everyday.chat_motion`, adds the experimental `ChatMotion`) and dyes, trims and heads in `/sbu look` (batch #1138), and the Etherwarp preview (`combat.etherwarp`, adds the experimental `VisibleBlocks.etherwarp`), Starlyn contests and quieter foraging sounds (`foraging.contest`, `foraging.fusion_quiet`, `foraging.tree_quiet`, adds the chat block fold `ChatFilter.Decision.compact`), Gunther's Rift race (in `world.races`), hidden particles behind fishing marks, the Guardian check and daily NPC sale limit (`items.guardian_check`, `items.npc_limit`), stash lines and Hub Selector counts (`everyday.hub_selector`), HotM perk goals (`/sbu perk`), the dungeon RNG meter (`dungeons.rng_meter`) and the air warning (`fishing.air`, batch #1144), and the Fossil Excavator solver (`mining.fossil_solver`, shapes from Skyblocker, LGPL-3.0, #418), the storage browser (`items.storage`, `/sbu storage`, adds the experimental `api.item.MenuSearch`, #946), room mark packs, looks and Etherwarp spots (`/sbu room edit`, adds the experimental `MarkEditor`) and the caves you have seen on the Hollows map (#1146), and island chests (`items.island_chests`, `/sbu find`, adds the experimental `IslandChestStock` and `SkyblockValues.GUEST`), the Enchanted Clock (`everyday.enchanted_clock`), sell or salvage for Kuudra gear (adds `ItemUpgrades.salvages`), farming income by source, Tree Gifts (`foraging.tree_gifts`) and menu panels that narrow to the free side (keep charts in them at 120 px or less, batch #1150), and reward messages in one line (in `everyday.chat_compact`, shared patterns in `api.skyblock.PayoutPatterns`), Hoppity calls and Rabbit the Fish (`world.hoppity_call`, `world.hoppity_fish`), Garden level and the Stereo Harmony disc (`garden.level`, `garden.stereo`), the Frog Mask region (`foraging.frog_mask`), Exp Sharing (`items.exp_share`), fishing notices and a quieter Banshee (`fishing.notices`), a Gummy Polar Bear reminder, Enderman sounds (`combat.enderman_sounds`, off by default) and party outlines (in `combat.player_tags`, off by default, batch #1169), and your own profit lists (`everyday.custom_profit`, `/sbu profit`), quieter mining and garden sounds (`mining.quiet`, `garden.quiet`, off by default), Mantid stacks (`garden.mantid`, off by default), finished Croesus runs and the First Draft hint (adds the experimental `SkyblockState.struckLore`), the equipped pet, pet items, Pocket Sacks and local calendar times (`items.pet_active`, `items.calendar_time`, adds the experimental `Tooltips.addMenu` and `SlotDecoration.outline`) and the Diana spade reminder (batch #1178), and the Magma Boss (`combat.magma_boss`), Shellwise, Coralot and Blue Jays (in `foraging.critters`, adds the experimental `Mobs.hasRider`), terminal sounds (`dungeons.term_sounds`, off by default), a quieter egg jingle and the stray wait (in `world.hoppity_eggs` and `items.hoppity_rabbits`), dropped item outlines (`performance.drop_outline`, off by default, adds the experimental `DropOutlines`), Piggy Bank repair (`items.piggy_bank`) and opened minions (in `items.minion_helper`, off by default, batch #1185), and contest rewards, Nucleus and spade messages in fewer lines (in `everyday.chat_compact` and `everyday.chat_filter`), the Agaricus Cap timer (`world.rift_agaricus`), thinner whip trails (`performance.whip_trails`, off by default, adds the experimental `RenderLimits.hideWhipTrails`) and the replanting cost (in `garden.farming`, batch #1192); all need a
  live recording to verify their text patterns. Pattern audits per module (rule 14) run before new features: garden, mining, foraging, dungeons (#532), combat (#533), everyday, items, fishing and world (#534) and the shared domain readers (#535, 198 keys) landed. A second, deeper re-audit (#722, 2026-12-21) proved every label against the reference file and the live recordings, across all modules, api, the capture layer and island scopes: about 200 patterns fixed, summary and per-area reports in [docs/audits/2026-12-21/](docs/audits/2026-12-21/README.md). Lessons for all new game text: Hypixel's private-use icon glyphs replace the old stat symbols (raw in chat, action bar, name tags and tooltip lore; stripped from sidebar, tab, menu titles and menu lore; table in glyphs.md), chat patterns must match the whole line, and Marc's raw recordings in the Prism dev instance (`skyblockultimate/recordings/`, never commit them) are ground truth.

- **Rival gaps, from round 9 (2026-12-23):** every storage page at once in `/sbu storage` (adds the experimental
  `ItemPages`) and wardrobe sets worn by your own character (adds the experimental `Ui.worn` and `WornLooks`, #1161).
  One search there over storage, sacks, wardrobe, Accessory Bag, island chests and what you carry, and one editor screen for
  player lists (`/sbu todo|alias|nav|radial|tag|replace edit`; `EditList` and `ListEditor` in `api.ui`, #1188): use it for any new list.
  Players build their own widgets and rules on a screen (`/sbu widget edit`, `/sbu rule edit`, or Widgets & rules in the settings, #1215).
  Its names for values and events come from the build (`platform/studio-names.gradle`, words in `core/studio/NameWords.java`); a better
  one is a line in `core/src/main/resources/skyblockultimate/studio/names.tsv`, and `StudioNamesTest` says which line is missing.
  One widget or rule is shared as a code (`ShareCode`, #1326): a pasted code is a stranger's text, so it is only shown until **Add**.
  Round 11 (#1324, #1325, 2026-12-24) used open data with its licence beside it: `/sbu area` opens a list of places, doors from the
  held dungeon map, named Goldor terminals, first Blood room defaults, more Glacite veins, Rift Guide places, Diana enchantments.
  Skyblocker's dungeon secret places stay out: they come from a GPL project (its `dungeons/catacombs/attribution.md`).
  Game changes caught up in #1341: no special mayor is predicted for Scorpius' years, a Mining Fiesta lasts the whole term and
  doubles nothing, and `SkyblockEvent` knows Harvest Feast and the Year of the Seal, Witch and Pig.
  Rounds 12 and 13 (#1373, 2026-12-25) went over every module: chat search (Ctrl+F, `/sbu chat find`), the player's own scoreboard
  lines (`/sbu scoreboard`), the waypoint screen (`/sbu waypoint edit`), the screenshot gallery, Mineshaft layouts and routes, Safari
  camouflage and hives, warp landings, crafting plans through the Forge, one buy list (`/sbu buy`). What each beats: better-than.md.
  A warp word stands in three lists (`WarpCatalog`, `warps.csv`, `warp_aliases.csv`); `WarpCatalogTest` compares them.
  In a game test, `pressKey` carries no Ctrl: send a `KeyEvent` with `MOD_CONTROL` to test a shortcut.
  Round 14 (#1444, 2026-12-25) compared about 2,700 settings of SkyHanni, Skyblocker, Skysoft and Feesh with ours, one by one: what was
  built, what stays open and why is in [docs/audits/options/](docs/audits/options/). Read the page of your area before adding a setting.
  New experimental api: `ActionBarReceived`, `VisibleBlocks.landing`, `SlotLabelKey`. Every marker of a feature has a
  category in Waypoint look (`world.waypoint_style`).
  Round 15 (#1472) built what was left there. A tracker counts gains with the experimental `Tracker.count`, not `add`, so that the
  player's pause (`/sbu tracker pause`) holds it; new api `Tooltips.hideMenuLore` and `PlayerPosition.experienceLevel`.
  Lines of this work stand here, not in the long list above, which conflicts on every merge.
  Round 16 (#1482) went through the "still behind" column of better-than.md: past days in Earnings, several reminder times per event, market conditions
  for price alerts, "Can craft now" lists parts to craft first (a list, nothing is sent), `items.carrolyn`, `world.rift_hearts`, `/sbu bosses`, four more profile pages. A counter another module reads is a tracker of its own.
  Round 17 (#1492) closed small gaps: to-do pictures and days of the month, one 12 or 24 hour choice for the whole mod
  (`everyday.local_time.format`, experimental `api.time.ClockFormat`: write no time of day without it), a warning for a
  muted narrator (`everyday.narrator_check`), who earned a traded Wizard Portal piece (`everyday.portal_owner`), an
  invite by key after `/boop` (off), any sound for a chat word, parts from the Forge in the recipe book, your last NPC
  trades (`items.npc_history`, `/sbu shops`), pest pace (off), a taskbar flash before a contest (off, experimental
  `Alerts.attention()`), smooth block cracks (off, experimental `BreakCracks`), fishing profit by kind and Slayer loot
  without a sack.
  Round 18 (#1496) read what SkyHanni, Skyblocker, SBO, Feesh, Odin and Skysoft changed since 2026-11-20 and fixed the
  faults we shared; verdicts per commit in [docs/audits/2026-12-25/](docs/audits/2026-12-25/) (start the next such
  round from those dates). Coins for a tracker come from the experimental `FoundCoins.in(...)`, never from
  `PurseChanged.difference()` alone: sales and collected auctions are no loot. Sack loot goes through `SackGains`, so
  what a compactor makes counts once.
  Round 19 (#1501) did the same for their fixes from 2026-06-01 on (about 1,170, files rivals-d to rivals-i there).
  Where the server first put the player: the experimental `PlayerPosition.arrival()` (PR #1519), not the first `feet()` a feature sees.
  Batch 7 (#1504) built what those lists had left: `dungeons.chest_close` (off), `everyday.helmet_ledger`, the way back on the pest key
  (`garden.pest_warp_back`), held currency beside a shop trade, Cold on the Safari, outlines for every Diana mob (off). New experimental api:
  `ChatFilter.takeBack` (takes lines out of the chat again) and `HelpOffers.Warp`.
  Batch 8 (#1522) compared 36 smaller mods and built what was left: a picture of all warps (`everyday.warp_screen`, `/sbu warps`), tree timers and the
  next tree (`foraging.tree_regrow`), encounters on the Safari card, catches left to a certain Gold or Diamond trophy fish, `mining.breakpoints.ping_cue`
  (off, experimental `PlayerPosition.digging()`). What those mods have beyond that is small or against our rules: do not compare them again.

- **The ground itself (#1612, 2026-12-29):** guide lines work out the best way from the chunks the game loads (`world.walked_paths.ground`, `TerrainSearch` in
  `core/world`; [how](docs/combat-fishing.md#the-ground-itself-1612)). A trail answers with the known way at once and with the best one when it is asked again,
  so keep one `Trail` in a field and never make a new one per question. The map holds heights only: never add block names or offer it to features.
  To choose between places ask the experimental `WalkedPaths.walks()` (#1622), never a straight line; the same list back means nothing changed. Rounds use it by themselves.

- **Silent recording (Marc, 2026-12-29):** `/sbu record silent` (or `/sbu capture on`) records every visit to SkyBlock on the player's PC with nothing on screen: what arrives when, clicks,
  drops, held items, steps, the players around, the dungeon map, and when our cards, alerts and guide lines follow. `python tools/capture/analyze.py` finds where we wait too long; findings and how to read them: [docs/guides/capture.md](docs/guides/capture.md). Look there
  before a feature waits for the tab list: it changes in steps of 3 seconds, while chat and menus say the same at once. Raw captures never leave the PC.
  First read (2026-12-30, 47 minutes of mining): a guide needs slack at its goal and keeps the last way for a moment, or its line blinks; news can come before the first tab list of an island, so a chat line counts alone.

- **Batch #1535 (2026-12-26):** Crystal Hollows lobby age (`mining.hollows_lobby`), gems worth taking out before a listing, cheaper menu panels. The day behind F3 is
  `ConnectionSample.defaultClockTicks` divided by 24,000, never `gameTime`. A menu panel is asked again on every changed icon: remember what the title means.

- **Batch #1541 (2026-12-26):** close particles kept out of the eyes in first person (`performance.close_particles`, off by default). `ClearView.allExcept` hides all
  kinds but the listed ones, and each `clearView` rule now keeps its own distance.

- **Batch #1538 (2026-12-26):** what a Nucleus run still needs you to bring (on the Mining card, value `mining.nucleus_bring`), the next Museum milestone that opens
  something with the donations that reach it, and where XP stops in the experiments.

- **Batch 9 (#1549, 2026-12-26), what sits between the features:** typical sessions played on paper instead of comparing mods. New: the card "Waiting for you" at login and
  `/sbu today` (`everyday.waiting`), `everyday.pet_check`, `everyday.party_full`, played-before notes from the last runs, a pointer to `/sbu guides` for new players, wood, shards,
  Tree Gifts and treasure chests in Earnings. Rules for every feature that speaks: `Alerts.line` waits its turn, `Alerts.urgent` is only for danger, countdowns of seconds and answers
  to a key; news that can wait asks `Alerts.hold(key, ...)` first and calls `settled(key)` when it is dealt with; "in a run or boss fight" is `api.skyblock.InFight`; a notice for
  something that already waited at login goes through `SessionCard.unlessCarried` with a row in `WaitingRows`. One loot in two sums: claim it with `CountedOnce`.

- **Guide line you pick up (Marc, 2026-12-29):** `appearance.style.guide_line` has a third value `pickup`: dots in the air (core `GuidePellets`) that fly to the player with a sound.
  Dots also lie on top of snow and stand up on climbs. Everything that draws a `Shape.Line` with a `Ground` gets this for free; do not draw a trail of your own.

- **Full bright (Marc, 2026-12-29):** `performance.full_bright`, off by default, lights dark places without Night Vision (experimental `RenderLimits.fullBright`; the player's own
  brightness option is never touched). A key that turns a whole feature on and off is one line in `SWITCHES` of `FeatureKeys`. After setting an `.enabled` value in code, call `features().refresh()`.

- **Batch #1553 (2026-12-27):** news the login card held back survives a second warp, the Pests row says the fortune loss, and the contest reminder names the plot of your farm. A notice
  that waits on a feature's own scheduler ends with a warp: keep what kind of news waits in `AcrossWarps`, never the notice itself.

- **Batch 10 (#1557, 2026-12-27), more sessions on paper:** reforge advice that judges a piece by its job and stays silent when unsure (`reforge_jobs.tsv`, ask `ReforgeVerdict.of`), one list of the
  next upgrades for all worn gear (`items.upgrade_audit.panel`), a new mayor on the login card, the Hitman's free slots, Kuudra Basic and Hot steps, a way back for a dead player on the Next card,
  chest changes in a co-op. Rules: the Auction House collect tax is only `AuctionFees` (Derpy takes 4x). `skyblock.profile_id` is a key, not always the plain id: a second account in one co-op on one PC
  has its own (`ProfileOwners`). `skyblock.coop` says that a partner may have changed what was last seen: claim less then. Every chat line of ours goes through `OwnChat` and names its feature on [SBU].
- **Batch 12 (#1573, #1571, 2026-12-28), is every built-in number right:** timers, amounts, chances and costs compared with recordings, guides and wikis; about 20 were wrong or claimed too much
  ([pages](docs/audits/2026-12-28-numbers/), which also list what only the live game can answer). New: `combat.new_mob_types` (what Ike still pays for), "2nd brings" on the mayor card. Rules: a time nobody has proven
  says "about", "within" or "any moment", never an exact second. The wiki's overview tables are often older than its item pages: take the number that fits the recipe. A menu known from one wiki page
  is believed only when a proven count agrees. A new step in a guide never changes the order of the older ones: progress is the id of the current step.
- **Batch 11 (#1568, 2026-12-28), is our advice right:** every recommendation, ranking and profit in the mod worked through by hand for early, middle, late and Ironman players; about 60 were wrong
  ([tables](docs/audits/2026-12-28-advice/), one row per advice; add yours there). Rules: what decides (best, skip, worth it, payback) counts after tax and fees through the experimental `api.price.SaleFees`,
  bought parts at what buying costs; a running tracker counts loot at its price. A raw crop or log is worth 1/160 of its enchanted item. Without prices `RecipePlan` never unpacks blocks for a material.

- **Lowest BIN of copies like yours (Marc, 2026-12-30):** `Prices.lowestBin(plain key)` is the cheapest bare copy. To price a player's own item ask `ListingPrice` in `features/items` (or the experimental
  `Prices.upgradedKey`), never the plain key: a recombobulated item mostly costs far more ([how](docs/prices.md#auction-listing-price-302)).

- **Small gaps from the paper sessions (PR #1564, #1566, 2026-12-27):** average kills to the next Special Zealot, raise or buy the next Kuudra armor tier, and the taskbar flash for your own timers, invites
  and messages. `Alerts.attention()` is for what the player set or what a person says, never for the game world. Blacksmith coin fees are not in Hypixel's item list: they are in `PrestigeCost`.
- **What a pause holds (2026-12-31):** all that feeds a sum or a rate per hour is `Tracker.count`; what the player owns (a collection, a record, a streak) is `Tracker.add` and goes on ([list](docs/everyday.md#pause-all-trackers-everydaytracker_pause)).
- **One feature off no longer breaks another (#1419, 2026-12-27):** 30 cases fixed, [list](docs/audits/2026-12-27/r23-switched-off.md). A value or trigger that a second feature uses comes from a
  `SharedReading` every reader joins; what its owner says goes through the experimental `SharedListener`, silent while the owner is off. Test a new reader with the owner switched off.

- **Pets menu (Marc, 2026-12-30):** pets carry a small level and no letters; `items.frequent_pets` lists the 5 most used pets, one click summons one. It is GREY and on by default, by Marc's word for this one feature only
  ([how](docs/prices.md#most-used-pets-itemsfrequent_pets)). A row of our panel that clicks a menu slot is the experimental `PanelPart.press`; a small mark on an icon is `SlotDecoration.small`.

- **See-through inventory (Marc, 2026-12-25):** `everyday.inventory_hud` is now an always-on copy of the player's slots, also a part of the setup
  tour. New experimental api for any card: `Ui.slots`, `ItemIcon(id, size, opacity)`, `ItemIcon.SLOT` (the real stack in a slot) and
  `ColorRef.withOpacity`. A tour part for a feature stays out of the style codes and the launcher.

- **Batch #1205 (2026-12-23):** City Project (`items.city_project`), Fruit Bowl (`everyday.fruit_bowl`), clear shortbows
  (`items.shortbow_overlay`, adds the experimental `CooldownShades`), Harp lanes (`items.harp`, adds the experimental
  `Tooltips.hideMenu`), duplicate enchantments (adds the experimental `Tooltips.filterEnchantments`), Brewing Stand labels,
  Brood name tags, quiet Arachne chat and radio lines in the chat filter.
- **Batch #1214 (2026-12-23):** Island NPCs on Stranded (`items.island_npcs`), pet level lines (in `items.pet_leveling`, off by
  default), the Chicken Head egg (in `everyday.cooldowns`) and quiet Fossil Excavator tooltips (in `mining.fossil_solver`, off by default).

- **Shader packs (#1272, 2026-12-23):** tested with Sodium, Iris and one pack ([performance.md](docs/performance.md#shader-packs-iris-1272)); repeat with
  `-PsbuShaders` ([testing.md](docs/testing.md#with-a-shader-pack)) after touching world marks or Smart skip. Do not default a key to K, R or O: Iris has them.

- **Smooth tab out (#1594, 2026-12-28):** `performance.tab_out`, on by default. Sodium turns exclusive full screen on at the first start, plain Minecraft is borderless; we go
  back once per start and keep what the player picks later. While another window is in front the game draws 30 FPS (experimental `api.render.GameWindow`).

- **Batch #1230 (2026-12-23):** chosen Pristine sizes (in `mining.gem_profit`), the Archfiend Dice ledger (`everyday.dice_ledger`), Witches Stew
  (`everyday.witch_stew`), Coral's fish (`items.coral_fish`) and `/viewstash` in the command autocomplete. A new HUD card needs an icon in core `CardIcons`.

- **Far terrain (#1278, 2026-12-24):** Bobby's feature in our own mod, `performance.far_terrain` (off by default). Remembered ground is
  drawn only; it never enters the chunk store. **A feature that reads blocks asks `RealChunks`, never `hasChunk`:** with Bobby installed the game
  calls outdated ground loaded. Test with `-PsbuTerrain`: [performance.md](docs/performance.md#far-terrain-performancefar_terrain).
- **Batch #1282 (2026-12-24), the first with other mods' data:** Fairy Souls (`world.fairy_souls`), bundled places for Dark Monoliths,
  commissions and Metal Detector chests, rescue routes, Trevor zones and Kuudra throwing places. A bundled list can make a quiet feature
  loud: check what it shows on day one. Rebuild the lists with `tools/fairysouls`, `tools/mining` and `tools/combat`.
- **Batch #1285 (2026-12-24):** farming tool level (`garden.tool_level`), Spider's Den relics (`world.relics`, `/sbu relics`) and bundled
  Enigma Soul places, rebuilt with `tools/world`. Guides to collectibles rest 30 minutes after the last find: most visits are for something else.
- **Batch #1290 (2026-12-24):** built-in Mirrorverse routes, Hoppity egg places and Blood Effigies. Patch 0.28 rebuilt the Deep Caverns:
  our descent guide (`world.races.descent`) follows the new map since PR #1293, but other mods' lists for that island may be for the old one.
  Nodes in SkyHanni-REPO's `island_graphs` are at eye height: the block to stand on is two lower.

- **Ready-made paths (#1296, PR #1301, 2026-12-24):** guide lines lead around walls from the first visit on 15 islands (`world.walked_paths.mapped`,
  hollow dots; ground the player walked is filled and wins; `Shape.Line` and `Shape.Guide` carry the `Ground`). A feature that leads somewhere asks the experimental `WalkedPaths.trail()` at least every
  10 ticks, also while the player stands still: ways load in the background. Rebuild the data with `tools/world/build_ways.py`.
  A guide with several places to choose from uses `collect/Lead` in `features/world`, which holds one place on a detour (Fairy Souls, relics and Enigma Souls, PR #1303).
  It visits them in a round by walking distance (experimental `WalkedPaths.round()`, PR #1307). Ways do not avoid guards or other dangers: never call one safe.
- **Places known from the first visit (PR #1311, 2026-12-24):** `/sbu area` leads to 878 named areas, houses, NPCs and shops on 15 islands (`tools/world/build_areas.py`);
  critters, honeyhives, Hideyho (`tools/foraging`) and Glacite gems start with SkyHanni-REPO's places. **Gem to farm** (`mining.tunnel_gems.gem`) takes the line from the commission route.
  Bundled places wait until the player shows interest (a sighting, a loot, a command) and are never saved or counted as the player's own.
- **Batch #1315 (2026-12-24):** the way to the rescue mission around known guard places (adds the experimental `WalkedPaths.Trail.avoid`: one trail keeps out of
  places, others do not), hotspot and wormhole places (`tools/fishing`) with a line for the Hotspot Radar, and honeyhive rounds. A graph node can mark where somebody
  stood, not the thing itself: compare with our recordings before moving a mark onto one.
- **Batch #1319 (2026-12-24):** critter places in walking order (`RoundLead` in `features/foraging`, shared with Honeyhives), built-in routes for the three
  Dungeon Hub races, and the way to the next faction quest or the Town Board (`combat.crimson_quests.lead`, begins only when a quest gets ready or the board is read).
  The Crimson Isle's live mode is `crimson_isle`; `combat_3` is The End.
- **Batch #1323 (2026-12-24):** ready-made ways on the Safari and Lotus Atoll, Floor Drop places after a pickup, minion XP before the first collection (marked `base`),
  Menu focus lists, and known head skins (`HeadSkins` in `features/combat`). Before a feature waits for a recorded skin or table, look in SkyHanni-REPO's `constants/`.
- **Batch #1332 (2026-12-24):** `/sbu area` on the Safari and Lotus Atoll, the edge of a deployable's reach (off by default) and its mana bonus, and
  Hypixel's own item flags in `ItemUpgrades` (`auctionable`, `tradeable`, `salvageable`, `soulbound`): ask those before a bundled list, and never for `ENCHANTED_BOOK` or `ATTRIBUTE_SHARD`.
- **Batch #1336 (2026-12-24):** your click or the owner line decides whose deployable it is, and `/sbu area safari bell` is a round (`ROUNDS` in `build_areas.py`).
  Before a constant or an owner is guessed, look in the live recordings: they settled both here.
- **Batch #1343 (2026-12-24):** Income features default to a price source `auto`, which follows `prices.valuation` (NPC on Ironman). A saved source wins, no NPC price means unknown, and market costs are left out there.
- **Swarm batch 1 (2026-12-24):** Beach Ball, players still to gift, Carnival perks, contest calendar, Egglocator trail, commission calls, fishing cues and Garden
  alerts. Several features may now write lines on one menu icon (`Tooltips.addMenu`). A player name in a pattern example must be made up, never copied from a mod's comment or a recording.
- **Swarm batch 2 (2026-12-24):** 20 branches: greenhouse layouts, party commands, fishing profit and costs, `/sbu mute`, chat words, bank interest, Kat,
  Shiny Pigs, Christmas presents in the lobby. New experimental reads: `PlayerPosition.biome()` and `bobber()`, `ReeledItems`, `GameContextLeaving` (settle what is pending before
  a warp clears it). `/sbu chat <word>` goes to the feature that registers `chat`; `hidden` and `history` are the mod's own.
- **Swarm batch 3 (2026-12-24):** 12 branches: Bingo card, treasure chest loot, Crystal Hollows pass, skill goals (`/sbu skill`) and Earnings by day, week, month and mayor,
  Zealots and area minibosses, prices on ground drops, Sven Tier V, `/sbu remind`, `/last`, shard goals, minion payback, corpse keys and Rift buttons. New experimental reads:
  `GroundItems` (a feature that names a drop claims it with `label()`, so it never gets two), tracker periods in `api.track`, `PcClock`, `WalkedPaths.dangers`, `RenderLimits.veil()` and `clearAir()`. Hiding a name tag beats another feature's edit of its text.
- **Own kills (PR #1359, #1361, 2026-12-24):** to count the player's kills use the experimental `api.world.KillCredited` (left clicks, and bow or ability kills through
  Combat XP); `MobDied` is every death in sight. A feature test that posts a hand-made event does not prove the game ever sends it: also feed real facts once.
- **One guide line at a time (PR #1348, 2026-12-24):** the experimental `api.world.GuideLines` decides which guide of all modules draws its ground line. A guide that
  draws one joins with a `Rank`, looks for a way only while `waits()` is false, calls `lead(found)` before drawing and `rest()` when done; marks and rounds stay (`Lead.pause`).
  Ranks and reasons: [combat-fishing.md](docs/combat-fishing.md#one-line-at-a-time). Add a new guide to `OneLineTest` in `bench`. What the player is doing now ranks above what is on by default.

- **The mod itself lighter (#1374, 2026-12-25):** about half the garbage in steady play, island changes and drawing, 7 MB less memory, a 13 MB jar
  instead of 17. Numbers and rules: [own-cost.md](docs/own-cost.md#the-whole-mod-second-round-1374-2026-12-25). `BudgetTest` now also plays guides,
  moments and warps: over a limit, make the feature cheaper first. Far terrain takes a sixth of its memory at 32 chunks and stays off by default
  until somebody measures FPS on a real PC: `-PsbuTerrain=cost` ([performance.md](docs/performance.md#far-terrain-performancefar_terrain)).

- **Whole-mod bug sweep (#1419, 2026-12-24):** about 200 fixes, [overview](docs/audits/2026-12-24/sweep/README.md). For every feature: a value others read comes from a
  `SharedReading`, never from one card; forget on `ProfileSwitch`, not when the id arrives; redraw on `Tracker.onReset`; rest on a visited island or Garden (`ownOnly`).

- **Backend and live data hardened (2026-12-24):** rate limits, party safety, reports, client ownership and Discord admin commands are built, not
  deployed ([backend.md](docs/backend.md) section 15). Prices: a run that looks wrong keeps the old files (data repository README, "When a prices run fails").
  `modVersions` in live data takes suffixes (`until 0.1.0-alpha.7`) from the next alpha on; the rules are in [data-repo.md](docs/data-repo.md).

- **Speedrun roles (#1363, 2026-12-24):** `dungeons.roles` and `/sbu role` pick a job in the run; `RolePlanner` finds the next room from the held map
  alone and publishes it, the Next card (`CopilotRules`) says it. Tables from guides, not yet played: [research](docs/research/dungeon-speedrun-roles.md),
  questions for Lucas in #1365. A new clear-phase step for a role is a `RoleStep`, never a second card.
- **Routes to secrets (#1369, 2026-12-24):** `dungeons.room_marks` knows secret places from the first visit (`secrets.csv`, plain facts,
  [decision](docs/decisions.md)), learns the player's best way through each room and leads along it (`/sbu room route`). `dungeons.secret_tracker`
  marks where the item points. A feature that needs the open secrets of a room reads `RoomMarks.PLACES`.

- **Dungeons, second pass (#1432, 2026-12-25):** ten lanes and five reviews over every dungeon feature; notes in [docs/dungeons.md](docs/dungeons.md) and
  [the audit](docs/audits/2026-12-24/dungeons.md). A way around walls asks the experimental `GroundBlocks` (budgeted reads, closed doors are walls); a room's own
  secrets come from `SecretsShown`. The four-stage Simon Says, new score formula and boss times are not played live yet. `WholeRunTest` plays four runs in a row
  with every default and writes what the player would see to `features/dungeons/build/whole-run.txt`: read it after changing a card or a callout.
  `RealRunTest` does the same with a real F5 run of Marc's (`build/real-run.txt`); his own stats may stay in a scrubbed fixture, other players' names and chat never.
  `dungeons.next_floor` says what the next floor needs and how many +40% clears are left. One block far away: the experimental `Mobs.watchBlock`.

- **Dungeon gaps from 23 more mods (#1457, 2026-12-25):** `/sbu room` marks also work in boss rooms, per phase and class (the
  shared reading `BossRoom` says which phase runs), `/sbu runs` lists the last runs, the Next card counts who leaped to you and reminds of
  Maxor's crystal, and the Goldor card shows who is on Melody. A new dungeon notice goes on the Next card (`CopilotRules`), not on a card of its own.

- **Batch 13 (#1577, 2026-12-28), Marc's catch-up answers built:** quieter from the start (Skill XP card hidden, Party card only while someone needs help, no event reminder until it is turned on), one Bits card,
  one shopping list, one fishing clutter feature. New: `/sbu carry`, own keys with a farming tool, page keys, visitor guard, `/sbu room import` for a player's own Odin pack, fixed Attribute fusions. Rules: a feature that
  hides chat lines is a switch of Chat filter. One key press is at most one click or one movement of the player's own: only the experimental `MenuKeys` and `ToolKeys` ([rules](docs/research/hypixel-rules.md), section 5).
  A changed default for somebody who had set the thing up goes into `SettingMoves.once`. An MIT licence on a program says nothing about its data: SkyShards' list came from a non-commercial wiki page, so ours is built from
  NotEnoughUpdates-REPO ([fusion-list.md](docs/research/fusion-list.md)). Names of other players (carry customers) stay on the PC: never in a value, a setting, a pack or Discord.

- **Quiet screen (#1597, 2026-12-28):** read [docs/quiet-screen.md](docs/quiet-screen.md) before adding a card. The preset Everything adds no cards; a counter, rate, price or
  progress card is `.hiddenByDefault()`; nothing repeats the scoreboard, hotbar or tab list; nothing stands over the crosshair. Count with `./gradlew :bench:cardCount`.
- **Panels and small screens (#1703, 2026-12-31):** never break a line by hand in a menu panel, `Ui.row`, `Ui.line` and `Ui.hint` wrap by the real room; test such a panel with `update(...)` and a width of 120.
  Rows that are kept are broken again when the font changes. "Show card" is only the name of a card's own switch. How to play the pictures at a laptop's size: [quiet-screen.md](docs/quiet-screen.md#small-screens).
- **Lists on cards (#1703, 2026-12-31):** a list never ends with "+1 more": ask `Ui.shown`. Names on marks further than 32 blocks are small on purpose (Marc). A new season
  of the holiday edge (`SeasonEdge`) stays above a card's first row. What another player wrote silences only a notice made from that very line (`ToldInChat`).
- **Said twice (#1703, 2026-12-31):** `SaidTwiceTest` in `bench` compares cards with the scoreboard, island by island. It cannot see what needs a place in the world: look at the `in_play` pictures for that.
  A made-up scoreboard has at most 15 lines.
- **Advice and tables of December 31:** `slayer_drops.csv` (`SlayerDrops`) is the one table of slayer drops: change it there and in `docs/game/combat-slayers.md` (#1730). Price divided by XP goal ranks any
  RNG meter; its bonus to the chosen drop comes from `DropOdds.meter`, never added to Magic Find ([how](docs/drop-chances.md)). The slayer level of each single drop is not proven either (`DropOdds`); the Minecraft Wiki may not be used for it (#1732).
  A crop never farmed is guessed only in `CropPace`, the Forge's idle time comes from `ForgeAdvice.idle`, storage chests of a plan from `MinionPlans.bought`.
- **Upgrade pages (#1731, #1735, 2026-12-31):** `/sbu damage alive` ranks for a `PlayerGoal` (`DamageModel` or `LifeModel`): a new kind of step needs both answers ([how](docs/research/damage-page.md#staying-alive)).
  `/sbu fishing` searches one set for both caps ([how](docs/prices.md#fishing-caps-itemsfishing_caps)): fishing totals come from `StatReading.fishing`, alternatives that exclude each other stay together in `FishingSteps`.
  Neither is tried live.
- **One card under the scoreboard (#1597, 2026-12-29):** default cards share the place `hud.activity` in the order of `core/hud/CardPlaces`; news of any island is a note of the Now
  line (`everyday.now`), not a card or alert of its own. Both are drawn in the player's scoreboard style by `core/ui/board/BoardCards`: a new `BoardLook` needs its case there.
- **Most screens are small (#1703, 2026-12-31):** "Auto" GUI scale leaves 480 x 270 GUI pixels at 1080p and 426 x 240 at 1440p and 4K: look at a new card there (`-Dsbu.scale=4` at 1920 x 1080). The scoreboard goes up
  for the cards under it (`Dock.foot`, `Dock.lifted`), one the player moved never does. Lite and Classic have no free rows over the health bar: there the cards go to the left. A time on a mark says "in 60m".
- **Pop-ups (Marc, 2026-12-30):** `Alerts.line` follows the small notices switch like `notice`: off by default, then one gray chat line. Use the experimental `Alerts.asked` for what the
  player turned on by name (with an icon it is a card; never `notice` for these), `toast` (small card, top right) for the few moments they wait for, `title` only for what needs a hand this second. A test that reads the line calls
  `ReplayHarness.showNotices()`. Kills left until a slayer boss and miniboss return labels are off by default.
  Small stats above the hotbar are left out: [quiet-screen.md](docs/quiet-screen.md#pop-ups).
- **Round 17, Marc's picks for the look (#1580, 2026-12-28):** [what Marc picked](docs/design/overhaul/feedback-round17.md). Rules for new work: a card has at most one key number
  (`Ui.key`, `Ui.keyRow`), every other value is plain or has the color of its state (`HudCardsTest`); several facts in a row are columns (`Ui.columns`, `Ui.columnNames`), not dots.
  Cards at the default spots dock (`core/hud/Dock`), so give a card a placement and leave its width to the column. A full screen of ours uses the shared bar and says `ClearsCards`.
  Pop-up cards are off by default (`appearance.notices.show`): `Alerts.notice` is then one gray line in chat. A new look setting: end of the `code` table, `Looks.tourKnown()`, a control in the tour.

- **Mineshaft corpses (Marc, 2026-12-29):** `mining.mineshaft_marks` marks every place a corpse can lie (`corpse_places.csv`) until the player looked there, and works the corpse out from the
  Organ Donor ding, which is muted by default ([how](docs/mining.md#mineshaft-markers-miningmineshaft_marks)). Vanilla `hasLineOfSight` stops at ice and glass: a feature that asks whether something can
  be seen uses `WornItem.inSight` or the experimental `VisibleBlocks.figureInSight`. An entity's exact position is never rounded to a block mark. Never use a stand the player has not seen.

- **Equipment in the inventory (Marc, 2026-12-30, #1668):** four slots between player and crafting grid (`items.equipment.slots`, experimental `InventoryColumn`) replace the
  card beside it. What is worn is read from the Loadouts menu too: it opens again with the new pieces after a swap. A feature that remembers something a loadout changes
  (pet, power, HotM and HotF tree, tuning) has to read that menu as well, or it shows the old one ([how](docs/prices.md#equipment-beside-the-inventory-445-itemsequipment)).

- **Real symbols (#1607, Marc 2026-12-29):** every icon was compared with the wiki, and wrong ones replaced. Currencies come from the one table `api.ui.Symbols`: write them with
  `Ui.symbolRow` or `Ui.costRow`, never as a bare word. Items pass their SkyBlock id (`core/item/Pictures` adds what Hypixel's list leaves out). "Symbols without words"
  (`appearance.game_ui.symbols_only`, off by default) drops the word. Rules: [design-system.md](docs/design-system.md#icons-and-symbols-1607).

- **Round 18, notes from the setup tour (#160, 2026-12-29):** [what changed](docs/design/overhaul/feedback-round18.md). `appearance.style.motion` picks how things come in (Slide, Snap, Spring, Drop, Page;
  None is `reduce_motion`): move new things with the shared motion, never with an animation of their own. A new level grows with its number (`LevelGrowth`, maxima in `LevelMoment`); new drops
  open a Door (`Reveal`) and always end in their collection slot. **No sunbursts or turning rays anywhere** (Marc: "unprofessional"). A new setting of the tour goes at the end of the `code` table; `SetupGameTest.grown` and `style-codes.json` then change too.

- **Dungeons count the team (Marc, 2026-12-29):** the next room is weighed by points per second and shared out by where teammates are (`RolePlanner`; try a change of its weights in `TeamSimTest`),
  the lines under the map say what everybody does (`TeamJobs`), ways to secrets go through walls with a Dungeonbreaker, and chest lines of strangers are hidden unless really rare. The first recorded run, alone on F5,
  is what the fixes rest on; no party run is recorded yet. New facts about a teammate go into those lines, not on a card: [dungeons.md](docs/dungeons.md#speedrun-roles-dungeonsroles).

- **What the player is doing (Marc, 2026-12-30, #1660):** `everyday.activity` works it out from actions, never from the island alone; key **B** or `/sbu doing` picks it
  ([how](docs/everyday.md#what-you-are-doing-everydayactivity)). **A route shows nothing before the first real action or the player's pick** (Marc: "it shouldn't give me that until I click on my first
  hive"). Every new feature that leads from place to place, or marks places, gets a line in `core/doing/ActivityTable`; a sign only it hears goes through the experimental `api.skyblock.Doing`.

- **Dungeon marks on the live server (Marc, 2026-12-30):** the Livid finder and starred mobs were on, but knew nothing: name tags now begin with private-use icons (`\p{Co}`) and carry a colored
  icon or a `BOSS` line, and a red Livid changes no block. Rules: a pattern for a name tag allows icons before a star or name, the color of a tag is the color of its word, a state that can hold
  from the start is read once as it is and never only from its changes, and a tag feature is proven in `RealRunTest`, not with a made-up tag.

- **Mining routes look at the ore (Marc, 2026-12-29):** in the Glacite Tunnels the commission route and the gem veins move on just before a pocket is empty and skip places
  others emptied ([how](docs/mining.md#veins-that-run-out)). A guide to something that runs out asks the experimental `VisibleBlocks.inSight` (counts only what the player can see) and `VeinStock` in mining.
  What the player's commissions are comes from `CommissionBoard.watch`, never from the tab widget alone: the tab list only changes every 3 seconds, chat and the Commissions menu are at once.

- **Sizes (Marc, 2026-12-30):** every part of the screen has a size in percent in the setup tour and under Sizes (`appearance.size`, class `Sizes` in platform/ui). A new part of
  the screen asks `Sizes.of(...)` when it draws and gets its slider in `style-builder.json`; what the HUD editor can size is mirrored from the layout, never stored twice.

- **NPC dialogue out of the way (Marc, 2026-12-30):** one small box with one running text, only for lines not read before, gone for any screen
  ([how](docs/design/overhaul/design-language.md), 9.10a). Whatever pops up over the game leaves hotbar, crosshair and chat free, ends when a menu opens, never comes back
  after it, and has nothing to click through.
  A question of the game with answers belongs in that box too, each answer with a number key ([how](docs/everyday.md#confirmation-prompts-422)): hand it to `PromptKeys`, never make a card
  for it. No card may show a row of texts of unknown length: HUD cards are not limited to the width of the screen.

- **Hoppity egg places clear on sight (Marc, 2026-12-30, #1650):** a place the player looked at without an egg loses its mark and its line until the next egg comes out
  ([how](docs/combat-fishing.md#hoppity-eggs-worldhoppity_eggs)). Anything new that marks or leads to an egg asks `EggLooks.empty` first. An empty `Mobs.heads()` only proves something while `headsAvailable()`.

- **Review rounds (Marc, 2026-12-30):** existing features checked again and again against real recordings; pages in [docs/audits/2026-12-30/](docs/audits/2026-12-30/). Rules from round 1: an `observe`
  only hears changes, so read the value once at the start too; `Mob.lines()` starts with whatever floats on top (`BOSS`, a speech bubble), and a dungeon attribute ("Healthy ") or a corrupted mark stays in
  `Mob.name()`; remember an item by the experimental `Prices.copyKey` and value it with `valueOf` or `usualBin`, never a raw `lowestBin` (one absurd listing); a pet's type comes from `PetSkills.typeOf`.
  Before the profile id (PR #1740, [measured](docs/audits/2026-12-31/before-the-profile.md)): a known profile has its id 0.7 s after a warp, a new one after 3.4 s. Tab list, sidebar, worn, held and pet come
  before that and only once: keep the last one and use it again when `PROFILE_ID` comes; start with `null`, not with an empty map. What a menu left open to doubt lives in `Kept`. `ProfileOrderTest` in `bench` plays both orders.

- **From his play on alpha 48 (2026-12-31):** ask the experimental `Mobs.leftOver(mob)` before calling a mob new: a name tag outlives its body by a second. The sidebar lags up to 4 s: nothing is "not counted"
  before 6 s. A suggested place stays unless another is less than half as far. Luck-driven coins per hour show after 10 minutes, before that the coins.
  A card on the purse says "Purse", never "Coins" or "Session": players read those as profit. Coins that turn into items are no loss (`CoinTracker` keeps `net` and `bought` apart).
  A sack message is a sum of gains and crafts: read sack loot through `SackGains`. Slayer sums saved before 2026-12-31 still hold crafted Viscera.
- **Advice to make something for the Auction House (#1772, 2027-01-01):** our prices hold offers, never sales. Count first that it sells
  ([how](docs/mining.md#what-a-free-forge-slot-could-earn); never keep sellers' names) and value it at the lowest of `lowestBin` and both `averageBin`.
- **Short numbers (2027-01-01):** write them with `api.text.ShortNumber`. A counted word that can be one: `api.text.Plural`. `RoundNumbersTest` in `bench` fails on a form of your own that says "1000k" for a million.
- **Hypixel's other games (#1767, 2026-12-31):** outside SkyBlock whatever `ServerArt` recognises is the game's to draw (Ravengard's whole HUD is text in its own font). Anything new that restyles
  server text or a HUD picture asks `ServerArt` first; `StyledText.plain` loses the font. Our font has its own GUI shader (`OwnTextPipeline`). Not seen live yet: Ravengard with this fix, its boss bars.

- **Item protection asks rarely (Marc, 2026-12-29):** SkyBlock asks twice before a drop itself, so we ask only about locked items ([why](docs/prices.md)). A guard on `ItemGuard` asks
  only about what the player would really regret, never because it is rare or dear, and never before an item is used, crafted, salvaged or traded (Marc, 2026-12-30: "It even asks me before I drink a god potion"): the short list is in prices.md. A yes holds (3 s for a drop, 60 s for a sale or salvage). Fresh dungeon drops carry a reforge and enchantments up to V: that is no upgrade.

- **Small player wishes (#1685, 2026-12-30):** Diana arrows say Near, Medium or Far (`diana.arrow_range`), pets past the maximum say which level they would be (`PetLeveling.uncapped`), a wasted terminal
  click flashes (`dungeons.wasted_clicks`; clicks a terminal did not take come from `TermView.listen`), and the button that buys an overpriced BIN says how much too much. Big text (`Alerts.title`) lies behind an open
  menu: a warning about a menu goes on the button itself, with `Tooltips.addMenu`.

- **Accessory Power page (#1659, 2026-12-30):** `/sbu ap` ranks every accessory by coins per AP, craft or buy, with what the player still has to unlock ([how](docs/prices.md#the-accessory-power-page-sbu-ap-1659)).
  A feature that needs the next accessories joins `AccessoryStore.READING`. A page with a ranked list and details is a `RankedPage` (experimental `RankedPages`), never a screen of its own.
  A need nobody has seen is "Check …", never locked or done.

- **The real price of a pet (#1644, 2026-12-30):** Kat's step with its materials beside the price of the finished pet, and the cheapest set of steps to the next Pet Score reward ([how](docs/prices.md#pet-upgrades-at-kat-itemskat_upgrade)).
  A search for the cheapest way to a pet is `PetRoute.Search`, and the choice of a set is `PetScorePlan`: extend those, never write a second one.

- **Outline first, names rarely (Marc, 2026-12-30):** a mark in the world is an outline while in sight; a name only on what is really important. Each kind has one choice, `MarkStyle.seen` (mobs, players,
  dungeon secrets: never through walls) or `MarkStyle.place`, handed over with `Handle.style(setting)`, and a row in `marks.tsv` for `/sbu marks`, the walkthrough by area. No more `labels` or `through_walls` switches: [marks.md](docs/marks.md).
  Mob names keep Hypixel's own symbols: `combat.mob_types.tags` is off by default, never write a type as a word without being asked.
  Boxes around slayer bosses, minibosses and demons are off by default too.

- **What an upgrade is worth (Marc, 2026-12-30, #1649):** Missing upgrades sorts by gain per coin, not by price ([method](docs/research/upgrade-value.md)). `UpgradeWorth` in
  `features/items` says what a stat, book, gem, star or reforge does for the job of a piece, in percent: ask it before ranking gear upgrades anywhere, never sort them by price alone.
  A new book needs its row in `enchant_worth.tsv`, or `UpgradeWorthTest` stops the build.

- **Slayer kills (Marc, 2026-12-30):** a small card after every kill with quest time, boss time and both bests, and kills per boss and tier beside Maddox's menu
  ([how](docs/combat-fishing.md#fight-timer-and-records-416-combatslayer_best)). `SlayerKills` counts always, also paused: ask it, never the profit tracker. A result the player waited for uses the
  experimental `Alerts.toast(itemId, title, text, best, seconds)`. A card with five columns beside a menu has room only for pictures as labels.

- **SkyBlock XP from food (2026-12-31):** the task page ranks the Consumables seen on this visit ([how](docs/everyday.md#skyblock-xp-left-everydaylevel_tasks)); not proven: the next page and a partly eaten food. `LevelTasksPatterns` is in `api.skyblock`.

- **Collection log counts right (Marc, 2026-12-30, #1692):** `slayer.boss` and `slayer.boss_slain` name the quest with its tier ("Revenant Horror V"): never match the bare name, and write tests with the tier.
  A new slot in the catalogue takes over what Discovered holds by itself; shards with a drop rate have slots ([how](docs/collection-log.md#where-drops-come-from)).

- **Calm particles (Marc, 2026-12-30):** `combat.spawn_effects` and `combat.armor_effects`, both on by default: next to no particles where a boss or miniboss spawns and around a player in
  Crimson armor ([how](docs/combat-fishing.md#calm-boss-spawns-combatspawn_effects)). `ClearView.aroundPlayer` counts in third person too. Which kinds the game uses is unproven: silent recordings now hold a `particles` line, read it there.

- **Triggers come from readings (2026-12-31):** `slayer.boss_slain` is fired by `SlayerKills`, so it is heard while any slayer card is on. A trigger that another feature needs
  is fired by a `SharedReading`, never by a card. For new unproven game text add a row to `unproven.tsv` and leave `docs/unproven-text.md` to the review rounds.

- **Party finder (#100, Marc 2026-12-30):** server and live connection (`tools/backend`, `PartyLink`, experimental `api.online.PartyFinder`) are here, deployed 2026-12-31; the screen is closed client
  code and never enters this repository. One key press of the leader sends one `/party invite`, nothing invites, accepts or kicks by itself ([backend.md](docs/backend.md#party-finder-live-2026-12-30-issue-100)).
  A new activity also goes into `tools/discord/src/backend-admin.js`.

- **From the notes of December 30 and 31:**
  - F3 is our board ([f3.md](docs/design/f3.md)): what we draw at a screen edge asks `DebugView.covers`; never list lines of other mods.
  - Autopet ([how](docs/everyday.md#autopet-rules-everydaypet_checkrules)): a trigger no recording has is never judged; a new one goes into `AutopetPatterns` and `Rule.known()`. `OwnedPets` says a pet is missing only after every page was read.
  - `/sbu doubles`: a new, renamed or removed feature that SkyHanni, Skyblocker or SBO has too changes its row in `overlaps.tsv` ([how](docs/other-mods.md)). The old item look is left to Detexturify and PackDisabler.
  - Crimson quests: a new need is a step in `QuestNeeds`, a place a row in `tools/combat/build_quest_spots.py`. The profile line comes seconds after the first tab list: what began before it survives the reload.
  - One place per question: where an item lies `StoragePlaces` or `KitFinder`; what became of it `LostSearch`; where to get it `MaterialWays` (`gather.tsv`); which island chest is open `OpenChest`; what the Museum misses `MuseumReading`; a chance with Magic Find `DropOdds`; Magic Find `MagicFind.READING`; what a day's amount costs `SkillMarket`; what opens a recipe `CraftNeeds`; what a minion makes `MinionYield`; gains and losses of gear `UpgradeWorth.changes`; stat caps `StatReading.caps`; Fishing Speed caps `FishingCaps`; more damage `DamagePlan.Builder`; an armor color `PieceColor` and `ColorDistance`.
  - A menu that keeps items on pages or in sets goes into `LostPlace.KEEPS`, or what is put there counts as lost. Never save a menu title: it can hold a player's name. Only the first `InventorySnapshot` after a menu closed says what the player has.
  - Rates per hour use `PayClock` where gains lie over 3 minutes apart; a new money counter goes into `Earnings.SOURCES` and `PayActivity`, or `Earnings.ASIDE`.
  - Buying costs `CraftCost.typical`, selling brings `CraftCost.usual`. Our Auction House data are listings, not sales: never rank by them as a sale. Advice that cannot be undone needs a known price, else "Your call"; a page with prices says when they are missing or old.
  - Clean out: a new reason to keep goes into `CleanReserved`. Dyes come from `tools/dyes/build_dyes.py`. Default key V belongs to the item comparison.
  - No table in the jar comes from hypixelskyblock.minecraft.wiki ([data-sources.md](docs/research/data-sources.md)); an unproven value is an `unknown` row.
  - `everyday.game_language`: translate at the last step through `GlossaryHook`, match and search the English text ([languages.md](docs/languages.md)).
  - `mayor.perk.*.active` has no value while nobody knows the mayor: `orElse(true)` keeps a feature running.
  - A shared store that reads menus reads once for all its users (`StorageStore`), and a panel provider first asks `contents.items().isEmpty()`: terminals sit at the cost limit.
  - Mobs, blocks and `Mobs.player()` are read every 4 ticks: a runner is several blocks further each time. Judge a route by where they are on it, never by the next step alone.
  - A name tag stays about a second at 0 health after its body, with an id of its own: no new mob. A clue about a special mob counts only at one in the player's sight.
  - Say it once ([quiet-screen.md](docs/quiet-screen.md#say-it-once-1703)): no card with sample numbers (`Element.EMPTY`, samples in `.preview`), no chat line for what a card on screen says (`Hud.switchedOn`), a grind's notices once (`ChatAlerts.routine`), one beam at a time.
  - Tests: a new activity gets a scene in the game test section `in_play`; pictures of boxes and beams use `SbuClientGameTest.frameShot`; a test that moves the player puts them back; work in `bench` needs an entry in `Budget`; a new reader of `SackCounts` or `EquipmentReading` is named in the reader lists of their tests.

- **Numbers and ids from Hypixel (review rounds 18 and 19, 2027-01-01):** compare a built-in number with Hypixel's keyless lists (`resources/skyblock/items`, `skills`, `collections`) before a wiki or
  another mod, and run `tools/recipes/check_ids.py` after adding item ids. What an NPC sells a day is `NpcStock.today`, never a fixed 640.
- **Greenhouse and RNG meter (2027-01-01):** ready layouts are ours, built by `tools/garden/build_layouts.py` from `mutations.csv`; never copy one from SkyMutations, SkyLayouts or a video. Whether a crop is right is
  `GreenhousePlan.same`. A feature that needs plots joins `GardenReadings.PLOTS`; missing armor counts only after `WornSnapshot`. Cards that rank RNG drops share `MeterRanking`.

- **Net worth, lists and teammates (2027-01-01):** what an item is worth with its upgrades is `ItemEstimate.resale` (`api.estimate`). Parts for an upgrade go on the shopping list through `UpgradeList` only. A new page of the profile
  viewer is stored in `extraRows`, or an older version loses the whole sheet. Names of teammates stay in private labels, never in a value. An upgrade never replaces something whose effect has no score.
- **Joining a server (#1799, 2027-01-01):** take the `ServerData` from the saved `ServerList`, hidden entries included (`get(String)`), as `HypixelJoin.server` does, or Minecraft forgets the player's answer about the resource pack.

- **Inventory features only in SkyBlock (Marc, 2027-01-01, #1800):** on a server, outside SkyBlock, menus, inventory, tooltips, their sounds and the held item's name are the game's. New code there has a SkyBlock scope or asks
  `SkyblockMenus.theirs(screen)` or `elsewhere()`. A screen has two ways into our look, `ContainerStyle` and `MenuSkin`: change both.
- **The setup tour shows real sizes (Marc, 2027-01-01):** never zoom or shrink a sample in `TourStage`; a part with a size says where it stands with `note` and joins `SetupGameTest.realSizes`.
- **Runs page and island chests (#1803, 2027-01-01):** what an open page reads across restarts is `RunHistory.Books`, never a feature. Names there go in a `Span` marked sensitive. New facts about a chest go into its second label
  (`chest_facts`), so older versions still read the first. A copy seen in two places counts where it was seen last.
- **A currency costs what it could bring:** count medals, Brass and the like at the best trade that always sells, after tax (`AnitaPlan.goldSale`, `VisitorQuote.best`), never as free.
- **Pet items on More damage (#1802, 2027-01-01):** they count in saved stats, swaps and leveling ([how](docs/research/damage-page.md#pet-items)). An item nobody has seen is `Pet.UNKNOWN`, never "none". Rebuild the table with `node tools/pets/build_damage_pet_items.mjs`.

- **Recording guide in plain words (PR 1813, 2027-01-01):** a new chat, menu title, sidebar, tab list or action bar pattern needs its key in `recording-hints.tsv` (domain), in at most 40 characters, or on
  a `never` line; `RecordingHintsTest` in `bench` says which one is missing. An item matched by its name needs the name of Hypixel's own item list ("Redstone Dust", not "Redstone").

- **Times (2027-01-01):** write a time that can pass a minute with `SkyblockCalendar.countdown`, never as `seconds + "s"`.
- **Buying to use (#1820, 2027-01-01):** `Prices.purchaseBin` is the cheaper listing with or without upgrades; crafted sales keep `usualClean`. A route that buys its own output is no crafting profit ([how](docs/prices.md)).
- **Forge times (#1824, 2027-01-01):** ask the experimental `api.item.ForgeTime`; the player's own speed comes from `/hotm`. No short-job exception is known for Cole: check live.
- **Player totals (#1814, 2027-01-01):** `StatReading.join(context)` is the one reader of stats and caps; a cache also checks `version()` for expiry ([how](docs/research/upgrade-value.md#item-comparison)).
- **George's Taming cap (#1822, 2027-01-01):** the cheapest way to each pet, Kat and her wait included ([how](docs/prices.md#pets-for-the-taming-cap-itemsgeorgetaming)). Not known: whether he accepts a higher rarity.
- **Proven by recordings (#1816, 2027-01-01):** `proven.tsv` (domain) lists pattern keys that are in recordings on Marc's PC; `/sbu guide` does not ask for them. Look there, and search all recordings, before
  you call a text missing. Still in none: a page inside an unfinished chapter, Crop Diagnostics with crops, a played Harp song, a dungeon run with a party. A proven key does not prove a special form of its text.

- **What the player has unlocked (2027-01-01):** before advising a craft ask `CraftAccess` (one per list) in `features/items`, and join `ProgressReading.READING` yourself, or it is empty while the recipe book is off.
  Needs are in `api.item.CraftUnlocks`. What was not read yet leaves a suggestion in; only a whole category page proves a collection unstarted. A carried minion proves access only on Bingo. A list that leaves out a
  locked craft replaces it before ranking. Still to see live: "Needs Wheat XI" on a visitor's offer after reading Farming Collections. Anything remembered as locked must end with the level-up line in chat, not with the next look at a menu.
  Shopping list and craft cost use it too: a locked craft is bought after stock is used, except for a goal the player set; a price shown for it claims no saving and no profit.
- **Proven where? (#1830, 2027-01-01):** `proven.tsv` says in its second column where a text was seen; compare that with the place our reader looks (the HotM tier was looked for in lore, but stands in an item name).
  Which perks belong to a mining job stands only in `HotmTree.Job` ([how](docs/mining.md#the-tree-for-a-job)).

- **Two small rules (round 26, 2027-01-02):** what a name calls "this session" counts on through warps, with a `Tracker` or `AcrossWarps`, never a plain field (`AfterEveryTest` checks it). A bid is compared with
  copies like it through `BidCopy`; `MenuItem.auctionItem` holds the live item on bid pages only and is never recorded.

- **Small pieces at the Draconic Altar (#1848, 2027-01-02):** what an Ender piece is surely worth there comes from the experimental `api.price.DraconicAltar`, after tax. Before advice to sell one to an NPC, ask it.
- **A card never shows its title alone (round 27):** without rows it returns `Element.EMPTY`. `AfterEveryTest` draws every card after each feature test and stops on one.
  Also on one wider than 400 (round 28): a list as a value is `Ui.rowLines`. Counted words are `Plural.of`, big numbers in full `ShortNumber.grouped`; the tab menu is `/tab` in our words.

- **Sprint key (Marc, 2026-12-28):** `everyday.sprint` sets Minecraft's own Sprint: Toggle option and shows a tiny figure beside the hotbar
  ([why it is no auto-sprint](docs/everyday.md#sprint-key-everydaysprint)). Never press a movement key for the player, also not to put a toggle back.

- **Quests and island chapters (#1687, 2026-12-30):** `world.quests`, `/sbu quests` ([how](docs/quests.md)): Hypixel's own chapters and Quest Log, the step to do now and the way.
  A feature with steps uses `StepWay` (mark and line), `GuideCard` and `StepList` in `features/world`. Who wants to know what is done reads `skyblock.chapters`: unknown is not open,
  and an id in `quest_ids.txt` never changes. The page of a single chapter was never recorded.

- **Visual overhaul (#160, 2026-12-15):** every screen moves to one purple-blue look. The target
  is [docs/design/overhaul/design-language.md](docs/design/overhaul/design-language.md) (it wins
  over design-system.md where they differ); build order in its section 13, mocks in `mocks/`.
  Pictures of every screen in every look at one size: `:platform:runClientGameTest -PsbuCritique=<GUI scale>`
  ([self-critique](docs/design/overhaul/self-critique.md)); add new screens to `CritiqueSheets`.

- **The look of everything (#160, 2026-12-25):** every card, menu, panel, alert and world mark went through all three looks. Rules for new cards
  ([design-language.md](docs/design/overhaul/design-language.md)): values are plain; `WARNING` only for something unusual, `DANGER` for loss, `SUCCESS` for gain or
  ready, one value per card, the number the player came for, is marked with `Ui.key` (round 17; a plain number beside the title gets it by itself), lists of the same facts use `Ui.columns`; bars keep the normal gradient (`Ui.meter(x)`). Words: "No price", "Not seen", ×64, a real minus sign (−), "1h 0m",
  "/crypt runs /warp crypt" (no arrows). An action on a panel is a `Ui.chip(label, Tone.ACCENT)`, never a grey hint. A mark on a mob that shows its own name tag has no name.

- **Open issues round (2026-12-25):** one pass over every open roadmap issue. New: `everyday.scoreboard_lines`, `everyday.collections`, `everyday.level_tasks`,
  `everyday.bank_interest`, `everyday.auctions`, `items.shop_upgrades`, `/sbu fee`, `garden.sowdust`, `world.rift_buttons`, `combat.packmaster`, `combat.kuudra_lair_health`,
  and `/sbu guides` ([docs/guides-menu.md](docs/guides-menu.md); never rename a guide or step id).
  Rules it left: on mining islands listen to the experimental `api.world.BlockMined`, not `BlockBroken`. Ask `Election.window(event, now)` for a mayor's event, never
  `SkyblockEvent` alone. Auction end times go through `AuctionBid.slack`. A new `Shape` needs its room in `ShapeBounds`, or it is not drawn. Player names in our own text keep
  their colours through `ColorCodes`. A full visitor queue is `garden.visitor_queue_full`. Rarities come from NotEnoughUpdates item lore, not SkyHanni-REPO's sea creatures.
  Facts that the guides correct (#1423) are overridden in the build tools (`tools/recipes`, `tools/fairysouls`), so a rebuild keeps them.

- **Second wave of open issues (#1437, 2026-12-25):** `/sbu pack` shares settings, look, HUD places, widgets, rules and waypoints as one code or file, with a backup and Undo;
  a new setting that is private, online, guards items or sends something must be kept out in `core/pack/PackPolicy` (its test stops on suspicious names).
  Coins after the Bazaar tax come from the experimental `api.price.BazaarTax`, never from a rate of a feature's own. Magical Power is called Accessory Power (AP) in
  everything players read; ids keep `magical_power` and `mp`. New: `garden.mutations`, `garden.chips` (menu text assumed), `world.montezuma`, the entry money of the Dark Auction.

- **The guides walked against the mod (#1490, 2026-12-25):** every step of the 49 how-to guides compared with what the mod shows. About 25 outdated facts
  corrected (enchantment goals, Golem pets, Forge tiers `Needs HotM n`, travel scrolls, pest fortune loss) in the build tools' overrides, so a rebuild keeps them.
  Built where a player was left alone: flips after tax, the cheapest way to a Museum piece, Forge advice per hour, Turbo-Crop caps, what a contest still needs,
  the cheapest Bestiary tiers, souls ready for Tia, the way to an island without its warp (`tools/world/build_island_ways.py`), and five more `/sbu guides`.
  The next round of this kind starts from what a player does, not from what other mods have: that list is nearly empty.

- **Second text audit (#1429, 2026-12-24/25):** all game text added since 2026-12-21, checked against Marc's recordings and nine mods:
  [report](docs/audits/2026-12-24/text/README.md). What nobody could prove, most players first, with a walk that settles it:
  [docs/unproven-text.md](docs/unproven-text.md) (built by `tools/playtest/unproven.py` in review rounds; for new unproven text add a row to its table and leave the page alone). Ids of renamed books and shards:
  `api.item.ProductNames`; `tools/recipes/check_ids.py` lists ids the game does not know. Lore keeps icons behind numbers, menus split a label and its value over two lines, the sidebar cuts long lines.
  SkyHanni dropped its sidebar patterns after 9.8.0: use that tag.

- **Setup tour (#691, 2026-12-21):** three looks, then an optional self-guided tour with a live sample
  screen (`WelcomeScreen`, `TourPanel`, `TourStage`). Every new look setting goes into `Looks.known()` and
  `presets/style-builder.json`: [docs/style-builder.md](docs/style-builder.md), section 0. Styles can be
  saved and shared as a code (`/sbu style`), and the launcher has the same setup (`launcher/ui/style/`): a new
  look setting is also appended to the `code` table and copied to the launcher (section 9 there). Check it with `:platform:runClientGameTest -PsbuSetup`.

- **Guided playtest (#425, 2026-12-17):** `/sbu playtest [start <area> [full]|next|back|skip|mark|mic on|stop]`
  walks a player through every feature that needs a live check (route in
  `domain/src/main/resources/skyblockultimate/playtest.json`, 501 steps in 13 areas, 65 of them
  required; steps verify QoL features, looks are left to the overhaul; a run turns on the features it tests as unsaved overrides), records as `/sbu record` does; the player screen-records and `tools/playtest/frames.py` cuts the video
  into frames per step for review against each step's checks (Marc, 2026-12-17). The opt-in microphone and
  `tools/playtest/report.py` (local Whisper) still work. Guide: [docs/guides/playtest.md](docs/guides/playtest.md).
  New features that need a live check get a step there. A run holds the required steps, `full` adds the optional ones.
  **`/sbu playtest start quick`** (#1112) is the short run (about an hour, most useful checks first); it repeats other steps in extra form, so it stays out of the whole route.
  First walkthrough reviewed in [docs/playtests/2026-12-21.md](docs/playtests/2026-12-21.md). Its lesson for every feature:
  **stay quiet until there is something to act on now** (no "nothing yet" cards, no alert for a state that already held
  before a world change, small lines instead of banners for minor news).

- **First hours (#1118, 2026-12-23):** every feature and setting has a plain name, a line and search words, and starts
  quiet. A new feature needs its words in `assets/sbu_<area>/lang/en_us.json`, a line in `settings-queries/<area>.txt`,
  `public static final` settings, and defaults that follow the quiet rules: [docs/settings-search.md](docs/settings-search.md).
  `SettingsWordsTest` and `FirstHoursTest` check it; `:bench:firstHours` and `-PsbuFirst` show what a new player meets.

- **Easy to use (#1375, 2026-12-25):** every name, description, command, card and alert was read as a player would, twice.
  The words to use are the list in [settings-search.md](docs/settings-search.md): American spelling, the same word for the same thing,
  units after a comma, an error says what to type. A new `/sbu` word also goes into `core/command/CommandTable`, or `CommandTableTest` stops
  the build. A setting that needs another one says so with `onlyIf`, a color is `Setting.color`, a merged setting moves in `SettingMoves`.
  Two features that hear of one event speak once through the experimental `OneVoice`. Marks that mean something by color use
  `shapes.meaning(...)`: one switch makes them color-blind safe. Rules: [accessibility.md](docs/accessibility.md).

- **Feature commands (#502, 2026-12-22):** a feature adds its own `/sbu <word>` through the experimental `api.command.ModCommands`
  (`/sbu timer`, `/sbu route`); do not add new feature words to `SbuCommands`. `/sbu pause [minutes|off]` is built in. Slot marks and
  these commands have a one-minute game test: `:platform:runClientGameTest -PsbuSlots`.

- **Share key (#995, 2026-12-22):** a feature offers one chat line through the experimental `api.command.ShareOffers`; the player sees it on
  the Share card (`everyday.share`) and one press sends it through `CommandSend`. Features can never send. Used by Vanquisher, Diana
  sharing, Diana kill times and fishing catches: [docs/everyday.md](docs/everyday.md#share-key-everydayshare). Checked by `-PsbuSlots`.

- **In-game notes (#794, 2026-12-21):** `/sbu note <text>` or the `\` key saves a remark with a picture, the cards and alerts of
  the last minute (and which feature they came from) and a replayable minute of facts, on the player's PC only. When Marc has
  been playing, collect them there with `python tools/playtest/notes.py` and fix from that: [docs/guides/notes.md](docs/guides/notes.md).

- **Stress test (#1249, 2026-12-23):** long sessions, old saves, 57 other mods and odd setups all played; report in
  [stress-test.md](docs/audits/2026-12-23/stress-test.md), tools in [docs/testing.md](docs/testing.md) (`:bench:longSession`, `-PsbuEverything`,
  `-PsbuWindow`, `-PsbuLanguage`). The build stops on `String.format` without `Locale.ROOT` and on `.formatted(...)`.
  A new kind of card beside menus also goes into `MenuExtras.around`, so JEI, REI and Reliable Recipe Viewer keep off it.

- **Game test in parts (#1383, 2026-12-25):** every pull request with code runs the full client game test on GitHub in five parts, about 8 minutes;
  in the cloud `tools/cloud/setup.sh` once, then `tools/cloud/gametest.sh [sections]`. All of it must be green, no failure is expected anywhere any more.
  How to run one section and write a steady check: [testing.md](docs/testing.md#the-game-test).

- **Bug hunt (#985, 2026-12-22):** every module and the engine read for bugs, about 160 fixes; reports in
  [docs/audits/2026-12-22/](docs/audits/2026-12-22/README.md). Its lesson for every feature: **a warp is a restart.** Hypixel opens a new
  connection on each island change, so fields are gone and "warned once" flags forget. Keep such state in the `Tracker` or in
  `api.feature.Kept`, treat the first reading after a start as a baseline (no alert), and test with `ReplayHarness.warp(...)`. Every feature test
  now also ends with a warp and a damaged save (`AfterEveryTest`): what a failure means and how to fix it is in
  **[docs/testing.md](docs/testing.md)**.

- #48 local replay added three scrubbed sessions and 30 newly verified keys. See docs/game-state.md for remaining gaps.

Foundation done; first features built (December 2026). Milestone A, "Everyday HUD": SkyBlock clock
and event timers, coin and skill trackers, chat alerts, and the player's own widgets and rules
(**[docs/customization.md](docs/customization.md)**: `/sbu widget`, `/sbu rule`, `/sbu values`).

- **Foundation design: [docs/architecture.md](docs/architecture.md).** Read it before writing any
  code. It sets the layers, the feature lifecycle, threading, data, customization, add-on and
  Hypixel-rule constraints.
- **Language: Java 25**, Fabric. **Minecraft 26.4** (platform ported 2026-12-14). In scope besides information features: cosmetics and SkyBlock-aware FPS
  optimisation (architecture sections 18 and 19). Decisions: [docs/decisions.md](docs/decisions.md).
- **Names (defaults, changeable until first release):** mod id `skyblockultimate`, package
  `io.github.maltenn.skyblockultimate`, command `/sbu`, data repo `SkyblockUltimate-Data`.
- **To-dos and ideas are GitHub Issues** (labels `idea`, `todo`, `doing`, plus `priority: high`/`medium`/`low`; closed = done), shown live in
  Discord. Assistants: track work there too. Setup and commands: [docs/discord.md](docs/discord.md),
  code in `tools/discord/`.
- **Feature roadmap: [docs/roadmap.md](docs/roadmap.md)**: catalogue by area with value, effort and
  building blocks needed. **Top priority: guided progression** (quests, achievements, a mod level
  with cosmetic rewards), designed by Lucas. First QoL milestone: A, "Everyday HUD".
- **Two products (Marc, 2026-12-14): [docs/client.md](docs/client.md).** The free open-source mod
  for every launcher (all QoL features), and our own client (launcher plus closed add-on modules:
  full progression, ghost guide, shared cosmetics, leaderboards, party finder) built in parallel;
  the client carries the monetization. Decisions from the Marc and Lucas call in its §11.
- **Pack browser (#1507, 2026-12-25):** Featured setups in the mod, on top of `/sbu pack`: `/sbu pack featured`, `/sbu pack <id>`, **Try it** (also after a
  restart until kept or taken back) and **Exactly like theirs**. They come as data set `packs` ([data-repo.md](docs/data-repo.md#packs)), and only samples of ours show until it
  has one. A real name goes in only once that person sent the pack. Community opens at the beta, with a report button: [README](docs/design/pack-browser/README.md).
- **Marc's catch-up answers (2026-12-28):** 100 decisions on looks, defaults, rules, the online service and prices, first entry in [decisions.md](docs/decisions.md). Read it before you change a default.
  Work: #160, #1577, #1578, #1579, #69.
- **Ghost guide (#69, first client feature, Marc 2026-12-28):** [design](docs/design/ghost-guide/README.md). The guide is closed code: never in this repository, and neither are recorded routes or downloaded island maps.
  Since 2026-12-29 (Marc) nothing is recorded for Fairy Souls: the guide finds its own way with `WalkedPaths`. Public parts: the experimental `api.world.Figures` (a small model of our own in the world, posed once per tick) and `/sbu walk`, which records the way from soul to soul ([how](docs/guides/record-a-route.md)), kept for parkours only.
- **Monetization options: [docs/monetization.md](docs/monetization.md)** (its recommendation still holds for the mod; the client part is in client.md).
  Recommended: free and complete mod, community support (donations, Patreon with off-game perks,
  platform rewards). Its open questions were answered on 2026-12-14 (§6): income from the start, large client features may be paid, the mod stays free.
- **Website (#81, 2026-12-17):** `website/`, static, for Cloudflare Pages on skyblockultimate.com; not deployed yet (steps in its README, Marc's Cloudflare account). Claims stay honest: nothing live-verified is oversold.
- **Launcher: [docs/launcher.md](docs/launcher.md)** (issue #89). Open-source Tauri 2 launcher in `launcher/`; profile mode or own mode with Microsoft sign-in (approved 2026-12-19, #80).
- **Online backend plan** (progression sync, leaderboards, shared cosmetics, party finder):
  [docs/backend.md](docs/backend.md), decided. **Phase 1 is built in `tools/backend`** (Cloudflare
  Worker: Mojang sign-in, accounts and profiles, cosmetics sync, party finder with voice pool,
  privacy; `npm test` there). Deployed by Marc on 2026-12-31; updating it: its README. The mod side (#99) is
  `BackendClient` in `platform/net`, off by default: features use `api.online`, never HTTP.
- **Progression prep for Lucas: [docs/progression/](docs/progression/README.md)**: the quest sheet template
  (xlsx/csv, 22 goal types, skins column), `tools/quests/` (sheet to quest data converter, checks, JSON
  Schema for the data repo), and which milestones the mod can prove (for decision 2.3). The quest line is Lucas's.
- **Marc and Lucas decisions (2026-12-14): [docs/meeting-agenda.md](docs/meeting-agenda.md)**, 32 items with their answers,
  summarised in decisions.md. Progression is per profile with flat XP; follow-ups are issues #77 to #83.
  [Meeting topics 2](docs/meeting-topics-2.md) was answered on 2026-12-19 (decisions.md): the client is
  a one-time purchase (about $10) bound to one Minecraft account, cosmetics sold on top, Ultimate+ a
  battle-pass subscription; achievements give no XP. [Decisions for Marc](docs/decisions-for-marc.md)
  was answered on 2026-12-15 (decisions.md); its three look-and-feel calls moved to
  [docs/decisions-for-marc-2.md](docs/decisions-for-marc-2.md), current defaults meanwhile. Steps that
  need Marc's own accounts, money or keys: [docs/guides/marc-steps.md](docs/guides/marc-steps.md).
**Everything waiting on Marc in one place: [docs/review-sheet.md](docs/review-sheet.md)** (2026-12-28: the choices are answered, mostly hands-on steps are left; tick items off and remove them when answered).
- Research: [Hypixel rules](docs/research/hypixel-rules.md),
  [why features do not touch Minecraft code](docs/research/minecraft-isolation.md).

## Code layout and build

Gradle multi-project (Gradle 9.9.4, Fabric Loom 1.20.2, Minecraft 26.4, Fabric API 0.169.4+26.4).
Build and test everything: `./gradlew build` (needs JDK 25 and network access to Fabric's and
Mojang's servers; without those, the pure-Java modules still build with
`./gradlew :api:build :core:build :domain:build :testkit:build -PjavaRelease=21`).

- **Start the game in development:** `./gradlew :platform:runClient`. Joining Hypixel needs a real
  account, so test on Hypixel by putting the built jar (`platform/build/libs/`) into a normal
  26.4 Fabric instance together with Fabric API and the Hypixel Mod API mod.
- **Smoke test:** `./gradlew :platform:runClient -PsbuSelfTest` starts the game, checks that the
  mod came up (kernel on the client thread, packet hooks applied, Mod API present, facts reach the
  session), writes `platform/run/sbu-selftest.txt` and quits.
- **Marc's PC:** `GRADLE_USER_HOME` is `F:\Android\gradle` and its `gradle.properties` pins Gradle to
  JDK 21. Run Gradle with the Java 25 JDK that ships with Prism Launcher:
  `-Dorg.gradle.java.home=%APPDATA%\PrismLauncher\java\java-runtime-epsilon` (and the same as
  `JAVA_HOME`).

| Project | What | May use Minecraft |
| --- | --- | --- |
| `api/` | Public API: ids, events, feature lifecycle types, scheduler, module descriptors, UI elements and the HUD service (`api.ui`, `api.hud`) | No |
| `core/` | Kernel: event bus, tick scheduler, feature manager, module graph, services; UI toolkit (`core.ui`) and HUD runtime and editor model (`core.hud`) | No |
| `domain/` | SkyBlock state from captured game facts: fact types and their recording format, the fact queue, the game session (context, chat dispatch, latest sidebar/tab/menu), the chat dispatcher, and the typed readers (sidebar, tab list, menus, profile) with their pattern catalogue | No |
| `processor/` | Annotation processor for compile-time feature registration | No |
| `testkit/` | Replays recordings through the real wiring without Minecraft (`ReplayHarness`, `Recording`) | No |
| `bench/` | `./gradlew :bench:run`: what the mod costs on the client thread, over the live recordings, per feature. Its `BudgetTest` fails the build when a feature costs too much. In game: `/sbu cost`. Rules for fast code: **[docs/own-cost.md](docs/own-cost.md)** | No |
| `platform/` | The only code that touches Minecraft, Fabric and mixins: entrypoint, capture, `/sbu` command, recorder, self-test. Builds the mod jar for now | Yes |
| `launcher/` | The client's launcher (Rust, Tauri 2; not Gradle): `core` crate with all logic and tests, `app` Tauri shell, `ui` plain HTML. Profile mode into the official launcher or Prism until Microsoft sign-in is approved. **[docs/launcher.md](docs/launcher.md)**; build with `cargo test --workspace` in `launcher/` | No (installs it) |
| `website/` | skyblockultimate.com: static landing page, privacy and terms, for Cloudflare Pages (no build step; [README](website/README.md)) | No |
| `tools/backend/` | Online backend: Cloudflare Worker + D1 + Durable Objects, JavaScript, tested with `npm test` ([README](tools/backend/README.md)) | No |
| `features/<area>/` | Features, using `api` only, handed in through the `skyblockultimate:modules` Fabric entrypoint. First: `features/everyday` (milestone A), `features/items` (milestone 2: prices, slot text, upgrade audit; [docs/prices.md](docs/prices.md)), `features/combat`, `features/fishing` and `features/world` (milestone 3: slayer tracker, boss and mob highlights, sea creature alerts, waypoints; command keys `/sbu key`, `/sbu highlight`, `/sbu waypoint` in platform; mobs and world shapes in `api.world`; [docs/combat-fishing.md](docs/combat-fishing.md)), `features/garden` (milestone 4: Garden panel and alerts; [docs/garden.md](docs/garden.md)), `features/dungeons` (milestone 5: live score, callouts, run stats; [docs/dungeons.md](docs/dungeons.md)), `features/performance` (milestone 6: render limits through `api.render`; [docs/performance.md](docs/performance.md)), `features/mining` (milestone 7: mining panel and Forge timers; [docs/mining.md](docs/mining.md)) | No |

Rules that the build enforces: warnings are errors; `api`, `core`, `domain` and `testkit` have no
Minecraft on the classpath. Every public API type carries `@Experimental`, `@Stable` or `@Internal`.

Done so far, all with tests: kernel (feature lifecycle with owned resources, scoped activation,
circuit breaker, event bus, scheduler, thread guard, module graph), keyed text patterns with
remote overrides, chat dispatcher, crash-safe file storage, value registry, typed settings with
storage, overrides and feature toggles, facts and their JSON-lines recording
format, replay test kit, and the platform layer (section 14 step 3): location from the official
Hypixel Mod API, chat and action bar, sidebar, tab list and menu contents captured only after the
packets that change them, `/sbu status` and `/sbu record start|stop` (writes
`.minecraft/skyblockultimate/recordings/*.jsonl` for replay tests).

Typed domain state: readers for the sidebar, tab list (split into widgets), menus (title to a
menu type) and profile, offered to features as values (`SkyblockValues`), the `SkyblockState`
store and events. Every text pattern has a key, examples and a confidence label in one catalogue,
correctable from the data repository. **Read [docs/game-state.md](docs/game-state.md)**; it also
says how to turn an `/sbu record` capture into verified patterns. `/sbu guide` shows an in-game checklist of
everything not yet captured, ticked off while recording. Nothing is verified against the
live server yet. Without access to Fabric's servers, build everything except
`platform` with `./gradlew build -PskipPlatform`.

**Registering features** (project `processor/`): put `@RegisterModule(id = "garden")` on the
module's root package (`package-info.java`) and `@RegisterFeature(id = "garden.timer", islands =
{"garden"})` on each public `Feature` class with a no-argument constructor. A feature project adds
`annotationProcessor project(':processor')`; the build generates `<package>.GeneratedModule` (a
`ModuleProvider`, also listed in `META-INF/services`) and fails on any mistake. Name that class
under the `skyblockultimate:modules` entrypoint in `fabric.mod.json`.

**Settings in the game:** the kernel owns the `Settings` service; values load from
`.minecraft/config/skyblockultimate/settings.json` at startup, save two seconds after the last
change on a background thread, and flush on shutdown. Every feature's switch is the setting
`<feature id>.enabled`.

**Broken hooks do not crash the game:** the mixin config is not "required". Each packet hook has a
`HookWatch`; a hook that is missing or has not fired yet is replaced by polling every 10 ticks,
and a working one is still double-checked every 100 ticks. `/sbu status` shows hook health. New
mixins must follow the same rule: optional injection plus a fallback or a clean "feature
unavailable".

**Data repository** ([docs/data-repo.md](docs/data-repo.md)): live data (pattern overrides,
islands, kill switch, notices) lives in its own repository
[SkyblockUltimate-Data](https://github.com/Maltenn/SkyblockUltimate-Data); edit data there. `data/`
here is a signed copy of its latest release, built into the jar as the offline fallback; refresh
it with `node tools/sync-data.mjs` before a release and commit it. In the game, `core/data`
(`DataService`) loads it, checks for a new signed release every 10 minutes, caches it and applies
the kill switch and pattern overrides; `/sbu status` shows the data line. Notices appear once per
session in chat, warnings stay as a HUD panel until `/sbu notices dismiss`.

**License:** LGPL-3.0-or-later; add-ons may use any license (`LICENSE-ADDONS.md`,
[reasoning](docs/research/license.md)).

**Design system** ([docs/design-system.md](docs/design-system.md)): build every widget from
`api.ui.Ui` (card, header, rows, meter, chip) with a `Tone`, never raw colours or `BoxStyle`; it
lists the tokens, motion and the editor look. **UI toolkit and HUD editor**
([docs/ui-toolkit.md](docs/ui-toolkit.md)): features add HUD widgets
through the `Hud` service with a content function over values (rebuilt only when a read value
changes) and preview values for the editor. Built and tested in `core`: layout, cached draw lists,
themes as JSON, animation, interactive components with focus, the HUD runtime, layouts with
per-context overrides and share strings, and the full editor model. In `platform/ui`: the painter
over the 26.4 GUI renderer, the HUD layer, `hud_layout.json`, the editor screen (`/sbu hud` or its
key) and the narrator bridge; the self-test screenshots the editor
(`platform/run/screenshots/sbu-hud-editor.png`). Rounded corners (`core.ui.RoundedRect`, no
shader), SkyBlock item icons (`core.item`: Hypixel's keyless item list, cached, refreshed daily)
and all ten vanilla element positions (`core.hud.VanillaLayout`) are in. **World-based client game
test:** `./gradlew :platform:runClientGameTest` (needs a display) creates a world, checks the HUD
there and takes screenshots, in a 1920 x 1080 window (`-PsbuSmallWindow`: the HUD alone at 854 x 480). **Settings screen:** `/sbu settings [search]` lists every feature switch and
setting, searchable, in the blue theme (docs/ui-toolkit.md). Still to do: an SDF corner shader.

Next: per-area typed readers and items are being built in a parallel thread. The dev-client self-test passes (20 checks,
2026-12-14, Marc's PC). Not yet checked: anything on the
live Hypixel server (record a session with `/sbu record`, scrub player names, turn it into replay
fixtures).

## Reference mods studied (docs/mods/)

| Mod | Loader / MC | Language | License | Doc |
| --- | --- | --- | --- | --- |
| SkyHanni 9.8.0 | Fabric, MC 26.2/26.3 | Kotlin | LGPL-2.1 | [docs/mods/SkyHanni.md](docs/mods/SkyHanni.md) |
| Skyblocker (main) | Fabric, MC 26.3 | Java 25 | LGPL-3.0-or-later | [docs/mods/Skyblocker.md](docs/mods/Skyblocker.md) |
| SkyblockOverhaul (SBO) 0.8.1 | Fabric, MC 26.2/26.3 | Kotlin + Java mixins | Apache-2.0 (some files adapted from LGPL code) | [docs/mods/SBO.md](docs/mods/SBO.md) |
| Coleweight 1.13 (archived) | ChatTriggers, MC 1.8.9 | JavaScript | MIT | [docs/mods/Coleweight.md](docs/mods/Coleweight.md) |
| Feesh 1.20 | Fabric, MC 26.2/26.3 | Kotlin | Apache-2.0 | [docs/mods/Feesh.md](docs/mods/Feesh.md) |
| Odin 0.4.3 | Fabric, MC 26.3 | Kotlin | BSD-3-Clause | [docs/mods/Odin.md](docs/mods/Odin.md) |
| SkyOcean 1.19 | Fabric, MC 26.2/26.3 | Kotlin | custom (code MIT, assets reserved): ideas only | [docs/mods/SkyOcean.md](docs/mods/SkyOcean.md) |
| Skysoft 0.1.33 | Fabric, MC 26.1 to 26.3 | Kotlin | LGPL-3.0-only (SkyHanni parts LGPL-2.1) | [docs/mods/Skysoft.md](docs/mods/Skysoft.md) |

The comparison and what we take from each: [docs/comparison.md](docs/comparison.md). The last five
(studied 2026-12-17) added 133 rows to docs/parity.md; their excluded, rule-breaking features are listed
in each doc.

Research on optimization, UI, HUD editors and visuals from the best clients and mods (Sodium,
Lunar, YACL, owo-lib, Catharsis and more), with recommendations for the foundation:
[docs/research/README.md](docs/research/README.md). Team rule (approved 2026-12-14): never open the Essential
mod's own source repository (its licence forbids using it as a reference). Essential's open-source
libraries (Elementa, Vigilance, UniversalCraft: LGPL-3.0) are fine to read and use.

## Game knowledge (docs/game/)

**50 how-to guides** ([docs/game/guides/](docs/game/guides/README.md)), checked on 2026-12-25 against patch 0.28, both wikis and our
recordings: ask them before a wiki or your own memory. [read-sources.md](docs/game/guides/read-sources.md) says how to read both
wikis whole. Mod data they contradict: issue #1423.

How Hypixel SkyBlock works, area by area, with the data each area shows and mod ideas:
[docs/game/README.md](docs/game/README.md). The official wiki closed in July 2026; use the community
Fandom wiki (hypixel-skyblock.fandom.com).

To get the sources locally, download each project's source zip and extract it to `sources/<name>/`.
