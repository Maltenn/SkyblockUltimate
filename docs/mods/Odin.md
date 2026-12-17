# Odin: source analysis

Source: `sources/odin/` (shallow clone of github.com/odtheking/Odin, main branch, last commit
2026-12-15), plus `sources/odin-legacy/` (github.com/odtheking/OdinLegacy) for comparison. Both are
git-ignored. Only ideas are taken from Odin; everything we build is our own implementation, and no
Odin code goes into a commit, doc or issue.

## Identity

| | |
| --- | --- |
| Name | **Odin** (mod id `odin`), "A Hypixel Skyblock QoL mod" |
| Version in tree | 0.4.3 (`gradle.properties`) |
| Author | odtheking (plus contributors) |
| Home | github.com/odtheking/Odin, Modrinth `odin`, own Discord |
| Loader / Minecraft | Fabric, Minecraft 26.3 (Fabric API 0.160.5+26.3) |
| Language | Kotlin 2.4 (220 files), 29 Java mixins; about 21k lines in all |
| License | BSD-3-Clause (permissive; still: ideas only, our own code) |
| UI | Own click GUI (category panels), own HUD editor, Compose-runtime screens for waypoint managers |
| Network | Odin's own Hypixel API proxy (`hypixel.odtheking.com`, no player key), 7-day lowest-BIN averages from `lb.odtheking.com`, a map websocket between Odin users, a version telemetry ping, Soopy bot command proxy |

## What it is

A **dungeons and Kuudra specialist**. About two thirds of its 60 modules serve Catacombs (mostly
Floor 7 and Master Mode 7) or Kuudra; the rest is a small set of general SkyBlock helpers
(keybinds, stat bars, waypoints, render cleanup). Its strength is depth on the hardest content:
tick-accurate boss timers, M7 dragon handling, terminal solvers with a practice simulator, and a
dungeon map that teammates running Odin share in real time.

**Cheater build.** The Fabric repo has a single build with no cheat modules. The old Forge
version (OdinLegacy, 1.8.9) shipped two builds from one repo: `odin` and `odinclient`. OdinClient
held the cheats (auto terminals, terminal aura, relic aura, ghost blocks, triggerbot, auto
clicker, auto experiments, auto harp, auto sell, secret hitboxes, chest ESP, trajectories and
more). None of that is in scope, and none of it is listed below. OdinLegacy's non-cheat build had
little the Fabric one lacks; the only notable extras are a Diana helper, deployable timers and a
Vanquisher notifier, which we already cover (`diana-*`, `combat-deployables`, `crimson-vanquisher`).

## Features by area

"In our backlog" gives the docs/parity.md row id, or **new** (proposed as a row), or **n/a**.
Settings are summarised in brief. Parts that break Hypixel rules are marked *(excl.)* and listed
in the next section.

### Dungeons: clearing

| Module | What it does (main settings) | In our backlog |
| --- | --- | --- |
| Dungeon Map | Own map from the map item plus a world scan of loaded chunks; room names, checkmarks, player heads and class colours, per room-type and door-type colours, special-column room prediction, hide in boss | dungeon-map, dungeon-rooms |
| Map websocket | Odin users in one party share map and secret state live | dungeon-secret-sync |
| Map Info | Score, secrets found and remaining (minimum or to S+), crypts, deaths or unknown secrets; 300 score title with elapsed time; highlights the blood portal at 300 | dungeon-score, dungeon-secrets, dungeon-threshold |
| Mimic | Mimic, Prince and Bat detection; marks trapped chests *(excl.: party messages)* | dungeon-special |
| Puzzle HUD | Puzzles remaining, done and failed, with who solved or failed each; pre-run only option | **new** (dungeon-puzzle-status) |
| Room Clear | Title or sound when a room turns green or white | **new** (dungeon-room-clear) |
| Secret Clicked | Box on clicked secrets (locked chest colour, item boxes), chime, stay time, boss toggles; close secret chests on any key | dungeon-secret-chime |
| Secrets Counter | Secrets per player, listed at the end of the run | dungeon-secret-personal |
| Dungeon Waypoints | Room-relative waypoints the player places and edits (type, colour, size, filled, depth), shareable packs (import from string or URL), per-room reset | dungeon-secret-waypoints; **new** (dungeon-room-waypoints) |
| Door Highlight | Wither and blood doors and keys, openable colour *(excl.: key spawn party announce)* | dungeon-keys |
| Highlight | Starred mob boxes (depth-tested), hide non-starred name tags, teammate class glow | dungeon-starred, dungeon-teammates |
| Blood Camp | Watcher move alert, watcher health bar; "assist" boxes at predicted blood mob spawn points *(excl.)* | dungeon-blood |
| Blessing Display | Active Power, Time, Stone, Life and Wisdom blessings, per-colour | **new** (dungeon-blessings) |
| Breaker Display | Dungeonbreaker charges on HUD | **new** (dungeon-breaker) |
| Invincibility Timer | Bonzo Mask, Spirit Mask and Phoenix procs: alert, cooldowns on HUD and on the item, equipped-mask marker *(excl.: party announce)* | **new** (dungeon-invincibility) |
| Mage Beam | Recolour and lengthen the Mage beam, hide its particles | n/a (cosmetic, low value) |
| Dungeon Queue | Warp cooldown HUD *(excl.: auto requeue)* | **new** (dungeon-warp-cooldown) |
| Better Party Finder | Stats of players who join (PB, secrets, Magical Power, items) *(excl.: auto kick, kick lines)* | dungeon-party |
| Croesus | Chest claim state, most profitable chest (7-day average prices, key cost optional), hide claimed, warning threshold | dungeon-croesus, dungeon-profit |
| Extra Stats | Parses the end-of-run stats (bits, class XP, combat and team stats) *(excl.: auto `/showextrastats`)* | dungeon-records |
| Leap Menu | Custom Spirit Leap screen sorted by class, quadrant keybinds *(excl.: keybind clicks, leap announce)* | dungeon-leap |
| Puzzle Solvers | Water Board (optimised, tracer), TP Maze (one/multiple/visited pads, tracer), Ice Fill (optimised patterns), Blaze (order, next lines, hide solved blazes), Creeper Beams, Three Weirdos, Quiz, Boulder (all clicks), puzzle timers *(excl.: Blaze "send complete")* | dungeon-water, dungeon-teleport, dungeon-ice, dungeon-blaze, dungeon-creeper, dungeon-three-weirdos, dungeon-trivia, dungeon-boulder |

### Dungeons: bosses and Floor 7

| Module | What it does (main settings) | In our backlog |
| --- | --- | --- |
| Terminal Solver | Solutions for all six terminals, three render styles including a custom GUI, rubix fewest-clicks mode, melody column and pointer *(excl.: wrong-click blocking, custom GUI forwarding clicks, client click prediction)* | dungeon-terminal-order, dungeon-terminal-color, dungeon-terminal-text |
| Terminal Simulator | Client-only practice screens for every terminal, with simulated ping (`/termsim`) | **new** (dungeon-term-practice) |
| Terminal Times | Time per terminal, PBs, terminal splits, real or tick time | **new** (dungeon-term-times) |
| Terminals Status | HUD and world markers for inactive terminals, devices and levers; hide Hypixel's floating names | dungeon-terminal-hud |
| Terminal Titles / Sounds | Shorter terminal, lever and device titles; custom click and complete sounds | n/a (low) |
| Melody Message | Shows who is on the melody terminal *(excl.: progress and coords to party)* | dungeon-terminal-hud |
| Tick Timers | Storm, Goldor, Necron and Outbounds timers in ticks or seconds, start-of-phase countdown, time lost to lag | **new** (dungeon-tick-timers) |
| Wither Dragons | M7 dragon spawn timers, spawn boxes, tracer to the priority dragon, titles, health, ice-spray and time-alive notes, no-hit tint *(excl.: sending them to party)* | **new** (dungeon-dragons) |
| King Relics | Beacon at the right cauldron, relic placement time and PB | **new** (dungeon-relics) |
| Simon Says | Order of the three next buttons *(excl.: blocking wrong clicks, party progress)* | dungeon-simon |
| Arrow Align | Clicks needed per frame *(excl.: blocking wrong clicks)* | dungeon-arrow |
| Arrows Device | Sharp Shooter target marking, completion alert *(excl.: "aim positions")* | dungeon-target |
| Livid Solver | Box on the right Livid, invulnerability timer | dungeon-livid |
| Spirit Bear | F4 Spirit Bear spawn countdown | **new** (dungeon-spirit-bear) |
| Terracotta Timer | F6 terracotta respawn timers | dungeon-terracotta |
| Splits | Dungeon and Kuudra phase splits, boss-entry split, tick time beside real time | dungeon-splits; **new** (kuudra-splits) |

### Kuudra and Crimson Isle

| Module | What it does (main settings) | In our backlog |
| --- | --- | --- |
| Supply Helper | Supply and drop-spot waypoints, area render, compact pickup line with time *(excl.: send supply time)* | kuudra-supplies |
| Pre-Spot Alert | Crate priority by pre spot, "advanced" priority *(excl.: auto party alert)* | **new** (kuudra-crate-priority) |
| Build Helper | Ballista build %, unfinished pile waypoints, stun % alert, hide default tags | **new** (kuudra-build) |
| Pearl Waypoints | Preset and dynamic pearl landing spots, closest only | kuudra-safe |
| Kuudra Info | Kuudra outline (depth-tested), HP and scaled HP over the boss | kuudra-health |
| Fresh Tools | Party Fresh Tools timers *(excl.: auto notify)* | **new** (kuudra-fresh) |
| Remove Perks | Hides perks of other roles in the Perk Menu and blocks clicks on them | **new** (kuudra-perks) |
| Vesuvius | Kuudra chest profit, hide claimed, salvage value, Kuudra pet and Lava Leech bonus | kuudra-profit |
| Kuudra Tracker | Per-run profit tracker with item lines | kuudra-records, kuudra-profit |
| Misc *(excl.)* | Mana drain party message, auto requeue | n/a |

### General SkyBlock, render and HUD

| Module | What it does (main settings) | In our backlog |
| --- | --- | --- |
| Player Display | Health, mana, overflow mana, defence, EHP, speed on HUD; hide vanilla hearts, food, armour, XP and action bar parts | hud-stat-bars, hud-extra-stats, hud-vanilla-position |
| Quiver Display | Arrow type and count | hud-quiver |
| Spring Boots | Expected jump height while charging | dungeon-boots |
| Ragnarock | Cast and cancel alerts, Strength gained *(excl.: announce)* | **new** (combat-ragnarock) |
| Gyro Wand | Gyrokinetic Wand radius and cooldown | combat-area-effects |
| Etherwarp | Landing block preview, fail colour, server-position mode, custom sound | **new** (nav-etherwarp) |
| Performance HUD | FPS, TPS, ping | hud-ping |
| Render Optimizer | Hide falling blocks, lightning, XP orbs, death animation, armour stands, explosion particles, fire overlay; in dungeons hide archer passive arrows, healer fairy, Soul Weaver skulls, tentacle heads | perf-dead, perf-stands, perf-particles, qol-fire, dungeon-cleanup; **new** (perf-world-clutter) |
| Hide Players | Hide nearby players, dungeon-only, distance | perf-players |
| Camera | Skip the front-facing third-person view | **new** (qol-camera) |
| No Cursor Reset | Keeps the cursor position when a menu opens | **new** (qol-cursor) |
| Waypoints | Manager screen; waypoints scoped to an island, a Kuudra tier or a dungeon phase *(excl.: command triggers)* | nav-waypoints, nav-style |
| Temporary Waypoints | Waypoints from coordinates in party or all chat | nav-chat |
| Command Keybinds | Keys for /pets, /storage, wardrobe, /eq, loadouts, /stats, dungeon hub, potion bag | covered by `/sbu key` |
| Custom Name Replacer | Local name replacements | qol-player-tags |
| Player Size | Dev and supporter player scaling cosmetic | n/a (own cosmetics plan) |
| `/cata` command | Catacombs stats of any player through Odin's API proxy | dungeon-party, qol-profile |
| Wardrobe / Pet / Loadout Keybinds, Slot Binds, Auto Sprint, Chat Commands | see exclusions | n/a |

## Excluded (Hypixel rules)

Source of the rules: [docs/research/hypixel-rules.md](../research/hypixel-rules.md).

| Feature | Why excluded |
| --- | --- |
| Auto Sprint | Automates movement; named by Hypixel as a banned macro. |
| Chat Commands (`!warp`, `!pt`, `!kick`, `!coords`, dice, 8ball, auto confirm...) | Replies and runs commands on other players' chat messages, without a key press. |
| Auto requeue (dungeons and Kuudra) | Sends `/instancerequeue` on a timer after the run. |
| Auto kick in Better Party Finder, kick cache | Sends `/p kick` on its own when stats miss a threshold. |
| Auto `/showextrastats` | Sends a command on a chat event. We only parse the stats when the player asks for them. |
| Party announcements (Mimic, Prince, Bat, keys, masks, Ragnarock, melody progress and coords, Simon Says progress, dragon notes, supply time, fresh tools, pre-spot, mana drain, leap, Blaze done) | Automatic chat on game events. Our versions stay local (title, sound, HUD); sharing needs one explicit key press. |
| Wardrobe, Pet and Loadout keybinds; Leap Menu keybinds; Slot Binds | Click slots in menus or swap inventory slots for the player. Our `item-loadouts` and `dungeon-leap` only open or display. |
| Terminal Solver wrong-click blocking, custom GUI click forwarding and click prediction | Cancels or rewrites vanilla menu clicks and changes what the client sends. Display-only solutions stay in scope. |
| Simon Says and Arrow Align wrong-click blocking | Cancels clicks on blocks and entities in the world. |
| Blood Camp assist boxes | Predicts where blood mobs will appear before they are visible, an aim aid in combat. |
| Arrows Device aim positions | Tells the player where to aim; aim assistance. |
| Waypoints with command triggers | Runs commands when the player walks into a zone. |
| Remove Perks click blocking | Borderline: blocks menu clicks. Ours would only dim other roles' perks, or block as a purchase guard the player can override, like sale protection. |
| OdinClient (Legacy cheat build) | Auto terminals, auras, ghost blocks, triggerbot, ESP and the rest: plain cheats. |

## What we take from it

- **Floor 7 depth.** Tick timers, dragon timers with priority, relic cauldron and terminal times are
  where dungeon players judge a mod. Ours should read phase starts from server ticks the way Odin
  does, show the timers in our blue card style, and add what Odin lacks: per-player history, a
  sum of best across phases, and replay tests from recordings.
- **Terminal practice.** A client-only simulator with simulated ping is valuable to new F7
  players and needs no server. Ours can reuse our terminal solvers as the checker and keep a PB
  history per terminal type.
- **Room waypoint packs.** Odin lets players place room-relative waypoints and share packs.
  Ours: the same, on top of our own room identification, with pack signatures and a preview before
  import, and a clear split between our curated secret data and user packs.
- **Map sharing.** Odin's websocket shares map state between Odin users. Our `dungeon-secret-sync`
  can run on our own backend with opt-in, privacy rules and no third-party proxy.
- **Masks and blessings.** Small, cheap features that players use every run: invincibility procs
  with cooldowns on the item, blessing list, Dungeonbreaker charges, warp cooldown.
- **Kuudra build phase.** Ballista build %, unfinished piles, stun alert, crate priority and party
  Fresh Tools timers fill gaps in our Kuudra area; all display-only.
- **Odin is behind us on** general SkyBlock (no garden, mining, fishing, slayer, economy depth),
  on UI polish and editor, on data-driven patterns with remote fixes, and on testability.
