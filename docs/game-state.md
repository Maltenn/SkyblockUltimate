# Game state: the typed readers

How Skyblock Ultimate turns what Hypixel shows (sidebar, tab list, menus, chat) into typed state that
features use, and how every piece of game text stays correctable without a release. Code: `domain/`
(readers) and `api/.../api/skyblock/` (what features see). Architecture: section 5.2.

## What features get

All through `api`, never by reading Minecraft or raw text:

- **Values** (`SkyblockValues`, read with `Values`): purse, bits, area, date, time, server, objective,
  profile mode, copper, motes, North Stars (sidebar); tab area, profile, profile id, SkyBlock level,
  gems, fairy souls, bank (tab list and chat); the open menu's type. Present only on SkyBlock and
  only once the game has shown them; a line missing from one update keeps its last value, because
  the sidebar flickers while Hypixel rewrites it.
- **Store** (`SkyblockState` service): the current `Sidebar` (lines, blank-line sections, unparsed
  lines), `TabList` (players, widgets, footer) and open `Menu` (type, title detail, items with
  plain name and lore).
- **Events**: `SidebarChanged`, `TabWidgetChanged` (one per changed widget, and only built when
  something listens), `MenuChanged` (opened, contents arrived, closed), `ProfileChanged`, plus the
  existing `PurseChanged` and `AreaChanged`.

## How the readers work

| Reader | Input fact | What it does |
| --- | --- | --- |
| `sidebar/SidebarParser`, `SidebarState` | `scoreboard` | Matches each line once against the sidebar patterns; the line after `Objective` is the objective |
| `tab/TabListParser`, `TabState` | `tab_list` | Four columns of 20. `Players (n)`, `Guests (n)`, `Coop (n)` start a player list; `Info` starts widgets. A widget is an unindented header (`Skills: 55.3`, `Commissions:`) plus the indented lines under it. Unknown widgets are kept by name |
| `menu/MenuTypes`, `MenuState` | `menu_opened`, `menu_contents`, `menu_closed` | Recognises the title as a menu type; the `detail` group is the varying part (Bazaar item, minion name, page) |
| `profile/ProfileState` | chat, tab list | `You are playing on profile:` and `Profile ID:`, and the tab list's `Profile:` widget |

Rules they follow:

- **Cleaned text.** `CleanText` removes leftover colour codes, the emoji fillers Hypixel puts in
  sidebar teams, and invisible characters. Symbols with meaning (`⏣ ф ♲ ☀ ☽ Ⓑ`) stay.
- **Only on SkyBlock**, only when the input changed. On leaving SkyBlock everything is withdrawn;
  on an island change the per-island values (area, objective, tab area) are cleared.
- **Never crash.** A reader that throws is reported against `domain.sidebar`, `domain.tab` or
  `domain.menu` and skipped; other readers and the game go on. Text nobody recognises goes to the
  `UnparsedReport` (sidebar lines, unknown widgets, unknown menu titles) for the debug report.

## Remote fixes

Every pattern has a stable key in one `PatternCatalog`. The data repository's `patterns` data set
(docs/data-repo.md) delivers `PatternOverride`s: a replacement regex plus examples of the new
wording. `GameSession.setPatternOverrides(overrides, isKilled)` applies them to chat and to these
readers alike and returns the rejected ones. An override must match its own examples (or the
declared ones when it brings none) and keep the declared named groups, or the built-in stays in
force. A pattern the kill switch turns off matches nothing, so its reader just reports the value as
not shown. `tab.known_widget` is the list of widget names, so a new Hypixel widget
can be added from the data repository too. Loading overrides from SkyblockUltimate-Data is the data
repo work; it only needs to call that method.

## How sure we are: confidence per pattern

- **verified**: one of our own live recordings contains it (checked by a test).
- **observed**: the same wording appears in the reference mods' own pattern tests, which those mods
  run against the live game. Notes only; no code was copied.
- **unverified**: from the wiki's `/UI` pages (docs/game/) or memory only.

Nothing is verified yet. To verify:

1. In game, `/sbu record start`, play a while (hub, a few menus, another island), `/sbu record stop`.
   The file is in `.minecraft/skyblockultimate/recordings/`.
2. Replace other players' names (keep your own only if you want to), then copy it to
   `testkit/src/test/resources/recordings/live/`.
3. Run `./gradlew :testkit:test -PskipPlatform` and open `testkit/build/reports/game-state/coverage.txt`.
   It lists the hits per pattern, the patterns the recording confirms ("Ready to mark VERIFIED"),
   and every text no reader recognised.
4. Change those patterns to `Confidence.VERIFIED`. `LiveRecordingsTest` fails if a pattern is marked
   verified that no live recording contains, so the label stays honest.

## Pattern catalogue

Every built-in key (the test `GameStateDocTest` checks this table lists all of them).

| Key | Confidence | Example |
| --- | --- | --- |
| `sidebar.server` | observed | `12/14/26 m1A` |
| `sidebar.date` | observed | `Late Winter 14th` |
| `sidebar.time` | observed | `8:50am` |
| `sidebar.area` | observed | `? Village` |
| `sidebar.profile_mode` | observed | `? Ironman` |
| `sidebar.purse` | observed | `Purse: 1,234,567` |
| `sidebar.bits` | observed | `Bits: 140,965` |
| `sidebar.copper` | observed | `Copper: 3,416` |
| `sidebar.motes` | observed | `Motes: 137,242` |
| `sidebar.north_stars` | observed | `North Stars: 1,539` |
| `sidebar.objective` | observed | `Objective` |
| `sidebar.footer` | observed | `www.hypixel.net` |
| `tab.players_header` | observed | `Players (24)` |
| `tab.info_header` | observed | `Info` |
| `tab.known_widget` | observed | `Skills` |
| `tab.area` | observed | `Area: Hub` |
| `tab.profile` | observed | `Profile: Banana` |
| `tab.skyblock_level` | observed | `SB Level: [302] 45/100 XP` |
| `tab.gems` | observed | `Gems: 350` |
| `tab.fairy_souls` | observed | `Fairy Souls: 11/267` |
| `tab.bank` | observed | `Bank: 1.2B` |
| `menu.skyblock_menu` | observed | `SkyBlock Menu` |
| `menu.your_skills` | observed | `Your Skills` |
| `menu.skill` | unverified | `Hunting Skill` |
| `menu.collections` | unverified | `Collections` |
| `menu.collection_category` | observed | `Farming Collections` |
| `menu.collection` | observed | `Carrot Collection` |
| `menu.bestiary` | unverified | `Bestiary` |
| `menu.crafted_minions` | observed | `Crafted Minions` |
| `menu.minion` | unverified | `Cobblestone Minion I` |
| `menu.bazaar_category` | unverified | `Bazaar ? Farming` |
| `menu.bazaar_item` | unverified | `Farming ? Wheat` |
| `menu.auction_house` | unverified | `Auction House` |
| `menu.auctions_browser` | unverified | `Auctions Browser` |
| `menu.bank` | unverified | `Personal Bank Account` |
| `menu.bank_deposit` | unverified | `Bank Deposit` |
| `menu.bank_withdrawal` | unverified | `Bank Withdrawal` |
| `menu.booster_cookie` | unverified | `Booster Cookie` |
| `menu.community_shop` | unverified | `Community Shop` |
| `menu.calendar` | unverified | `Calendar and Events` |
| `menu.fast_travel` | unverified | `Fast Travel` |
| `menu.hub_selector` | unverified | `SkyBlock Hub Selector` |
| `menu.slayer_rng` | unverified | `Slayer RNG Meter` |
| `menu.slayer` | unverified | `Slayer` |
| `menu.pets` | unverified | `Pets` |
| `menu.wardrobe` | unverified | `Wardrobe (1/2)` |
| `menu.accessory_bag` | unverified | `Accessory Bag` |
| `menu.equipment_and_stats` | unverified | `Your Equipment and Stats` |
| `menu.profile_management` | unverified | `Profile Management` |
| `menu.skyblock_leveling` | unverified | `SkyBlock Leveling` |
| `menu.museum` | unverified | `Your Museum` |
| `menu.fairy_souls` | unverified | `Fairy Souls Guide` |
| `menu.enchant_item` | unverified | `Enchant Item` |
| `menu.anvil` | unverified | `Anvil` |
| `menu.croesus` | unverified | `Croesus` |
| `menu.party_finder` | unverified | `Party Finder` |
| `menu.contacts` | unverified | `Contacts Directory` |
| `menu.composter_upgrades` | unverified | `Composter Upgrades` |
| `menu.garden_upgrades` | unverified | `Garden Upgrades` |
| `menu.heart_of_the_forest` | unverified | `Heart of the Forest` |
| `menu.melody` | unverified | `Melody` |
| `menu.confirm` | unverified | `Confirm` |
| `chat.profile.joined` | observed | `You are playing on profile: Banana` |
| `chat.profile.id` | observed | `Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16` |

## Not done yet

- Typed readers per widget and per area (commissions, slayer quest, dungeon run, garden): they
  build on `TabWidget` and `Sidebar.sections()` and belong with the features that need them.
- Action bar (health, mana, skill XP) and items (SkyBlock id, rarity, from custom data).
- Demand-driven readers: today the readers always run on SkyBlock. Each runs only when its input
  changed and the cost is small, but architecture 5.2 asks that no parser runs when nothing reads it.
