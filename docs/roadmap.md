# Feature roadmap

Drafted 2026-12-14 for issue #14. The guided progression system (quests, achievements, mod level)
is the top priority overall; Marc chose milestone A as the first QoL milestone the same day. The
order after it can change as we learn.

Sources: the game map ([docs/game/](game/README.md), each file's "Where a mod can help"), the
reference mod studies ([docs/mods/](mods/), [comparison](comparison.md)), the research
([docs/research/](research/README.md)), [architecture](architecture.md) (especially §8
customization, §10 rules, §14 probe features, §18 performance, §19 cosmetics) and
[game-state](game-state.md) (which readers are verified).

## How to read this

- **Value**: how much a typical SkyBlock player gains. **H** used every session by many players,
  **M** useful in one activity, **L** niche or nice to have.
- **Effort**: **S** a day or two, **M** about a week, **L** two to three weeks, **XL** a month or
  more (one person with an assistant), once its building blocks exist.
- **Needs**: the building blocks from the table below. A feature can start only when all of them
  exist.
- **Rules**: every feature is **safe** (shows information) unless marked **grey** (tolerated in
  other mods, closer to the line: off by default, labelled, `RulesRating.GREY`). Anything that
  clicks, moves, aims, fishes, farms or accepts for the player is not on this list at all; see
  [Never build](#never-build).
- **Rank** inside each area table: the order we would build that area in.
- **Status (2026-12-25)** under a heading says what of that table is not built yet; everything else in it is in the mod.

## Two products: the mod and the client

Decided by Marc on 2026-12-14 ([client.md](client.md), issue #72): we build **two products in
parallel**. The **mod** is free and open source for every launcher and has every QoL and
information feature in this catalogue. Our own **client** (a launcher) installs the same mod plus
closed add-on modules for the features that need our servers or carry the mod's identity: the
**full progression system** (#51), the **ghost guide** (#69), **shared cosmetics** and the reward
track (#53), **leaderboards** (#52) and the **party finder** (#56); it also carries the
monetization. The mod keeps a light local version of progression (a "what next" checklist and
local achievements). Client phases: [client.md §10](client.md#10-phased-plan-both-tracks-in-parallel).

## Top priority: guided progression (quests, achievements, mod level)

Decided by Marc on 2026-12-14: **the mod's core identity is guiding the player through the whole
game's progression.** Quests lead from a new profile to the endgame; custom achievements mark
milestones; a **mod level** rises as quests and achievements are completed and unlocks rewards,
mainly cosmetics, so progressing in SkyBlock also feels like progressing in the mod. Lucas (v1dd7)
is designing it; this section lists what the foundation must give it, so the QoL work below builds
those parts on the way.

| Needed by quests | What it is | Comes from |
| --- | --- | --- |
| Progress snapshot per profile | Skill levels and XP, collection tiers, bestiary, SkyBlock level, slayer levels, Catacombs, HotM, garden level, museum, Magical Power, fairy souls; kept per profile and updated from the tab list, menus seen and level-up chat | `TAB`, `MENU`, `CHAT`, `AB`, a new progress store |
| Triggers | Named events with fields: skill level up, collection tier, boss killed, item obtained, area entered, menu opened | `VTA` (built in milestone A) |
| Conditions | "Done when" written in the bounded expression language over values, never code | `VTA` |
| Quest data | Quests, chains and achievements as data in SkyblockUltimate-Data, so they grow without a release and can be fixed remotely | `DATA` |
| Persistent progress | Which quests and achievements are done, mod level and XP, per profile, crash-safe | `TRK` storage |
| Guide UI | Quest log screen, a "current quest" HUD widget, waypoints and highlights toward objectives | `HUD`, `WORLD`, `SLOT` |
| Rewards | Mod-level unlocks: themes, HUD skins, own-player cosmetics, titles; local first | `COS` |

**Decided 2026-12-14 (Marc and Lucas):** everything is **per profile** (quests, mod XP, level), and
cosmetic unlocks carry over between profiles; **flat XP** (every quest gives the same XP, a level is
a fixed number of quests, about 10, and later quests simply take longer); cosmetic progression counts
only what the mod can confirm from game data (#77 lists what can't be); quests are drafted by Lucas
in a shared sheet and converted to data (#78), and quest menus show the NPC, boss or mob skins
involved. The ghost guide is our own translucent mascot (#79).

Rules: quests only tell and show. They never click, move or send anything for the player.
Milestone A builds the Triggers, Values, rules and tracker storage that quests stand on.

## Building blocks

What features stand on. "Built" means on `main` with tests; "verified" means a live Hypixel
recording confirmed the text (docs/game-state.md).

| Code | Building block | State |
| --- | --- | --- |
| `LOC` | Island and server from the Hypixel Mod API | Built, working in game |
| `SB` | Sidebar reader (purse, bits, date, time, area, server) | Built; purse, bits, date, time, area verified. Copper, motes, North Stars, objective unverified |
| `TAB` | Tab-list reader and widgets (area, profile, SB level, gems, fairy souls, bank, skills) | Built, core lines verified. Area widgets (commissions, pests, visitors, dungeon) not yet typed |
| `MENU` | Menu reader (title to menu type, items with name and lore) | Built; skills, collections, bestiary, bazaar, bank verified. AH, minions, pets, wardrobe, accessories, museum, slayer and dungeon menus unverified |
| `CHAT` | Chat dispatcher with keyed, remotely fixable patterns | Built |
| `HUD` | HUD service, widgets over values, editor, per-context layouts, share strings | Built (`/sbu hud`); polish in issue #18 |
| `SET` | Settings, feature switches, storage | Built |
| `DATA` | Data repository (pattern overrides, islands, kill switch, notices) | Built |
| `AB` | Action-bar reader (skill XP gains, mana, health, defence, ability cooldowns) | Fact captured; typed reader missing. Note: `❤`/`❈` now arrive as private-use glyphs |
| `ITEM` | SkyBlock item identity from custom data (id, uuid, rarity, modifiers, enchants, gems, stars), cached per stack | Missing; in progress in the parallel readers thread |
| `CLOCK` | SkyBlock calendar computed from Unix time, resynced from the sidebar date | Missing; pure arithmetic (epoch 1560275700, 1 year = 124 h) |
| `TRK` | Shared tracker base: session/total, per hour, per profile, persisted, profit with prices | Missing; architecture probe (a) |
| `VTA` | Values, Triggers, Actions registries; custom text widgets; simple rules ("when, if, do") | Values built; Triggers, Actions, rules and the custom widget missing (§14 step 8) |
| `NET` | Outbound gateway and HTTP service (keyless public endpoints, cached) | Data repo fetcher exists; general gateway missing (§14 step 9) |
| `PRICE` | Price service: Bazaar (keyless API), lowest BIN, NPC prices, craft cost | Missing; needs `NET`. Lowest-BIN source is an open question (see below) |
| `SLOT` | Menu overlays: slot highlights, slot text, extra tooltip lines | Missing; architecture probe (c) |
| `ENT` | Entity capture: name tags, armor stands grouped into one SkyBlock mob, owner ("Spawned by") | Built 2026-12-14 (`Mobs`, docs/combat-fishing.md) |
| `PART` | Particle capture (type, position) | Missing |
| `WORLD` | World shapes: waypoints, boxes, lines, beacons, text, with culling | Built 2026-12-14 (`WorldShapes` over vanilla gizmos) |
| `KEY` | Command keybinds: one command per key press (allowed, docs/research/hypixel-rules.md §2) | Built 2026-12-14 (`/sbu key`, docs/combat-fishing.md) |
| `CULL` | Render decision hooks for entities, name tags and particles (draw or skip, cached per entity) | Missing; §18.2 |
| `COS` | Cosmetic primitives: player attachment points, item appearance pipeline, Catharsis compatibility | Missing; §19 |
| `REPO` | Static game data (item list, recipes, fairy souls, room data), from our data repo | Data repo exists; these data sets not yet |

### Build order of the missing blocks

1. `CLOCK`, `AB`, `VTA` (Triggers, Actions, custom text widget) and `TRK`: small, pure Java, and
   together they unlock the first milestone.
2. `ITEM`, `NET`, `PRICE`, `SLOT`: unlock tooltips, profit trackers and every "value" feature.
3. `ENT`, `WORLD`, `KEY`, `PART`: unlock alerts on mobs, waypoints, slayer, dungeons, Diana.
4. `CULL`, `COS`: unlock the performance and cosmetics areas.

Steps 1 to 3 are also the four probe features of architecture §14: the foundation is "done" when
one feature of each kind runs on `api` only.

## First milestone: pick one

Each option is a small set that shows off the HUD editor and uses only readers that are already
verified. All three are safe.

### Option A (chosen 2026-12-14): "Everyday HUD"

**Built 2026-12-14** (docs/customization.md): all five features, plus the `CLOCK`, `AB`, `TRK`
and `VTA` blocks (triggers, alerts, custom widgets, rules with conditions).

Things every player sees in every session, built on verified readers plus the cheapest missing
blocks. It exercises probes (a) and (b) and the customization spine, which is our main difference
from the other mods.

| # | Feature | Needs | Why it is in |
| --- | --- | --- | --- |
| A1 | **Custom text widgets**: any value in a template (`Purse: {skyblock.purse:short}`), placed in the HUD editor, shown per island | `VTA`, `HUD` | The base of "near-endless customization"; every later readout can also be rebuilt by users |
| A2 | **SkyBlock clock and event timers**: date and time, next Dark Auction, Jacob's contest, Spooky Festival, Season of Jerry, New Year, Hoppity eggs, election, Cult of the Fallen Star | `CLOCK`, `SB` | Pure arithmetic, used by everyone, resyncs from the verified sidebar date |
| A3 | **Coin tracker**: purse and bank change per hour and per session, per profile | `TRK`, `SB`, `TAB` | First user of the shared tracker base (probe a) on verified purse and bank |
| A4 | **Skill XP tracker**: XP per hour, time to next level, from the action bar and the verified Skills widget | `AB`, `TRK`, `TAB` | The most-used tracker in every reference mod |
| A5 | **Chat alerts**: a rule like "when chat matches, show a title and play a sound", with built-in presets (rare drop, Dark Auction, Fire Sale, server restart) | `VTA`, `CHAT` | First user of Triggers and Actions (probe b) |

Effort: about three weeks including the missing blocks. Afterwards milestone 2 (prices and items)
completes probe (c), and milestone 3 (waypoints and slayer) completes probe (d).

### Option B: "Garden starter"

Visitor helper, Jacob's contest HUD, pest tracker, composter overlay. High value for the large
farming crowd and SkyHanni's strongest area, so a strong showcase. But most garden text (plot line,
pests, visitors widget, garden menus) is still unverified, so it needs a garden recording first and
`ENT` for pests. About four to five weeks.

### Option C: "Prices everywhere"

Price tooltips (Bazaar, lowest BIN, craft cost), item upgrade audit, chest and sack value, Bazaar
order tracker. Very high value, but needs `ITEM`, `NET`, `PRICE` and `SLOT` first and the
lowest-BIN question answered. About four weeks; shows the HUD editor less.

## Milestones after the first

The order once milestone 1 is done (assuming option A):

| Milestone | Theme | Main features | New blocks |
| --- | --- | --- | --- |
| M2 | Prices and items (probe c). **Built 2026-12-14**: price tooltips, slot text, upgrade audit, Cookie/Bits HUD, item protection, Bazaar order status (docs/prices.md). AH fee calculator followed on 2026-12-25 (`/sbu fee`) | Price tooltips, item upgrade audit, Bazaar order tracker, AH fee calculator, item protection, Booster Cookie/Bits HUD | `ITEM`, `NET`, `PRICE`, `SLOT` |
| M3 | World and mobs (probe d). **Part 1 built 2026-12-14**: slayer HUD and tracker, rare sea creature alerts, command keybinds (docs/combat-fishing.md). **Part 2 built 2026-12-14**: own boss highlight and HP, mob highlight by name, player waypoints. Fairy souls wait for a data set | Fairy soul waypoints, slayer HUD and tracker, boss highlight, sea creature alerts, warp keybinds | `ENT`, `WORLD`, `KEY` |
| M4 | Garden. **Part 1 built 2026-12-14**: Garden panel with pests, visitors, composter and contest alerts (docs/garden.md) | Visitor helper, pests, Jacob contests, composter, fortune calculator, milestones | garden readers |
| M5 | Dungeons. **Part 1 built 2026-12-14**: live score HUD, S/S+ alerts, key/blood/puzzle callouts, run stats and personal bests (docs/dungeons.md); wording unverified | Score HUD, puzzle solvers, F7 terminal overlays, chest profit, run stats | dungeon readers, room data |
| M6 | Performance pack. **Part 1 built 2026-12-14**: presets off/light/strong/custom, decorative stand, name tag, damage number and item limits, hide other players, particle rules (docs/performance.md); off until measured | Armor-stand culling, name-tag limits, particle rules, island presets | `CULL`, `PART` |
| M7 | Mining. **Part 1 built 2026-12-14**: mining panel (commissions with time left, powder per hour, ability cooldown, events and rare alerts), Forge timers on every island (docs/mining.md) | Commissions, powder, forge timers, events, Crystal Hollows and Glacite tools | mining readers |
| M8 | Crimson Isle and Kuudra | Kuudra phases and profit, faction tracker, minibosses, essence calculator | |
| M9 | Fishing, foraging, hunting | Trophy fish, fishing HUD, hotspots, Hunting Box, Galatea tools | |
| M10 | Diana and events | Burrow guesses and routing, rare-mob alerts, Hoppity, Carnival, Spooky | `PART` |
| M11 | Rift | Rift time, Enigma Souls, Vampire slayer | |
| M12 | Cosmetics | GUI themes, HUD skins, own-player capes and accessories, Catharsis compatibility | `COS` |

Client track (parallel, [client.md](client.md)): profile-mode installer, then our own launcher with
Microsoft sign-in, then closed modules: shared cosmetics and reward track, ghost guide, full
progression with Lucas, leaderboards, party finder; monetization last.

Customization grows alongside every milestone: each feature publishes its values and triggers, so
users can rebuild or restyle it (architecture §8.1).

## Catalogue

### 1. HUD, customization and general QoL

**Status (2026-12-25):** open: "what's new" in the settings, one combined pack for settings, layouts and rules together, movable vanilla elements beyond their saved positions (#26). Lines of the scoreboard: `/sbu scoreboard edit`.

Our main difference from SkyHanni, Skyblocker and SBO: everything below is built on the same
Values, Triggers and Actions that users get.

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Custom text and bar widgets over any value | H | M | `VTA`, `HUD` | Milestone 1 |
| 2 | Rules: "when trigger, if condition, do action" (title, sound, chat line, waypoint, highlight, show widget, timer) | H | M | `VTA` | Bounded expressions, no scripting |
| 3 | Packs: share settings, layouts, rules, waypoints as one file or string | H | M | `VTA`, `SET`, `HUD` | Distributable through the data repo |
| 4 | Custom sidebar (scoreboard) with reorderable, hideable lines | H | M | `SB`, `HUD` | Every reference mod has one |
| 5 | Tab widgets as HUD elements, compact tab list | H | M | `TAB`, `HUD` | Generic widgets keep working for unknown tabs |
| 6 | Movable vanilla HUD (action bar, hotbar, XP bar, held-item name) | M | M | `HUD` | Rest of issue #18 |
| 7 | Chat filters by category, compact repeated lines, data-driven filter lists | H | M | `CHAT`, `DATA` | |
| 8 | Player chat formatting (hide or reorder rank, level, emblem) | M | S | `CHAT` | |
| 9 | Command keybinds and short commands (`/warp` ids, `/pt`, wardrobe page) | M | S | `KEY` | One command per key press |
| 10 | Searchable settings screen with "what's new" from `since` | H | M | `SET` | Needed before first release |
| 11 | Ping, TPS estimate, server restart and lobby info | L | S | `CHAT`, `SB` | |
| 12 | Discord Rich Presence (island, activity) | L | S | `LOC` | Optional |
| 13 | Area navigation: path to an NPC or area on the island | M | L | `WORLD`, `REPO` | Island graphs in data repo |
| 14 | Reminders (`/sbu remind 20m bake cake`), to-do list | L | S | `VTA` | |

### 2. Economy and prices

**Status (2026-12-25):** built, fee calculator included (`/sbu fee`). Open: how many Bazaar order slots are left, and a purse check before the Dark Auction (#27).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Price tooltips: Bazaar buy/sell, lowest BIN, NPC, craft cost, total item value | H | M | `ITEM`, `PRICE`, `SLOT` | Milestone 2 |
| 2 | Coin tracker: purse and bank per hour and session | H | S | `TRK`, `SB`, `TAB` | Milestone 1 |
| 3 | Bazaar order tracker: fill %, outbid warning, slot count, expiry | H | M | `MENU`, `PRICE`, `SLOT` | |
| 4 | Bazaar flip overlay: margin after the player's own tax, 7-day average | M | M | `PRICE` | |
| 5 | Auction helpers: fee calculator, expiry and sold reminders, BIN under-price highlight | M | M | `MENU`, `PRICE` | Highlight only; never auto-buy |
| 6 | Booster Cookie and Bits HUD, coins per Bit for the Bits shop | H | S | `MENU`, `SB`, `PRICE` | |
| 7 | Bank interest countdown and projected interest | L | S | `MENU`, `TAB` | |
| 8 | Minion manager: fuel and storage per minion, profit per hour, slot progress | M | L | `ENT`, `MENU`, `PRICE` | |
| 9 | Dark Auction timer with purse check | M | S | `CLOCK`, `SB` | Part of event timers |
| 10 | Chest, sack and storage value | M | M | `ITEM`, `PRICE`, `SLOT` | |
| 11 | Community Shop upgrade timers, Fire Sale alerts | L | S | `MENU`, `CHAT` | |

### 3. Items and gear

**Status (2026-12-25):** built (#28); how each menu reads still needs live checks (#60).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Item upgrade audit: missing recomb, reforge, books, stars, gems, enchants | H | M | `ITEM`, `SLOT` | |
| 2 | Slot text: stars, pet level, minion tier, enchant level, potion level | H | S | `ITEM`, `SLOT` | |
| 3 | Item protection: block dropping or selling valuable items | H | S | `ITEM` | Only cancels the player's own action locally |
| 4 | Accessory bag and Magical Power advisor: missing accessories, cost per MP, best power | H | L | `MENU`, `ITEM`, `PRICE`, `REPO` | |
| 5 | Pet HUD: active pet, level, XP per hour, wrong-pet warning | H | M | `TAB`, `MENU`, `TRK` | |
| 6 | Ability cooldown HUD and item cooldowns as slot text | M | M | `AB`, `ITEM`, `CHAT` | |
| 7 | Reforge advisor | M | M | `ITEM`, `PRICE`, `REPO` | |
| 8 | Stacking enchant progress (Champion, Compact, Cultivating, Expertise, Hecatomb) | M | S | `ITEM` | |
| 9 | Item list and recipe viewer (NEU-style) | H | XL | `REPO`, `ITEM`, `PRICE` | Large; needs an item data set |
| 10 | Wardrobe and equipment helper, loadout keybinds | M | M | `MENU`, `KEY` | One command per press |
| 11 | Experimentation table: profit overlay; Chronomatron/Ultrasequencer/Superpairs highlight | M | M | `MENU`, `SLOT` | Highlight is **grey** |
| 12 | Item search overlay in storage and menus | M | M | `ITEM`, `SLOT` | |

### 4. Skills, collections and progression

**Status (2026-12-25):** built except the Bingo card (#1372). Quests, achievements and mod levels are Lucas's (#92).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Skill XP tracker: per hour, ETA to next level | H | S | `AB`, `TRK`, `TAB` | Milestone 1 |
| 2 | Stats HUD from the tab list (wisdoms, fortunes) | M | S | `TAB`, `HUD` | |
| 3 | Collection tracker and next-tier notice | M | S | `MENU`, `CHAT` | Menus verified |
| 4 | Bestiary tracker: kills to next tier | M | S | `MENU` | Menu verified |
| 5 | Fairy soul waypoints, hidden once found | M | S | `WORLD`, `REPO`, `CHAT` | 267 souls |
| 6 | SkyBlock Level helper: XP left per category | M | M | `MENU`, `TAB` | |
| 7 | Skill average overview and calculators | L | S | `MENU` | |
| 8 | Museum helper: missing items and their value | M | M | `MENU`, `PRICE` | |
| 9 | Profile type indicator and warnings (Ironman, Stranded, Bingo) | L | S | `SB` | |
| 10 | Bingo card overlay | L | M | `MENU` | Seasonal |

### 5. Islands, events and mayors

**Status (2026-12-25):** built (#30).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | SkyBlock clock and event timers | H | S | `CLOCK`, `SB` | Milestone 1 |
| 2 | Mayor and minister panel with active perks | H | S | `NET` or `MENU` | Keyless election endpoint or the Calendar menu |
| 3 | Event reminders: toast and sound before Jacob, Dark Auction, Fishing Festival, Mining Fiesta | H | S | `CLOCK`, `VTA` | |
| 4 | Per-island HUD layouts | H | S | `LOC`, `HUD` | Mostly built: per-context layouts exist |
| 5 | Warp helper: list of warps, unlocked state, warp keybinds | M | S | `MENU`, `KEY` | |
| 6 | Calendar overlay in the Calendar menu | L | M | `CLOCK`, `SLOT` | |
| 7 | Perk-aware hints (Aatrox in slayer, Finnegan in Jacob, Paul in chests) | M | M | mayor panel | |
| 8 | Hoppity / Chocolate Factory: egg timers and waypoints, upgrade advice | M | L | `CLOCK`, `WORLD`, `MENU` | |
| 9 | Event waypoints (Oringo, Fear Mongerer, Baker, event stands) | L | S | `WORLD` | |

### 6. Garden and farming

**Status (2026-12-25):** built except mutation recipes and chip prices (#31).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Visitor helper: requirement totals, copper per offer, new and rare visitors, 5-limit warning | H | M | `MENU`, `TAB`, `PRICE` | Garden menus unverified |
| 2 | Pest tracker: pests per plot, cooldown, repellent timer, plot highlight | H | M | `TAB`, `CHAT`, `ENT`, `WORLD` | Pest icon is now a private-use glyph |
| 3 | Jacob's contest HUD: next crops, bracket thresholds, rate | H | M | `CLOCK`, `TAB`, `CHAT` | |
| 4 | Farming fortune and profit calculator | H | L | `ITEM`, `TAB`, `PRICE` | |
| 5 | Composter overlay and cheapest organic matter | M | S | `MENU`, `PRICE` | |
| 6 | Crop milestone and Garden level tracker with ETA | M | S | `MENU`, `TRK` | |
| 7 | Greenhouse helper: growth timers, mutation recipes | M | M | `MENU`, `REPO` | New area, verify first |
| 8 | Chips and Sowdust tracker | L | S | `MENU`, `SB` | |
| 9 | SkyMart and Anita value comparison | L | S | `MENU`, `PRICE` | |
| 10 | Plot borders and sprayonator overlay | M | M | `WORLD`, `SB` | |

### 7. Mining

**Status (2026-12-25):** built; one live check decides whether block counts work on every mining island (#1128).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Commission HUD and daily tracker | H | S | `TAB`, `CHAT` | Commissions widget not yet typed |
| 2 | Powder and HotM tracker | H | M | `TAB`, `CHAT`, `TRK` | |
| 3 | Forge timers with ready alert, recipe profit | M | S | `MENU`, `TAB`, `PRICE` | |
| 4 | Pickaxe ability cooldown HUD | M | S | `AB`, `CHAT` | |
| 5 | Dwarven and Crystal Hollows event HUD (2x Powder, Gone with the Wind, Goblin Raid) | M | M | `CHAT`, `SB` | |
| 6 | Crystal Hollows: pass timer, crystals, shared coordinates as waypoints, Scatha alert | M | M | `TAB`, `CHAT`, `WORLD`, `ENT` | |
| 7 | Glacite: cold meter, mineshaft corpse finder, portal timer | M | M | `SB`, `ENT`, `WORLD` | |
| 8 | Fossil excavator solver (shows best next square) | M | M | `MENU`, `SLOT` | **grey** |
| 9 | Mining stat calculator: break time, softcap, best tool per block | L | M | `ITEM`, `REPO` | |
| 10 | Gemstone and Nucleus profit overlays | L | S | `PRICE` | |

### 8. Fishing, foraging and hunting

**Status (2026-12-25):** built. Open: the full list of shard fusions, whose source is not settled (#33).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Sea creature alerts and highlights (Jawbus, Thunder, Ragnarok, Reindrake...) | H | S | `CHAT`, `ENT`, `VTA` | |
| 2 | Fishing HUD: catches per hour, double hooks, loot value | H | M | `CHAT`, `TRK`, `PRICE` | |
| 3 | Trophy fish tracker with pity counters | M | S | `CHAT`, `MENU`, `TRK` | |
| 4 | Sea creature cap counter and despawn timer | M | S | `ENT` | |
| 5 | Bite cue and bobber timer | M | S | `ENT` | Display only, never reel |
| 6 | Hotspot highlighter | M | M | `PART`, `WORLD` | |
| 7 | Hunting Box overlay: shards to next level, fusion preview | M | M | `MENU`, `REPO` | |
| 8 | Foraging tools: tree cutting order, Starlyn contest timer, Heart of the Forest planner | M | M | `MENU`, `CLOCK`, `WORLD` | |
| 9 | Catch-rate calculator for bait, rod and zone | L | M | `ITEM`, `REPO` | |

### 9. Combat and slayers

**Status (2026-12-25):** built; one recorded slayer quest has to confirm the boss marks (#34, #103).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Slayer HUD: boss, tier, XP, kills to spawn, boss HP, timer | H | M | `SB`, `CHAT`, `ENT` | M3: quest, progress and spawn alert built; boss HP waits for `ENT`. Wording unverified |
| 2 | Slayer tracker: kills, time per boss, profit per hour, RNG meter | H | M | `TRK`, `PRICE`, `MENU` | |
| 3 | Own boss and miniboss highlight, others dimmed | H | S | `ENT`, `WORLD` | Visible entities only |
| 4 | Boss helpers: Voidgloom hits and glyph warning, Inferno attunement, Revenant/Tarantula timers | H | L | `ENT`, `CHAT`, `WORLD` | One per boss |
| 5 | Damage indicator: boss HP and phase as a HUD bar | H | M | `ENT` | |
| 6 | Mob level and HP from name tags, kill-time ETA | M | S | `ENT` | |
| 7 | End dragon tools: eye counter, variant, loot weight; Zealot and Special Zealot counters | M | M | `CHAT`, `ENT` | |
| 8 | Bestiary progress per area | M | S | `MENU` | |
| 9 | Combat calculators: EHP, expected damage, ferocity | L | M | `ITEM`, `TAB` | |
| 10 | Call Maddox keybind, Batphone ready reminder | L | S | `KEY`, `CHAT` | |

### 10. Dungeons

**Status (2026-12-25):** built (#35); a second pass is running (#1432).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Dungeon HUD: live score estimate, time, secrets, crypts, deaths, S/S+ warnings | H | M | `SB`, `TAB`, `CHAT` | Dungeon text unverified |
| 2 | Puzzle solvers: Three Weirdos, Quiz, Tic Tac Toe, Water Board, Blaze, Boulder, Ice Path, Teleport Maze, Creeper Beams | H | L | `ENT`, `WORLD`, `CHAT` | Show only; **grey** for some |
| 3 | Chest profit and Croesus: best chest, Kismet advice, expiry reminders | H | M | `MENU`, `PRICE`, `SLOT` | |
| 4 | F7 terminals: which terminal, correct slots highlighted, progress per section | H | M | `MENU`, `SLOT`, `CHAT` | Highlight only, **grey** |
| 5 | Room detection and secrets per room, dungeon map | H | XL | `WORLD`, `REPO` (room data) | Needs our own room scan data |
| 6 | Boss helpers: Livid finder, Giga Lightning, dragon timers and colours (M7) | M | L | `ENT`, `CHAT`, `WORLD` | |
| 7 | Key and door helpers, blood room ready | M | S | `CHAT` | |
| 8 | Party Finder filters by class and Catacombs level | M | M | `MENU`, `SLOT` | |
| 9 | Run statistics, personal-best splits | M | M | `TRK`, `CHAT` | |
| 10 | Milestone tracker per class | L | S | `CHAT`, `TAB` | |

### 11. Crimson Isle and Kuudra

**Status (2026-12-25):** built (#36).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Kuudra profit tracker: chest value minus key cost | H | S | `MENU`, `PRICE` | |
| 2 | Kuudra phase HUD: supplies, fuel, ballista, wave alerts | H | M | `CHAT`, `ENT` | |
| 3 | Faction and Town Board tracker, daily quests, rep to next title | M | M | `TAB`, `MENU`, `CHAT` | Reputation widgets seen in recording |
| 4 | Essence and star upgrade calculator | M | S | `ITEM`, `PRICE`, `REPO` | |
| 5 | Minibosses and Vanquisher: alerts, timers, pity counter | M | M | `CHAT`, `ENT`, `TRK` | |
| 6 | Matriarch and Heavy Pearl daily helper | L | S | `CHAT`, `CLOCK` | |
| 7 | Dojo helper overlays | L | M | `ENT`, `WORLD` | Display only |

### 12. The Rift

**Status (2026-12-25):** built except the Montezuma soul pieces (#37).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Rift time HUD with warnings, motes per hour | M | S | `SB`, `AB`, `TRK` | Motes unverified |
| 2 | Enigma Soul and Montezuma finder, found N/52 | M | S | `WORLD`, `REPO`, `CHAT` | |
| 3 | Vampire slayer HUD: Steak Stake threshold, Mania, Ichor | M | M | `ENT`, `CHAT` | |
| 4 | Rift puzzle hints (Mirrorverse, Simon says) | L | M | `WORLD`, `ENT` | Hints only |

### 13. Diana (Mythological Ritual)

**Status (2026-12-25):** built (#38).

SBO's whole reason to exist; a strong area to beat it in.

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Burrow detection from particles, waypoints | H | M | `PART`, `WORLD` | |
| 2 | Spade guess (arrow and particle trail) and nearest warp | H | L | `PART`, `WORLD`, `KEY` | Warp by key press only |
| 3 | Rare mob alerts (Inquisitor and others), share in party chat on key press | H | S | `CHAT`, `ENT`, `KEY` | |
| 4 | Diana loot and mob tracker, profit per hour | M | M | `CHAT`, `TRK`, `PRICE` | |
| 5 | Griffin pet and gear warnings | L | S | `TAB`, `ITEM` | |

### 14. Performance (SkyBlock-aware FPS)

**Status (2026-12-25):** built; which preset becomes the default waits for a measurement on a real PC (#39, #123).

Rules from architecture §18.2: rendering only, hide never reveal, step aside for Sodium, Iris,
Entity Culling and ImmediatelyFast, and measured before shipped.

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Armor-stand and display-entity culling (decorative, far, off screen) | H | M | `ENT`, `CULL` | Biggest expected win: hub, garden, dungeon lobbies |
| 2 | Name-tag and hologram limits with a keep-list | H | S | `ENT`, `CULL` | |
| 3 | Particle rules per island and source, from a data file | H | M | `PART`, `CULL`, `DATA` | |
| 4 | Hide or simplify other players and their pets in crowded places | M | S | `ENT`, `CULL` | |
| 5 | Damage-number and item-drop caps | M | S | `ENT`, `CULL` | |
| 6 | Island performance presets, shareable as packs | M | S | all above | |
| 7 | Performance level for our own overlays | M | S | `WORLD`, `HUD` | |

### 15. Cosmetics

**Status (2026-12-25):** item looks, player colours and pack icons are built; badges and capes wait for a decision (#40).

Local first, no uploads, no per-player lookups (docs/research/cosmetics-and-visuals.md).

| Rank | Feature | Value | Effort | Needs | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | GUI and HUD themes and skins (rounded corners, colours, fonts), as packs | M | M | `HUD` | Rounded corners in issue #18 |
| 2 | Catharsis compatibility for item textures (step aside, use its entrypoints) | M | M | `COS`, `ITEM` | Do not invent a pack format |
| 3 | Own-player cosmetics: capes, accessories, name styling (only you see them) | M | L | `COS` | |
| 4 | Contributor badges from a curated manifest in the data repo | L | S | `COS`, `DATA` | UUID list, matched locally |
| 5 | Visual words: replace any text client-side | L | S | `CHAT` | |
| 6 | Shared cosmetics (other users see yours) | L | XL | own service | Client only (client.md) |

## Never build

Automation is out of scope however it is asked for (docs/research/hypixel-rules.md): auto
farming, mining, fishing or reeling; auto clicking terminals, puzzles, harp, experiments or the
fossil excavator; auto Spirit Leap, auto warping in loops, auto accept of visitors or trades; auto
buy, sell or flip; aim assist; anything that reveals what the game hides (through-wall entity
ESP, invisible mobs). Highlights that point at the answer are the furthest we go, rated grey.

## Open questions

1. **Lowest BIN source.** Decided 2026-12-14 (Marc): the data repository computes it every 15
   minutes from Hypixel's public auction list and publishes one small file (docs/prices.md).
2. **Item data set** (item list, recipes, NPC prices) for the recipe viewer, accessories and craft
   cost: build our own in SkyblockUltimate-Data, or read the NEU repository (check its license).
3. **Dungeon room data**: we need our own scan of rooms and secret positions; the wiki only has
   partial counts.
4. **Issues**: this catalogue is tracked as one `idea` issue per area. When a milestone is picked,
   its features become `todo` issues.
