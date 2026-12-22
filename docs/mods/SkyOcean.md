# SkyOcean: source analysis

Studied from a shallow clone in `sources/skyocean/` (git-ignored), commit `1f640f5` (2026-12-15).
Read-only: nothing was built or run. Only ideas are taken from it; every feature we build from this
list is our own implementation in our own code (rule 4 in CLAUDE.md). No source is copied into
this repository.

## Identity

| | |
|---|---|
| Name | **SkyOcean** (mod id `skyocean`, command `/skyocean`), "All around Hypixel SkyBlock mod" |
| Version | 1.19.0 in the tree |
| Loader / MC | Fabric, Minecraft 26.2 and 26.3 (Stonecutter multi-version, one source tree) |
| Language | Kotlin (431 files, about 35k lines) plus 72 Java mixin files; Fabric Language Kotlin required |
| Libraries | The meowdding stack: SkyBlockAPI (`tech.thatgravyboat:skyblock-api`, game state), its repo-lib (items, recipes), meowdding-lib, KtModules and KtCodecs (KSP code generation), ResourcefulLib/ResourcefulConfig, keval (calculator) |
| Authors | The meowdding team (also behind Catharsis, the SkyBlock resource-pack mod; SkyOcean integrates with it) |
| Home | github.com/meowdding/SkyOcean, Modrinth `skyocean`, own Discord |
| License | **"SkyOcean License v1"** (`LICENSE.md`, `fabric.mod.json` says "Modified MIT"). See below |

**License finding.** The license splits the repository in two. "Code" means every `.java`, `.kt`,
`.kts`, `.fsh` and `.vsh` file, plus anything under `src/repo/` and `buildSrc/`: that part is under
the standard MIT license (keep the copyright and permission notice). Everything else (textures,
sounds, fonts, language files, other resources) is "All Rights Reserved". So code files could in
principle be adapted under our rule 4 with the MIT notice kept and the source named in the commit;
assets must never be copied. Because the split is custom and the line between code and data files
(for example JSON in `src/repo/` versus `src/main/resources/`) is easy to get wrong, we treat
SkyOcean as **ideas only** unless Marc decides otherwise for a specific file.

## What it is

A general SkyBlock mod whose stated aim is to blend into the game: it changes item stacks, lore and
menus so they look like Hypixel made them, rather than adding many floating panels. Its strongest
parts are a global item search over every container it has ever seen (island chests, storage,
wardrobe, sacks, museum, forge, vault, Rift, drill and rod parts) with click-to-open, a crafting
tree helper that tracks progress from inventory and sacks, context-aware hotkeys with nested
conditions, and an item customization screen (names with gradients, models, trims, glint, animated
skins). It also has a lot of fun features (gambling animations for dungeon chests, players rendered
as animals, Crop Fever coin rain). Weak spots: few HUD panels, fixed chat formats, several
features that only restyle what Hypixel already shows, and two features that can post in chat on
their own.

**Architecture ideas worth noting.** Every text pattern is a remote string group that can be
overridden from their data repository (we already do this with keyed patterns). Item changes go
through one modifier pipeline, and every line or item the mod changed can carry a marker (prefix,
suffix or lore line, "Added by SkyOcean" on hover), so players can tell game text from mod text.
Search sources are one interface (`ItemSource`: list items, open the container), so adding a new
container is one small class. Config migrations are numbered JSON patch files. Overlays and HUD
use one overlay base class with an editor.

## Feature list

"In our backlog" is the parity.md row id, or **new** (proposed id in brackets).

### Items, inventory and search

| Feature | In our backlog |
|---|---|
| Item search over all cached containers, highlight results, click to open the container (one command), museum owned or not, REI search bar | item-search, item-storage |
| Item value screen (`J` on hover): value broken down by stars, recombobulator, enchants and more | price-estimate |
| Item customization: name colour and gradients, model, dye colour or gradient, armour trim, glint, static and animated skins | item-dyes |
| Storage preview in tooltip (backpacks, Ender Chest) | item-storage-preview |
| Sack value per item and total, Bazaar or NPC price | price-sack |
| Sack HUD: chosen sack items and their counts, with an editor | new (hud-sack-pins) |
| Inventory buttons (tabs above and below the inventory) with an in-game editor | qol-quicknav |
| Rarity outlines around items (shader outline, not a background) | item-rarity |
| Accessories helper: status icon per accessory (missing, upgradable, duplicate) and a screen of missing ones | item-accessories |
| Minion helper: cheapest next-tier upgrades in the Crafted Minions menu | qol-minion |
| Salvaging helper: highlight and block salvaging items not yet donated to the museum | dungeon-salvage, item-museum |
| Museum donation status in tooltips; all pieces of a museum armour set | item-museum |
| Anvil helper: highlight the book that matches the one in the anvil | item-anvil |
| Lore: Dungeon Quality out of 50 | item-dungeon-quality |
| Lore: compact drill part lines | new (item-lore-drill) |
| Lore: dye hex code | item-exotic |
| Lore: Midas weapon bid breakdown | new (item-midas) |
| Lore: Prehistoric Egg blocks walked | new (item-egg-walk) |
| Lore: compact SkyBlock level bars | not added (niche) |
| Show hidden pet candy line on max-level pets | new (item-pet-candy) |
| Item stars as stack size; revert Master Stars to the stacked look | item-slot-basic |
| Marker on every item and line the mod changed | new (item-modified-mark) |

### Crafting

| Feature | In our backlog |
|---|---|
| Craft helper: recipe tree with progress from inventory and sacks, HUD overlay, tree or raw view, ignore list, "done" alerts | price-craft, bz-materials |
| Quick-set the craft target from forge, recipe and Garden visitor menus; SkyShards tree import from clipboard | price-craft, farm-visitor-craft |
| Forge recipe view (`/skyocean recipe`) | item-recipes |
| Fetchur: today's item with a one-click craft helper | mine-fetchur |

### Chat

| Feature | In our backlog |
|---|---|
| Profile icon (Ironman, Bingo, Stranded) next to player messages | new (chat-profile-icons) |
| White text for players without a rank | chat-format |
| Stylized icon prefixes for Party, Guild, Officer, Friend, Co-op and NPC | `everyday.chat_format` (chat-prefix-icons) |
| Guild Discord-bridge formatter (messages from a bridge bot shown as "Discord > name: text") | new (chat-bridge) |
| Markdown in chat (bold, italic, strike) | new (chat-markdown) |
| Sack notification for chosen items | new (chat-sack-watch) |
| Hide Blazetekk radio messages | chat-categories |
| Piggy Bank repair: click the message to take Enchanted Pork from sacks | not proposed (Piggy Bank niche) |
| `/rboop`: boop the last player who messaged you | not proposed |
| Text replacements in all rendered text, with categories | chat-replace (chat only), new (qol-text-replace) |
| `/skyocean calc`, `/skyocean sendcoords` | qol-calculator, nav-share |

### Combat and slayers

| Feature | In our backlog |
|---|---|
| Highlight own slayer boss, minibosses (separate colour for high tiers) | slayer-mini-highlight |
| Blaze highlight in attunement colour | slayer-blaze-attune |
| Mob icons in name tags spelled out, with custom colours | new (combat-mob-icons) |
| Totem animation when Bonzo Mask, Spirit Mask, Phoenix or Remnant saves you | new (combat-saved-anim) |
| Extra hitboxes for Hub rats | not proposed (niche) |

### Fishing

| Feature | In our backlog |
|---|---|
| Trophy fish count in the catch message | fish-trophy-tracker |
| Bite marker text scale | fish-bite |
| Bobber timer; hide other bobbers | fish-bobber, fish-clutter |
| Bobber fix (stop the bobber rubber-banding) | not proposed (changes entity physics client-side) |
| Lava shown as water in the Crimson Isle | new (fish-lava-view) |
| Hotspot circle (surface, outline), warning when it disappears, click to share | fish-hotspots |
| Wormhole circle, column, hide its particles, warning when it disappears | fish-wormholes |

### Mining

| Feature | In our backlog |
|---|---|
| Commission items change icon by progress | mine-commissions |
| HotM: level as stack size, total progress, shift-click cost, total left, powder reminder | mine-hotm, mine-hotm-cost |
| Forge reminder for expired, unclaimed items, click to warp or call Fred | mine-forge |
| Mineshaft enter title, pity message, corpse markers at known spots, corpse keys in sacks | mine-mineshaft, mine-pity |
| Scatha: worm type, spawn cooldown, pet drop titles by rarity | new (mine-scatha) |
| Metal Detector solver with ding and title | mine-metal |
| Crystal Hollows zone walls | new (mine-area-walls) |
| Dwarven Mines carpets recoloured red | new (mine-carpets) |
| Puzzler solver | mine-puzzler |
| Vanguard slot-machine animation | not proposed (fun) |

### Foraging, Garden, dungeons, other areas

| Feature | In our backlog |
|---|---|
| HotF: level as stack size, total progress, costs, powder reminder | forage-hotf |
| Moonglade Beacon colour by state | forage-beacon |
| Mute Galatea phantoms | hunt-phantom |
| Recolour Galatea shulkers for visibility | new (forage-shulker) |
| Pest bait type in the Trap menu | new (farm-pest-bait) |
| Highlight plots with pests in Configure Plots | new (farm-desk-pests) |
| Pest warning at 4 or more | farm-pest-alert |
| Crop Fever effects: start sound, music, hue shader, coin rain | farm-events (tracking), new (farm-fever-fx) |
| Dungeon chest case-opening animation (also in Croesus) | new (dungeon-chest-reveal) |
| Weather report screen (forecast per island, next intensities) and alerts with click to warp | new (hud-weather) |
| Darker Crimson Isle sky with Night Vision | new (crimson-sky) |
| Minister in the calendar | hud-mayor |

### Misc and visual

| Feature | In our backlog |
|---|---|
| Hotkeys: conditions (island, dungeon class, mayor perk, Garden plot) joined with and, or, not; key-order sequences; shared and community presets | new (qol-hotkey-context); ours is `/sbu key` |
| Previous-server notice (you were here recently) | qol-server-history |
| Queue position estimate (Alpha and main) | new (hud-queue) |
| Hide lightning and sky flash; hide entity fire | new (perf-world-clutter), qol-fire |
| Hide clouds per island | new (qol-island-clouds) |
| Transparent armour for self and others | perf-armor |
| Hide Wither Impact implosion particles | perf-particles |
| Mute Stereo Pants music | new (qol-mute-stereo) |
| Quick join button on the title screen | covered by the visual overhaul (Hypixel quick-join, round 2) |
| Players rendered as animals (many types and variants) | new (qol-player-animals) |
| Timber sound and texture when a tree falls; falling-cat overlay | not proposed (fun) |
| Text shadow options, prefix gradient | qol-themes |

## Excluded (Hypixel rules)

| Feature | Reason |
|---|---|
| Mineshaft announcement in "Party" mode | Sends `/pc` on its own when a shaft is entered. We may offer a click-to-share line instead (one deliberate click, one command). |
| Hotspot announcement in "Automatic" mode | Posts coordinates in chat with no player input. The click mode is fine and is how ours would work. |

Everything else is display, sound, or one command per deliberate key press or click (search
click-to-open, sack fetch, Fetchur craft target, weather warp, Forge "call Fred", command
hotkeys), which fits our rules. Blocking a salvage is allowed (the 2021 post exempts it). Corpse
markers come from a fixed list of known spots per Mineshaft layout, not from detecting hidden
entities. The bobber fix changes client-side entity physics through a mixin; not against the rules
as written, but low value and fragile, so not proposed.

## What we take from it

- **Search everywhere (item-search, item-storage).** SkyOcean's best feature: a single search over
  every cached container including island chests, wardrobe, forge, vault, museum and drill or rod
  parts, with click to open. Ours should cover the same sources through one source interface, show
  where each match is and how old the cache is, and open the right menu with one click.
- **Context hotkeys (qol-hotkey-context).** Our `/sbu key` has ten flat keys. Add conditions from
  our existing values and rule engine (island, area, dungeon class, mayor, Garden plot) so one key
  does the right thing per place, with share strings like our HUD layouts. Keep one command per
  press; key-order sequences count as one press.
- **Craft tree (price-craft, bz-materials).** Tree with live progress from inventory and sacks and
  quick-set from menus. Ours adds prices per branch and a buy-or-craft choice per node.
- **Weather (hud-weather).** A forecast per island and alerts for chosen weather types. Ours as a
  HUD widget and timer source for rules, not only a screen.
- **Mark what the mod changed (item-modified-mark).** A small, trust-building idea: every line we
  add to a tooltip or chat message carries a subtle marker and a hover note.
- **Accessories and minions.** Icons on each accessory and the cheapest minion upgrade list are
  good cues; ours ranks by coins per Magical Power and coins per production gain.
- **Powder reminders (mine-hotm, forage-hotf).** Remind when enough powder for the next chosen
  perk is banked.
- **Hotspots and wormholes.** Draw the visible area as a flat circle and warn when it disappears.
- **Customization (item-dyes).** Their customization screen is the bar for our client cosmetics.

## Not taken

Gambling and fun animations (chest case opening, Vanguard slot machine, Timber, falling cats) are
proposed at most as low-value cosmetic rows. Piggy Bank helper and `/rboop` are too niche.
