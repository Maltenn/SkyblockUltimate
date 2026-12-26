# Batch 8 study, part b (2026-12-25, read only)

Mods: skyblock-tweaks, cariboustonks, skycubed, skyblock-enhancements, skytils, aaron-mod, custom-scoreboard, rfu,
shaftutils, safari-patron, foraging-planner, scatha-pro, ping-offset-miner, crittermod (all in `G:\SkyblockUltimate\sources`).

How it was checked: each mod's README, config classes, feature file list and language file were read for its features.
Each feature was then searched by meaning in all our setting names and descriptions (`platform/src/main/re`sources/assets/*/lang/en_us.json`,
8,610 lines), in `docs/better-than.md`, `docs/parity.md`, `docs/audits/options/*.md` and the area docs. Nothing was run, nothing in the repo changed.
Not checked: mixin bodies of the mods, and our Java code beyond a few greps. "No hit" below means no hit in those files.

## Licences

| Mod | Licence | Use |
| --- | --- | --- |
| skyblock-tweaks | LGPL-3.0 | code and data allowed |
| cariboustonks | LGPL-3.0 | code and data allowed |
| skycubed | MIT | code and data allowed (map data comes from SkyGuide, not checked) |
| skyblock-enhancements | GPL-3.0 | ideas only |
| skytils | AGPL-3.0 | ideas only |
| aaron-mod | All rights reserved | ideas only |
| custom-scoreboard | LGPL-2.1 | ideas only |
| rfu | GPL-3.0 | ideas only |
| shaftutils | CC0 (built-in routes are Mining Cult's, not CC0) | not on the brief's list: ideas only until Marc says CC0 counts |
| safari-patron | Apache-2.0 | code and data allowed |
| foraging-planner | MIT | code and data allowed |
| scatha-pro | none (README: no republishing of parts) | ideas only |
| ping-offset-miner | CC0 | as shaftutils |
| crittermod | MIT | code and data allowed |

## Worth building

Five rows, strongest first. Rows 3 to 5 are weaker: each serves one crowd, and two rest on facts nobody here has played.

| # | Feature | Mod | Who gains, how often | How ours could be better | Effort | Where in our code | Proof that we lack it |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **Tree regrow timers and the next tree.** A cut tree gets a countdown until it is back, the regrow time is learned from what the player saw, a ready tree is marked, an arrow or line leads to the best next one, and a warning says when a tree grows back where you stand. | foraging-planner | Everyone who cuts trees on Galatea, every session, all session long. Foraging is a main skill since its update. | Lead with `WalkedPaths.trail()` and `GuideLines` instead of a plain arrow; learn the time per tree kind and keep it per profile; say nothing until the first tree is cut; pick the next tree by walking distance and by which is ready first. | M | New feature in `features/foraging` beside `foraging.tree_progress` and `foraging.wood_rate` (they already know when a tree is done). | Searched lang for `regrow`, `grow back`, `next tree`, `tree timer`, `tree marker`: 0 hits. `docs/foraging.md` uses "regrowth" only for Galatea plants (lines 1351, 1385). Not in parity.md or the foraging options page. Our 34 foraging features (listed from lang) have progress, rates, gifts, Sweep and clean trees, no timer and no guide between trees. |
| 2 | **Trophy pity.** Catches of each Trophy Fish and Trophy Frog since the last Gold and Diamond, against the guaranteed 100 and 600, read once from Hypixel's `/pity` menu and counted on from catch messages. | rfu (`TrophyPityTracker`) | Trophy fishers, every session until Master rank; the number decides which fish to stay on. | Put it on our Trophy Fish card and in Odger's list instead of a separate tracker: "Gold in 37 at most". Seed without the menu from our own counts when the profile data has them, mark the number as a guess until `/pity` was opened. | S to M | `features/fishing`, `fishing.trophy_collection` and `fishing.trophy_frogs`; a menu reader for `/pity` in `domain`. | lang has 105 lines with `pity`, none under `fishing.`; `docs/combat-fishing.md` line 3863 states the 100 and 600 rule but no setting or card shows progress. **Also corrects parity.md row `hoppity-pity`**, which says no mod in `sources/` reads the `/pity` menu: RFU reads its Crimson Isle and Lotus Atoll tabs (lore lines `Progress to GOLD: n/` and `Progress to DIAMOND: n/`). RFU is GPL, so the pattern must be written from a recording or a look at the menu, not copied; it does not cover the Hoppity tab. |
| 3 | **Safari encounters.** The timed and hidden steps of a Safari visit: when Doomspiral can first be hit (countdown, then a bell), what each Scrappy eats (worked out from the Hunter beside it), Gemzie and Wumpa as ready, started, done, how many Snooper walls, Troodon walls and Rockmite mounds are left, the Hunter trade offers found this visit, and a reminder to hand over the ticket before the Safari Manager throws you out at 30 seconds. | safari-patron, crittermod | Safari runners, every visit (one ticket a day from the perk, more from contests). Hunting players only. | One line on our existing Safari card per biome ("Cavern: 2 walls, Gemzie ready") instead of four panels; no automatic party chat (ours goes on the Share key); nothing through walls. | M to L | `features/foraging`, `foraging.safari` (card and checklist are there) and `foraging.capsule`. | Searched lang, `docs/foraging.md`, better-than.md and the foraging options page for `doomspiral`, `scrappy`, `gemzie`, `podium`, `snoozle`, `snooper`, `troodon wall`, `incense`, `macaw`, `hunter trade`, `ticket` (Safari sense): 0 hits, except Wumpa and Troodon as names in the checklist example. parity.md knows these two mods only for the row `safari-runs` (done). Caution: all of it is name tags, timings and chat nobody recorded here; both mods read them live, so text can be taken as observed from them, but the Doomspiral and Wumpa timings need one visit to check. If that counts as "needs a recording first", drop this row. |
| 4 | **Ping glide cue.** While mining, the block under the crosshair changes color (and may click) at the moment the server has most likely broken it, worked out from Mining Speed, ping and server TPS, so the player moves on at the right time. | ping-offset-miner | Gemstone and Glacite miners with more than about 100 ms ping, for hours a day. Useless to everyone else. | We already have the tick math (`mining.breakpoints`, with "Extra time for your ping, ticks") and measure ping and TPS ourselves (#357), so the offset could set itself instead of being typed in. Off by default. | S to M | `features/mining`, inside `mining.breakpoints`; outline through `world.block_outline` / `BlockOutlines`. | lang: `glid` hits only item and camera glides; `mining.breakpoints` shows a speed and a goal, no "broken now" signal. 0 hits for `ping glid` or `ping offset` in mining.md, better-than.md, parity.md and the mining options page. |
| 5 | **Organ Donor distance.** The talisman's ding rises as you near a corpse; the pitch gives the distance (ShaftUtils: about 20 × √(2 − pitch) blocks). Show distance and "no corpse within 20 blocks here". | shaftutils | Mineshaft miners who own the talisman, every shaft. A small crowd. | A distance row on the mining card and a value for rules; combine two readings into one guessed spot as our Diana and Theodolite guesses do. | M | `features/mining`, `mining.mineshaft_marks` (it already hears the ding for `mining.quiet.donor`). | lang has Organ Donor only as a mute (`mining.quiet.donor`); `docs/mining.md` line 2373 says its pitches are **unverified** here. That is the weak point: the formula is one author's research. Their preset corpse spots are left out on purpose (better-than.md line 634: "preset spots reveal unseen corpses, which we skip"). |

## Small, not worth a batch

- **Bestiary pace** (cariboustonks): kills per hour and time to the next tier. Ours shows kills left only (`combat.bestiary`). Two rows on an existing card.
- **Effective health and damage reduction as numbers** (skyblock-tweaks). We publish `skyblock.defense` and `skyblock.health`; no `ehp` value. One derived value for the player's own widgets.
- **Pressure and tickers from the action bar** (skyblock-tweaks): the diving Pressure % and the ticker dots. No value of ours (searched `pressure`, `ticker`: 0). Few players dive.
- **Rainmaker time left** (skyblock-tweaks), read from Vanessa's menu. `everyday.weather` forecasts rain but not a bought one.
- **Red screen at low health** (cariboustonks). No setting found (`low health` hits are for mobs and pools). A rule on `skyblock.health` nearly does it.
- **Picture preview for links in chat** (aaron-mod). Not ours (searched `image`, `imgur`, `link preview`). Fetches a stranger's link from the player's PC, so it needs a short list of hosts; a product call more than a batch.
- **Tiki Mask missing on a hotspot**, **expired Century Cakes**, **a sound for a cast that did not land** (rfu). Each a line in `fishing.ready_check` or `fishing.notices`. Century Cakes are named as separate in everyday.md line 3761.
- **Lord Jawbus invulnerable until its followers die** (rfu): timer over the boss. No hit for `follower` outside Ashfang. Rare creature, rare day.
- **Resend the last message to another channel** (`/wc pc`, rfu). The player types it; small.
- **One profit line per mineshaft on leaving** (shaftutils): corpses plus mining. We have corpse profit and gem profit apart.
- **Scatha extras** (scatha-pro): a sound just before a worm spawns, an "anti-sleep" nudge, the age of the Hollows lobby. Ours has type, cooldown, counts, edge warning.
- **Durability-style bar for snowballs in a launcher** (skycubed), **favorite Abiphone contacts** (cariboustonks), **no double sneak on high ping** (skyblock-enhancements): few would notice.

Left out by the rules, so not listed as gaps: island minimap and full map (skycubed; review-sheet.md line 78, Hypixel names minimaps), slot binding (parity `item-slot-bind`, skip), auto sprint (parity, skip),
ESP through walls, Clear Water, auto "[Sure]", Rockmite clicker, gem placing and the Masterful throw filter (safari-patron), quick fusion keys (cariboustonks, "Not taken" in the foraging options page),
preset corpse spots (shaftutils), party finder, leaderboards and profile lookups on their own servers (rfu, foraging-planner), achievements, daily streaks and challenges (rfu, safari-patron, scatha-pro: Lucas),
cosmetics, emoji, cinematics and the gambling reel (rfu, safari-patron, scatha-pro), automatic party messages (several; ours go on the Share key).

## Looked at and already ours

- **skyblock-tweaks:** health, mana, overflow mana, speed, drill fuel, quiver, coordinates, real time, Rift time, secrets, skill progress, armor stacks, mining event timer, Fetchur, commissions, goblin titles, powder calculator, mouse lock, hide vanilla HUD parts, Brewing Stand, reforge and minion XP overlays, menu highlights, chat confirmations, party commands.
- **cariboustonks:** prices, item value, price charts, item search, Bazaar order marks, reminders (Cookie, greenhouse, Ubik's Cube, Stonks Auction, Forge, Enchanted Clock), command keys, drop protection, zoom, tooltip scroll, chat copy and history, hide fire and HUD parts, held item look, muted sounds, rare drop effect, rarity backgrounds, navigation buttons, storage preview, deployables, mob tracking and highlights, tab widgets as cards, sack contents, pet, bait and compactor marks, waypoints and shared coordinates, enchantment colors, Etherwarp and Gyro previews, FPS, ping, TPS, cocoons, Ragnarock, mask and pet savers, Wither Shield cooldown, camera lock, pest guess and plot borders, floor drops, tree progress, clean trees, shard prices, tracker and Hunting Box, rare sea creatures, bobber timer, hotspots, wormholes, corpses, slayer spawn alerts and averages, egg sacs, Sven Tier V, Spirit Bear, Terracotta, M7 dragons, Hoppity eggs, skill levels past the maximum, dye hex, obtained date, sign calculator, calendar times, server history, autocomplete, recipe viewer search.
- **skycubed:** location and RPG bars (our vanilla HUD and stat bars), compact tab list, pinned sack items, Trophy Fish card, dungeon map, pickup log, commissions, NPC dialogue look, cold, boss bar, movable hotbar, equipment, wardrobe on your character, cooldown shades, command completion, chat colors, compact chat, own chat filters, corner notices, own name tag.
- **skyblock-enhancements:** slot locks, rarity drop guard, keep the mouse in place, potion and compactor marks, missing and not-maxed enchantments, tooltip scroll, Night Vision brightness, item frame limits, disconnect confirmation.
- **skytils** (this build is small): command aliases, command keys, Enter confirms a sign, hide potion effects, keep the mouse in place, rarity backgrounds, dropped item size.
- **aaron-mod:** scoreboard and name tag look, FPS, fire overlay, zoom, chat copy, chat history length, text replacer, particle filters, screenshots, max enchantment colors, Party Finder stats, dungeon score, Master Star number, M7 dragon boxes, timers and health, `/bzprice`, `/lbin`, blessings, Croesus, net worth, profile, Accessory Power (in `/sbu pv`).
- **custom-scoreboard:** own scoreboard lines, order, hiding, look and formats (`everyday.scoreboard_lines`, `/sbu scoreboard`, tab widgets).
- **rfu:** catch messages, double hook, hotspot marks, pointer, sharing and expiry, lily pad sizes, rod parts, bait, armor and Moby-Duck checks, rod timer, Slugfish, trophy counts, rare creature alerts and party lines, Vanquisher, Reindrake, deployables, lootshare range, boss health, personal bests, Bobbin' Time, ink and rain (weather), bestiary, chat coordinates, dye tracking, full inventory, hidden messages and players, lobby history, TPS, Etherwarp zoom, Brain Food (our Party Finder is the dungeon one; theirs needs their server).
- **shaftutils:** shaft kind on entry with its corpses, corpses seen and looted, key check, Frozen Corpses list, corpse profit, ordered routes with import, Share key for corpses, Organ Donor mute.
- **safari-patron:** critter marks and checklist per biome, Sparkling alert, visit history with time and shard value, capsule path and hit check, Hideyho places, bee nests, Rockmite and other untagged critters, floor drops with a lead, honeyhives and refill timers, Miria's contest, capture chat filter, frost, cold.
- **foraging-planner:** wood, XP and coin rates, tree gifts, contest card and bests, tree progress, Throwing Axe and Sweep, clean trees, routes with import, laps and best times, critters, Invisibugs, plants, Moonglade Beacon, Forest perk costs, shard tracker and goals, lasso cue, Huntrap, compact chat, phantom and tree sounds, skill goals and forecasts, price alerts.
- **scatha-pro:** worm or Scatha call, spawn cooldown, counts and Scathas since the last pet, pet drop notice, bedrock edge warning, heat, goblins, ability ready.
- **ping-offset-miner:** ticks per block and the speed for the next step, smooth cracks, Precision Mining mark, block outline, ping and TPS.
- **crittermod:** visit history and value, missing list per biome, Bloodbat and mound marks, bee spots, floor drops, Sparkling alert, hotspot line (the rest is row 3).
