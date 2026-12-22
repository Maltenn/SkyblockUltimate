# Skysoft: source analysis

Studied 2026-12-17 from a shallow clone of `github.com/Akinsoft/Skysoft` (commit `baf5828`, 2026-12-01)
in `sources/skysoft/` (git-ignored). Read-only: nothing was built or run, and no code from it is in
this repository. Paths below are relative to `src/main/kotlin/com/skysoft/`.

## Identity

| | |
|---|---|
| Name | **Skysoft** (mod id `skysoft`, commands `/ss` and `/skysoft`) |
| Self-description | "A modern Fabric mod with quality-of-life features for Hypixel SkyBlock" (README); inspired by SkyHanni and Firmament |
| Version in tree | 0.1.33 (`gradle.properties`) |
| Home | GitHub `Akinsoft/Skysoft`, Modrinth `skysoft`, support on the author's Discord |
| Loader / MC | Fabric, Minecraft 26.1, 26.2 and 26.3 (one source tree plus small `target26_x` folders), Java 25 |
| Language | Kotlin (888 files, about 101k lines) plus 146 Java files (mixins, a waypoint codec) |
| Depends on | Fabric API, Fabric Language Kotlin, Hypixel Mod API; a modified MoulConfig fork for settings |
| License | LGPL-3.0-only; files adapted from SkyHanni stay LGPL-2.1-only (`credits.md` lists them) |
| Data | Item List uses the SkyBlock API Repo and NEU repo (MIT) and wiki text (CC BY-NC-SA); prices from the author's own server `api.findthesoft.com` (Bazaar, order depth, lowest BIN, auctions), NPC prices from Hypixel's keyless items endpoint |

This is the right mod: the README and `fabric.mod.json` both say Hypixel SkyBlock.

## What it is

A young, broad QoL mod with a strong inventory and UI focus. Its showcase features are an Item List
(NEU-style item browser with recipes, uses, obtain sources, Bazaar history and order-depth charts
and waypoints to NPCs), a Bazaar order tracker that estimates fills without opening the Bazaar, user
inventory buttons, and a searchable storage overlay. Around that sit a full Diana suite, profit
trackers with per-activity presets, a pet display that estimates pet XP (including Exp Share pets),
waypoints with ordered routes and Waypointer/Soopy imports, and many small UI fixes. It also has a
separate area for **Ravengard**, a different Hypixel game mode (Crown values, loot bags, weapon DPS),
which is out of scope for us.

Engineering notes worth knowing: every feature registers with an `isActive` lambda so listeners and
data downloads only run while a feature that needs them is on (`SkyBlockDataRepository.Demand`,
`PetFeatureDemand`); world highlights mostly check line of sight first (`EntityUtilities.isVisibleToPlayer`);
there is a "turn every feature off" switch and per-feature item conditions (Auto-Sprint, Block Overlay).

## Features by area

"In our backlog" is the parity.md row id, or **new** (proposed row in the hand-off). Items marked
*excluded* are covered in the next section.

| Area | Skysoft feature | In our backlog |
|---|---|---|
| HUD | Custom Bars: health, mana, vitality, XP, defence, speed, air with colours and icons | hud-stat-bars, hud-extra-stats |
| HUD | Skill EXP gain display, numbers or percent | hud-skill-xp |
| HUD | SkyBlock Level and progress on the vanilla XP bar | new (hud-sb-level) |
| HUD | Server info: ping, TPS, combined or split | hud-ping |
| HUD | Better TAB (compact, framed, hides store and address lines) | hud-tab-layout |
| HUD | Scoreboard, tab list and action bar position editor; action bar background | hud-vanilla-position |
| HUD | Party display HUD with lootshare checkmarks | new (hud-party) |
| HUD | Inventory, armour and equipment shown as a HUD element | new (hud-inventory) |
| HUD | Full inventory warning at a chosen empty-slot count, with sound | new (hud-full-inv) |
| HUD | Real-time clock and Minecraft day display | new (hud-real-time) |
| HUD | Item change log (recent gains and losses) | hud-pickup-log |
| Chat | Timestamps, chat peek key, longer and persistent history | `everyday.chat_format` (chat-timestamps), chat-peek, chat-history |
| Chat | Compact repeated messages (xN), remove blank lines | new (chat-repeat) |
| Chat | Channel tabs when chat is open | covered by the visual overhaul (chat tabs All, Chat, Guild, System) |
| Chat | Word highlights with notification | chat-rules |
| Chat | Copy hovered message with a key | chat-copy |
| Chat | Profile-mode and Crimson faction badges beside names | new (chat-profile-icons) |
| Chat | Animated messages and chat opening | new (chat-smooth) |
| Chat | Hide Sacks transfer messages; hide Autopet messages | chat-sacks, chat-categories |
| Items | Item List: catalogue, recipes (craft, Forge, Kat), uses, obtain sources, quick craft, NPC waypoint | item-recipes |
| Items | Item List Bazaar history and order-depth charts | built (bz-graph) beside the Bazaar product page |
| Items | Storage overlay (modern or classic), storage search, previews of backpacks, Ender Chest, cake bags, compactors, deletors | item-storage, item-storage-preview, item-compactor |
| Items | Inventory buttons with editor, icon search, shareable layouts | qol-quicknav |
| Items | Item protection (key per item, star marker, dungeon ultimate allowance) | item-protect-drop, item-protect-sell |
| Items | Slot locking | item-slot-lock |
| Items | Rarity highlight (shapes, opacity) | item-rarity |
| Items | Max-enchant chroma, duplicate enchantment fix | item-enchant |
| Items | Price tooltips: ordered price lines, hold key, stack totals, raw craft cost | price-npc, price-bazaar, price-bin, price-craft |
| Items | Crafting Helper: target items, missing-material tree, copy amounts | bz-materials, item-supercraft |
| Items | Sack display beside sack menus; pinned Sacks Tracker HUD | item-sacks, new (hud-sack-pins) |
| Items | Inventory equipment beside the inventory | item-equipment |
| Items | Experimentation helper (Chronomatron, Ultrasequencer, Superpairs memory) | item-experiment-chrono, item-experiment-ultra, item-experiment-pairs |
| Items | Input math in number signs | qol-calculator |
| Items | Preserve cursor position between menus | new (qol-cursor) |
| Items | Smooth item swapping animation | new (item-smooth-swap) |
| Items | Tooltip scrolling and moving (wheel, keys) | new (item-tooltip-scroll) |
| Items | Separate inventory and tooltip GUI scale | new (item-gui-scale) |
| Items | Player-head icon size | new (item-head-size) |
| Items | Slot binding (shift-click swaps two bound slots) | *excluded* |
| Items | Wardrobe and loadout keybinds | item-loadouts (theirs *excluded*) |
| Bazaar | Order tracker HUD, order history, alerts, co-op filter, slot status colours | bz-order-history, bz-orders |
| Bazaar | Fill estimate from the order book without opening the Bazaar | new (bz-fill-estimate) |
| Bazaar | Flipping info: invested coins and profit per session or total | new (bz-flip) |
| Profit | Profit trackers with presets (five slayers, Vampire, farming, fishing, foraging, mining, Diana), custom trackers, uptime pause | slayer-profit, fish-profit, diana-loot, mine-gem-profit |
| Pets | Pet display with XP estimate, Exp Share pets, active pet highlight in menus, visible pet height | hud-pet, item-pet-xp |
| Slayer | Boss and miniboss highlights with target line, spawn and cocoon alerts, kill times and PBs | slayer-boss, slayer-mini-highlight, slayer-spawn, slayer-personal-best |
| Slayer | Blaze attunement highlights | slayer-blaze-attune |
| Combat | Bestiary helper: mob picker beside Bestiary menus, highlights chosen mobs | combat-bestiary |
| Combat | Cocoon names and hatch timers | combat-cocoon |
| Combat | Better Shurikens: status at mob feet, reminders | new (combat-shuriken) |
| Combat | Wisp healing pool marker | new (combat-healing-pool) |
| Combat | Damage splash parsing | combat-damage |
| Fishing | Hotspot radar solver, hotspot waypoints | fish-hotspots |
| Fishing | Compact sea creature catch messages with Double Hook | new (fish-compact-catch) |
| Mining | Pickaxe ability cooldown bar | mine-ability |
| Foraging | Throwing Axe target logs, thrown-log highlights | new (forage-axe) |
| Foraging | Hide Throwing Axe particles and ghost log animations | new (forage-axe-clean) |
| Foraging | Floor Drop highlighter | new (forage-floor-drop) |
| Foraging | Queen Ant title and line | new (forage-queen-ant) |
| Foraging | Honeyhive refill tracker, ready list and waypoints | forage-honey |
| Hunting | Lasso bar and REEL prompt moved to screen | hunt-lasso |
| Hunting | Lotum line and highlight on Lotus Atoll | new (hunt-lotum) |
| Hunting | Safari capsule reappear markers, critter highlights, Honeybug hives | hunt-capsule, hunt-critters, hunt-safari |
| Garden | Pest highlights, pest spawn cooldown title | farm-pest-waypoints, farm-pests |
| Garden | Pest Helper key: teleport to the latest pest plot, return key | new (farm-pest-warp); the save-and-warp chain is *excluded* |
| Garden | No crop rotation (render crops without random offset) | new (farm-crop-rotation) |
| Garden | Mouse Lock (`/ss mouselock`) | new (farm-mouse-lock) |
| Diana | Burrow detection, arrow and spade guesses, chains, beams, labels, progress | diana-burrow, diana-arrow, diana-spade, diana-chains, diana-markers |
| Diana | Quick warp suggestion on a key | diana-travel |
| Diana | Rare mob markers, title alerts, received shares | diana-rare, diana-share |
| Diana | Lootshare helper (damage, 30-block radius, party checkmarks) | diana-lootshare |
| Diana | Sphinx answer highlight | diana-sphinx |
| Diana | Mythological ritual tracker | diana-loot, diana-mobs |
| Diana | Lobby compromised alert (too many strangers) | new (diana-lobby) |
| Events | Minister beside the mayor in the calendar | hud-mayor |
| Waypoints | Island waypoints, ordered routes with keys, Waypointer, Soopy and JSON import, sharing | nav-waypoints, nav-ordered, nav-import, nav-share |
| Misc | Short warp commands (`/garden` for `/warp garden`) | new (qol-warp-alias) |
| Misc | Zoom key with scroll and smooth transition | new (qol-zoom) |
| Misc | Screenshot manager, editor, clipboard copy | new (qol-screenshots) |
| Misc | Keep the SkyBlock resource pack between servers | new (qol-resource-pack) |
| Misc | Vanilla fixes: merged absorption hearts, no heart bobbing, centred crosshair, crosshair per perspective, head skin flash fix | new (qol-hud-fixes) |
| Misc | Hide recipe book, 2x2 grid, shortbow cooldown shade, status effects | new (qol-hide-recipe), qol-status-icons |
| Misc | Dropped item size by rarity; block overlay; sky colour; selected item name style | new (qol-dropped-scale, qol-block-overlay) |
| Misc | Held item position, scale, swing editor | qol-animations |
| Misc | Hide pause-menu buttons, death sound, Spotify player and lyrics | not proposed (low value or covered by our rules) |
| Misc | Update checker; turn every feature on or off | qol-update, qol-disable |
| Performance | Hide dead entities; hide glitch mob player models and bugged nameplates | perf-dead, perf-ghost |
| Performance | Keep visited terrain loaded per island | perf-chunks |
| Ravengard | Crown values, item comparison, weapon DPS, opened loot bags | out of scope (not SkyBlock) |

## Excluded (Hypixel rules)

| Skysoft feature | Why we do not build it this way |
|---|---|
| Auto-Sprint (`features/misc/autosprint`) | Auto-sprint is named as banned on Hypixel's Allowed Modifications page. |
| Diana party commands | Answers commands in party chat on its own: automatic chat. |
| Automatic sharing: rare mobs, lootshare secured, fishing hotspots, slayer PBs, rare loot to party or guild, "Lobby compromised!" | Sends party or guild messages triggered by game events, not by a key press. Ours shares only on a deliberate key or click (nav-share, diana-share). |
| Pest Helper save-and-warp | One key sends `/setspawn`, then sends `/tptoplot` when the server confirms: a command chain caused by a game event. A single `/tptoplot` per key is fine. |
| Party display refresh | Sends `/party list` by itself whenever the party changes. Use the Mod API party packet instead. |
| Diana particle quality | Sends the particle command by itself on connect (`DianaParticleQuality`). We may only warn and offer a click. |
| Menu keybinds (wardrobe, loadouts) | A key clicks a menu slot for the player (`MenuKeybinds`): clicking in menus. |
| Slot binding | Replaces a vanilla shift-click with a synthetic swap action (`SlotBindingManager`): changes a vanilla inventory interaction. |
| Menu Drop Fix | Rewrites a vanilla drop action inside the SkyBlock menu; Skysoft itself says "use at your own risk". |
| Storage overlay page clicks | Clicking a page in the overlay clicks the hidden menu slot for the player. Our item-storage must change pages with one command per click and never click menu slots. |

Nothing in Skysoft uses a player's Hypixel API key. As far as read, it does not render hidden
entities (it reads invisible armour stands only to find visible pest heads and lasso targets), and
most world highlights check line of sight; pest and critter highlights did not show such a check,
so ours stay visible-only.

## What we take from it

Only ideas; our code is our own. Skysoft's LGPL-3.0-only files could legally be adapted with their
notice kept, but our default is re-implementation, and its SkyHanni-derived files (LGPL-2.1-only,
listed in its `credits.md`) are ideas only under our rule 4.

1. **Bazaar fill estimate (bz-fill-estimate).** Estimating how far an order has filled without
   opening the Bazaar is the most original idea here. Skysoft pulls order depth from its author's own
   server; ours should use Hypixel's keyless Bazaar summary (top 30 orders per side) directly, show
   the estimate as a range with its age, and correct itself the moment the real order menu is seen.
2. **Item List (item-recipes).** Recipes, uses, obtain sources and an NPC waypoint in one panel is
   the bar to beat. Ours adds prices for every ingredient, the cheapest route (craft or buy), and the
   waypoint through our own waypoint service with a one-click `/warp` (one command per click).
3. **Profit tracker presets.** One tracker engine with per-activity presets, uptime pause and custom
   trackers. We have separate trackers; a shared engine with presets would make each one cheaper to
   build and consistent in look.
4. **Pet XP with Exp Share (hud-pet).** Skysoft estimates XP for the equipped pet and the Exp Share
   pets from skill gains. Ours should show all of them on one card with a confidence label.
5. **Storage overlay (item-storage).** Searchable cached pages in a modern grid, without menu clicks.
6. **Demand-driven listeners.** Features declare what data they need and nothing runs while they are
   off. Our kernel already scopes activation; the data-download part (only fetch a catalogue when a
   feature needs it) is worth copying as a pattern.
7. **Small UI wins** for the "really clean, smooth" rule: tooltip scrolling, cursor kept between
   menus, smooth item swaps, animated chat, separate inventory GUI scale.

## Where we are already ahead

Typed, replay-tested readers with a pattern catalogue and remote overrides (Skysoft hard-codes its
regexes), the HUD editor and themes, the guided playtest, and a strict one-command-per-input rule.
Skysoft has no tests in its tree.
