# Game state: the typed readers

How Skyblock Ultimate turns what Hypixel shows (sidebar, tab list, menus, chat) into typed state that
features use, and how every piece of game text stays correctable without a release. Code: `domain/`
(readers) and `api/.../api/skyblock/` (what features see). Architecture: section 5.2.

### Daily item checks

- `menu.experiment.table` (OBSERVED, SkyHanni GuardianReminder.kt) matches only
  `Experimentation Table`. The Guardian check uses the cleaned `pet.name` value.
- `chat.npc.sold` (OBSERVED, SkyHanni NpcDayLimitTracker.kt and Skysoft
  ProfitTrackerItemTracking.kt) and `chat.npc.buyback` (OBSERVED, Feesh
  InventoryItemPickupPublisher.kt) require a whole confirmation including the stack
  count and coin amount. Both capture `item`, `amount` and `coins` with optional thousands separators.
  Player quotes, Bazaar trades and auctions have different prefixes. The existing
  `menu.npc_shop` sell or buyback slot identifies where to show the total.
## Enchanted Clock

These four keys are OBSERVED in SkyHanni `EnchantedClockHelper.kt` (`misc.eclock`).

| Key | Confidence | Plain text |
| --- | --- | --- |
| `menu.enchanted_clock` | observed | Enchanted Time Clock |
| `menu.enchanted_clock.status` | observed | Status followed by CHARGING, READY or PROBLEM |
| `menu.enchanted_clock.cooldown` | observed | On cooldown followed by a single count in hours or minutes, including singular and comma groups |
| `chat.enchanted_clock.used` | observed | TIME WARP! You have successfully warped time for your …! (Chocolate Factory, minions, forges, aging items, training pets, pets being taken care of by Kat) |
| `menu.enchanted_clock.activity` | observed | SkyHanni EnchantedClockHelper.kt · names of the six boosts |

Read each changed status item regardless of slot. The item itself is Enchanted Clock
(`ENCHANTED_TIME_CLOCK`). Skysoft's item list gives the one-hour skip, 48-hour
cooldown and seven activities including Greenhouse. Menu labels
(`menu.enchanted_clock.activity`) are UNVERIFIED, with no reference for the actual buttons.
Record the labels and slots, any shared statuses, full PROBLEM lore, and the chat
confirmation including Greenhouse if available. Unrecognized endings do nothing.

## What features get

All through `api`, never by reading Minecraft or raw text:

- **Values** (`SkyblockValues`, read with `Values`): purse, bits, area, date, time, server, objective,
  profile mode, Brass (legacy Copper), fractional Motes, North Stars (sidebar); tab area, profile, profile id, SkyBlock level,
  gems, fairy souls, bank (tab list and chat); the open menu's type. Present only on SkyBlock and
  only once the game has shown them; a line missing from one update keeps its last value, because
  the sidebar flickers while Hypixel rewrites it.
- **Network** values survive island and lobby changes until disconnect. The Hypixel hello sets
  `skyblock.environment` to `production`, `beta` or `test`. Any non-production environment sets
  `skyblock.alpha` true. An Alpha footer can also set it true without changing the reported environment.
- **Profile keys** use the plain UUID on main and `alpha-<uuid>` on Alpha. A late hello updates
  `SkyblockValues.PROFILE_ID` immediately. Use `Profiles.key(values)` for a profile-name fallback
  with the same prefix while waiting for the ID. A second Minecraft account on the same profile gets
  `<uuid>_<12 hex digits>` (`ProfileOwners`), so everything kept by this key is its own. `Profiles.uuid(key)` gives the plain id.
  The id a profile's name had last is taken as soon as the tab list names it, seconds before the `Profile ID:` line, which still wins.
- **Co-op** (`SkyblockValues.COOP`, `skyblock.coop`): true after `You are playing on profile: Banana (Co-op)`, false when
  the line has no brackets, absent for a mode such as Ironman, which hides whether others play there. The `(Co-op)` form is in
  the live recordings beside the `Coop (3)` tab header.
- **Sack stock** (`SackStock.STOCK`, `items.sack_stock`) exposes per-profile counts,
  certainty and sack read times through `Values`. A missing entry means unknown.
- **Profile progress** (`skyblock.xp_tasks`, `skyblock.warp_access`, `skyblock.boss_collections`,
  `skyblock.crafted_minions`, `skyblock.minion_limit`): see
  [below](#what-the-profile-did-before-the-mod).
- **Store** (`SkyblockState` service): the current `Sidebar` (lines, blank-line sections, unparsed
  lines), `TabList` (players, widgets, footer) and open `Menu` (type, title detail, items with
  plain name and lore).
- **Events**: `SidebarChanged`, `TabWidgetChanged` (one per changed widget, and only built when
  something listens), `MenuChanged` (opened, contents arrived, closed), `ProfileChanged`, plus the
  existing `PurseChanged` and `AreaChanged`.

After `hypixel_hello`, the `party_info` fact records party membership, UUIDs, roles and the local player flag. A connection change clears the snapshot. Scrub UUIDs before sharing recordings.
The `border` fact records world-border warning settings (`initialize`, `warningTime`, `warningBlocks`) used for the Shadow Assassin cue.

Game chat facts (`chat`) now carry `hover`, passed through to `ChatReceived`. This is an ordered
list of plain ShowText strings with legacy codes and adjacent repeats removed, capped at eight
entries of 4,000 characters each. Old recordings, signed player chat, action bars and failed reads
have an empty list. Scrub hover details as carefully as visible chat before sharing a recording.

Sack detail (#260) has reference examples. The 26.4 hover layout still needs a recording. Record a minute of farming or mining with `/sbu record`
to check 26.4 ShowText capture, separate added/removed siblings, headers, rows, truncation and
the trailing “This message can be disabled” note. Check display-name resolution for gemstones,
runes, trophy fish and enchanted books.

## Catacombs RNG meter

| Keys | Evidence | Use |
| --- | --- | --- |
| `menu.dungeon.meter`, `meter_title`, `meter_icon`, `meter_floor`, `meter_empty`, `meter_selected` (same prefix) | OBSERVED SkyHanni RngMeterInventory.kt | Plain title and lore. The shared RNG Meter suffix alone cannot identify a dungeon. |
| `menu.dungeon.meter_score` | OBSERVED SkyHanni TestCopyRngMeterValues.kt | Dungeon Score pair, including comma groups, k/M and scores above goal |
| `sidebar.dungeon.meter_queue`, `sidebar.dungeon.meter_tier` | OBSERVED, SkyHanni 9.8.0 ScoreboardPattern.kt queued and queuetier; the `MM ` form UNVERIFIED | Catacombs queue and Roman floor, combined with the existing entry and run cues |
| `chat.dungeon.meter_reselect` | OBSERVED SkyHanni DungeonsAchievements.kt | Reselection names a reward and normal floor. Clear the old progress until another reading. |
| `menu.dungeon.meter_header`, `menu.dungeon.meter_progress` | UNVERIFIED for the Catacombs | Our recording of a slayer meter: the selected drop shows `Progress: 10.0%` and a padded `1,234/12,340`, an icon names the drop below `Selected Drop`. |
| `menu.dungeon.meter_detail`, `menu.dungeon.meter_stored` | UNVERIFIED, no reference | Exact individual title prefix and standalone score wording need a recording. |

The tracker stores each floor separately. A malformed reading becomes unknown. No reference
established a dungeon fill message or a conversion from team score to meter credit.

## Dungeon room grid

Odin WorldScan samples even chunks −12 through −2 at offset 7, giving centres
−185 + 32i on each axis. Its player index uses block + 201. Skyblocker
DungeonMapUtils snaps the corner with floor((block + 8) / 32) × 32 − 8.
They assign the intervening block to opposite sides. RoomGrid takes only the
31 shared blocks (centre ±15), leaving −169 + 32i on either axis unassigned.
The first cell covers −200 through −170, the last −40 through −10.
Index = column + 6 × row. Like Odin, reject block Y above top − 10.
These are reference-derived boundaries pending a recording.

## Mob health bars (#347)

`combat.health` reuses `mob.name` and `mob.spawned_by` from the shared four-tick mob read.
No new text pattern is needed. The reader already supplies current and optional maximum
health, level, ownership and body bounds. We match tag text to the original lines for placement
and estimate missing maxima from nearby mobs of the same name and level. Starred names,
private-use hearts and family consistency still need live recordings.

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

## The action bar

The stack segment supplies `skyblock.armor_stacks` and `skyblock.armor_stack_symbol`. Three consecutive bars without it withdraw both values.
The vitality segment supplies `skyblock.vitality` and `skyblock.max_vitality`. Three consecutive bars without it withdraw both values.

The observed Rift segment supplies `skyblock.rift_seconds` until three consecutive bars omit it, with `RiftTimeRepeated` marking unchanged readings so a pause can be distinguished from silence.

`actionbar/ActionBarState` splits the action bar at runs of two or more spaces and matches each
segment. Since late 2026 the stat icons are private-use glyphs from Hypixel's resource pack
(`\ue010` health, `\ue008` defence, `\ue003` mana, `\ue017` overflow mana); the patterns match
those glyphs and the older ❤, ❈, ✎ and ʬ symbols, so if Hypixel moves them the data repository can correct the patterns by key. Values:
`skyblock.health`, `max_health`, `defense`, `mana`, `max_mana`, `overflow_mana`. Skill XP gains
(`+12.5 Farming (1,234.5/50,000)`) are posted as `SkillXpGained` once per change, since Hypixel
repeats the bar about twice a second. The live recording also shows a fourth stat, `138/138\ue028`,
that is not identified yet, and SkyBlock XP gains in the middle slot (`+6 SkyBlock XP (Pet Score)
(20/100)`).

Every chat line on Hypixel is also posted as `ChatReceived`, for player rules; features should
still use keyed patterns.

The standalone item decoder uses the catalogue defaults at capture time.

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

Verified so far: the keys in `LiveEvidence` (domain/text), from a live recording of 2026-12-14
(`testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz`). To verify more:

1. In game, `/sbu record start`, play a while (hub, a few menus, another island), `/sbu record stop`.
   The file is in `.minecraft/skyblockultimate/recordings/`.
2. Replace player names: `python tools/scrub_recording.py <recording>.jsonl scrubbed.jsonl` (names
   from the tab list and ranked names everywhere become `Player1`, `Player2`, ...; profile ids are
   zeroed). Check the output for names it missed, then copy it to
   `testkit/src/test/resources/recordings/live/`, gzipped (`.jsonl.gz`) if it is large.
   It also finds names without a rank in co-op lists, collection contributions, bank history, seller lines and profile titles.
   A name it has no rule for stays, so read the co-op and profile menus once by eye before you commit. Names it made up
   (`Player15`) stay as they are, so a committed recording can go through it again.
3. Run `./gradlew :testkit:test -PskipPlatform` and open `testkit/build/reports/game-state/coverage.txt`.
   It lists the hits per pattern, the patterns the recording confirms ("Ready to mark VERIFIED"),
   and every text no reader recognised.
4. Change those patterns to `Confidence.VERIFIED`. `LiveRecordingsTest` fails if a pattern is marked
   verified that no live recording contains, so the label stays honest.

## What the profile did before the mod

`ProgressState` (domain/menu, #96) reads the menus that show old progress. Each page the player opens adds to
what is known for that profile; a warp hides the values until the profile id is back; nothing is saved to disk.

| Value | From | Holds |
| --- | --- | --- |
| `skyblock.xp_tasks` | Ways to Level Up, `Tasks ➜ X`, a task's own page | Per task: XP, maximum, steps done or open, how many steps exist |
| `skyblock.warp_access` | Fast Travel, `Hub Warps` and the other island pages | Per `/warp` name: open or locked. A warp that says neither stays unknown |
| `skyblock.boss_collections` | Boss Collections | Count per dungeon boss and Kuudra. Master Mode kills count twice |
| `skyblock.crafted_minions`, `skyblock.minion_limit` | Crafted Minions, any page | `Crafted minions: 668/798`, `Minion limit: 31/33` |

A step the page does not list (`And 13 more...`) is unknown, never open: `XpTasks.done` answers empty.

## Guided recording (`/sbu guide`)

The mod lists what to do so that a recording catches every pattern no live recording has confirmed yet
(`domain/guide/RecordingGuide`). It is built from the pattern catalogue, so new patterns join the list by
themselves and verified ones leave it. Patterns that one action shows are one step; the steps, their words and
their order are in `recording-hints.tsv` (domain resources). A new pattern needs a line there, or `RecordingHintsTest`
stops the build. What the guide cannot see is not listed: item lore, name tags, and buttons inside menus (`never` lines).
Nor is what Marc's own recordings already hold: `proven.tsv` (domain resources) has those keys with date and count, no text. The
recordings stay on his PC, so no test replays them and the keys keep their confidence in the tables below.

- `/sbu guide` shows or hides the checklist panel (top left; movable in `/sbu hud`). It is always
  shown while `/sbu record` runs.
- Steps tick off by themselves when a recording sees them, with a chat line per step. A silent
  recording ticks them too, without a word (not for what other players write, which it leaves out). Progress is
  saved in `config/skyblockultimate/recording_guide.json`, so several sessions add up.
- `/sbu guide list` prints every step left, with more about it; `/sbu guide reset` starts over.
- Items marked "if you can" depend on the profile (Ironman, Abiphone, a finished dungeon) and come
  last. Guidance only: the mod never clicks or sends a command for the player.

## Guided sessions, 2026-12-14 (#48)

The two scrubbed sessions retain scoreboard and menu evidence and numeric action bars.
Private chat, profile screens, tab lists, item contents and account balances unrelated to
these checks were omitted. Both sessions together add 29 verified keys. A hit verifies
one observed wording, not every alternative in a pattern.

Ironman appeared in the scoreboard title. Garden Brass uses skyblock.brass and still
updates skyblock.copper. Fractional Rift balances use skyblock.motes_exact alongside
the legacy whole-number skyblock.motes. The old area icon stays readable but is no
longer a recording task. Page numbers can precede menu names.

Unclassified examples include Plot - 14, Sowdust, Rift Dimension, Slayer Quest,
Revenant Horror V, combat progress, Crafting, Recipe Book, Catacombs Gate
and Your Bags. These need dedicated readers if features start consuming them.
A third capture adds one verified skill XP pattern. The same +14.9 Combat
gain appeared on three consecutive action bars with a zero target. Replay must
emit one event even as health changes. Only the three complete XP frames are
retained. Mob nameplates still lack verified evidence.
The guide now checks action bar segments for skill XP. Mob tags require a separate
entity capture and privacy review, so the normal checklist omits them.

## What the first live recording showed (2026-12-14)

Recorded on Minecraft 26.4 with a large tour of menus (hub, garden, Crimson Isle, private island).

- **Icons are no longer text characters.** The sidebar area icon (`⏣`) and the garden's pest icon
  now arrive as private-use glyphs from Hypixel's resource-pack font (for example `\ue067`), which
  cleaning removes. The old `sidebar.area` pattern therefore matched nothing; the area is now read
  as the line right after the time, or the line with the glyph (`\ue067`, in the Rift `\ue020`, whose
  sidebar shows no time), through `sidebar.area_after_time`. A blank area line leaves the area as it was. The action bar shows the same
  change: health and defence numbers arrive without `❤` or `❈ Defense`, so action-bar readers must
  not rely on those characters.
- **While a server loads, the tab list is plain player names** with no `Players (n)` or `Info`
  headers. The tab reader now treats such a list as players only instead of reporting every name as
  an unknown widget.
- `Mage Reputation` and `Barbarian Reputation` are tab widgets on the Crimson Isle.
- Not read yet (reported, not errors): the garden plot line under the area (`Plot - 12`), the
  slayer quest section, garden sidebar currencies (contest medals), and about
  twenty garden menus (Desk, Configure Plots, SkyMart, Crop Milestones and others).

## Pattern catalogue

The 2026-12-17 shared-reader audit uses plain game text. The source shown with each example
supports the key, and can cover only part of a combined filter. Older accepted spellings remain
for compatibility. Verified means at least one live replay covers the key. New alternatives
still need live coverage. Additional examples are in `domain/src/test/resources/reader-examples.tsv`.
See [reader audit](domain.md) for changes and recording steps.

Every built-in key (the test `GameStateDocTest` checks this table lists all of them).

| Key | Confidence | Example |
| --- | --- | --- |
| `effects.gummy` | observed | SkyHanni NonGodPotEffect.SMOLDERING · `You ate a Re-heated Gummy Polar Bear!` |
| `item.combat.slayer_weapon` | observed | Skysoft item_list/items.json and recorded lore · `Gain +45☯ Combat Wisdom against` |
| `item.rarity_line` | observed | SkyHanni UtilsPatterns.kt · `a SHINY MYTHIC DUNGEON CHESTPLATE a`, `COMMON COMBAT SHARD (ID C9)` |
| `item.pet_level` | observed | SkyHanni PetStoragePatterns.kt · `[Lvl 200] [122✦] Golden Dragon` |
| `item.lore.stat` | observed | Skyblocker ItemUtilsTest.java · `Strength: +517 (+30) [+5] (+220) (+32) (+3,194.1)` |
| `item.lore.gear_score` | observed | Skyblocker ItemUtilsTest.java · `Gear Score: 1561 (5000)` |
| `item.lore.gem_slots` | observed | live recording 2026-12-14 · Skyblocker ItemUtilsTest.java · `[⚔] [⚔]` |
| `item.lore.ability` | observed | Skyblocker ItemAbility.java · `Ability: Wither Impact  RIGHT CLICK` |
| `item.lore.breaking_power` | observed | live recording 2026-12-14 · `Breaking Power 10` |
| `item.lore.set_bonus` | observed | Skyblocker ItemUtilsTest.java · `Full Set Bonus: Witherborn (0/4)` |
| `item.lore.mana_cost` | observed | Skyblocker ItemAbility.java · `Mana Cost: 150` |
| `item.lore.cooldown` | observed | Skyblocker ItemAbility.java · `Cooldown: 120s` |
| `item.lore.fuel` | observed | live recording 2026-12-14 · Skyblocker ItemUtils.java · `Fuel: 9,748/10k` |
| `item.lore.pet_progress` | observed | SkyHanni PetStoragePatterns.kt · `Progress to Level 52: 29.7%` |
| `item.lore.pet_max` | observed | SkyHanni PetStoragePatterns.kt · `MAX LEVEL` |
| `item.lore.pet_xp` | observed | SkyHanni PetStoragePatterns.kt · `2,877.5/9.7k` |
| `item.lore.not_rarity` | observed | SkyHanni UtilsPatterns.kt · `RARE CROP` |
| `item.lore.separator` | observed | Skyblocker ItemUtilsTest.java · `-----------------` |
| `item.lore.shortbow` | observed | Skysoft ShortbowCooldownHider.kt · `Shortbow: Instantly shoots!` |
| `item.name_stars` | observed | Skyblocker ItemUtilsTest.java · `Withered Dark Claymore ✪✪✪✪✪➎` |
| `mob.keeper` | observed | Skyblocker MetalDetector.java · `Keeper of Lapis` |
| `sidebar.guest_title` | observed | SkyHanni HypixelLocationApi.kt and Skyblocker Utils.java check the GUEST suffix, SkyHanni HypixelData.kt and Skysoft Waypoints.kt GUEST anywhere. The full example `SKYBLOCK GUEST` needs a recording. |
| `sidebar.plain_title` | observed | SBO World.kt · `SKYBLOCK` |
| `tab.pet.header` | verified | testkit recordings/live; SkyHanni TabWidget.kt · `Pet` |
| `sidebar.server` | verified | testkit recordings/live · `12/14/26 m1A` · with a room after it observed: SkyHanni DungeonApi.kt, MiningApi.kt · `11/15/24 m4F 830,-420`, `12/24/26 m12A JASP_1` |
| `sidebar.mineshaft_layout` | observed | SkyHanni MineshaftDetection.kt MineshaftType, the room after the server id · `TOPA_1`, `RUBY_C`, `LITT_L` |
| `sidebar.date` | verified | testkit recordings/live · `Late Winter 14th` |
| `sidebar.time` | verified | testkit recordings/live · `8:50am` |
| `sidebar.area` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt · `⏣ Village` (icon no longer sent as text in December 2026) |
| `sidebar.area_after_time` | verified | testkit recordings/live · `Your Island`, `Plot - 12` (the line after the time) |
| `sidebar.profile_mode` | verified | testkit recordings/live · `SKYBLOCK ♲`; observed SkyHanni BingoApi.kt · `SKYBLOCK Ⓑ` |
| `sidebar.purse` | verified | testkit recordings/live · `Purse: 1,234,567` |
| `sidebar.bits` | verified | testkit recordings/live · `Bits: 140,965` |
| `sidebar.copper` | verified | testkit recordings/live · `Brass: 260` |
| `sidebar.sowdust` | verified | testkit recordings/live · `Sowdust: 116,235,794`. Short while it rises, from SkyHanni ScoreboardPattern.kt: `Sowdust: 30.1M (+798)`, not seen live yet |
| `sidebar.motes` | verified | testkit recordings/live · SkyHanni 9.8.0 ScoreboardPattern.kt · `Motes: 2,868,062.5 (+10)` |
| `sidebar.north_stars` | verified | testkit recordings/live · `North Stars: 1,539` |
| `sidebar.objective` | verified | testkit recordings/live · `Objective` |
| `sidebar.footer` | verified | testkit recordings/live · `www.hypixel.net` |
| `sidebar.combat.magma_boss` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt · Boss percentage |
| `sidebar.combat.magma_soaked` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt · Damage Soaked header |
| `sidebar.combat.magma_magmas` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt · Kill the Magmas header |
| `sidebar.combat.magma_bar` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt · coloured segments |
| `sidebar.combat.magma_forming` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt · forming or reforming |
| `sidebar.combat.magma_health` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt · Boss Health header |
| `sidebar.combat.magma_last` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt · remaining health out of 10M |
| `sidebar.footer_alpha` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt footer and Feesh WorldUtils.kt readIsOnAlpha · `alpha.hypixel.net` |
| `sidebar.combat.slayer_progress` | observed | `(1,777/10k) Combat` (live, 2026-12-14-guide-1.jsonl), `(660/6.6k) Combat X` (live, 2026-12-17: the last word can be cut), `(1,200/2,400) Combat XP`, `38/40 Kills` (optional parentheses, k/M suffixes) · SkyHanni SlayerApi.kt, SlayerBossSpawnSoon.kt · fixed 2026-12-21: unit `Combat(?: XP)?` (#507) |
| `sidebar.combat.kuudra_tier` | observed | `Kuudra's Hollow (T5)` (T1 to T5 in parentheses anywhere in the area line) · SkyHanni KuudraApi.kt · matched · Retained and tested |
| `mob.combat.hellion_shield` | observed | `ASHEN ♨8`, `SPIRIT ♨3`, `CRYSTAL` (inside a tag, optional hits) · Skyblocker AttunementColors.java, SkyHanni DamageIndicatorManager.kt · matched · Retained and tested |
| `mob.combat.hellion_immune` | observed | `IMMUNE` · Skyblocker AttunementColors.java · matched · Retained and tested |
| `mob.combat.vampire_twinclaws` | observed | `TWINCLAWS 1.2s`, `TWINCLAWS` · SkyHanni VampireSlayerFeatures.kt (twinclaws-name), Skyblocker TwinClawsIndicator.java · matched · Retained and tested |
| `mob.combat.vampire_mania` | observed | `MANIA` · Skyblocker ManiaIndicator.java · matched · Retained and tested |
| `mob.combat.vampire_steak` | observed | `Bloodfiend III 312/1,800❤ ҉`, `☠ Bloodfiend V 580/3,000❤ ҉` · SkyHanni VampireSlayerFeatures.kt (steak-health), Skyblocker StakeIndicator.java · matched · Retained and tested |
| `mob.combat.atoned_boom` | observed | `Boom!` · SkyHanni DamageIndicatorManager.kt · matched · Retained and tested |
| `mob.combat.packmaster_state` | observed | `Vulnerable (2s) 1 03:18`, `Vulnerable (5s) Protected (80%) 03:49`, `03:58` · SkyHanni WolfSlayerFeatures.kt (timer-stand) · matched · Icons around the stacks are allowed, not seen |
| `mob.wolf_chief` | observed | `Warrior Wolf`, `Ranger Wolf`, `Howling Wolf`, `Explosive Wolf` · SkyHanni WolfSlayerFeatures.kt (minion-name) · matched · Domain catalogue. Skull and owner line, but not the boss |
| `chat.combat.tarantula_hatchlings` | observed | `You need to kill the Broodfather's hatchlings before it can be damaged again!` · SkyHanni SlayerSpiderFeatures.kt · matched · Whole line |
| `mob.combat.tarantula_sac_shoot` | observed | `SHOOT ME!`, `Shoot me!` · SkyHanni SpiderEggSacHighlighter.kt · matched · Whole tag, case-insensitive |
| `mob.combat.tarantula_sac_timer` | observed | `5s 1/3`, `12s 3/4` · SkyHanni SpiderEggSacHighlighter.kt · matched · Whole tag, meaning of the a/b numbers unverified |
| `mob.combat.fire_pillar` | observed | `7s 8 hits`, `3s 2 hits`, `1s 1 hit` (seconds and hits left) · SkyHanni FirePillarDisplay.kt · fixed · Read fractional seconds |
| `tag.dungeon.cleanup.superboom` | observed | `Superboom TNT` prefix · SkyHanni DungeonHideItems.kt |
| `tag.dungeon.cleanup.blessing` | observed | `Blessing of Power V` · SkyHanni DungeonHideItems.kt |
| `tag.dungeon.cleanup.revive_stone` | observed | `Revive Stone` · SkyHanni DungeonHideItems.kt |
| `tag.dungeon.cleanup.premium_flesh` | observed | `Premium Flesh` · SkyHanni DungeonHideItems.kt |
| `tag.dungeon.cleanup.healer_orb` | unverified | SkyHanni DungeonHideItems.kt checks DAMAGE, ABILITY DAMAGE and DEFENSE prefixes only. No reference for tails. Record `dungeons.cleanup`. |
| `mob.combat.kuudra_drop_open` | unverified | `Place a supply chest here!` · no reference · Record `kuudra` |
| `mob.combat.kuudra_drop_done` | observed | Odin KuudraUtils.kt (drop spot name tag) (audit 2026-12-21) · `Supply received!`, `✔` · Record `kuudra` |
| `mob.combat.kuudra_build_spot` | observed | `Sneak and punch to build!` · Skyblocker KuudraWaypoints.java · matched · Retained and tested |
| `mob.combat.kuudra_dropship` | unverified | `Dropship`, `Kuudra Dropship` (whole mob name, case-insensitive) · no reference · Record `kuudra` |
| `mob.combat.kuudra_build_total` | observed | Odin KuudraUtils.kt (buildRegex) (audit 2026-12-21) · `Building Progress 45% (3 Players Helping)`, `Ballista 100%` (overall percent and optional helpers) · Record `kuudra` |
| `mob.combat.kuudra_build_pile` | observed | Odin KuudraUtils.kt (progressRegex) (audit 2026-12-21) · `PROGRESS: 45%`, `Progress 7%` (individual pile) · Record `kuudra` |
| `mob.combat.kuudra_build_pile_done` | unverified | `COMPLETE!`, `Completed` (whole completion word) · no reference · Record `kuudra` |
| `item.combat.dagger_attuned` | observed | `Attuned: Spirit` (case-insensitive lore) · SkyHanni BlazeSlayerDaggerHelper.kt · fixed · Find the mode inside decorated lore |
| `chat.combat.hellion_strike_with` | observed | `Strike using the ASHEN attunement on your dagger!` · SkyHanni BlazeSlayerDaggerHelper.kt · matched · Retained and tested |
| `chat.combat.hellion_reduced` | observed | `Your hit was reduced by Hellion Shield!` · SkyHanni BlazeSlayerDaggerHelper.kt · matched · Retained and tested |
| `chat.combat.kuudra_elle` | observed | `[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!` · Odin KuudraUtils.kt, Skyblocker Kuudra.java · matched · Retained and tested |
| `chat.combat.kuudra_supply_recovered` | observed | Odin SupplyHelper.kt (supplyPickUpRegex) (audit 2026-12-21) · `[MVP+] Alex recovered one of Elle's supplies! (3/6)` · Record `kuudra` |
| `chat.combat.kuudra_supply_picked` | observed | `You retrieved some of Elle's supplies from the Lava!` · Athen KuudraAPI.kt, IQ IQConstants.java · Record `kuudra` |
| `chat.combat.kuudra_supply_slipped` | observed | `You moved and the Chest slipped out of your hands!` · Athen KuudraAPI.kt, IQ SupplyDetector.java · Record `kuudra` |
| `chat.combat.kuudra_run_start` | observed | `Okay adventurers, I will go and fish up Kuudra!` · Odin KuudraUtils.kt and SupplyHelper.kt runStartRegex · Record `kuudra` |
| `chat.combat.extreme_focus` | observed | `Used Extreme Focus! (1200 Mana)` · Odin Misc.kt endStoneRegex · Record `kuudra` |
| `chat.combat.kuudra_cannonball` | observed | `You purchased Human Cannonball!` · Athen StunHelper.kt, IQ KuudraStunTracker.java · Record `kuudra` |
| `chat.combat.ability_hit` | observed | `Your Implosion hit 7 enemies for 4,452,817.4 damage.`, `Your Spirit Sceptre hit 1 enemy for 47,253.4 damage.` · Skyblocker ImplosionFilterTest.java, SpiritSceptreFilterTest.java · Same line as `chat.filter.ability_damage` |
| `chat.combat.ichor_cast` | observed | `Casting Spell: Ichor Pool!` · Athen IchorPool.kt, IQ AbilityAnnounceFeature.java · Record `kuudra` |
| `chat.combat.ichor_party` | observed | `Party > [MVP+] Alex: Ichor pool casted at -101 79 -106` · Athen IchorPool.kt · Read in Kuudra only |
| `chat.combat.kuudra_fuel_recovered` | observed | `[MVP+] Alex recovered a Fuel Cell and charged the Ballista! (40%)` · Athen KuudraBreakdown.kt · Record `kuudra` |
| `chat.combat.kuudra_fuel_picked` | observed | `You retrieved a Ballista Fuel Cell from the Lava!` · Athen KuudraAPI.kt · Read on Basic and Hot only · Record `kuudra` |
| `chat.combat.kuudra_fire` | unverified | `Looks like Kuudra has re-emerged! It's time to shoot him with the Ballista!` · no reference, both wikis' Elle page · Record `kuudra` on Basic or Hot |
| `chat.combat.kuudra_death` | observed | ` ☠ Alex was killed by Kuudra Follower.`, ` ☠ You were killed by Kuudra Follower.` · SkyHanni PlayerDeathManager.kt, live recording 2026-12-17 · Record `kuudra` |
| `title.combat.kuudra_cannon_count` | observed | `3`, `2`, `1` as title or subtitle, read only after the purchase line · IQ EatenTimerWidget.java · Record `kuudra` |
| `chat.combat.kuudra_pre_window` | observed | `Head over to the main platform, I will join you when I get a bite!` · Odin NoPre.kt preRegex · Record `kuudra` |
| `chat.combat.kuudra_crates_fell` | observed | `Not again!` · Odin NoPre.kt startRegex · Record `kuudra` |
| `chat.combat.kuudra_fresh_self` | observed | `Your Fresh Tools Perk bonus doubles your building speed for the next 10 seconds!` · Odin KuudraUtils.kt and FreshTools.kt ownFreshRegex · Record `kuudra` |
| `menu.combat.kuudra_perks.title` | observed | Exact `Perk Menu` · Odin RemovePerks.kt · Record route pages and remote shop |
| `menu.combat.kuudra_perks.perk` | observed | Group `perk` matches Steady Hands, Bomberman, Mining Frenzy or Human Cannonball on word boundaries, or exactly Elle's Lava Rod, Elle's Pickaxe or Auto Revive · Odin RemovePerks.kt · Record tiers and bought or maxed names |
| `chat.combat.kuudra_fresh_party` | observed | `Party > [MVP+] Alex: FRESH` · Odin KuudraUtils.kt partyFreshRegex · Record `kuudra` |
| `chat.combat.kuudra_no_pre` | observed | `Party > [MVP+] Alex: No Triangle!` · Odin NoPre.kt partyRegex · Record `kuudra` |
| `chat.combat.alignment_received` | observed | `Skirtwearer casted Cells Alignment on you!` · Coleweight gyroGui.js · optional rank |
| `chat.combat.alignment_others` | observed | `You aligned 3 other players!` · Coleweight gyroGui.js · subject inferred |
| `chat.combat.alignment_self` | observed | `You aligned yourself!` · Coleweight gyroGui.js · subject inferred |
| `chat.combat.alignment_singular` | observed | `You aligned 1 other player!` · SkyHanni ItemAbilityCooldown.kt (`players?`) |
| `chat.combat.ragnarock_cancelled` | observed | `You were hit! Your Ragnarock cast was cancelled.`, `Cast canceled after a hit! Ragnarok failed.` · SkyHanni ItemAbilityCooldown.kt · matched · Retained and tested |
| `chat.combat.fire_freeze_professor` | observed | `[BOSS] The Professor: Oh? You found my Guardians' one weakness?` · SkyHanni MobFinder.kt · matched · Retained and tested |
| `tab.mining.mineshaft_pity` | observed | `Glacite Mineshafts: 640/2,000`, `Glacite Mineshafts: 1,999/2,000` in Pity tab or menu lore · SkyHanni MineshaftPityDisplay.kt |
| `chat.mining.mineshaft` | observed | `MINESHAFT! A Mineshaft portal spawned nearby!` (capital M: Marc's recording 2026-12-30) shared by Mining Events and Mineshafts · `WOW! You found a Glacite Mineshaft portal!` shared by Mining Events and Mineshafts · SkyHanni MiningNotifications.kt |
| `sidebar.mining.cold` | observed | `Cold: -15❄`, `Cold: -3 ❅` (mining feature) · SkyHanni MiningApi.kt |
| `sidebar.mining.heat` | observed | SkyHanni MiningApi.kt heat.scoreboard · `Heat: IMMUNE`, `Heat: 14♨`, `Heat: 0♨`. The old icon is optional after sidebar cleanup. |
| `chat.mining.metal_pickup` | observed | SkyHanni CrystalNucleusChatFilter.kt · `PICK IT UP!` |
| `chat.mining.nucleus_vault` | observed | SkyHanni CrystalNucleusChatFilter.kt · `Pick it up near the Nucleus Vault!` |
| `chat.mining.crystal_explore` | observed | SkyHanni CrystalNucleusChatFilter.kt · `  Keep exploring the Crystal Hollows to find the rest!` |
| `chat.filter.spade` | observed | SBO MessageHider.kt and ChatSettings.kt · `Follow the arrows!`, `There are blocks in the way!`, `Couldn't find an appropriate burrow, try again!`, `Follow the arrows to find the treasure!`, `Defeat all the burrow defenders in order to dig it!` |
| `chat.mining.metal_found` | observed | SkyHanni MetalDetectorSolver.kt · `You found Gemstone Powder with your Metal Detector!` · SkyHanni CrystalNucleusChatFilter.kt |
| `chat.mining.crystal_found_header` | observed | SkyHanni CrystalNucleusChatFilter.kt · `✦ CRYSTAL FOUND (1/5)` |
| `chat.mining.crystal_found_name` | observed | SkyHanni CrystalNucleusChatFilter.kt · `Jade Crystal`, `Amethyst Crystal` |
| `chat.mining.crystal_placed` | observed | SkyHanni CrystalNucleusChatFilter.kt · `✦ You placed the Sapphire Crystal! Keep exploring the Crystal Hollows to find the rest!` |
| `chat.mining.crystal_keeper` | observed | SkyHanni CrystalNucleusChatFilter.kt · `[NPC] Keeper of Lapis: You found all of the items! Behold... the Jade Crystal!` |
| `chat.mining.nucleus_bundle` | observed | SkyHanni CrystalNucleusApi.kt · `You've earned a Crystal Loot Bundle!` · `  CRYSTAL NUCLEUS LOOT BUNDLE` |
| `chat.mining.structure_npc` | observed | SkyHanni CrystalNucleusChatFilter.kt · King Yolkar, Kalhuiki Door Guardian, Keepers of Lapis, Diamond, Emerald and Gold |
| `chat.mining.coords_share` | observed | Party sender, whole place or alias and plain, labelled or colon coordinates (Skyblocker CrystalsLocationsManager.java, CrystalsLocationManagerTest.java and SkyHanni PlayerChatManager.kt) |
| `area.mining.hollows_place` | observed | Seven sidebar places (Skyblocker CrystalsLocationsManager.java and MiningLocationLabel.java, SkyHanni DiscordLocationKey.kt, Skysoft SkyBlockLocationCatalog.kt) |
| `chat.mining.hollows_npc` | observed | Golden Dragon, Odawa and Xalx prefixes (Skyblocker MiningLocationLabel.java) |
| `mob.mining.corleone` | observed | Boss Corleone (SkyHanni MobHighlight.kt) |
| `tab.mining.corpse_status` | observed | SkyHanni CorpseFinder.kt · Frozen Corpses widget · ` Lapis: NOT LOOTED`, ` Tungsten: LOOTED` |
| `tab.mining.crystal_status` | observed | Skyblocker WishingCompassSolver.java · Crystals widget values such as `✔ Placed`, `✖ Not Found`, `✔ Found`, `✖ Not Placed` |
| `chat.mining.compass_nothing` | observed | `The Wishing Compass can't seem to locate anything!` · Skyblocker WishingCompassSolver.java |
| `chat.mining.campfire` | observed | `The warmth of the campfire reduced your ❄ Cold to 0!` · SkyHanni MiningApi.kt |
| `chat.mining.frozen` | observed | ` ☠ You froze to death.` · SkyHanni MiningApi.kt |
| `chat.mining.corpse_loot` | observed | SkyHanni CorpseLoot.kt · `  CORPSE LOOT!` header of a corpse reward message (mining.corpse_profit) · `  LAPIS CORPSE LOOT!` header of a corpse reward message (mining.corpse_profit) |
| `chat.mining.corpse_end` | observed | SkyHanni CorpseLoot.kt · the `▬▬▬▬▬▬▬▬` line that closes a corpse reward message |
| `chat.mining.corpse_key_saved` | observed | SkyHanni CorpseLoot.kt · `LUCKY! Your Resourceful perk saved your key from being consumed!` |
| `chat.mining.gem_pristine` | observed | `PRISTINE! You found ❈ Flawed Amethyst Gemstone x12!` gives `gem` and `count` · SkyHanni GemstoneMoneyPerHour.kt |
| `item.mining.gem_name` | observed | `Rough Ruby Gemstone` or `☘ Fine Jade Gemstone` gives `tier` and `gem` after an optional glyph · SkyHanni SackApi.kt |
| `chat.mining.corpse_reward` | observed | SkyHanni CorpseLoot.kt · one reward line inside a corpse reward message |
| `chat.mining.sky_mall_new_day` | observed | `New day! Your Sky Mall buff changed!` or `New day! Your Lottery buff changed!` gives `perk` · SkyHanni ChatFilter.kt |
| `chat.mining.sky_mall_buff` | observed | `New buff: Gain +100 ⸕ Mining Speed.` gives `text` for the preceding perk · Skyblocker SkyMallFilter.java |
| `chat.mining.fetchur_riddle` | observed | `[NPC] Fetchur: theyre yellow and see through` gives `riddle` · 13 riddles in data/mining/fetchur.csv · Skyblocker Fetchur.java, SkyOcean fetchur.json |
| `chat.mining.fetchur_thanks` | observed | `[NPC] Fetchur: thanks thats probably what i needed` · SkyOcean FetchurHelper.kt |
| `chat.mining.fetchur_tomorrow` | unverified | `[NPC] Fetchur: come back another time, maybe tmrw` (no reference) |
| `chat.mining.muncher_riddle` | observed | `[NPC] Fossil Muncher: the fossil i want is a hint` gives `riddle` · eight clues in data/mining/fossil_muncher.csv · Skyblocker FossilMuncher.java and FossilMuncherTest.java |
| `chat.mining.muncher_ate` | unverified | `[NPC] Fossil Muncher: mmm quite tasty.` (no reference) |
| `chat.mining.muncher_reward` | unverified | `You received +25,000 Glacite Powder and +100 Fossil Essence!` gives `powder` and `essence` (no reference) |
| `chat.mining.muncher_full` | unverified | `[NPC] Fossil Muncher: hmmm me no hungry` or `come back l8r.` with the same prefix (no reference) |
| `chat.mining.monolith` | observed | Coins, Mithril Powder or both, with optional ᠅. Unknown rewards kept as text. SkyHanni DarkMonolithFeatures.kt `mining.dwarves.darkmonolith.drop.chat.colorless`. Rock the Fish wording UNVERIFIED (no reference). |
| `chat.mining.puzzler_clue` | observed | `[NPC] Puzzler: ◀▲◀▲▲▶▶◀▲▼` gives `arrows` · Skyblocker Puzzler.java, PuzzlerTest.java |
| `chat.mining.king_talisman` | observed | `You have received a King Talisman!` · SkyHanni KingTalismanHelper.kt |
| `menu.mining.weight_skill` | observed | `Mining LIV` in Your Skills, recording 2026-12-14 and SkyHanni SkillExperience.kt inventory. Digit variant unverified. |
| `menu.mining.weight_counter` | observed | `5,141,173.2/5.5M`, `43,649/50k` · SkyHanni CollectionApi.kt counter.new |
| `menu.mining.weight_total` | observed | `Total Collected: 1,371,960` · SkyHanni CollectionApi.kt singlecounter.new |
| `menu.mining.weight_coop` | observed | `Co-op Contributions:` · SkyHanni CollectionApi.kt literal |
| `menu.mining.weight_member` | observed | `[MVP+] Steve: 1.4M` · SkyHanni CollectionApi.kt playercounter.new |
| `menu.mining.weight_skill_max` | observed | `Max Skill level reached!` · SkyHanni SkillApi.kt skill.menu.maxreached |
| `menu.mining.commissions` | observed | `Commissions` · SkyHanni KingTalismanHelper.kt |
| `area.mining.royal_palace` | observed | `Royal Palace` · SkyHanni DiscordLocationKey.kt |
| `chat.mining.cult_attended` | observed | `[NPC] Dalir: You’ve now attended 8 meetings of the Cult of the Fallen Star! As a reward, here's some Starfall!` gives `count` · SkyHanni StarCultAchievement.kt |
| `chat.mining.don_full` | observed | `[NPC] Don Expresso: I DON'T FEEL SO GOOD...` · SkyHanni DonExpressoFeedingReminder.kt |
| `sidebar.mining.gourmand_remaining` | observed | `Remaining: 80 Tasty Mithril` gives `left`, `Remaining: FULL` gives `full` · SkyHanni 9.8.0 ScoreboardPattern.kt |
| `sidebar.mining.gourmand_yours` | observed | `Your Tasty Mithril: 70 (+70)` gives `yours` · SkyHanni 9.8.0 ScoreboardPattern.kt |
| `sidebar.mining.event_name` | observed | `Event: RAFFLE` · SkyHanni 9.8.0 ScoreboardPattern.kt |
| `sidebar.mining.event_zone` | observed | `Zone: Goblin Burrows` · SkyHanni 9.8.0 ScoreboardPattern.kt |
| `sidebar.mining.raid_remaining` | observed | `Remaining: 1 goblin` · SkyHanni 9.8.0 ScoreboardPattern.kt |
| `sidebar.mining.raid_kills` | observed | `Your kills: 85 ☠` · SkyHanni 9.8.0 ScoreboardPattern.kt |
| `sidebar.mining.raid_hint` | observed | `Kill goblins!` · SkyHanni 9.8.0 ScoreboardPattern.kt |
| `tab.mining.event_widget` | observed | `Mining Event: Goblin Raid` · SkyHanni MiningEventsApi.kt |
| `tab.mining.event_none` | observed | `Mining Event: Not announced` · SkyHanni MiningEventsApi.kt |
| `tab.mining.event_ends` | observed | `Ends in: 5m 30s` · SkyHanni MiningEventsApi.kt |
| `mob.mining.golden_goblin` | observed | `Golden Goblin` · SkyHanni GoldenGoblinHighlight.kt |
| `mob.mining.superprotectron` | observed | `Superprotectron` · SkyHanni GoblinRaidFeatures.kt |
| `menu.mining.sky_mall_current` | observed | `Current Effect:` introduces the active Sky Mall bullet in `/hotm` · SkyHanni HotxPatterns.kt |
| `chat.mining.chest_found` | observed | `You uncovered a treasure chest!` starts one timer · SkyHanni PowderMiningChatFilter.kt |
| `chat.mining.chest_opened` | observed | `TREASURE CHEST OPENED!` starts treasure rewards · `CHEST LOCKPICKED` starts treasure rewards · SkyHanni PowderMiningChatFilter.kt |
| `chat.mining.chest_loot` | observed | `LOOT CHEST COLLECTED!` starts separate structure rewards · SkyHanni PowderMiningChatFilter.kt |
| `chat.mining.chest_reward` | observed | `+1,234 Gemstone Powder` or `Fine Ruby x2` gives `amount` and `item` · SkyHanni PowderMiningChatFilter.kt |
| `chat.mining.hard_stone` | observed | `COMPACT! You found an Enchanted Hard Stone!` · SkyHanni PowderTracker.kt, Skysoft ProfitDropMessages.kt |
| `chat.mining.chest_end` | observed | `────────────` closes the current reward block · SkyHanni PowderMiningChatFilter.kt |
| `area.mining.glacite` | observed | `Glacite Tunnels` and `Great Glacite Lake` (SkyHanni MiningApi.kt) |
| `area.mining.hollows_zone` | observed | Six whole Crystal Hollows zone names, group `zone` (SkyHanni DiscordLocationKey.kt) |
| `area.mining.camp` | observed | `Dwarven Base Camp` (SkyHanni MiningApi.kt) |
| `area.mining.fossil_center` | observed | SkyHanni IslandGraphs.kt (glacite area pattern) · `Fossil Research Center` (new 2026-12-21) |
| `area.mining.mines_of_divan` | observed | SkyHanni MiningApi.kt (area.minesofdivan) · `Mines of Divan` (new 2026-12-21) |
| `tab.mining.powder` | observed | `Mithril: 99,918` and `Gemstone: 37,670` (SkyHanni HotmData.kt) |
| `tab.mining.collector` | observed | `Glacite Collector` and `Onyx Gemstone Collector` (SkyHanni TunnelsMaps.kt and MiningCommissionsBlocksColor.kt) |
| `mining.sky_mall_kind` | observed | Six mining roll categories (Skyblocker SkyMallFilter.java) |
| `tab.mining.commission` | observed | `Goblin Slayer: 40%` (Skyblocker CommsWidget.java) |
| `tab.mining.forge` | observed | `1) Refined Diamond: 2h 5m` (Skyblocker ForgeWidget.java) |
| `tab.mining.forge_free` | observed | `2) LOCKED` (Skyblocker ForgeWidget.java) |
| `mining.number` | observed | `99,918` (SkyHanni HotmData.kt) |
| `mining.duration` | observed | `30m 2s` (Skyblocker ForgeWidget.java) |
| `mining.color` | observed | `§b` (SkyHanni MiningApi.kt (legacy formatting)) |
| `menu.mining.pity` | unverified | `Pity` (no reference) |
| `mob.mining.keeper` | observed | `Keeper of Diamond` (Skyblocker MetalDetector.java) |
| `tab.mining.kings_scent` | observed | `King's Scent I` (Skyblocker WishingCompassSolver.java) |
| `menu.mining.sky_mall_bullet` | observed | `■ Gain +100⸕ Mining Speed.` (SkyHanni HotxPatterns.kt) |
| `tab.mining.ability` | unverified | `Pickobulus: 1m 2s` (no reference) |
| `menu.mining.hotm_tokens` | observed | `Token of the Mountain: 15` (SkyHanni HotmData.kt) |
| `menu.mining.hotm_spent` | unverified | `Tokens Spent: 9` (no reference) |
| `menu.mining.hotm_refund` | observed | `- 4 Token of the Mountain` (SkyHanni HotmData.kt) |
| `menu.mining.hotm_tier` | observed | `Tier 7`, the name of a tier's icon (recordings of 2026-12-30) |
| `menu.mining.hotm_tier_state` | observed | `UNLOCKED`, the last line of that icon (recordings of 2026-12-30) |
| `chat.mining.hotm_reset` | observed | `Reset your Heart of the Mountain! Your Perks and Abilities have been reset.` (SkyHanni HotmData.kt) |
| `menu.mining.hotm_level` | observed | `Level 1/50 (0 0%):skull:` (SkyHanni HotmData.kt) |
| `menu.mining.hotm_enabled` | observed | `ENABLED` (SkyHanni HotmData.kt) |
| `menu.mining.hotm_selected` | observed | `SELECTED` (SkyHanni HotmData.kt) |
| `menu.mining.hotm_disabled` | observed | `Click to select!` (SkyHanni HotmData.kt) |
| `menu.mining.hotm_locked` | observed | `Mountain!` (SkyHanni HotmData.kt) |
| `menu.mining.hotm_cost` | observed | `Cost` (SkyHanni HotmData.kt) |
| `menu.mining.hotm_price` | unverified | `1,234 Mithril Powder` (no reference) |
| `chat.mining.event_soon` | unverified | `⚑ The Goblin Raid event starts in 20 seconds!` (no reference) |
| `chat.mining.event_started` | observed | `2X POWDER STARTED!` (SkyHanni MiningEventsApi.kt) |
| `chat.mining.event_ended` | observed | `GOBLIN RAID ENDED!` (SkyHanni MiningEventsApi.kt) |
| `chat.mining.golden_goblin` | observed | `A Diamond Goblin has spawned!` (SkyHanni MiningNotifications.kt) |
| `chat.mining.fallen_star` | unverified | `✯ A Fallen Star has crashed at Royal Mines! Nearby ore and Powder drops are amplified!` (no reference) |
| `chat.mining.powder_ghast` | unverified | `Find the Powder Ghast near the Forge Basin!` (no reference) |
| `chat.mining.worm` | observed | `You hear the sound of something approaching...` (SBO PartyEventHints.kt) |
| `chat.mining.ability_used` | observed | `You used your Pickobulus Pickaxe Ability!` (SkyHanni ChatFilter.kt) |
| `chat.mining.pickobulus_none` | observed | `Your Pickobulus didn't destroy any blocks!` (SkyHanni data/MiningApi.kt, pickobulus.fail) |
| `item.mining.ability_header` | observed | `Ability: Mining Speed Boost  RIGHT CLICK` (Skyblocker ItemAbility.java and ItemUtilsTest.java, Pickobulus tool lore pending recording) |
| `chat.mining.pickobulus_result` | observed | `Your Pickobulus destroyed 140 blocks!` (SkyHanni data/MiningApi.kt, singular added locally) |
| `chat.mining.ability_ready` | observed | `Mining Speed Boost is now available!` (SkyHanni ChatFilter.kt) |
| `tab.players_header` | verified | testkit recordings/live · `Players (24)` |
| `tab.info_header` | verified | testkit recordings/live · `Info` |
| `bossbar.passive_event` | observed | SkyHanni MiningEventsApi.kt · `PASSIVE EVENT 2X POWDER RUNNING FOR 06:34` |
| `bossbar.event` | observed | SkyHanni MiningEventsApi.kt · `EVENT RAFFLE ACTIVE IN DIVAN'S GATEWAY for 01:06` |
| `tab.known_widget` | verified | Live recordings and SkyHanni TabWidget.kt, including Good to know, spawn and egg headers. Mining Event extension observed in SkyHanni MiningEventsApi.kt and Skyblocker PlayerListManager.java. |
| `tab.fire_sale.header` | verified | Live 2026-12-14, SkyHanni TabListRenderer.kt · `Fire Sales: (2)` |
| `tab.fire_sale.stock` | verified | Live 2026-12-14, Skyblocker FireSaleWidget.java · `Sled Penguin: 1256/3k` |
| `tab.fire_sale.starts` | verified for hours | Live 2026-12-17, Skyblocker FireSaleWidget.java · `Starts in: 45h` |
| `tab.fire_sale.time` | observed for hours | `45h` · Days, minutes and seconds unverified (no reference) |
| `tab.section.continuation` | observed | Skyblocker PlayerListManager.java, SkyHanni 9.8.0 ScoreboardPattern.kt eventtime · `Ends in: 5m 30s` |
| `tab.section.empty_value` | observed | SkyHanni TabWidget.kt FULL_TRAPS and MiningEventsApi.kt · `None` |
| `tab.section.never` | observed | SkyHanni TabWidget.kt ADVERTISEMENT · `Advertisement` |
| `tab.section.header_count` | observed | SkyHanni TabWidget.kt ACTIVE_EFFECTS, VISITORS, DUNGEON_PUZZLE, DRAGON · `Active Effects: (2)` |
| `tab.section.key_value` | observed | Skyblocker CommsWidget.java and ForgeWidget.java, SkyHanni HotmData.kt · `Goblin Slayer: 40%` |
| `tab.section.progress` | observed | Skyblocker CommsWidget.java and SkyHanni TabWidget.kt PEST_TRAPS · `40%` |
| `tab.section.group_profile` | observed | SkyHanni TabWidget.kt and TabWidgetDisplay.kt FULL_PROFILE_WIDGET · `Profile` |
| `tab.section.group_traps` | observed | SkyHanni TabWidget.kt and TabWidgetDisplay.kt PEST_TRAPS · `Pest Traps` |
| `tab.section.group_pet` | observed | SkyHanni TabWidget.kt and TabWidgetDisplay.kt PET_TRAINING · `Pet` |
| `tab.section.group_area` | observed | SkyHanni TabWidget.kt and TabWidgetDisplay.kt AREA, SERVER · `Area` |
| `tab.section.group_dungeon_party` | unverified | no reference (a name inside Skyblocker only) · `Dungeon Player 1` |
| `area.fishing.blazing_volcano` | OBSERVED | SkyHanni DiscordLocationKey.kt and GeyserFishing.kt, Skysoft SkyBlockLocationCatalog.kt · exact `Blazing Volcano` in the cleaned area. Fishing catalogue test, live sidebar recording pending. |
| `tab.fishing.volcano` | OBSERVED | SkyHanni TabWidget.kt VOLCANO and VolcanoExplosivityDisplay.kt confirm the header shape only. The words in `Volcano: INACTIVE` and `Volcano: ACTIVE` are our examples. |
| `tab.fishing.volcano_erupting` | UNVERIFIED | no reference · `ERUPTING`, `Eruption` are guesses pending a Crimson recording. Both Volcano keys are feature-local. Live overrides require domain catalogue registration. |
| `tab.fishing.event_ends` | verified | live recording 2026-12-17 · Skysoft SkyBlockEventState.kt, read under the tab EVENT widget · ` Ends In: 30h` |
| `tab.area` | verified | testkit recordings/live · `Area: Hub` |
| `tab.profile` | verified | testkit recordings/live · `Profile: Banana` |
| `tab.skyblock_level` | verified | testkit recordings/live · `SB Level: [302] 45/100 XP` |
| `tab.gems` | verified | testkit recordings/live · `Gems: 350` |
| `tab.fairy_souls` | verified | testkit recordings/live · `Fairy Souls: 11/267` |
| `tab.bank` | verified | testkit recordings/live · `Bank: 1.2B` |
| `menu.terminal_starts_with` | observed | Skyblocker StartsWithTerminal.java · `What starts with: 'S'?` |
| `menu.skyblock_menu` | verified | testkit recordings/live · `SkyBlock Menu` |
| `menu.chocolate_factory` | observed | Skyblocker ChocolateFactorySolver.java / SkyHanni HoppityApi.kt · `Chocolate Factory` |
| `menu.your_skills` | verified | testkit recordings/live · `Your Skills` |
| `menu.skill` | verified | testkit recordings/live · `Hunting Skill` |
| `menu.collections` | verified | testkit recordings/live · `Collections` |
| `menu.collection_category` | verified | testkit recordings/live · `Farming Collections` |
| `menu.collection` | verified | testkit recordings/live · `Carrot Collection` |
| `menu.bestiary` | verified | testkit recordings/live · `Bestiary`, plus `(1/2) Bestiary ➜ Critter Safari` (SkyHanni BestiaryApi.kt) |
| `menu.xp_tasks` | verified | testkit recordings/live · `Ways to Level Up`, `Skill Related Tasks`, `Tasks ➜ Core` |
| `menu.xp_task` | observed | SkyHanni SkyblockGuideHighlightFeature.kt · `Miscellaneous ➜ Abiphone Contac` (long titles arrive cut off) |
| `menu.catacombs_profile` | observed | Catharsis repo/guis/npc/mort/catacombs_profile/catacombs_profile.json · title only; its lore needs a recording |
| `menu.commission_milestones` | unverified | no reference · `Commission Milestones` |
| `lore.progress.task` | verified | testkit recordings/live · `▶ Anita's Shop Upgrades` |
| `lore.progress.task_xp` | verified | testkit recordings/live · `255/255 XP` |
| `lore.progress.task_total` | verified | testkit recordings/live · `Total Progress: 100%` |
| `lore.progress.task_gained` | verified | testkit recordings/live · `XP Gained from Task: 990 XP` |
| `lore.progress.task_count` | verified | testkit recordings/live · `6 Tasks` |
| `lore.progress.task_step` | verified | testkit recordings/live · `✔ SkyBlock Hub - Museum` |
| `lore.progress.task_done` | verified | testkit recordings/live · `You have completed this task!` |
| `lore.progress.task_open` | observed | SkyHanni SkyblockGuideHighlightFeature.kt · `This task can only be completed once!` |
| `lore.progress.warp` | verified | testkit recordings/live · `/warp wizard_tower` |
| `lore.progress.warp_open` | verified | testkit recordings/live · `You are here!` |
| `lore.progress.warp_locked` | verified | testkit recordings/live · `Warp not unlocked!` |
| `lore.progress.crafted_minions` | verified | testkit recordings/live · `Crafted minions: 668/798` |
| `lore.progress.minion_limit` | verified | testkit recordings/live · `Minion limit: 31/33` |
| `lore.progress.boss_next` | verified | testkit recordings/live · `Progress to Kuudra II: 14%` |
| `lore.progress.boss_bar` | verified | testkit recordings/live · `22/1k` |
| `lore.progress.boss_none` | observed | SkyHanni SkyblockGuideHighlightFeature.kt · `Kill this boss once to view collection` |
| `menu.crafted_minions` | verified | testkit recordings/live · `(1/3) Crafted Minions` |
| `menu.minion` | verified | testkit recordings/live · `Cobblestone Minion I`, `Inferno Minion 1` · SkyHanni InfernoMinionFeatures.kt |
| `menu.minion.need_more` | observed | SkyHanni MinionUpgradeHelper.kt · `You need 64 more Enchanted Cobblestone.` |
| `menu.minion.held_coins` | observed | SkyHanni MinionFeatures.kt updateCoinsPerDay and Skyblocker ChestValue.java · `Held Coins: 151,389` |
| `chat.minion.hopper_emptied` | observed | SkyHanni MinionFeatures.kt minion.chat.coin-colorless · `You received 3,520,690 coins!` |
| `menu.minion.action_time` | unverified | no reference for menu · `Time Between Actions: 14s`, `12.5s`, `1,013s` (Skysoft items.json item lore) |
| `menu.minion.fuel_speed` | observed | Skysoft items.json · `Speed multiplier: 20x` |
| `menu.minion.fuel_specialty` | observed | Skysoft items.json · `Specialty: Nether Wart` |
| `chat.items.eyedrops_empty` | observed | SkyHanni MinionFeatures.kt · `You applied the eyedrops on the minion and ran out!` |
| `menu.minion.max_storage` | unverified | no reference · `Max Storage: 1,024` |
| `chat.minion.picked_up` | observed | SkyHanni MinionFeatures.kt (minion.chat.pickup) · `You picked up a minion!`, also with more text behind it |
| `menu.crafted_minions.tier` | observed | Skyblocker profileviewer2/widgets/MinionWidget.java (rebuilds the Crafted Minions lore line "✔ Tier I" / "✖ Tier II"), SkyOcean MinionStorage.kt (counts the ✔ lines of each Crafted Minions head) (audit 2026-12-21) · `✔ Tier I`, `✖ Tier XI` |
| `tab.minions.entry` | verified | live recording 2026-12-14 · Skyblocker tabhud/widget/MinionWidget.java · `14x Gold XI [ACTIVE]`, `5x Slime XI [FULL]`, `1x Lily Pad XI [SLOW]`; `[BLOCKED]` from Skyblocker |
| `menu.minion_storage.locked` | unverified | no reference · `Locked`, `Storage Slot Locked` |
| `menu.bazaar_category` | verified | testkit recordings/live · `Bazaar ? Farming` |
| `menu.bazaar_item` | verified | testkit recordings/live · `Farming ? Wheat` |
| `menu.create_bin_auction` | observed | SkyHanni AuctionHouseCopyUnderbidPrice.kt, HideNotClickableItemsFeature.kt · `Create BIN Auction` |
| `menu.create_auction` | observed | SkyHanni HideNotClickableItemsFeature.kt · `Create Auction` |
| `menu.auction_house` | verified | testkit recordings/live · `Auction House` |
| `menu.auctions_browser` | verified | testkit recordings/live · `Auctions Browser` |
| `menu.bank` | verified | testkit recordings/live · `Personal Bank Account`, `Co-op Bank Account`. On a co-op with both, `Bank` opens first and leads to either (it is a choice, not an account, so it has no type) |
| `menu.bank_deposit` | verified | testkit recordings/live · `Bank Deposit` |
| `menu.bank_withdrawal` | verified | testkit recordings/live · `Bank Withdrawal` |
| `menu.bank_upgrades` | verified | testkit recordings/live · `Bank Account Upgrades` |
| `menu.effects` | observed | SkyHanni EffectApi.kt · `(1/2) Active Effects`, `Active Effects` |
| `menu.booster_cookie` | verified | testkit recordings/live · `Booster Cookie` |
| `menu.community_shop` | verified | testkit recordings/live · `Community Shop` |
| `menu.calendar_month` | verified | Skyblocker DateCalculatorTooltip.java and SkyHanni CalendarApi.kt · `Early Spring, Year 473` |
| `fame.projects.project` | observed | SkyHanni CityProjectFeatures.kt · first lore of slot 4, `City Project` |
| `fame.projects.open` | observed | SkyHanni CityProjectFeatures.kt · `Contribute this component!` |
| `fame.projects.ready` | observed | SkyHanni CityProjectFeatures.kt · `Click to contribute!` |
| `fame.projects.completed` | observed | SkyHanni CityProjectFeatures.kt · being built or released |
| `fame.projects.contribute` | observed | SkyHanni CityProjectFeatures.kt · `Contribute again: 1d 3h` |
| `fame.projects.time` | observed | SkyHanni CityProjectFeatures.kt · duration after the prefix |
| `fame.projects.soon` | observed | SkyHanni CityProjectFeatures.kt · `Soon!` |
| `fame.projects.bits` | observed | SkyHanni CityProjectFeatures.kt · skip Bits |
| `fame.projects.cost_header` | observed | SkyHanni LoreCostUtils.kt · `Donation Cost:` |
| `fame.projects.material` | unverified | No project recording for the cost lines or title. Check at Elizabeth. |
| `sidebar.city.fight` | observed | SkyHanni SlayerApi.kt · `Slay the boss!` |
| `menu.calendar.day` | observed | SkyHanni CalendarApi.kt · `Day 3`. The stack count as day remains UNVERIFIED. |
| `menu.calendar.timer` | observed | Skyblocker DateCalculatorTooltip.java, SkyHanni CalendarApi.kt and recorded menus · `Starts in: 44h`, `Ends in: 23h`, `All day: Traveling Zoo (40h)` |
| `menu.calendar.zoo_day` | observed | SkyHanni CalendarApi.kt · `All day: Traveling Zoo (40h)`, or without a countdown; near days as `(04h 36m 05s)`, from the festival lines of 2026-12-14 |
| `menu.calendar` | verified | testkit recordings/live · `Calendar and Events` |
| `menu.stash` | observed | Skyblocker ChestValue.java · `View Stash` |
| `menu.fast_travel` | verified | testkit recordings/live · `Fast Travel`, `Hub Warps` · Skyblocker FastTravelMenu.java |
| `menu.sack` | observed | SkyHanni SackApi.kt / SBO DianaState.kt · `Large Mining Sack`, `Sack of Sacks` |
| `menu.items.stat_total` | verified | live recording 2026-12-14 (Stats & Equipment, Your Stats Breakdown) · `Crit Damage 1,205.89%` |
| `menu.items.capped_stat` | verified | live recording 2026-12-14 (Stats & Equipment, Your Stats Breakdown) · `Fishing Speed 76`, `Sea Creature Chance 27.8%`, `Magic Find 68.9` |
| `menu.items.stats_breakdown` | verified | live recording 2026-12-14 · `Your Stats Breakdown` |
| `menu.items.sack_of_sacks` | observed | SkyHanni HideNotClickableItemsFeature.kt and SackApi.kt / SBO DianaState.kt via `menu.sack` · `Sack of Sacks` |
| `menu.items.sack_opens` | verified | live recording 2026-12-14 (every sack in the Sack of Sacks) · `Right Click to open!` |
| `autocomplete.warp` | observed | live recording 2026-12-14 · `/warp dungeon_hub` |
| `autocomplete.lock` | observed | live recording 2026-12-14 · `Click to warp!`, `Warp not unlocked!` |
| `autocomplete.player` | observed | SkyHanni AdvancedPlayerList.kt · `[123] [MVP+] Name` |
| `autocomplete.stored` | observed | SkyHanni SackApi.kt · `Stored: 1,024/20,160` |
| `autocomplete.callable` | observed | live recording 2026-12-17 · `Left-click to call!` |
| `autocomplete.friend_added` | observed | SkyHanni FriendApi.kt · `You are now friends with [MVP+] Throwpo` |
| `autocomplete.friend_removed` | observed | SkyHanni FriendApi.kt · `You removed [MVP+] Throwpo from your friends list!` |
| `autocomplete.friend_request` | observed | Skysoft ChatTabMessageRouter.kt (wording only) · `Friend request from [VIP] Name` |
| `autocomplete.friend_page` | observed | SkyHanni FriendApi.kt (reads the page by the word `Friends`) · the rest of our example is made up |
| `autocomplete.friend_name` | observed | SkyHanni FriendApi.kt, hover text · `Click here to view Throwpo's profile` |
| `autocomplete.guild_list` | observed | SkyHanni GuildApi.kt · `Guild Name: Sky Players` |
| `autocomplete.guild_row` | observed | SkyHanni GuildApi.kt (names split at `●`) · `[MVP+] Throwpo ●  Alex ●` |
| `autocomplete.guild_name` | observed | SkyHanni GuildApi.kt · `[MVP+] Throwpo` |
| `menu.hub_selector` | verified | testkit recordings/live · `SkyBlock Hub Selector` |
| `menu.hub_selector` case variant | observed | SkyHanni HubSelectorCapacityHighlight.kt · `Skyblock Hub Selector` |
| `hub.selector.players` | observed | SkyHanni HubSelectorCapacityHighlight.kt · `Players: 54/60`, `Players: 60/60` |
| `hub.selector.here` | unverified | no reference · `Already connected!` from the Hub Selector UI notes, check in `hub_occupancy` |
| `menu.slayer_rng` | verified | testkit recordings/live · `Slayer RNG Meter` |
| `menu.slayer` | verified | testkit recordings/live · `Slayer` |
| `menu.quiver` | observed | SkyHanni QuiverApi.kt · `Quiver`, `(1/2) Quiver`, `Quiver (2/2)` |
| `menu.exp_sharing` | observed | SkyHanni PetStorageExpShare.kt · `Exp Sharing` → `exp_sharing` |
| `menu.pet_sitter` | observed | Feesh GuiUtils.kt (title contains it) · Kat's menu, `Pet Sitter` → `pet_sitter` |
| `chat.items.kat_done`, `chat.items.kat_collected` | observed | Feesh InventoryItemPickupPublisher.kt · `[NPC] Kat: ✆ Hi! I've finished training your Guardian!`, `[NPC] Kat: I was able to upgrade your pet Guardian to LEGENDARY.` |
| `item.pet.kat` | verified | testkit recordings/live · `Can be upgraded at Kat in The Hub!` |
| `menu.pet.favorite` | verified | testkit recordings/live · `⭐ [Lvl 100] Mooshroom Cow` |
| `item.pet.growth_item` | observed | testkit recordings/live and Feesh FishingProfitDrops.kt · `Rare Combat Growth Boost`; the urns and all-skill boosts have no reference |
| `menu.exp_share.empty`, `.perk` | observed | SkyHanni PetStorageExpShare.kt and MayorData.kt · No pet in slot, Sharing is Caring |
| `menu.exp_share.pet`, `.skill`, `.held`, `.item`, `.equipped`, `.bonus` | observed | Marc’s Pets recordings · level, skill, skin, mount and held item |
| `menu.exp_share.auto`, `.only`, `.isle`, `.button`, `.gain`, `.deployed` | observed | Marc’s Pets recordings · Kuudra and Exp Sharing button |
| `menu.pets` | verified | testkit recordings/live · `Pets` |
| `chat.pet.autopet` | observed | Skyblocker AutopetFilterTest.java · `Autopet equipped your [Lvl 42] Rabbit! VIEW RULE` |
| `menu.autopet.title`, `.used`, `.number`, `.off`, `.when`, `.equip`, `.held`, `.edit` | verified | testkit recordings/live, 2026-12-14-menus · `Autopet`, `Rules used: 4/4`, `Autopet Rule #1`, `RULE IS DISABLED!`, `When:`, `Equip: [Lvl 100] Scatha ✦` |
| `menu.autopet.on_hook`, `.on_enter`, `.on_quest`, `.on_boss` | verified | testkit recordings/live, 2026-12-14-menus · `You throw a fishing hook.`, `You enter Glacite Tunnels.`, `You start a slayer quest.`, `Any Slayer Boss spawns.` |
| `menu.autopet.except` | observed | Skyblocker ChoosePetLevelAdder.java · `Except if:` |
| `menu.autopet.except_place` | unverified | no reference; the wiki names "Except if in" and "Except if NOT in" an island |
| `chat.pet.summon` | observed | SkyHanni CurrentPetApi.kt · `You summoned your Rabbit ✦!` |
| `chat.pet.despawn` | observed | SBO PetReader.kt · `You despawned your Rabbit!` |
| `chat.pet.item_given` | observed | SkyHanni PetStoragePatterns.kt · `Your pet is now holding Burnt Texts.` |
| `chat.pet.item_removed` | observed | SkyHanni PetStoragePatterns.kt · `You removed Quick Claw from your pet!` |
| `tab.pet.none` | observed | SBO PetReader.kt · `No pet summoned!` |
| `pet.label` | observed | SkyHanni PetStoragePatterns.kt · `[Lvl 100] Ghoul`, `⭐ [Lvl 100] Ender Dragon` (a favourite in the Pets menu) |
| `pet.xp` | observed | SkyHanni PetStoragePatterns.kt · `2,877.5/9.7k XP (29.7%)`, `303.5/670` |
| `pet.progress` | observed | SkyHanni PetStoragePatterns.kt · `Progress to Level 8: 45.3%` |
| `pet.max` | observed | SkyHanni PetStoragePatterns.kt · `MAX LEVEL` |
| `menu.pet.active` | observed | SBO PetReader.kt · `Click to despawn!` |
| `pet.item` | observed | SkyHanni PetStoragePatterns.kt · `Held Item: Exp Share` |
| `pet.rarity` | unverified | no reference (seen in the Auctions Browser) · `LEGENDARY PET` |
| `menu.wardrobe` | verified | live/2026-12-14-guide-1.jsonl · `(1/3) Armor Sets`, `(3/3) Armor Sets` |
| `menu.accessory_bag` | verified | testkit recordings/live · `(1/6) Accessory Bag` |
| `menu.your_bags` | observed | SkyHanni MaxwellApi.kt · `Your Bags` |
| `menu.thaumaturgy` | observed | SkyHanni MaxwellApi.kt · `Accessory Bag Thaumaturgy`, `(1/2) Accessory Bag Thaumaturgy` |
| `menu.stats_tuning` | observed | SkyHanni MaxwellApi.kt · `Stats Tuning` |
| `menu.equipment_and_stats` | verified | testkit recordings/live · `(1/2) Equipment Sets`, `Stats & Equipment`, `Your Equipment` · SBO EquipmentReader.kt |
| `menu.profile_management` | verified | testkit recordings/live · `Profile Management` |
| `menu.skyblock_leveling` | verified | testkit recordings/live · `SkyBlock Leveling` |
| `menu.items.museum_page_title` | observed prefix | SkyHanni EstimatedItemValue.kt, SkyOcean MuseumDonationHelper.kt · `Museum ➜ Weapons`, `(2/5) Museum ➜ Armor Sets`, `Museum Rarities`. Page syntax needs confirmation. |
| `menu.items.museum_confirm_title` | observed | Skyblocker MuseumItemCache.java · `Confirm Donation` |
| `menu.items.museum_items_donated` | observed percentage, verified fraction | SkyHanni MuseumCategoryHighlighter.kt · `Items Donated: 100%`, 2026-12-14_09-51-05 · `Items Donated: 12/647` |
| `menu.items.museum_special_donated` | verified | 2026-12-14_09-51-05, another player's profile · `Special Items Donated: 1` |
| `menu.items.museum_slot_name` | observed marks | SkyOcean MuseumRepoData.kt prefixRegex · `✖` or `✔` before the name |
| `menu.items.museum_set_name` | observed | SkyOcean MuseumRepoData.kt armorNames, Skyblocker MuseumUtils.java · `Necron's Armor`, `Salmon Armor`, `Vanquisher Set`, `Prospector's Outfit` |
| `menu.items.museum_rewards_name` | observed | SkyHanni BitsApi.kt · `Museum Rewards` |
| `menu.items.museum_milestone` | observed | SkyHanni BitsApi.kt · `Milestone: 11/30` and `Milestone: 20/40` |
| `menu.items.museum_task_title` | verified | 2026-12-14_09-51-05 · `Tasks ➜ Core` |
| `menu.items.museum_task_name` | verified | 2026-12-14_09-51-05 · `Museum Donations` |
| `menu.items.museum_xp_task` | verified | 2026-12-14_09-51-05 · `Total Progress: 54.5%`, `2,016/3,698 XP` |
| `menu.items.museum_armor_set` | observed | SkyHanni EstimatedItemValue.kt · lore containing `Armor Set` |
| `menu.museum` | verified | testkit recordings/live · `Your Museum` |
| `menu.fairy_souls` | verified | testkit recordings/live · `Fairy Souls Guide` |
| `menu.enchant_item` | verified | testkit recordings/live · `Enchant Item` |
| `menu.anvil` | verified | testkit recordings/live · `Anvil` |
| `menu.brewing_stand` | observed | SkyHanni BrewingStandOverlay.kt · `Brewing Stand` |
| `menu.npc_shop` | observed | Skyblocker ItemProtection.java · Container button or lore, e.g. `Sell Item`, `Sell Inventory`, `Click to buyback!` |
| `menu.sell_all` | observed | Skyblocker ItemProtection.java · `Sell Inventory`, `Sell All` |
| `menu.salvage` | observed | SkyHanni HideNotClickableItemsFeature.kt / Skyblocker SalvageHelper.java · `Salvage Items` |
| `menu.craft_item` | observed | SkyHanni QuickCraftFeatures.kt · `Craft Item`. Record suggestion slots 16, 25 and 34. |
| `menu.quick_crafting` | observed | SkyHanni QuickCraftFeatures.kt · `Quick Crafting`. In both menus verify SkyBlock IDs (otherwise price by name only) and whether icon counts equal output quantities. |
| `menu.quick_craft_click` | observed | SkyHanni QuickCraftFeatures.kt · `Click to craft!` in lore, also accepts Ctrl or Cmd prefixes. |
| `menu.quick_craft_empty` | observed | SkyHanni QuickCraftFeatures.kt · `Quick Crafting Slot` placeholder name. |
| `menu.salvage_button` | observed | live recording 2026-12-29 · `Salvage Items`, `Confirm Salvage` |
| `menu.player_trade` | observed | SkyHanni TradeValue.kt · `You       Player` (multiple spaces), `Trading with Player` |
| `menu.protection_excluded` | unverified | no reference · `Rift Shop`, `Garden Visitor`. The Rift island is also excluded. |
| `menu.visitor_offer_button` | observed | SkyHanni VisitorRewardWarning.kt, VisitorListener.kt · `Accept Offer`, `Refuse Offer` |
| `menu.croesus` | verified | testkit recordings/live · SkyHanni CroesusChestTracker.kt · `Croesus` (plain title only). The prefix in `(1/3) Croesus` is observed. |
| `menu.vesuvius` | observed | Skyblocker CroesusHelper.java · `Vesuvius`, `(2/2) Vesuvius` |
| `menu.dungeon_rewards` | observed | SkyHanni InstanceChestAPI.kt · `Catacombs - Floor VII`, `Master Catacombs - Floor VII` |
| `chat.foraging.contest_bracket` | observed | SkyHanni CompactStarlynSisters.kt and Feesh FishingProfitTracker.kt |
| `chat.foraging.contest_points` | observed | SkyHanni CompactStarlynSisters.kt |
| `chat.foraging.contest_best` | observed | SkyHanni CompactStarlynSisters.kt |
| `chat.foraging.contest_previous` | observed | SkyHanni CompactStarlynSisters.kt |
| `chat.foraging.contest_place` | observed | SkyHanni CompactStarlynSisters.kt |
| `chat.foraging.contest_collection` | observed | SkyHanni CompactStarlynSisters.kt |
| `chat.foraging.contest_sweep` | observed | SkyHanni CompactStarlynSisters.kt |
| `chat.foraging.contest_record` | observed | SkyHanni CompactStarlynSisters.kt |
| `chat.foraging.contest_keep` | observed | SkyHanni CompactStarlynSisters.kt |
| `sidebar.foraging.contest` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt, agathas-contest and miriasContestPattern |
| `tab.foraging.contest` | observed | SkyHanni TabWidget.kt, headings only |
| `chat.dungeon.countdown` | observed | SkyHanni DungeonCopilot.kt · One-minute countdown, optional rank before the player. |
| `chat.dungeon.ready` | observed | SkyHanni DungeonCopilot.kt · `[VIP] Player2 is now ready!` captures `player` without the rank. |
| `chat.dungeon.wither_door_open` | observed | Skyblocker DungeonManager.java · `[MVP+] Player1 opened a WITHER door!` or `Player2 opened a WITHER door!` gives the opener in `player`. |
| `chat.dungeon.prince_killed` | observed | Skyblocker DungeonScore.java · `A Prince falls. +1 Bonus Score`. Record floor availability. |
| `chat.dungeon.bat_killed` | observed | Skyblocker DungeonScore.java · `A Bat has been slain. +1 Bonus Score`. Check whether both Prince and Bat appear on every floor. |
| `chat.dungeon.mimic_hypixel` | unverified | `Mimic Killed!` without a channel prefix. Check whether Hypixel announces this at all. |
| `chat.dungeon.party_bonus` | observed | Skyblocker DungeonScore.java · `Party > [MVP+] Player1: Mimic dead!`, `Party > Player2: Bat Killed!`. Capture ranked and unranked senders and Prince calls. |
| `chat.dungeon.boss_death` | observed | SkyHanni damageindicator/MobFinder.kt (handleChat) · Record Bonzo, Scarf, Professor and Sadan dialogue timing against reward chests. |
| `chat.dungeon.weirdos.npc` | observed | Skyblocker ThreeWeirdos.java · Capture all three speakers and complete sentences, including punctuation. |
| `chat.dungeon.weirdos.solved` | observed | SkyHanni DungeonChatFilter.kt · Player and NPC in the “wasn't fooled” message. · Confirm player and NPC in the “wasn't fooled” message. |
| `chat.dungeon.weirdos.failed` | observed | Odin PuzzleSolvers.kt (any puzzle fail) · Confirm “was fooled” and whether the NPC identifies the opened chest. |
| `chat.dungeon.weirdos.clause.self_holds` | unverified | no reference (clauses; Skyblocker and Odin read whole sentences) · `My chest has it` |
| `chat.dungeon.weirdos.clause.self_not` | unverified | no reference (clauses; Skyblocker and Odin read whole sentences) · `It isn't in my chest` |
| `chat.dungeon.weirdos.clause.other_holds` | unverified | no reference (clauses; Skyblocker and Odin read whole sentences) · `Mira has it in her chest` |
| `chat.dungeon.weirdos.clause.other_not` | unverified | no reference (clauses; Skyblocker and Odin read whole sentences) · `It is not in Mira's chest` |
| `chat.dungeon.weirdos.clause.none_hold` | unverified | no reference (clauses; Skyblocker and Odin read whole sentences) · `None of our chests have it` |
| `chat.dungeon.weirdos.clause.other_truthful` | unverified | no reference · `Mira is truthful` |
| `chat.dungeon.weirdos.clause.other_lying` | unverified | no reference · `Mira lies` |
| `chat.dungeon.weirdos.clause.both_truthful` | unverified | no reference (clauses; Skyblocker and Odin read whole sentences) · `Both of them tell the truth` |
| `chat.dungeon.weirdos.clause.all_truthful` | unverified | no reference (clauses; Skyblocker and Odin read whole sentences) · `All of us are truthful` |
| `chat.dungeon.weirdos.clause.some_liar` | unverified | no reference (clauses; Skyblocker and Odin read whole sentences) · `At least one of them lies` |
| `chat.dungeon.weirdos.clause.one_truthful` | unverified | no reference · `One of us is truthful` |
| `chat.dungeon.weirdos.clause.self_truthful` | unverified | no reference (clauses; Skyblocker and Odin read whole sentences) · `I am truthful` |
| `mob.dungeon.puzzle_blaze` | observed | Skyblocker DungeonBlaze.java · Stripped name `Blaze`. Check the level, health and glyph on the original tag. · Synthetic stripped name `Blaze`. Check the level, health and glyph on the original tag. |
| `tab.dungeon.blaze_puzzle` | observed | Odin DungeonEnums.kt (Puzzle), DungeonListener.kt (audit 2026-12-21) · `Higher Or Lower` (tab Puzzles widget) |
| `mob.dungeon.mimic` | unverified | Record the dying mob's name tag on F6/F7/M6/M7 to check for the exact name `Mimic`. |
| `menu.kuudra_rewards` | observed | SkyHanni InstanceChestAPI.kt · `Kuudra - Infernal Tier` |
| `chat.dungeon.start`, `blood_open`, `blood_done` | unverified | Mort's map or Orb instructions, `The BLOOD DOOR has been opened!` or Watcher greeting, then `You have proven yourself. You may pass.` |
| `chat.dungeon.boss_entry`, `chat.dungeon.phase.*` | unverified | First boss dialogue on floors 1–7. Phase keys cover bonzo, scarf, guardians, professor, terracottas, giants, maxor, storm, terminals, goldor and necron. Examples include `[BOSS] Sadan: ENOUGH!` and `The Core entrance is opening!` |
| `chat.dungeon.run_end`, `chat.dungeon.team_score` | unverified | ` ☠ Defeated Necron in 6m 23s`, `Team Score: 300 (S+)`. Check order against the final sidebar time. |
| `menu.croesus.*` (feature lore) | unverified | `No chests opened yet!`, `Infernal Tier`, `Chests expire in 1d 4h`, `Wither Essence x20`. See [Dungeons](dungeons.md#croesus-dungeonscroesus-216) |
| `menu.party_finder` | verified | testkit recordings/live · `Party Finder` |
| `menu.contacts` | verified | testkit recordings/live · `(1/4) Abiphone Flip+: Clockwork` |
| `menu.composter` | verified | testkit recordings/live · `Composter` |
| `menu.composter_upgrades` | verified | testkit recordings/live · `Composter Upgrades` |
| `menu.garden_upgrades` | verified | testkit recordings/live · `Garden Upgrades` |
| `menu.crop_milestones` | observed | SkyHanni GardenCropMilestoneInventory.kt · `Crop Milestones` |
| `menu.heart_of_the_forest` | verified | testkit recordings/live · `Heart of the Forest` |
| `menu.heart_of_the_mountain` | observed | `Heart of the Mountain` (SkyHanni HotmData.kt (inventory)) |
| `menu.lift` | observed | `Lift` (SkyHanni DeepCavernsGuide.kt) |
| `menu.storage_chest` | observed | SkyHanni PageScrolling.kt · `Chest`, `Large Chest` (storage checks only) |
| `menu.ender_chest` | observed | SkyHanni StorageApi.kt · `Ender Chest`, `Ender Chest (1/9)` |
| `menu.backpack` | observed | SkyHanni StorageApi.kt, ChestValue.kt (`Small Backpack ✦ (Slot #9)`) · `Jumbo Backpack (Slot #2)` after colour removal |
| `menu.melody` | verified | testkit recordings/live · `Melody ♫` |
| `menu.harp` | observed | SkyHanni HarpFeatures.kt harp.inventory · `Harp - Amazing Grace`, live recording `Harp - Hymn to the Joy`. Excludes `Harpy ➜ Instant Buy`. Slots 37–43 UNVERIFIED. |
| `menu.loadouts` | verified | testkit recordings/live · `(1/3) Loadouts`, `(1/3) Loadout` · SBO LoadoutKeybinds.kt |
| `menu.confirm` | verified | testkit recordings/live · `Confirm` |
| `chat.profile.joined` | verified | testkit recordings/live · `You are playing on profile: Banana` |
| `chat.current_channel.switched` | observed | SkyHanni CurrentChatDisplay.kt · `You are now in the SKYBLOCK CO-OP channel`. Capture All, Party, Guild, Officer and co-op, including after tab clicks. Check persistence across relogs. |
| `chat.current_channel.moved_all` | observed | SkyHanni CurrentChatDisplay.kt · `You are not in a party and were moved to the ALL channel.` or `The conversation you were in expired and you have been moved back to the ALL channel.` |
| `chat.current_channel.private_open` | observed | SkyHanni CurrentChatDisplay.kt · `Opened a chat conversation with [VIP] Alex for the next 5 minutes. Use /chat a to leave` with and without rank |
| `chat.current_channel.already` | unverified | `You're already in this channel!` |
| `chat.current_channel.dm` | observed | SkyHanni PlayerChatManager.kt · `From [VIP] Alex: hello`, `To Alex: hi`. Time expiry after an outgoing message to check the assumed refresh. |
| `chat.current_channel.party_gone` | observed | SkyHanni PartyApi.kt · `You left the party.`, `The party was disbanded by Alex.`, `You have been kicked from the party by Alex.`, `You are not currently in a party.` |
| `chat.current_channel.party_joined` | observed | SkyHanni PartyApi.kt · `You have joined [VIP] Alex's party!`, `Alex joined the party.` |
| `tab.current_channel.party_size` | observed | SkyHanni TabWidget.kt · `Party (3)`, `Party: (0)`. Check whether zero is displayed or the widget disappears. |
| `chat.profile.id` | verified | testkit recordings/live · `Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16` |
| `chat.format.prefix` | observed | SkyOcean StylizedChatPrefixes.kt, SkyHanni PlayerChatManager.kt and live Guild, Friend and NPC lines · `Party > nea89o: peee`, `Friend > Name joined.`, `[NPC] Bazaar Agent: Hello!` |
| `chat.channel.party` | observed | SkyHanni PlayerChatManager.kt · `Party > [MVP+] Name: hi` (also `Party > Name ✦: text`); Odin ChatCommands.kt · faction badges `Party > [MVP+] Name ቾ: !warp`, `⚒` |
| `chat.channel.coop` | observed | SkyHanni PlayerChatManager.kt, SBO PartyCommandsTest.kt · `Co-op > [VIP] Name: hallo`, `Co-op > ♲ [MVP+] Name: !since chim` |
| `chat.channel.guild` | observed | SkyHanni PlayerChatManager.kt · `Guild > [MVP+] Name [Em]: text`, `Guild > ⚔ [MVP++] Name: !warp` |
| `chat.channel.officer` | observed | SkyHanni VanquisherWaypointShare.kt · `Officer > [MVP+] Name [Officer]: text` |
| `chat.channel.private_from` | observed | SkyHanni PlayerChatManager.kt · `From [MVP+] Name: Boop!` |
| `chat.channel.private_to` | observed | SkyHanni PlayerChatManager.kt · `To [MVP+] Name: danke` |
| `chat.channel.public` | observed | SkyHanni PlayerChatManager.kt · `[264] [MVP+] Name: text`, `[12] Name: hello`, `Name: text`, Odin TemporaryWaypoints.kt · `[271] Name ቾ: hi` |
| `chat.channel.speaker` | observed | SkyHanni DungeonChatFilter.kt, PhantomleafSolver.kt, HideyhoFinder.kt, Skyblocker Trivia.java · `[BOSS]`, `[MOB]`, `[CROP]` and `[STATUE]` lines (shown under System) |
| `chat.channel.npc` | observed | SkyHanni CrystalNucleusChatFilter.kt · `[NPC] Jacob: Welcome to the Garden!`, `[NPC] Bazaar Agent: Hello!` (its own kind for the NPC dialogue box, #179; shown under System) |
| `chat.phone.ring` | observed | SkyHanni AbiphoneFeatures.kt · `✆ RING... RING... [PICK UP]`; what the caller says then opens the NPC dialogue box |
| `chat.keep.party_invite` | observed | SkyHanni AcceptLastPartyInvite.kt · `[MVP+] Name has invited you to join their party!` |
| `chat.keep.trade_request` | unverified | no reference · `[VIP] Name has sent you a trade request. Click here to accept!` |
| `chat.keep.friend_request` | observed | Skysoft ChatTabMessageRouter.kt (wording only) · `Friend request from [VIP] Name` |
| `chat.keep.guild_invite` | observed | Skysoft ChatTabMessageRouter.kt (wording only) · `Name has invited you to join their guild!` |
| `chat.keep.rare_drop` | observed | SkyHanni RareDropMessages.kt · `RARE DROP! Enchanted Bone`, `PET DROP! Enderman` |
| `chat.keep.warning` | unverified | no reference · `☠ You died!`, `WARNING: Your inventory is full!`, `[Important] This server will restart soon: Scheduled Reboot` |
| `chat.fold.separators` | verified | testkit recordings/live; SkyHanni ChatFilter.kt · a line of 8 or more `-`, `▬`, `=` (Hypixel's struck-through rule), or an empty line |
| `chat.fold.lobby` | verified | testkit recordings/live; SkyHanni ChatFilter.kt · `[MVP+] Name joined the lobby!`, `Sending to server mini123A...`, `[WATCHDOG ANNOUNCEMENT]` |
| `chat.fold.ability` | observed | Skyblocker AbilityFilterTest.java / SkyHanni ChatFilter.kt · `This ability is on cooldown for 3s.`, `+5 Kill Combo +3% ✯ Magic Find` |
| `chat.fold.ads` | verified | testkit recordings/live; Skyblocker AdFilter.java · in public chat only: `visit me`, `/visit Name`, `lowballing`, `selling` |
| `chat.fold.sky_mall` | verified | testkit recordings/live; Skyblocker SkyMallFilterTest.java · `New day! Your Sky Mall buff changed!`, `New day! Your Lottery buff changed!` (live) |
| `chat.fold.sacks` | verified | testkit recordings/live · `[Sacks] +1 item. (Last 20s.)` (live), `[Sacks] +12 items, -3 items. (Last 30s.)` |
| `chat.sacks.summary` | observed | SBO Pickuplog.kt, Skyblocker SackMessagePrice.java, SkyHanni SackApi.kt · `[Sacks] +12 items, -3 items. (Last 30s.)` with added and removed counts · matched · Retained and tested |
| `chat.sacks.hover_header` | observed | Skyblocker SackMessagePrice.java · `Added items:`, `Removed items:` |
| `chat.sacks.hover_row` | observed | SkyHanni SackApi.kt · ` +1,200 Enchanted Diamond (Mining Sack)` · fixed · Keep parenthesized item names separate from the last sack field |
| `chat.sacks.hover_more` | observed | SkyHanni SackApi.kt · `and 2 other items` |
| `chat.fold.travel` | verified | testkit recordings/live; SkyHanni ChatFilter.kt · `Warping you to the Garden...`, `This menu has been throttled! Please slow down...` (seen live), spawn-point and visit notes |
| `chat.fold.presence` | verified | testkit recordings/live; SkyHanni ChatFilter.kt · `Friend > Name joined.`, `Guild > Name left.`, `You earned 12 GEXP + 6 Event EXP from playing SkyBlock!` (seen live) |
| `chat.fishing.loot` | observed | SkyHanni FishingProfitTracker.kt, ChatFilter.kt, RareDropMessages.kt, AttributeShardsData.kt · `GOOD CATCH! You found a Fish Bait.`, U+E025 coin, pet and shard catches; `You caught x4 Carrot King Shards!` from Feesh ShardsCaughtPublisher.kt · `You caught a Raw Fish!`, `GOOD CATCH! You caught 4x Enchanted Raw Fish!`, `GREAT CATCH! You caught 133,431 Coins!` |
| `actionbar.health` | verified | testkit recordings/live · `5,580/5,205\ue010` (health and maximum, with Hypixel's glyph) |
| `actionbar.defense` | verified | testkit recordings/live · `924\ue008` |
| `actionbar.rift_time` | observed | Skyblocker StatusBarTracker.java, StatusBarTrackerTest.java · `7m32s\ue020 Left`, `45s\ue020 Left`, `7m 32sф Left`, `12m 0sф`. Record glyphs, spacing, suffix, times above an hour, paused colour and visibility, Gunther's race, Colosseum and paused drain rates, and feature activation on `rift`. |
| `chat.rift.collapsing` | unverified | no reference — `THE RIFT IS COLLAPSING` (check wording and punctuation near ten seconds) |
| `actionbar.mana` | verified | testkit recordings/live · `747/747\ue003 400\ue017` (mana, maximum, overflow) |
| `actionbar.armor_stack` | observed | SkyHanni ArmorStackDisplay.kt · `10ᝐ` |
| `actionbar.ragnarock` | observed | SkyHanni ItemAbilityCooldown.kt · `CASTING IN 3s`, `CASTING`, `CANCELLED` (posts `RagnarockCast` on change) |
| `chat.world.rift_race_start` | observed | SkyHanni RiftGunthersRace.kt · full Rift Racing start message. |
| `chat.world.rift_race_finish` | observed | SkyHanni RiftGunthersRace.kt · finish time with optional PERSONAL BEST. |
| `chat.world.rift_race_cancel` | observed | SkyHanni RiftGunthersRace.kt · plain cancellation, timeout or area exit. |
| `sidebar.world.rift_race_area` | observed | SkyHanni RiftApi.kt inWestVillage · West Village or Infested House on `rift` (`the_rift`). |
| `actionbar.race` | observed | SkyHanni DungeonsRaceGuide.kt · `PRECURSOR RUINS RACE 00:05.443` sets `skyblock.race` and `skyblock.race_millis` until three missed bars or leaving SkyBlock. No reference reads Dungeon Hub race finish or cancel lines. |
| `actionbar.rift_combo` | observed | SkyHanni SunGeckoHelper.kt · Two groups of five squares around the multiplier. Each reading posts `ComboBar` including repeats. Filled counts black squares of any colour. Green counts §a squares, or −1 without colours. Its timing meaning is inferred. |
| `actionbar.room_secrets` | observed | Skyblocker Room.java, Odin ActionBarListener.kt, NoammAddons ActionBarParser.kt · `6/10 Secrets` posts `SecretsShown`, every bar, and sets `skyblock.room_secrets_found` and `skyblock.room_secrets_total` until three bars without it. Just after a door it may still be the last room's |
| `actionbar.treasure_distance` | observed | SkyHanni MetalDetectorSolver.kt · `TREASURE: 79.2m`, `TREASURE: 5m` (every segment, including repeats) |
| `actionbar.drill_fuel` | observed | SkyblockTweaks ActionBarTransformer.java · `2,345/10k Drill Fuel`. Only to leave it out of the line above the hotbar |
| `actionbar.ability_used` | observed | Skyblocker StatusBarTracker.java, StatusBarTrackerTest.java · `-24 Mana (Instant Transmission)`, `-300 Mana (Wither Impact)`. Check U+E003 after or instead of Mana. One event per distinct consecutive segment |
| `actionbar.gain` | verified | testkit recordings/live · `+12 Undead Essence`, `+3 Wither Essence`. Left out of the line above the hotbar |
| `actionbar.bare_stat` | unverified | no reference. A number with only one of Hypixel's icon glyphs behind it, `10` and a glyph (screenshot of 2026-12-30, which may also be `10ᝐ`). Left out of the line above the hotbar |
| `cooldowns.lore_ability` | observed | `Ability: Instant Transmission  RIGHT CLICK`, `⦾ Item Ability: Ether Transmission  SNEAK RIGHT CLICK` · Skyblocker ItemAbility.java |
| `cooldowns.lore_mana` | observed | `Mana Cost: 20` · Skyblocker ItemAbility.java, live recording 2026-12-17 |
| `cooldowns.lore_cooldown` | observed | `Cooldown: 3s`, `Cooldown: 0.5s` · Skyblocker ItemAbility.java |
| `cooldowns.on_cooldown` | observed | `This ability is on cooldown for 4s.` · Skyblocker AbilityFilter.java |
| `cooldowns.charge` | observed | `No more charges, next one in 1.5s!` · Skyblocker AbilityFilter.java |
| `actionbar.skill_xp` | verified | testkit recordings/live · `+14.9 Combat (720,909,385/0)`, `+12.5 Farming (1,234.5/50,000)`, `+3 Mining (45.2%)` |
| `mob.name` | observed | SkyHanni MobFilter.kt, MobFinder.kt, Feesh EntityUtils.kt, SBO OverlayExamples.kt · `[Lv90] Zombie 2,000/2,000❤`, `☠ Voidgloom Seraph 15M❤` · fixed · Separate tiers, hit shields, frames, bars and health. The Demonlord's demons are in circled letters (`ⓆⓊⒶⓏⒾⒾ`). Ignore the F5 intro label |
| `mob.spawned_by` | observed | SkyHanni MobFilter.kt · `Spawned by: Player` · `Ernor's SLAYER BOSS`, `cutelybarks' SLAYER BOSS`, legacy `Spawned by: Me` · fixed · Read possessive owner tags, including names ending in s |
| `world.fishing.bite_marker` | observed | SkyHanni FishingHookDisplay.kt · `!!!`, `1.2`, `0.5` |
| `world.deployable.timer` | observed | SkyHanni Deployable.kt, Feesh DeployablesTimer.kt, live capture 2026-12-17 · `Radiant 32s`, `Mana Flux 60s`, `Umberella 298s`, `Black Hole 179s`, and `Black Hole` alone in its first second |
| `world.deployable.owner` | observed | Feesh DeployablesTimer.kt, live capture 2026-12-17 · `Spawned by: Alex` · Black Hole only, half a block under its timer |
| `chat.deployable.refused` | observed | Skyblocker AbilityFilter.java, SkyHanni DungeonChatFilter.kt · `This ability is on cooldown for 3s.` · not seen for a deployable |

Metal Detector (#264) needs a live recording to verify both lines including glyphs and spacing,
the Mines of Divan area text, Keeper names and positions from `Mobs`, and distance geometry
(feet or eyes, corner or centre, one block above the chest). Check server lag against the
0.2-block stillness window over ten ticks.

### Sea creature species (#276)

The [creature catalogue](../features/fishing/src/main/resources/data/fishing/sea_creatures.csv)
retains earlier [wiki](game/fishing-foraging-hunting.md) variants alongside the reference lines.
Confidence applies to the example shown. Legacy alternatives and the inline Double Hook prefix
still need a recording. Session totals and species share the same one-second pairing window.
Common catch groups have eight messages each, including alternate spellings.
The same names are used for parsed mob tags (Skyblocker SeaCreatureTracker.java).
Rare alerts use the same messages under `chat.fishing.<species>` without the species segment.

| Key | Confidence | Source | Example |
| --- | --- | --- | --- |
| `chat.fishing.double_hook` | observed | SkyHanni SeaCreatureManager.kt, Skyblocker SeaCreatureTracker.java | `It's a Double Hook! Woot woot!`, `Double Hook!` |
| `chat.fishing.double_hook_alt` | unverified | no reference | `Woah! A Double Hook!` |
| `chat.fishing.cocooned` | observed | Feesh SeaCreaturesCocoonPublisher.kt, SkyHanni CocoonAPI.kt | `CAUGHT! You cocooned a Lord Jawbus!` |
| `nametag.fishing.tadgang` | observed | Feesh HideTadgangNametags.kt (checks `[Lv1]` and `Tadgang` only) | `[Lv1] Tadgang 100/100❤` |
| `chat.fishing.trophy_fish` | observed | SkyHanni TrophyFishMessages.kt | U+E02A then `TROPHY FISH! You caught Lavahorse SILVER!` |
| `chat.fishing.common_catch_1` | observed | Skyblocker SeaCreature.java | `A Squid appeared.` |
| `chat.fishing.common_catch_2` | observed | Skyblocker SeaCreature.java | `Gross! A Sea Leech!` |
| `chat.fishing.common_catch_3` | observed | Skyblocker SeaCreature.java | `A Lava Flame flies out from beneath the lava.` |
| `chat.fishing.common_catch_4` | observed | Skyblocker SeaCreature.java | `You spot a fin as blue as the water it came from, it's a Blue Shark.` |
| `chat.fishing.common_catch_5` | observed | Skyblocker SeaCreature.java | `An Oasis Rabbit appears from the water.` |
| `chat.fishing.common_catch_6` | observed | Skyblocker SeaCreature.java | `Frozen Steve fell into the pond long ago, never to resurface...until now!` |
| `chat.fishing.common_catch_7` | observed | Skyblocker SeaCreature.java | `The Trash Gobbler is hungry for you!` |
| `chat.fishing.common_catch_8` | observed | Skyblocker SeaCreature.java | `Smells of burning. Must be a Fried Chicken.` |
| `chat.fishing.common_catch_9` | observed | Skyblocker SeaCreature.java | `An inquisitive Atoll Croaker takes the bait!` |
| `chat.fishing.common_catch_10` | observed | Skyblocker SeaCreature.java | `You feel a burning sensation as you reel in a Volcanic Snail!` |
| `chat.fishing.water_hydra` | observed | Skyblocker SeaCreature.java | `The Water Hydra has come to test your strength.` |
| `chat.fishing.great_white_shark` | observed | Skyblocker SeaCreature.java | `Hide no longer, a Great White Shark has tracked your scent and thirsts for your blood!` |
| `chat.fishing.phantom_fisher` | observed | Skyblocker SeaCreature.java | `The spirit of a long lost Phantom Fisher has come to haunt you.` |
| `chat.fishing.grim_reaper` | observed | Skyblocker SeaCreature.java | `This can't be! The manifestation of death himself!` |
| `chat.fishing.yeti` | observed | Skyblocker SeaCreature.java | `What is this creature!?` |
| `chat.fishing.reindrake` | observed | Skyblocker SeaCreature.java | `A Reindrake forms from the depths.` |
| `chat.fishing.thunder` | observed | Skyblocker SeaCreature.java | `You hear a massive rumble as Thunder emerges.` |
| `chat.fishing.lord_jawbus` | observed | Skyblocker SeaCreature.java | `You have angered a legendary creature... Lord Jawbus has arrived.` |
| `chat.fishing.plhlegblast` | observed | Skyblocker SeaCreature.java | `WOAH! A Plhlegblast appeared.` |
| `chat.fishing.ragnarok` | observed | Skyblocker SeaCreature.java | `The sky darkens and the air thickens. The end times are upon us: Ragnarok is here.` |
| `chat.fishing.abyssal_miner` | observed | Skyblocker SeaCreature.java | `An Abyssal Miner breaks out of the water!` |
| `chat.fishing.fiery_scuttler` | observed | Skyblocker SeaCreature.java | `A Fiery Scuttler inconspicuously waddles up to you, friends in tow.` |
| `chat.fishing.alligator` | observed | Skyblocker SeaCreature.java | `A long snout breaks the surface of the water. It's an Alligator!` |
| `chat.fishing.titanoboa` | observed | Skyblocker SeaCreature.java | `A massive Titanoboa surfaces. It's body stretches as far as the eye can see.` |
| `chat.fishing.blue_ringed_octopus` | observed | Skyblocker SeaCreature.java | `A garish set of tentacles arise. It's a Blue Ringed Octopus!` |
| `chat.fishing.wiki_tiki` | observed | Skyblocker SeaCreature.java | `The water bubbles and froths. A massive form emerges- you have disturbed the Wiki Tiki! You shall pay the price.` |
| `chat.fishing.loch_emperor` | observed | Skyblocker SeaCreature.java | `The Loch Emperor arises from the depths.` |
| `chat.fishing.nessie` | observed | Skyblocker SeaCreature.java | `You've caused a disturbance in the loch. Could it be... Nessie?` |
| `chat.fishing.puddle_jumper` | observed | Skyblocker SeaCreature.java | `A Puddle Jumper is preparing for liftoff—cast your rod into it and hold on tight!` |
| `chat.fishing.frog_prince` | observed | Skyblocker SeaCreature.java | `Bow down before the Frog Prince... or pay the hefty price!` |
| `chat.fishing.silkbreeze` | observed | Skyblocker SeaCreature.java | `Something zips through the air - it's a Silkbreeze!` |
| `chat.fishing.giant_isopod` | observed | Skyblocker SeaCreature.java | `A Giant Isopod was dredged up from the depths!` |
| `chat.fishing.sea_emperor` | unverified | no reference | `The Sea Emperor arises from the depths.` |
| `chat.fishing.species.squid` | observed | Skyblocker SeaCreature.java | `A Squid appeared.` |
| `chat.fishing.species.sea_walker` | observed | Skyblocker SeaCreature.java | `You caught a Sea Walker.` |
| `chat.fishing.species.sea_guardian` | unverified | no reference | `You stumbled upon a Sea Guardian.` |
| `chat.fishing.species.sea_witch` | observed | Skyblocker SeaCreature.java | `It looks like you've disrupted the Sea Witch's brewing session. Watch out, she's furious!` |
| `chat.fishing.species.sea_archer` | observed | Skyblocker SeaCreature.java | `You reeled in a Sea Archer.` |
| `chat.fishing.species.rider_of_the_deep` | observed | Skyblocker SeaCreature.java | `The Rider of the Deep has emerged.` |
| `chat.fishing.species.catfish` | observed | Skyblocker SeaCreature.java | `Huh? A Catfish!` |
| `chat.fishing.species.carrot_king` | observed | Skyblocker SeaCreature.java | `Is this even a fish? It's the Carrot King!` |
| `chat.fishing.species.sea_leech` | observed | Skyblocker SeaCreature.java | `Gross! A Sea Leech!` |
| `chat.fishing.species.guardian_defender` | observed | Skyblocker SeaCreature.java | `You've discovered a Guardian Defender of the sea.` |
| `chat.fishing.species.deep_sea_protector` | observed | Skyblocker SeaCreature.java | `You have awoken the Deep Sea Protector, prepare for a battle!` |
| `chat.fishing.species.night_squid` | unverified | no reference | `A Night Squid appeared.` |
| `chat.fishing.species.magma_slug` | observed | Skyblocker SeaCreature.java | `From beneath the lava appears a Magma Slug.` |
| `chat.fishing.species.moogma` | observed | Skyblocker SeaCreature.java | `You hear a faint Moo from the lava... A Moogma appears.` |
| `chat.fishing.species.lava_leech` | observed | Skyblocker SeaCreature.java | `A small but fearsome Lava Leech emerges.` |
| `chat.fishing.species.pyroclastic_worm` | observed | Skyblocker SeaCreature.java | `You feel the heat radiating as a Pyroclastic Worm surfaces.` |
| `chat.fishing.species.lava_flame` | observed | Skyblocker SeaCreature.java | `A Lava Flame flies out from beneath the lava.` |
| `chat.fishing.species.fire_eel` | observed | Skyblocker SeaCreature.java | `A Fire Eel slithers out from the depths.` |
| `chat.fishing.species.taurus` | observed | Skyblocker SeaCreature.java | `Taurus and his steed emerge.` |
| `chat.fishing.species.frozen_steve` | observed | Skyblocker SeaCreature.java | `Frozen Steve fell into the pond long ago, never to resurface...until now!` |
| `chat.fishing.species.frosty` | observed | Skyblocker SeaCreature.java | `It's a snowman! He looks harmless.` |
| `chat.fishing.species.grinch` | observed | Skyblocker SeaCreature.java | `The Grinch stole Jerry's Gifts...get them back!` |
| `chat.fishing.species.nurse_shark` | observed | Skyblocker SeaCreature.java | `A tiny fin emerges from the water, you've caught a Nurse Shark.` |
| `chat.fishing.species.blue_shark` | observed | Skyblocker SeaCreature.java | `You spot a fin as blue as the water it came from, it's a Blue Shark.` |
| `chat.fishing.species.tiger_shark` | observed | Skyblocker SeaCreature.java | `A striped beast bounds from the depths, the wild Tiger Shark!` |
| `chat.fishing.species.scarecrow` | observed | Skyblocker SeaCreature.java | `Phew! It's only a Scarecrow.` |
| `chat.fishing.species.nightmare` | observed | Skyblocker SeaCreature.java | `You hear trotting from beneath the waves, you caught a Nightmare.` |
| `chat.fishing.species.werewolf` | observed | Skyblocker SeaCreature.java | `It must be a full moon, a Werewolf appears.` |
| `chat.fishing.species.trash_gobbler` | observed | Skyblocker SeaCreature.java | `The Trash Gobbler is hungry for you!` |
| `chat.fishing.species.dumpster_diver` | observed | Skyblocker SeaCreature.java | `A Dumpster Diver has emerged from the swamp!` |
| `chat.fishing.species.banshee` | observed | Skyblocker SeaCreature.java | `The desolate wail of a Banshee breaks the silence.` |
| `chat.fishing.species.oasis_rabbit` | observed | Skyblocker SeaCreature.java | `An Oasis Rabbit appears from the water.` |
| `chat.fishing.species.oasis_sheep` | observed | Skyblocker SeaCreature.java | `An Oasis Sheep appears from the water.` |
| `chat.fishing.species.water_worm` | observed | Skyblocker SeaCreature.java | `A Water Worm surfaces!` |
| `chat.fishing.species.poisoned_water_worm` | observed | Skyblocker SeaCreature.java | `A Poisoned Water Worm surfaces!` |
| `chat.fishing.species.flaming_worm` | observed | Skyblocker SeaCreature.java | `A Flaming Worm surfaces from the depths!` |
| `chat.fishing.species.lava_blaze` | observed | Skyblocker SeaCreature.java | `A Lava Blaze has surfaced from the depths!` |
| `chat.fishing.species.lava_pigman` | observed | Skyblocker SeaCreature.java | `A Lava Pigman arose from the depths!` |
| `chat.fishing.species.water_hydra` | observed | Skyblocker SeaCreature.java | `The Water Hydra has come to test your strength.` |
| `chat.fishing.species.sea_emperor` | unverified | no reference | `The Sea Emperor arises from the depths.` |
| `chat.fishing.species.great_white_shark` | observed | Skyblocker SeaCreature.java | `Hide no longer, a Great White Shark has tracked your scent and thirsts for your blood!` |
| `chat.fishing.species.phantom_fisher` | observed | Skyblocker SeaCreature.java | `The spirit of a long lost Phantom Fisher has come to haunt you.` |
| `chat.fishing.species.grim_reaper` | observed | Skyblocker SeaCreature.java | `This can't be! The manifestation of death himself!` |
| `chat.fishing.species.yeti` | observed | Skyblocker SeaCreature.java | `What is this creature!?` |
| `chat.fishing.species.reindrake` | observed | Skyblocker SeaCreature.java | `A Reindrake forms from the depths.` |
| `chat.fishing.species.thunder` | observed | Skyblocker SeaCreature.java | `You hear a massive rumble as Thunder emerges.` |
| `chat.fishing.species.lord_jawbus` | observed | Skyblocker SeaCreature.java | `You have angered a legendary creature... Lord Jawbus has arrived.` |
| `chat.fishing.species.plhlegblast` | observed | Skyblocker SeaCreature.java | `WOAH! A Plhlegblast appeared.` |
| `chat.fishing.species.ragnarok` | observed | Skyblocker SeaCreature.java | `The sky darkens and the air thickens. The end times are upon us: Ragnarok is here.` |
| `chat.fishing.species.abyssal_miner` | observed | Skyblocker SeaCreature.java | `An Abyssal Miner breaks out of the water!` |
| `chat.fishing.species.fiery_scuttler` | observed | Skyblocker SeaCreature.java | `A Fiery Scuttler inconspicuously waddles up to you, friends in tow.` |
| `chat.fishing.species.agarimoo` | observed | Skyblocker SeaCreature.java | `Your Chumcap Bucket trembles, it's an Agarimoo.` |
| `chat.fishing.species.nutcracker` | observed | Skyblocker SeaCreature.java | `You found a forgotten Nutcracker laying beneath the ice.` |
| `chat.fishing.species.bayou_sludge` | observed | Skyblocker SeaCreature.java | `A swampy mass of slime emerges, the Bayou Sludge!` |
| `chat.fishing.species.alligator` | observed | Skyblocker SeaCreature.java | `A long snout breaks the surface of the water. It's an Alligator!` |
| `chat.fishing.species.titanoboa` | observed | Skyblocker SeaCreature.java | `A massive Titanoboa surfaces. It's body stretches as far as the eye can see.` |
| `chat.fishing.species.frog_man` | observed | Skyblocker SeaCreature.java | `Is it a frog? Is it a man? Well, yes, sorta, IT'S FROG MAN!!!!!!` |
| `chat.fishing.species.snapping_turtle` | observed | Skyblocker SeaCreature.java | `A Snapping Turtle is coming your way, and it's ANGRY!` |
| `chat.fishing.species.blue_ringed_octopus` | observed | Skyblocker SeaCreature.java | `A garish set of tentacles arise. It's a Blue Ringed Octopus!` |
| `chat.fishing.species.wiki_tiki` | observed | Skyblocker SeaCreature.java | `The water bubbles and froths. A massive form emerges- you have disturbed the Wiki Tiki! You shall pay the price.` |
| `chat.fishing.species.fried_chicken` | observed | Skyblocker SeaCreature.java | `Smells of burning. Must be a Fried Chicken.` |
| `chat.fishing.species.fireproof_witch` | observed | Skyblocker SeaCreature.java | `Trouble's brewing, it's a Fireproof Witch!` |
| `chat.fishing.species.stridersurfer` | observed | Skyblocker SeaCreature.java | `You caught a Stridersurfer.` |
| `chat.fishing.species.bogged` | observed | Skyblocker SeaCreature.java | `You've hooked a Bogged!` |
| `chat.fishing.species.wetwing` | observed | Skyblocker SeaCreature.java | `Look! A Wetwing emerges!` |
| `chat.fishing.species.tadgang` | observed | Skyblocker SeaCreature.java | `A gang of Liltads!` |
| `chat.fishing.species.ent` | observed | Skyblocker SeaCreature.java | `You've hooked an Ent, as ancient as the forest itself.` |
| `chat.fishing.species.loch_emperor` | observed | Skyblocker SeaCreature.java | `The Loch Emperor arises from the depths.` |
| `chat.fishing.species.nessie` | observed | Skyblocker SeaCreature.java | `You've caused a disturbance in the loch. Could it be... Nessie?` |
| `chat.fishing.species.atoll_croaker` | observed | Skyblocker SeaCreature.java | `An inquisitive Atoll Croaker takes the bait!` |
| `chat.fishing.species.lotus_guardian` | observed | Skyblocker SeaCreature.java | `A Lotus Guardian emerges, ready to protect the Atoll.` |
| `chat.fishing.species.gorf` | observed | Skyblocker SeaCreature.java | `What even is that?! A... gorF?` |
| `chat.fishing.species.drowned_captain` | observed | Skyblocker SeaCreature.java | `A Drowned Captain takes hold of your bobber!` |
| `chat.fishing.species.puddle_jumper` | observed | Skyblocker SeaCreature.java | `A Puddle Jumper is preparing for liftoff—cast your rod into it and hold on tight!` |
| `chat.fishing.species.frog_prince` | observed | Skyblocker SeaCreature.java | `Bow down before the Frog Prince... or pay the hefty price!` |
| `chat.fishing.species.haggard` | observed | Skyblocker SeaCreature.java | `A Haggard stumbles to the shore, ready for a fight!` |
| `chat.fishing.species.brineling` | observed | Skyblocker SeaCreature.java | `A Brineling interrupts you with a stream of bubbles!` |
| `chat.fishing.species.sprawl` | observed | Skyblocker SeaCreature.java | `A Sprawl emerges from the blue, and it's looking for you!` |
| `chat.fishing.species.torrid` | observed | Skyblocker SeaCreature.java | `The laughter of a Torrid echoes through the air.` |
| `chat.fishing.species.silkbreeze` | observed | Skyblocker SeaCreature.java | `Something zips through the air - it's a Silkbreeze!` |
| `chat.fishing.species.giant_isopod` | observed | Skyblocker SeaCreature.java | `A Giant Isopod was dredged up from the depths!` |
| `chat.fishing.species.volcanic_snail` | observed | Skyblocker SeaCreature.java | `You feel a burning sensation as you reel in a Volcanic Snail!` |
| `chat.fishing.species.magma_pillar` | observed | Skyblocker SeaCreature.java | `A Magma Pillar rises from the lava.` |
| `chat.fishing.species.jumpin_jack` | observed | Skyblocker SeaCreature.java | `Watch out! It's Jumpin' Jack.` |
| `chat.fishing.species.inkling` | observed | Skyblocker SeaCreature.java | `You get an inkling that you've caught... an Inkling!` |
| `chat.fishing.species.small_mithril_grubber` | observed | Skyblocker SeaCreature.java | `A leech of the mines surfaces... you've caught a Mithril Grubber.` |
| `chat.fishing.species.medium_mithril_grubber` | observed | Skyblocker SeaCreature.java | `A leech of the mines surfaces... you've caught a Medium Mithril Grubber.` |
| `chat.fishing.species.large_mithril_grubber` | observed | Skyblocker SeaCreature.java | `A leech of the mines surfaces... you've caught a Large Mithril Grubber.` |
| `chat.fishing.species.bloated_mithril_grubber` | observed | Skyblocker SeaCreature.java | `A leech of the mines surfaces... you've caught a Bloated Mithril Grubber.` |
| `chat.fishing.creature_cap` | observed | Feesh BarnFishingTimer.kt | `There is not enough space for another Sea Creature! Kill some to make space for new ones!` |

### Fame rank

| Key | Confidence | Source | Example |
| --- | --- | --- | --- |
| `menu.items.fame_rank` | observed and verified | SkyHanni BitsApi.kt sbmenufamerank and SBU 2026-12-14-menus | `Your rank: Councilor` |
| `menu.items.fame_shop_rank` | observed | SkyHanni BitsApi.kt communityshopfamerank | `Fame Rank: Attaché` |
| `menu.items.fame_total` | verified | SBU 2026-12-14-menus | `Your total: 86,820,000 Fame` |
| `menu.items.fame_next` | verified | SBU 2026-12-14-menus | `Next rank: Minister` |
| `menu.items.fame_progress` | verified M, unverified k, decimals and B | SBU 2026-12-14-menus, no reference for variants | `86,820,000/100M` |
| `menu.items.fame_multiplier` | verified | SBU 2026-12-14-menus | `Bits Multiplier: 2.592x` |
| `menu.items.fame_votes` | verified | SBU 2026-12-14-menus | `Election Votes: 100` |
| `menu.items.fame_per_cookie` | verified | SBU 2026-12-14-menus | `Per Cookie: +12,442 bits available` |
| `chat.items.fame_rank_up` | observed | SkyHanni BitsApi.kt data.bits.chat.rankup.rank | `  FAME RANK UP Statesperson` |
| `menu.items.bits_shop_title` | observed Community Shop, unverified Bits Shop | Skyblocker BitsHelper.java TITLE_PATTERN, no Bits Shop example | `Community Shop` |

### Bazaar quantities (#331)

| Key | Confidence | Example |
| --- | --- | --- |
| `menu.items.bazaar_instant_buy` | observed | SkyHanni HarpFeatures.kt (captured title "Harpy ➜ Instant Buy"), Feesh GuiUtils.kt (audit 2026-12-21) · `Wheat ➜ Instant Buy` |
| `menu.items.bazaar_order_amount` | observed | SkyHanni BazaarApi.kt · `How many do you want?` |
| `menu.items.bazaar_order_price` | observed | SkyHanni BazaarApi.kt · `How much do you want to pay?` |
| `items.bazaar_buy_up_to` | observed | Skyblocker BazaarMax.java · `Buy up to 71,680x.` |
| `items.bazaar_lore_amount` | unverified | no reference · `Amount: 2,240x` |
| `items.bazaar_lore_price` | verified | live recording 2026-12-14 · `Price: 0.7 coins` |
| `items.bazaar_sign_price` | observed | Skyblocker AbstractSignEditScreenMixin.java, Skysoft InputMath.kt: only the word `price` in the third line. `Enter price`, `Coins per unit` have no reference |

### Essence

| Key | Confidence | Example |
| --- | --- | --- |
| `items.essence_shop_title` | observed | SkyHanni EssenceShopHelper.kt · Wither Essence Shop, Crimson Essence Shop |
| `items.essence_shop_owned` | observed | SkyHanni EssenceShopHelper.kt · Your Wither Essence: 2,275 |
| `menu.npc_trade.balance` | observed | SkyHanni CurrencyApi.kt · What an icon of the open shop says you hold: `Premium Safari Tickets: 0`, `GOLD medals: 4` (also in our recording), `Pelts: 815`, `Your Tokens: 2,136`, `Your Kernels: 12` |
| `menu.npc_trade.ticket_sign` | observed | SkyHanni CurrencyApi.kt · `- Basic: 1`, `- First-Class: 0` |
| `items.essence_cost_label` | observed | Skyblocker EssenceShopPrice.java · Cost or Cost: |
| `items.essence_cost` | observed | Skyblocker EssenceShopPrice.java · 1,500 Wither Essence after the label, or Cost: 100 Forest Essence |
| `items.essence_perk_done` | observed | Skyblocker EssenceShopAdder.java / SkyHanni EssenceShopHelper.kt · UNLOCKED, Maxed out! |
| `items.essence_tab` | observed | SkyHanni CurrencyApi.kt essence.widget · `Wither: 1,234` under Essence |

Record a shop opening with the header, available and completed perks, and the Essence widget.
Capture a Kuudra item before and after prestige to check whether `upgrade_level` returns to zero.

### Quiver

| Pattern keys | Example or input |
| --- | --- |
| `quiver.name`, `quiver.active` | Flint Arrow, Active Arrow: Flint Arrow (1,234) |
| `quiver.remaining` | observed · Arrows Remaining: 1,327 on a stack with `quiver_arrow` · SkyHanni QuiverApi.kt |
| `quiver.select`, `quiver.reset` | Selection and favorite reset chat |
| `quiver.forge`, `quiver.add`, `quiver.fill` | Jax purchase, typed deposit and unnamed refill |
| `quiver.out`, `quiver.clear` | Type exhausted, quiver cleared or completely empty |
| `quiver.server_low`, `quiver.server_empty` | Server warnings at 50, 10 and zero |

Record purchases, selection, firing, emptying and each menu page. Check whether a single type
can span pages. Capture both ninth-slot tooltips separately since `skyblock.quiver_item` comes
from the cached stack reader outside the chat and menu replay stream.

### Quick navigation

| Key | Confidence | Source |
| --- | --- | --- |
| `menu.quicknav.storage` | observed | Skyblocker QuickNavigationConfig.java, SkyHanni StorageApi.kt |
| `menu.quicknav.ender_chest` | observed | SkyHanni StorageApi.kt |
| `menu.quicknav.backpack` | observed | SkyHanni StorageApi.kt |
| `menu.quicknav.auction_search` | observed | Skyblocker NewYearCakesHelper.java, QuickNavigationConfig.java |

### Accessory Power

Called Magical Power before patch 0.26.1. The game mixes both names (0.28), so every pattern reads both. These keys live in Everyday's `MagicalPowerPatterns`. Record the Your Bags, Accessory Bag
Thaumaturgy and Stats Tuning titles and contents, plus all three chat lines. Check which
power wording appears and whether dungeon accessories count double in these menus.

| Key | Expected text |
| --- | --- |
| `menu.magical_power.total` | verified · `Accessory Power: 1,290` on Accessory Bag · live recording 2026-12-14, SkyHanni MaxwellApi.kt (`Accessory Power: 419`) · old name `Magical Power: 1,263` |
| `menu.magical_power.selected` | observed · `Selected Power: Bloody` · SkyHanni MaxwellApi.kt |
| `menu.magical_power.loadout_current` | verified · `Current: Hurtful` on Power Stone in the Loadouts menu · live recording 2026-12-14 |
| `menu.magical_power.locked` | observed · `Requires 250 Redstone Collection!` · SkyHanni MaxwellApi.kt |
| `menu.magical_power.breakdown_total` | observed · `Total: 419 Accessory Power`, old name `Total: 419 Magical Power`, on Accessories Breakdown · SkyHanni MaxwellApi.kt |
| `menu.magical_power.power_selected` | observed · `Power is selected!` as the final lore line · SkyHanni MaxwellApi.kt |
| `menu.magical_power.tuning_points` | unverified · `Tuning Points: 126` on Stats Tuning |
| `menu.magical_power.unassigned` | observed · `Unassigned Points: 3!!` on a separate line · Skyblocker StatsTuningAdder.java |
| `menu.magical_power.stat_points` | observed · `Stat has: 34 points` or `Stat has: 1 point` on a stat · SkyHanni StatsTuning.kt |
| `menu.magical_power.abiphone_contacts` | observed · `Your contacts: 52/60` in the Abiphone menu · live recording 2026-12-14, SkyHanni MagicalPowerDisplay.kt |
| `chat.magical_power.selected` | observed · `You selected the Bloody power for your Accessory Bag!` with optional word `power` · SkyHanni MaxwellApi.kt |
| `chat.magical_power.set` | observed · `Your selected power was set to Bloody!` · SkyHanni MaxwellApi.kt |
| `chat.magical_power.auto_tuned` | observed · `Your Tuning Points were auto-assigned as convenience!` · SkyHanni MaxwellApi.kt |

### Bits

| Key | Input |
| --- | --- |
| `bits.pool` | observed · `Bits Available: 19,176` on Booster Cookie in SkyBlock Menu or Bits in Community Shop and Booster Cookie · SkyHanni BitsApi.kt |
| `bits.duration`, `bits.inactive` | `Duration: 140d 8h 35m 36s` or `Status: Not active!` |
| `bits.purse`, `bits.rank` | `Bits Purse: 283,149` on Bits and `Your rank: Attaché` or `Fame Rank: Citizen` on Fame Rank |
| `bits.consumed` | observed · `You consumed a Booster Cookie!` with optional trailing text · SkyHanni BitsApi.kt |
| `bits.compounded`, `bits.rank_up` | `You gained 17,664 Bits Available compounded from all your previously eaten cookies!` and `FAME RANK UP Settler` |
| `bits.amount`, `bits.stack` | `Amount: 3x` or `Booster Cookie x3` on a Booster Cookie stack |

Only a populated `skyblock_menu` missing its Booster Cookie button implies zero and no buff.
The sidebar's `skyblock.bits` is the purse. Buff updates also come from `cookie.seconds_left`.
Record all three menus including Bits and Fame Rank lore, inactive and active cookie lore,
consumption and rank-up chat, and timed purse gains with the buff active. Check stack lore,
rank names and multipliers against live readings. The [wiki table](https://hypixelskyblock.minecraft.wiki/w/Booster_Cookie)
provides provisional defaults until a profile's cookie yield can be measured.
### Garden pest finder (#333)

The Garden module checks cleaned lines from the 2026-12-14 recordings in
`PestFinderTest`. Private-use icons leave extra spaces in sidebar and lore text.

| Key | Confidence | Example | Recording |
| --- | --- | --- | --- |
| `sidebar.garden.plot_pests` | verified | `Plot - 14  x1`, `The Garden  x8` | guide-1 and menus · SBU 2026-12-14 live recordings |
| `menu.garden.configure_plots` | verified | `Configure Plots` | menus · SBU 2026-12-14 live recordings |
| `menu.garden.plot_pests` | verified | `This plot has 1  Pest!`, `This plot has 2  Pests!` | menus · SBU 2026-12-14 live recordings |
| `menu.garden.plot_pasting` | observed | SkyHanni GardenPlotApi.kt |

### Garden plots (#376)

Configure Plots uses `menu.garden.plot` so a custom name ending in x2 stays intact.
`PlotBookTest` checks these stripped lore lines against the 2026-12-14 menu capture.

| Key | Confidence | Example | Recording |
| --- | --- | --- | --- |
| `menu.garden.plot_preset` | verified | `Preset: FullInfinite1`, `Preset: EMPTY` | menus · SBU 2026-12-14 live recordings |
| `menu.garden.plot_cost` | verified | `Cost:` | menus · SBU 2026-12-14 live recordings |
| `menu.garden.plot_greenhouse` | verified | `Greenhouse Plot` | menus · SBU 2026-12-14 live recordings |

### Garden plot costs (#437)

| Key | Confidence | Example | Recording |
| --- | --- | --- | --- |
| `menu.garden.plot_cost_item` | verified | `Compost Bundle x8`, `Compost Bundle x7` | menus · Unverified alternatives `Compost x64`, `Compost x1,000` · SBU 2026-12-14 live recordings |
| `menu.garden.plot_requirement` | verified | `✔ Garden Level 7`, `✔ Garden Level 5` | menus · `✖ Garden Level III` · SBU 2026-12-14 live recordings |
| `menu.garden.plot_short` | verified | `You need more Compost to unlock this!` | menus · `You need more Compost Bundles to unlock this plot!` · SBU 2026-12-14 live recordings |
| `menu.garden.plot_ready` | unverified | `Click to unlock!`, `Click to unlock this plot!` | — |

### Garden composter upgrades

The 2026-12-14 recordings verify the titles `Composter` and `Composter Upgrades` only.
The Garden feature reads item names only in `composter_upgrades`. Its **observed**
`menu.garden.composter_upgrade` pattern captures the name and optional Roman tier.
Synthetic examples include `Composter Speed XII`, `Multi Drop`, `Fuel Cap XXV`,
`Organic Matter Cap IV` and `Cost Reduction IX`. No numeral means zero. Invalid tiers
leave the last reading intact. Record both menus with contents and check high tiers,
locked upgrades and timing against the tab balances.

### Garden pattern sources (2026-12-17)

Feature patterns consume plain text after formatting and private icons are removed.
Tab values exclude the field label. The plot tables above distinguish recorded examples
from additional variants. Observed means a reference reads this field, without implying
a capture of every spelling. In particular the visitor currency examples show Copper,
and Brass and the parenthesized charm suffix still need a recording.
Visitor tags use plain equality after name cleanup, ignoring case (SkyHanni NpcVisitorFix.kt).
The separate `CLICK` stand sits below the name (SkyHanni VisitorListener.kt).

| Key | Confidence | Source |
| --- | --- | --- |
| `chat.garden.repellent` | observed | SkyHanni NonGodPotEffect.kt |
| `chat.garden.fever_start` | OBSERVED | SkyHanni CropFeverTracker.kt (60 seconds, generalized here) |
| `chat.garden.fever_end` | OBSERVED | SkyHanni CropFeverTracker.kt |
| `chat.garden.fever_drop` | OBSERVED | SkyHanni CropFeverTracker.kt (Rare, Uncommon) and RngDropEnum.kt (Crazy Rare and Pray to RNGesus names only) |
| `chat.garden.rare_crop` | OBSERVED | SkyHanni RareCropTracker.kt and GardenBurrowingSporesNotifier.kt, Skyblocker RareCropFilter.java and SkyBlockIcons.java, Skysoft ProfitDropMessages.kt |
| `menu.garden.feast` | OBSERVED | SkyHanni HarvestFeastManager.kt (Harvest and Grand) |
| `menu.garden.feast_all` | OBSERVED | SkyHanni HarvestFeastManager.kt |
| `menu.garden.feast_out` | OBSERVED | SkyHanni HarvestFeastManager.kt |
| `menu.garden.feast_in` | OBSERVED | SkyHanni HarvestFeastManager.kt (20h, 13m) |
| `chat.garden.spray_washed` | observed | SkyHanni GardenPlotApi.kt |
| `chat.garden.sprayed` | observed | SkyHanni GardenPlotApi.kt |
| `garden.name` | observed | SkyHanni VisitorApi.kt |
| `garden.pest` | observed | SkyHanni PestType.kt |
| `garden.rancher_sign` | observed | SkyHanni SignUtils.kt, Skyblocker AbstractSignEditScreenMixin.java · observed (SkyHanni SignUtils.kt) · `Set your speed cap`, `Enter max speed`, `Maximum Speed` on one or two adjacent lines of the Rancher's Boots sign |
| `garden.mousemat_sign_yaw` | observed | SkyHanni SignUtils.kt · second line `Set Yaw Above!` |
| `garden.mousemat_sign_pitch` | observed | SkyHanni SignUtils.kt · third line `Set Pitch Below!` |
| `garden.visitor.accept` | observed | SkyHanni VisitorRewardWarning.kt |
| `garden.visitor.amount` | observed | SkyHanni VisitorToolTipParserTest.kt |
| `garden.visitor.bonus` | observed | SkyHanni GardenVisitorDropStatistics.kt |
| `garden.visitor.brass` | observed | SkyHanni GardenVisitorTooltip.kt |
| `garden.visitor.charmed` | observed | SkyHanni GardenVisitorTooltipTest.kt |
| `garden.visitor.footer` | observed | SkyHanni GardenVisitorTooltipTest.kt |
| `garden.visitor.missing` | unverified | no reference · `Wheat x2 (Missing)`, `Carrot ✖` |
| `garden.visitor.prefix` | observed | SkyHanni UtilsPatterns.kt |
| `garden.visitor.required` | observed | SkyHanni GardenVisitorTooltip.kt |
| `garden.visitor.reward` | observed | SkyHanni GardenVisitorCompactChat.kt |
| `garden.visitor.rewards` | observed | SkyHanni VisitorTooltipParser.kt |
| `garden.visitor.refuse` | observed | SkyHanni VisitorRewardWarning.kt |
| `garden.visitor.ready` | observed | SkyHanni GardenVisitorTooltip.kt, SkyHanni VisitorToolTipParserTest.kt, Skyblocker VisitorHelper.java |
| `garden.visitor.missing_all` | observed | SkyHanni GardenVisitorTooltipTest.kt |
| `garden.visitor.offers_accepted` | observed | SkyHanni VisitorListener.kt |
| `garden.visitor.reward_tier` | observed | SkyHanni VisitorReward.kt |
| `garden.visitor.rune` | observed | SkyHanni DropsStatisticsConfig.kt (◆ Music Rune I), ChatFilter.kt and GiftProfitTracker.kt rune names (audit 2026-12-21) · `◆ Ice Rune`, `◆ Pestilence Rune I` |
| `nametag.garden.click` | observed | SkyHanni VisitorListener.kt, SkyHanni MobFilter.kt |
| `chat.garden.visitor_arrived` | observed | SkyHanni GardenVisitorChat.kt |
| `chat.garden.visitor_partial` | observed | SkyHanni GardenVisitorChat.kt |
| `chat.garden.barn_skin` | observed | SkyHanni NpcVisitorFix.kt |
| `garden.visitor.visits` | observed | Skyblocker VisitorHelper.java |
| `menu.garden.composter_upgrade` | observed | SkyHanni ComposterUpgradesData.kt |
| `menu.garden.harvest` | observed | SkyHanni CropMilestonesApi.kt |
| `menu.garden.milestone` | observed | Skyblocker CropMilestonesAdder.java, raw recording 2026-12-14 · `Wheat XXIII`, `Melon Slice XXI`, `Wheat 12` (Roman or Arabic tier, fixed 2026-12-21) |
| `menu.garden.plot` | observed | SkyHanni GardenPlotApi.kt |
| `menu.garden.total` | observed | SkyHanni CropMilestonesApi.kt |
| `sidebar.garden.plot` | observed | SkyHanni PestApi.kt |
| `tab.garden.contest_crop` | observed | Skyblocker JacobsContestWidget.java, SkyHanni GardenNextJacobContest.kt |
| `tab.garden.contest_start` | observed | Skyblocker JacobsContestWidget.java |
| `tab.garden.duration` | observed | SkyHanni EffectApi.kt, PestSpawnTimer.kt, CalendarApi.kt |
| `tab.garden.inactive` | observed | SkyHanni ComposterApi.kt |
| `tab.garden.milestone` | observed | SkyHanni CropMilestonesApi.kt |
| `tab.garden.number` | observed | SkyHanni ComposterDisplay.kt, TabWidget.kt, PestSpawnTimer.kt |
| `tab.garden.repellent` | observed | SkyHanni EffectApi.kt |
| `tab.garden.spray` | observed | SkyHanni GardenPlotApi.kt |
| `tab.garden.traps` | observed | SkyHanni TabWidget.kt |
| `menu.garden.crop_diagnostics` | observed | SkyHanni GreenhouseUtils.kt |
| `menu.garden.pest_trap` | observed | SkyHanni PestTrapApi.kt, SkyOcean PestBaitType.kt |
| `chat.garden.pest_loot` | observed | SkyHanni PestApi.kt |
| `chat.garden.pest_rare_drop` | observed | SkyHanni PestProfitTracker.kt |
| `chat.garden.pest_shard_charmed` | observed | SkyHanni AttributeShardsData.kt |
| `chat.garden.pest_shard_caught` | observed | SkyHanni AttributeShardsData.kt |
| `chat.garden.mousemat_snapped` | observed | SkyHanni MouseSensitivityReducer.kt · `Snapped to squeaky mousemat!` |
| `chat.garden.tool_capsule` | OBSERVED | SkyHanni HoeLevelDisplay.kt (hoe.levels levelup-nocolor), Skysoft ProfitDropMessages.kt (also "an") |
| `lore.garden.greenhouse_next_stage` | observed | SkyHanni GrowthCycle.kt |
| `lore.garden.greenhouse_status` | observed | SkyHanni HarvestableHighlight.kt |
| `lore.garden.greenhouse_drops` | observed | SkyHanni HarvestableHighlight.kt |
| `lore.garden.greenhouse_water_ok` | observed | SkyHanni HarvestableHighlight.kt |
| `menu.garden.dna_title` | unverified | SkyHanni DnaAnalyzerSolver.kt suffix only, capture crop |
| `menu.garden.dna_strand` | unverified | SkyHanni DnaAnalyzerSolver.kt prefix only |
| `chat.garden.phantomleaf_start` | observed | SkyHanni PhantomleafSolver.kt poof |
| `chat.garden.phantomleaf_found` | observed | SkyHanni PhantomleafSolver.kt found |
| `chat.garden.phantomleaf_failed` | observed | SkyHanni PhantomleafSolver.kt failure |

`MenuItem.nameColor()` carries the first legacy colour code from the formatted name,
skipping reset and style codes. Zero means no colour. The name itself stays plain.

The greenhouse playtest step checks `water low`, inferred from the absence of both water lines (UNVERIFIED, no reference).

Shared verified entries are `tab.known_widget`, `sidebar.area_after_time`,
`menu.composter` and `menu.composter_upgrades`. SkyHanni TabWidget.kt confirms the
widget headers. ComposterDisplay.kt reads Organic Matter, Fuel, Stored Compost and
Time Left. PestSpawnTimer.kt reads Alive and Cooldown, PestApi.kt reads Plots,
and GardenVisitorTimer.kt reads Next Visitor. Those label lookups use TabWidget.value.
Record the ready-to-unlock prompt in Garden overview and missing request markers
in Visitors. The Spaceman footer “Missing items!” is separate from individual markers.

## Mobs (name tags)

While a feature needs them (`Mobs.need()`), `platform` reads the entities near the player every 4
ticks (within 48 blocks) into an `entities` fact, and `domain/world/MobReader` groups them: each
name-tag armor stand belongs to the visible body right under it; a stack of tags with a name but no
visible body still makes a mob, without a box. Invisible bodies are never read (Hypixel rules).
Features get `Mob` records (name, level, health, boss, "Spawned by", your own boss) and the
`MobsUpdated` event. Details: [combat-fishing.md](combat-fishing.md).

## Fishing clutter (#312)

Three local render patterns (observed, SkyHanni ChumBucketHider.kt) in `RenderPlan` use plain text. `fishing.chum.title`
matches titles such as `Alex's Chum Bucket` and `Sam's Chumcap Bucket`. `fishing.chum.count`
matches a line containing `/10 Chums`. `fishing.chum.bucket` matches the head or hand item
`Empty Chum Bucket` or `Empty Chumcap Bucket`. These are local defaults outside the domain
catalogue. Verify both variants and the stand positions in a crowded fishing spot.
With a block watch, the same fact can include `block` (id 0, integer corner), `worn_block`
(unnamed armor stand helmet) and `carried_block` (Enderman hand or the main or off hand of a Giant, up to 128 blocks away). The latter two use the holder's
entity id and feet. All three store the vanilla block id in `name` and feed `Mobs.blocks()`,
never mob matching. Older recordings simply lack these entries.
`block` rows carry the count in `age` for `Mobs.blockCount` (sea pickles today) and the
horizontal facing in `health` for `Mobs.blockFacing` (0 north, 1 east, 2 south, 3 west).
Older recordings leave missing fields null. Both reads are optional.

`render.pet_tag` in `RenderPlan` (observed, SkyHanni PetNametag.kt) matches a pet's floating name: `[Lv99] Ammonite`,
`[Lv100] Endermite ✦`. A mob's tag goes on with health or hits, or has icons before the name.

## Foraging plants (#638)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `minecraft:flowering_azalea` | observed | Skyblocker `skyblock/foraging/galatea/LushlilacHighlighter.java` treats every placed flowering azalea on Galatea as a Lushlilac. |
| `minecraft:sea_pickle` | observed | Skyblocker `skyblock/foraging/galatea/SeaLumiesHighlighter.java` identifies Sea Lumies on Galatea by sea pickles. The `pickles` property (1–4) gives the count, default minimum 3 (`ForagingConfig.seaLumiesMinimumCount`). |
| `minecraft:crimson_fungus` | observed | Skyblocker `skyblock/foraging/torrhus/RubyVeilshroomHighlighter.java` treats placed crimson fungus in Torrhus Canyon as Ruby Veilshroom. |
| Veilshroom Bunch | unverified | No reference. The resource pack has `VEILSHROOM_BUNCH`. Record which block, if any, gives it. |
| Picked block afterwards | unverified | No reference. Check for air, plain `minecraft:azalea` or fewer pickles, and time regrowth for all three plants. |

## Desert Temple (forage-temple)

| Pattern or read | Confidence | Source and form |
| --- | --- | --- |
| `sidebar.foraging.desert_temple` | observed | Skyblocker utils/Area.java and Skysoft SkyBlockLocationCatalog.kt · `Desert Temple`, `Torrhus Springs` |
| Floor glass | observed | Skyblocker DesertTemplePuzzle.java follows placed stained glass. Watch all 16 `minecraft:<colour>_stained_glass` IDs at floor level. |
| Wheel centre | unverified | Skyblocker DesertTemplePuzzle.java checks for any non-air block at (-612, 47, 233). We assume stained glass. |
| Button press | unverified | Skyblocker DesertTemplePuzzle.java supplies the corners. We count local `BlockUsed` events there for any block ID. |

## Fishing marker (#262)

`world.fishing.bite_marker` is **observed**. On a colour-stripped armor stand name, the
whole text must be `!!!` (group `alert`) or one or two digits with an optional fractional part
(group `seconds`, for example `1.2` or `0.5`). Each tick after settling, `FishingWatch`
picks the nearest match within 1.5 blocks horizontally and 0–3 blocks above your hook.
A stand as close or closer to any other loaded hook is excluded. This estimates ownership.

`fishing.bite_countdown_tenths` is a positive Long only during the selected countdown.
Zero means a bite, including `!!!`. On removal, `fishing.bobber_tenths` clears first,
then `fishing.bobber_liquid`, `fishing.bite` and the countdown. A reader failure logs once
and clears the selection and values.

**Unverified in game** — record exact text, colours and decimal format, stand height,
whether the countdown and `!!!` share an entity ID or a stand respawns, and separation
from neighbouring markers on crowded Crimson Isle and Backwater Bayou casts. Compare
bite disappearance and hook removal tick by tick (roughly 50 ms resolution).

## Frozen Treasure (#820)

| Key | Plain chat examples | Confidence · source |
| --- | --- | --- |
| `chat.frozen_treasure.found` | `FROZEN TREASURE! You found White Gift!`, `FROZEN TREASURE! You found Enchanted Packed Ice!`, `FROZEN TREASURE! You found Glowy Chum Bait!`, `FROZEN TREASURE! You found Einary's Red Hoodie!` | OBSERVED · SkyHanni FrozenTreasure.kt `event.jerry.frozentreasure.item.*` |
| `chat.frozen_treasure.compact` | `COMPACT! You found an Enchanted Ice!`, `COMPACT! You found an Enchanted Hard Stone!` | OBSERVED · SkyHanni FrozenTreasureTracker.kt `event.jerry.frozentreasure.compact` and PowderTracker.kt, Skysoft ProfitDropMessages.kt |
| `item.frozen_treasure.portrait` | `Steve's Head` | OBSERVED · SkyHanni FrozenTreasureHighlighter.kt skips heads whose name ends in Head |
| `chat.archfiend_dice.roll` | `Your Archfiend Dice rolled a 3! Bonus: -30❤`, `Your High Class Archfiend Dice rolled a 6! Bonus: +300❤`, `Your Archfiend Dice rolled a 7!` | OBSERVED · SkyHanni ItemAddManager.kt `data.itemmanager.diceroll`, Feesh ArchfiendDiceProfitTracker.kt; the text after a 7 needs a recording |
| `item.archfiend_dice.cost` | `Costs 666.7k coins to roll between 1-6.`, `Costs 6.7M coins to roll between 1-6.` | OBSERVED · Skysoft items.json |
| `item.archfiend_dice.payout` | `If you roll a 6, earn 15M coins but lose this dice.`, `If you roll a 6, earn 100M coins but lose this dice.` | OBSERVED · Skysoft items.json |

UNVERIFIED variants include outer spaces and a treasure article or amount (`a`, `an`, `2,048x`, `x32`). Check these and the Glacial Cave sidebar in the optional `events` step `frozen_treasure`.

## Hidden Jerries (#332)

| Key | Confidence | Plain chat or tag examples and source |
| --- | --- | --- |
| `chat.jerry.found` | observed | `☺ There is a Green Jerry!`, `☺ You found a Golden Jerry!`, `☺ Some Jerry was hiding, but now it's a Blue Jerry!`, `☺ A Purple Jerry appeared!` · observed · Skyblocker JerryTimer.java |
| `mob.boss_line` | observed | `BOSS` under Arachne · live recording 2026-12-17 |
| `mob.jerry_owner` | observed | `aThunderblade73's Golden Jerrya` after removing level, icons and hits · SkyHanni MobFilter.kt jerryPattern |
| `mob.jerry.tag` | observed | `[Lv1]  Throwpo's Green Jerry 3 Hits` · SkyHanni MobFilter.kt jerryPattern, including type glyphs. HighlightJerries.kt confirms Blue and Purple colours only. |

The [Hidden Jerry timer](everyday.md#hidden-jerries-332) requires the initial smiley and space
and captures `colour` before the whole word Jerry. No hover or formatting is required.
Record a Jerry term to check the examples and the five-second duplicate window.

## Great Spook

| Key | Plain example | Confidence |
| --- | --- | --- |
| `chat.great_spook.math` | `QUICK MATHS! Solve: (10*2)+12*5`, `QUICK MATHS! Solve: 12x11` | OBSERVED · SkyHanni TheGreatSpook.kt event.greatspook.chat.math.colorless, Skyblocker MathTeacherHelper.java confirms prefix and x |
| `chat.great_spook.speaking` | `[FEAR] Public Speaking Demon: Speak Steve!`, `[FEAR] Public Speaking Demon: Say something interesting Steve!` | OBSERVED · SkyHanni TheGreatSpook.kt event.greatspook.chat.speaking.colorless. Placeholder name, second example synthetic |
| `chat.great_spook.spawn` | `FEAR. A Primal Fear has been summoned!` | OBSERVED · SkyHanni TheGreatSpook.kt event.greatspook.mob.spawn.colorless |
| `tab.great_spook.fear` | ` Fear: 50`, `Fear: \uE00A120`, `Fear: ☠7` | OBSERVED prefix · SkyHanni SkyblockStat.kt stats.tablist.no-color.fear. Synthetic examples, U+E00A still needs a recording |

## Spooky Festival (#754)

| Key | Plain example | Confidence |
| --- | --- | --- |
| `chat.spooky.chest` | `SPOOKY! A Trick or Treat Chest has appeared!`, `PARTY! A Party Chest has appeared!` | OBSERVED · SkyHanni SpookyChestAlert.kt, event.spooky.chat.chest |
| `sidebar.spooky.festival` | `Spooky Festival 50:54` | OBSERVED · SkyHanni 9.8.0 ScoreboardPattern.kt, spooky |
| `tab.spooky.candy` | `Your Candy: 1 Green, 0 Purple (1 pts.)` | OBSERVED prefix · SkyHanni 9.8.0 ScoreboardEventSpooky.kt, counts from its display sample only |
| `chat.spooky.result` | `                   Your Candy: 4,036 (Position #342)` | OBSERVED · SkyHanni SpookyAchievement.kt, spooky-candy |

## Gifts (#812)

| Key | Plain example | Confidence |
| --- | --- | --- |
| `chat.gift.reward` | `COMMON! +500 Combat XP gift with [VIP] sn0wfxll!` | OBSERVED · SkyHanni GiftProfitTracker.kt misc.gifting.reward.* and SkillApi.kt chat.gift.skillxp (book partners supplied here, Santa also works without TIER) |
| `chat.gift.reward_coins` | `+5,000 Coins` | OBSERVED · SkyHanni GiftProfitTracker.kt misc.gifting.reward.coins |
| `chat.gift.reward_xp` | `+500 Enchanting XP` | OBSERVED · SkyHanni GiftProfitTracker.kt misc.gifting.reward.skillxp |
| `chat.gift.reward_potion` | `Foraging XP Boost III Potion` | OBSERVED · SkyHanni GiftProfitTracker.kt misc.gifting.reward.boostpotion |
| `chat.gift.reward_book` | `Looting IV` | OBSERVED · SkyHanni GiftProfitTracker.kt misc.gifting.reward.enchantmentbook |
| `chat.gift.reward_rune` | `◆ Ice Rune` | OBSERVED · SkyHanni GiftProfitTracker.kt misc.gifting.reward.generic |
| `chat.gift.reward_stack` | `2x Cryopowder Shard`, `Cryopowder Shard x2` | UNVERIFIED · no reference |
| `chat.gift.north_stars` | `EXTRA! +1 North Star` | OBSERVED · SkyHanni GiftProfitTracker.kt misc.gifting.reward.northstars |
| `chat.gift.unique` | `+1 Unique Gift given! To oBlazin!` | OBSERVED · SkyHanni UniqueGiftingOpportunitiesFeatures.kt event.winter.uniquegifts.gifted.colorless |
| `mob.gift.sign` | `ꤥ` | OBSERVED · SkyHanni UniqueGiftingOpportunitiesFeatures.kt HAS_GIFTED_NAMETAG (green before your first gift, red after it) |
| `chat.beach_ball.start` | `BOUNCE BONANZA! Keep the Bouncy Beach Ball in the air for as long as you can by bouncing it on your head!` | OBSERVED · SkyHanni BeachBallTracker.kt event.year-of-the-seal.beach-ball-tracker.start |
| `chat.beach_ball.result` | `INSANE! You kept the Bouncy Beach Ball in the air for 187 bounces and earned 20 Fishy Treats!` | OBSERVED · SkyHanni BeachBallTracker.kt event.year-of-the-seal.beach-ball-tracker.result.normal |
| `chat.beach_ball.giant_result` | `AW MAN! The Giant Bouncy Beach Ball was kept in the air for 0 bounces and 0 unique players have participated, rewarding you with 5 extra Fishy Treats!` | OBSERVED · SkyHanni BeachBallTracker.kt event.year-of-the-seal.beach-ball-tracker.result.giant |
| `chat.gift.refunded` | `oBlazin disconnected, gift refunded!` | OBSERVED · SkyHanni GiftProfitTracker.kt spamPatterns (our example name) |
| `chat.gift.wrong_player` | `This gift is for oBlazin, sorry!` | OBSERVED · SkyHanni GiftProfitTracker.kt spamPatterns (our example name) |
| `menu.gift.generow` | `Generow` | OBSERVED · SkyHanni UniqueGiftCounter.kt event.winter.uniqugifts.counter.amount |
| `menu.gift.unique_players` | `Unique Players Gifted: 123`, `Unique Players Gifted: 1,234` | OBSERVED · SkyHanni UniqueGiftCounter.kt event.winter.uniqugifts.counter.amount (our comma variant) |

## Mayor and election (#218)

The [Everyday card](everyday.md#mayor-and-election) uses these feature-local
patterns on plain text. Record the Election tab during voting and Calendar and Events
during Jerry's term, ideally on both sides of a rotation. Capture the head name and full
lore, including blank lines. The Calendar title alone does not verify the lore.

| Key | Example and scope |
| --- | --- |
| `tab.election.vote` | verified | live recordings 2026-12-14 and 2026-12-17 · Skyblocker ElectionWidget.java · `Diana: \|\|\|\|\|\|\|\|\|\| (26%)` under Election; the form without a bar, `Cole: 52.5%`, is not recorded |
| `menu.calendar.jerry_head` | observed · `Mayor Jerry` or `Jerry` in the calendar menu · SkyHanni ElectionApi.kt |
| `menu.calendar.jerry_mayor` | unverified · `Current Mayor: Paul` on that head |
| `menu.calendar.jerry_perks` | observed · `Perkpocalypse Perks:` followed by a recognizable perk such as `Mining Fiesta` · SkyHanni ElectionApi.kt |

## Mob deaths and Zealots (#229)

Before each update, `MobState` compares the previous visible bodies with the new read.
The optional Fabric unload callback and regular entity scan supply `dead` markers in the
same replayable fact for zero-health bodies. A missing body with a matching marker emits
one `api.world.MobDied` with the last id, name, max health and tag lines. Without a marker,
the last tag must show zero health or at most 5% of a known maximum within 16 blocks.
Loose tags, a lost tag on a still-visible body and clearing the world don't count.
`hitByPlayerRecently` is true when the player left-clicked that body within the last 50 reads,
about ten seconds (#1358). It was always false before.

`api.world.KillCredited` tells the player's own kills, once each. Proof `HIT` arrives with the
`MobDied`. Proof `COMBAT_XP` covers bows and abilities: Combat XP is on the action bar one read
before the death to three reads after it, the mob was within 48 blocks and no other visible
player stood closer (Goblins and other mobs with a player's shape do not count as one). Count kills with this event. `MobDied` is every death in sight.
Two features stay on left clicks (#1360): secret bats, where a room's Combat XP would credit a teammate's
bat, and the Rift's Crux kills, since nothing we have shows Combat XP for Rift mobs.

The Bruiser filter and Summoning Eye drop still need recordings.
The End mode `combat_3` also needs a live recording.

## Runic and corrupted mobs (#583)

Runic uses the §5 tag colour (0xAA00AA) and has no text key.

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `mob.combat.corrupted` | observed | Feesh EntityUtils.kt (captured corrupted Squid tag), SkyHanni MobFilter.kt (filter.basic) (audit 2026-12-21) · obfuscated glyph on each side, dropped from the name, trailing glyphs allowed. Playtest `special_mobs`. |
| `chat.combat.rune_drop` | observed | SkyHanni ChatFilter.kt matches `VERY RARE DROP!  (◆ End Rune I)`. Runic-mob drops unverified. |

## Deployables (#261)

`world.deployable.timer` matches the whole visible
name and seconds, optionally with minutes, e.g. `Radiant 29s`, `Plasmaflux 1m 5s` or
`Umberella 298s`. A bare `Black Hole` counts too: it has no time for about a second, then `Black Hole 179s`.
`world.deployable.owner` is the `Spawned by: <name>` line half a block (0.50 to 0.55) under a Black Hole's timer. The
slayer line `mob.spawned_by` has the same words, so position tells them apart (`DeployablePatterns.ownerGap`), both in
`MobReader` and in the feature. The recordings of 2026-12-17 show no name line near any of seven orbs. An orb's tag is
0.05 to 0.11 blocks over its head, a Black Hole's 2.5 to 2.8. Replacing a Black Hole shows both for one read.

An `entity_look` line holds what one named NPC or boss looks like, once per recording ([skins.md](progression/skins.md)).
The `entities` recording includes `head` for a stand with a player head and no visible name.
Its name is the catalogue item ID or `texture:<hash>`. The optional texture field retains the
hash for resolved heads. Both head and name-tag facts can include `age` in client ticks.
The separate `held_head` kind records the same fields for an unnamed stand holding a player head in its main hand.
Old lines have unknown age. A failed head hook disables that reader until restart.
Visible timers continue working. The reverse lookup uses the last path segment of the
base64 skin's `textures.SKIN.url`. For shared skins it prefers the DEPLOYABLE category
(Overflux shares a texture with the Master Key). The local Hypixel catalogue lists `WARNING_FLARE`,
`ALERT_FLARE` and `SOS_FLARE` as FIREWORK without skins, so their heads arrive as `texture:<hash>`. The feature
knows the three hashes from SkyHanni-REPO (`HeadSkins`, #1321); no live recording of ours has them yet.

Record each placement, walk away and back, and let overlapping tiers expire.

- Place your own of each kind and see that it warns, and that a neighbour's does not. Check what the game says when
  it refuses one (mana, cooldown). Check 18 blocks for the first three orbs and 20 for Plasmaflux. Orbs and flares currently count independently. Verify stacking.
- Compare each launched flare's skin with `HeadSkins`, and see whether the head is worn or held. Check 40 blocks from
  the stand and 180 seconds. A flare met late must say "up to".
- Read the first timer of Umberella and all lanterns (300 s expected, 600 s known). Check 30 blocks for Umberella and Mineshaft lanterns
  and the provisional 20 for Black Hole. Confirm Dwarven Lantern (catalogue icon `LANTERN`
  is named Golemheart Lantern; we read a tag of either name, as Feesh does; neither is recorded).

## Auctions

These patterns need a live recording. The four chat keys and three menu titles are in the
domain catalogue. The lore keys are local to `everyday.auctions`.

| Key | Confidence | Example |
| --- | --- | --- |
| `chat.auction.bid_placed` | unverified | no reference · `Bid of 1,000,000 coins placed for Hyperion!` |
| `chat.auction.outbid` | observed | SkyHanni AuctionOutbidWarning.kt · `[Auction] [MVP++] Alex outbid you by 59,083 coins for Firedust Dagger CLICK` |
| `chat.npc.sold` | observed | SkyHanni NpcDayLimitTracker.kt and Skysoft ProfitTrackerItemTracking.kt · `You sold Evergreen Chip x64 for 9,600,000 Coins!` |
| `chat.npc.bought` | observed | SkyHanni NpcTradeApi.kt and HoppityEggsManager.kt, Feesh InventoryItemPickupPublisher.kt · `You bought Treasure Bait x16!` |
| `chat.npc.buyback` | observed | Feesh InventoryItemPickupPublisher.kt · `You bought back Lily Pad x64 for 640 Coins!` |
| `chat.auction.sold` | observed | SkyHanni ShortenCoins.kt · `[Auction] Alex bought Atmospheric Filter for 2,650,000 coins CLICK` |
| `chat.auction.collected` | observed | SkyHanni PurseApi.kt · `You collected 1,732,500 coins from selling [Lvl 18] Griffin to [VIP+] Alex in an auction!` |
| `menu.your_bids` | observed | SkyHanni OwnInventoryData.kt · `Your Bids`, `(1/2) Your Bids` |
| `menu.manage_auctions` | observed | SkyHanni AuctionsHighlighter.kt · `Manage Auctions` · SkyHanni AuctionHouseCopyUnderbidPrice.kt |
| `menu.auction_view` | observed | SkyHanni OwnInventoryData.kt · `Auction View`, `BIN Auction View` |
| `menu.auction.price` | observed | SkyHanni AuctionsHighlighter.kt · `Top bid: 1,000 coins`, `Your bid: 500 coins` |
| `menu.auction.bidder` | unverified | `Bidder: [VIP+] Alex`, `Top bidder: You` |
| `menu.auction.ends` | observed | Skyblocker ItemUtilsTest.java · `Ends in: 1m 10s` |
| `menu.auction.status` | observed | SkyHanni AuctionsHighlighter.kt · `Status: Leading`, `You have been outbid!`, `Status: Expired!` |

Record a bid, a counterbid, a sale and collection, plus both sides of a live and expired
auction. Check rank prefixes, how the game marks your own bid, countdown rounding and any
extensions after a late bid. [Bids](everyday.md#auctions) uses the latest visible countdown.

## Fishing notices and Banshee

| Signal | Confidence | Evidence and interpretation |
| --- | --- | --- |
| `chat.fishing.chum_returned` | observed | Feesh `ChumBucketAutoPickupAlert.kt`. The full chat line supplies `bucket`. |
| `chat.fishing.moby_consumed` | observed | Feesh `ConsumablesPublishers.kt`. The icon before Fishing Wisdom may be any glyph. |
| `chat.fishing.own_death` | observed | Feesh `PlayerDeathAlert.kt`, SkyHanni `PlayerDeathManager.kt`. ` ☠ You were killed by Thunder.` supplies `name`. |
| `chat.fishing.chumcap_returned` | unverified | Feesh mentions both buckets in settings but only matches Chum Bucket. Record both pickups and check whether a warp produces either line. |
| `fishing.night` | derived | Verified `sidebar.time` via `SkyblockValues.TIME`. True from 7pm to before 6am. When `skyblock.time_visible` is false, fishing withdraws the value even though the sidebar reader keeps the previous time. |
| Banshee | observed | SkyHanni `MuteBanshee.kt` observes 20 raw pitches of `entity.ghast.ambient`. Its `ItemAbilityCooldown.kt` identifies Atomsplit at 31/63 and volume 0.15. Banshee volume and completeness of the pitch list need a Bayou recording. |

Both features use local `BOBBER_TENTHS` presence and a five-minute grace period,
independent of the fishing tracker. A warp starts a new window only after a fresh cast.

## Fishing bait (#236)

Record rod and bait lore, bag and sack menus and the festival sidebar. Live layout is still pending.

| Key | Confidence | Source | Example |
| --- | --- | --- | --- |
| `item.fishing.selected_bait` | unverified | no reference | `Selected Bait: Fish Bait`, `Bait: None` |
| `item.fishing.bait_remaining` | observed | SkyHanni FishingApi.kt | `Bait Remaining: 49` |
| `item.fishing.rod_type` | observed | SBO PartyEventHints.kt | `FISHING ROD`, also accepts fishing weapons |
| `menu.fishing.bait_storage` | observed | SkyHanni SackApi.kt, OldSkyblockMenu.kt | `Fishing Bag`, `Fishing Sack` |
| `menu.fishing.bait_stored` | observed | SkyHanni SackApi.kt | `Stored: 28,183/60.5k` |
| `sidebar.fishing.festival` | unverified | no reference | `Event: Fishing Festival 12m` |

`InventoryWatch` sends an optional `InventorySnapshot` of occupied SkyBlock slots on changes
outside screens (hotbar 0–8, storage 9–35). Without snapshots, held stacks, pickup deltas and
observed storage give partial counts. `FishingWatch` publishes `fishing.bobber_liquid` as
`water` or `lava` at first contact and clears it on removal. These platform signals are synthetic
in `FishingBaitTest`. Check them in the client as well as replaying menu facts.

## Wardrobe and loadouts (#337)

The three menu titles are verified above. Tick 12363 in `2026-12-14-menus.jsonl.gz` supplies page-one icon and hint examples. Keys without a reference reader still need a playtest. The data repository can
target the keys after domain catalogue registration. Until then the reader uses local defaults.

| Key | Confidence | Example |
| --- | --- | --- |
| `menu.wardrobe.selector` | verified | SkyHanni AbstractWardrobeApi.kt and `2026-12-17_15-08-49.jsonl` (25376, 25728), `2026-12-17_15-46-38.jsonl` (8214) · `Slot 10: Ready`, `Slot 3: Equipped`. Empty and Locked remain UNVERIFIED (no reference) |
| `menu.loadout.icon` | verified | 2026-12-14-menus.jsonl.gz (tick 12364, "Loadout 1" to "Loadout 12") (audit 2026-12-21) · `Loadout 7` |
| `menu.loadout.locked` | observed | SBO LoadoutKeybinds.kt · `Loadout 12 Locked` |
| `menu.loadout.equip_hint` | verified | silent recordings 2026-12-30 · `Left-click to equip!` stays on every usable icon |
| `chat.loadout.equipped` | observed | live recording 2026-12-30 (silent capture, three swaps) · `You equipped Loadout 1!`, `You equipped Loadout 2!`, `You equipped Loadout 3!` |
| `chat.loadout.renamed` | unverified | no reference · `You equipped Mining!` requires an exact icon name and a left click within two seconds |
| `menu.loadout.edit_hint` | verified | 2026-12-14-menus.jsonl.gz (tick 12364, every loadout icon) (audit 2026-12-21) · `Right-click to edit` |
| `menu.loadout.unused` | observed | SkyHanni LoadoutApi.kt · `You must customize this loadout first!`, `This loadout has to be customized first.` |

Armor and equipment selectors in slots 36–44 supply `number` and `state`. Unknown states use
the dye (lime equipped, gray ready, red locked) or pane (empty). Four rows above hold pieces.
Live Ready lore says `This slot is ready to be equipped.`, blank, `Click to equip!`.
Equipped says `This slot contains your current set.`, blank, `Click to unequip!`.
The shared signed stat reader handles `Health: +320 (+40) (+7) (+1,141.56)`,
`Mining Speed: +290 (+60) (+150)`, `Crit Chance: +15% (+15%) (+22.95%)` and
`Sea Creature Chance: +2.5%`. Ignore unsigned `Gear Score: 850 (2882)`.
`wd <page>` is UNVERIFIED (SkyOcean WardrobeItemSource.kt). Both loadout names supply `number`. Helmet and pet come from `loreValue`.
Chat gives the last equipped number. An edit hint alone remains a fallback from SkyHanni LoadoutApi.kt.
Equipment confirmations with `a` or `an` are excluded. See the [recording checklist](prices.md#wardrobe-and-loadouts-337).

## Equipment beside the inventory (#445)

`EquipmentPatterns` keeps these keys local. The stats title and four type lines come from
`2026-12-14-menus.jsonl.gz` (ticks 1305, 1494 and 2646). The first contents at 1305
stop at slot 32. Missing kinds stay unknown or retain their previous reading until a
bottom-row item arrives. The editor at tick 12434 is excluded.

| Key | Confidence | Example |
| --- | --- | --- |
| `menu.equipment.stats_title` | verified | 2026-12-14-menus.jsonl.gz and SBO EquipmentReader.kt · `Stats & Equipment`, `Your Equipment and Stats` |
| `item.equipment.type_line` | verified | 2026-12-14-menus.jsonl.gz (marked belt synthetic) · `EPIC NECKLACE`, `MYTHIC CLOAK`, `EPIC BELT`, `LEGENDARY GLOVES`, `a LEGENDARY BELT a` |
| `chat.equipment.equipped` | observed | SBO EquipmentReader.kt · `You equipped a Molten Necklace!` |

The Loadouts menu shows the worn pieces in slots 10, 19, 28 and 37 with these type lines, and comes back with the new ones
0.13 to 0.17 s after a swap, together with `You equipped Loadout 2!` in chat (silent recording 2026-12-30). The worn
loadout's own icon looks like every other: green name and `Left-click to equip!`.

The type accepts a dungeon prefix and maps bracelets to the gloves slot. Equipment Sets
reuses `menu.wardrobe.selector` above. The equipped column layout and chat timing need
[live checks](prices.md#equipment-beside-the-inventory-445-itemsequipment).

## Slayer profit (#338)

| Key | Confidence | Examples |
| --- | --- | --- |
| `chat.combat.slayer_autoslayer_bank` | observed | `Took 1.9k coins from your bank for auto-slayer...`, `25,000 coins were taken from your bank for Auto-Slayer.`, `1.9k coins were taken from your bank for Auto-Slayer.` (whole line, group `coins`) · SkyHanni SlayerProfitTracker.kt · fixed · Read Took … coins from your bank for auto-slayer... |

## Consumable lore hints (#371)

`ConsumeHints` matches whole, trimmed lore lines. The menu capture `2026-12-14-menus.jsonl.gz`
contains all four kinds of hint, mostly in recipe views. The drink and eat variants are predictions.
All four local patterns need verification on held items. Left-click hints do not qualify.

| Key | Confidence | Example |
| --- | --- | --- |
| `item.consume.right_click` | observed | SkyHanni ItemUtilsTest.kt · `Right-click to consume!`, `Right-click to drink!` |
| `item.consume.on_use` | observed | Hypixel item data (skysoft items.json), 2026-12-14-menus.jsonl.gz (audit 2026-12-21) · `Consumed on use` |
| `item.consume.tag` | observed | SkyHanni ItemUtilsTest.kt, 2026-12-14-menus.jsonl.gz (audit 2026-12-21) · `Consumable` |
| `item.consume.permanent` | observed | SkyHanni ItemUtilsTest.kt ("Consume to unwrap"), Hypixel item data (skysoft items.json), 2026-12-14-menus.jsonl.gz (audit 2026-12-21) · `Consume this item to add its`, `Consume this item to permanently` |

## Not done yet

Crystal Nucleus (#314) still needs a local replay, especially for party shares. Record the Crystals widget layout and status words,
the header and name indentation and line gap, placed, keeper, NPC and bundle messages and the party
prefix. Check sidebar spellings including Khazad-dûm, area transitions at entrances versus centres,
the Nucleus (513, 106, 524) and bounds X/Z 202–823, Y 31–188.

- Typed readers per widget and per area (commissions, slayer quest, dungeon run, garden): they
  build on `TabWidget` and `Sidebar.sections()` and belong with the features that need them.
- Action bar (health, mana, skill XP) and items (SkyBlock id, rarity, from custom data).
- Demand-driven readers: today the readers always run on SkyBlock. Each runs only when its input
  changed and the cost is small, but architecture 5.2 asks that no parser runs when nothing reads it.

### Active effects

See the [source table](#everyday-pattern-sources) and [Active effects](everyday.md#active-effects-283).

| Key | Expected input |
| --- | --- |
| `effects.remaining`, `effects.infinite` | `Remaining: 1h 23m 45s`, or `Infinite` in its place, in `menu.effects` |
| `effects.active_count` | VERIFIED · `Currently Active: 35` in `menu.effects`, also on a page or under a filter that lists fewer · live recording 2026-12-14 |
| `effects.tab` | observed · `God Potion: 4d`, `Agility IV 12:34` or `Hot Chocolate 1h 2m` · SkyHanni EffectApi.kt |
| `effects.footer_header`, `effects.footer_count` | `Active Effects:` and `You have 10 non-god effects.` |
| `effects.footer_god`, `effects.footer_hint` | VERIFIED · `You have a God Potion active! 4 days` and `Use "/effects" to see them!` · live recordings 2026-12-14 and -17, SkyHanni TabListReader.kt (`12 Hours`) |
| `effects.god_potion` | observed · `GULP! God Potion grants you powers for 28h 48m!` · SkyHanni EffectApi.kt |
| `effects.gained` | observed · `You drank an Agility Potion for 3m!` or `BUFF! You have gained Agility IV!` with optional TAB hint · SkyHanni CompactSplashPotionMessage.kt |
| `effects.cleared`, `effects.expired` | `You cleared all of your active effects!` or `Your Pest Repellent effect has expired!` |
| `effects.jyrre_consumed` | observed · `You consumed a Refined Bottle of Jyrre and gained +300 Intelligence for 60m!`, with a stat icon after the number · SkyHanni JyrreTimer.kt |
| `effects.moby_duck_consumed` | observed · `You consumed a Moby-Duck: Collector's Edition and gained +30☯ Fishing Wisdom for 60m!` · Feesh ConsumablesPublishers.kt |
| `effects.moby_duck_expiring` | observed · `Moby-Duck expires in 60s` · Feesh ConsumablesTimer.kt |
| `effects.moby_duck_expired` | observed · `Moby-Duck has expired!` · Feesh ConsumablesTimer.kt |
| `effects.salt_expired` | observed · `SALT: Your Lushlilac has expired!` · Feesh SaltExpiredAlert.kt |

## Foraging trees (#303)

[Tree progress](foraging.md) reads visible tags and plain chat on Galatea and Torrhus Canyon.

| Pattern | Confidence | Source and anchor | Expected plain text |
| --- | --- | --- | --- |
| `foraging.tree.progress` | observed | SkyHanni TreeProgressDisplay.kt | `FIG TREE 88%`, `MANGROVE TREE 5%`, `HELIX TREE 100%` · Name tag, `TREE` |
| `foraging.tree.cutters` | observed | Skyblocker TreeBreakProgressHud.java | `Alex`, `3 players`, `1 player` · Adjacent name tag |
| `foraging.tree.gift` | observed | SkyHanni ForagingTrackerLegacy.kt | `TREE GIFT` with optional surrounding spaces |
| `foraging.tree.share` | observed | SkyHanni ForagingTrackerLegacy.kt | `You helped cut 100% of the Fig Tree.`, `You helped cut 15.2% of the Mangrove Tree.` |
| `foraging.tree_gift.border` | observed | SkyHanni ForagingTrackerLegacy.kt | 64 separator characters |
| `foraging.tree_gift.rewards` | observed | SkyHanni ForagingTrackerLegacy.kt | +5 rewards gained! (hover) |
| `foraging.tree_gift.loot` | observed | SkyHanni ForagingTrackerLegacy.kt | Tender Wood x0-2 |
| `foraging.tree_gift.chance` | observed | SkyHanni ForagingTrackerLegacy.kt | Signal Enhancer (0.4%) |
| `foraging.tree_gift.bonus` | observed | SkyHanni ForagingTrackerLegacy.kt | BONUS GIFT |
| `foraging.tree_gift.drop` | observed | SkyHanni ForagingTrackerLegacy.kt | Chameleon (0.08%) |
| `foraging.tree_gift.book` | observed | SkyHanni ForagingTrackerLegacy.kt | Enchanted Book (Karma I) |
| `foraging.tree_gift.phantom` | observed | SkyHanni ForagingTrackerLegacy.kt | A Phanflare fell from the Tree! |
| `foraging.tree_gift.multiple` | unverified | Skysoft ProfitDropMessages.kt has no captured example | BONUS GIFT (2) |
| `foraging.tree_gift.variant` | unverified | Skysoft ProfitDropMessages.kt has no captured example | Chance range or trailing count, possibly from a chat mod |
| `foraging.tree_gift.helix` | unverified | no reference examples | You helped cut 100% of the Helix Tree. |
| `foraging.tree_gift.desert` | unverified | no reference examples | Desert Whispers x75 |
| `foraging.tree_gift.rune` | unverified | no reference examples | Rune icon before a name |
| `foraging.tree.timber` | observed | Skyblocker TreeFelledNotification.java | `TIMBER! You felled the entire Fig Tree!`, `TIMBER! You felled the entire Mangrove Tree!` |
| `mob.foraging.tree_protected` | observed | Foraging Planner TreeWarnings.java | `Tree Protection Order` · Name tag over a tree |

Additional plain labels used by the foraging readers follow. Observed rows include the reference format. Fallbacks such as prefixed lasso chat and countdown durations still need a recording.

| Key | Confidence | Source | Label |
| --- | --- | --- | --- |
| `menu.hunting_box.owned_prefix` | observed | SBO ShardStock.kt | Owned: prefix identifies malformed counts to skip |
| `menu.foraging.sweep_perk` | observed | SkyHanni HotfData.kt | Sweep |
| `menu.foraging.hotf_heart` | observed | SkyHanni HotfData.kt | Heart of the Forest |
| `menu.foraging.hotf_reset` | observed | SkyHanni HotfData.kt | Reset Heart of the Forest |
| `menu.foraging.hotf_filler` | unverified | no reference | Tier 2, HotF Locked, navigation buttons |
| `item.foraging.frog_mask_region` | observed | SkyHanni misc.frogmask description.active / Skysoft items.json FROG_MASK | Today's region: Dark Thicket / Today's region: Jungle Island (stripped helmet lore) |
| `item.foraging.hunting_toolkit` | unverified | no reference | Hunting Toolkit in the held item name |
| `menu.hunting_toolkit.title` | observed | SkyHanni HuntrapMisclickPrevention.kt, Skyblocker HuntingMenu.java | Hunting Toolkit menu title |
| `menu.hunting_toolkit.trap_empty` | observed | SkyHanni HuntrapMisclickPrevention.kt | Status: EMPTY lore line on a huntrap |
| `foraging.critter.name` (Lotum) | observed | Skysoft LotumHelper.kt and Bazaar recording 2026-12-14_09-51-05 | Whole name `Lotum` or `Lotum Shard` with the usual plural support |
| `foraging.critter.lotum_tag` | observed | Skysoft LotumHelper.kt | Word `Lotum` inside a tag, excluding shard names. Full format unknown. |
| `foraging.critter.name` | observed | SkyHanni ShulkerFinder.kt, SkyHanni BirriesHighlighter.kt | Birries, Hideonleaf, Hideonsun with optional shard suffix |
| `foraging.critter.name` (local species) | observed | Skyblocker en_us.json hunting.moongladeMobs, SkyHanni ModernIslandExceptions.kt, Skysoft SkyBlockMobEntityMatcher.kt | Shellwise, Coralot and Blue Jay with the shared optional shard suffix |
| `foraging.wood.name` | unverified | no reference | Fig Log, Enchanted Oak Wood and other wood aliases |
| `foraging.lasso.stamina` | observed | Skyblocker LassoHud.java | 20 spaces in two coloured runs, accepts 8–64 |

Record two Fig trees and one Mangrove, including one shared cut and one walk-away.
Check colour-free tags for all three types, especially the Helix name in Torrhus Canyon.
Measure cutter offsets and check for a bare name, `Cut by: <name>` or a player count.
Look for other players' tags within 48 blocks, a final 100% reading and how long tags
linger. Capture the gift separator, leading spaces, share and TIMBER spelling. Compare
shares above and below 10% to check whether every fell produces a gift.

## Chat filter (#339)

All examples describe plain chat before display filtering. These keys identify the patterns
for data-repo corrections. The direct `ChatFilter` callback currently uses the bundled
expressions. It cannot resolve remote overrides through the chat subscriber API.

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.filter.warping` | observed | SkyHanni ChatFilter.kt · `Warping...` or a warp to your island |
| `chat.filter.sending` | observed | SkyHanni ChatFilter.kt · Server send or join request ending in `...` |
| `chat.filter.profile` | observed | SkyHanni ChatFilter.kt · Profile name, profile ID or SkyBlock welcome |
| `chat.filter.ability_damage` | observed | Skyblocker ImplosionFilter.java · Ability hit count and damage |
| `chat.filter.cooldowns` | observed | Skyblocker AbilityFilter.java · Cooldown in seconds or blocks in the way |
| `chat.filter.lobby_joins` | observed | SkyHanni ChatFilter.kt · Player joined the lobby, optional rank and arrows |
| `chat.filter.logins` | observed | Skysoft ChatTabMessageRouter.kt (audit 2026-12-21) · Friend or guild join or leave |
| `chat.filter.kill_combo` | observed | Skyblocker ComboFilter.java · Kill combo bonus or expiry |
| `chat.filter.transactions` | observed | SkyHanni ChatFilter.kt · Escrow, order claim, auction setup, deposit, withdrawal or BIN claim ending in `...` |
| `chat.filter.autopet` | observed | Skyblocker AutopetFilter.java · `Autopet equipped your [Lvl 43] Wolf!` with optional `VIEW RULE` |
| `chat.filter.heals` | observed | Skyblocker HealFilter.java · Self or player heal with health amount |
| `chat.filter.teleport_pads` | observed | Skyblocker TeleportPadFilter.java · Named source and destination pads or missing destination |
| `chat.filter.show_off` | observed | Skyblocker ShowOffFilter.java · Player holding, wearing, owning or befriending a bracketed item or pet |
| `chat.filter.guild_exp` | observed | SkyHanni ChatFilter.kt · SkyBlock GEXP earned or `+70 Event EXP` |
| `chat.filter.sky_mall` | observed | Skyblocker SkyMallFilter.java · Daily Sky Mall buff or disable-message hint |
| `chat.filter.announcements` | observed | SkyHanni ChatFilter.kt · Fire Sale, rank or store promotion |
| `chat.filter.watchdog` | observed | SkyHanni WatchdogHider.kt · Watchdog frame, Watchdog and staff ban counts or blacklisted mods warning |
| `chat.filter.deaths` | observed | SkyHanni DungeonDeathCounter.kt · `☠ Someone died.` or named killer, excluding `You` |
| `chat.filter.dungeon_class` | observed | SkyHanni ChatFilter.kt · Doubled solo class stats or milestone |
| `chat.filter.dungeon_noise` | observed | SkyHanni DungeonChatFilter.kt · Locked or searched chest, ineffective lever or stone, Fairy revive stone |
| `chat.filter.achievements` | observed | SkyHanni ChatFilter.kt · Framed or plain achievement unlock or achievement reward |
| `chat.filter.chest_picked` | observed | SkyHanni PowderMiningChatFilter.kt · You have successfully picked the lock on this chest! |
| `chat.filter.chest_looted` | observed | SkyHanni PowderMiningChatFilter.kt · This chest has already been looted. |
| `chat.filter.tool_power` | observed | SkyHanni PowderMiningChatFilter.kt · Breaking Power 6 for Ruby Gemstone Block or 4 for Mithril; live an icon stands before "Breaking Power" |
| `chat.filter.blank_lines` | observed | SkyHanni ChatFilter.kt · Empty, whitespace or ten or more separator characters |
| `chat.filter.ads` | observed | Skyblocker AdFilter.java · Public player prefix and message containing an ad keyword |
| `chat.filter.trees` | observed | SkyHanni ChatFilter.kt unmineable-tree · Tree regenerating or too tough |
| `chat.filter.hunting` | observed | SkyHanni ChatFilter.kt redundant-comments, swoop-axe-message · Four fixed lines |
| `chat.filter.captures` | observed | Skyblocker CritterCaptureFilter.java · `CAPTURE!` and anything after it |
| `chat.filter.loot_share` | observed | Feesh HideLootshareMessages.kt, ShardsCaughtPublisher.kt, SkyHanni AttributeShardsData.kt · Loot or shards for assisting a player, or from a player's catch |
| `chat.filter.lottery` | observed | Skyblocker LotteryFilter.java, BeekeeperFilter.java, live recording · New day, new buff and settings hint |
| `chat.filter.factory` | observed | SkyHanni ChatFilter.kt (wording, no captured example) · Promotion, barn capacity, chocolate per click |
| `chat.filter.sacrifices` | observed | SkyHanni ChatFilter.kt · Another player turned an item into Dragon Essence, their bonus loot |
| `chat.filter.parkour` | observed | SkyHanni ChatFilter.kt · Started, reached checkpoint |
| `chat.filter.event_level` | verified | SkyHanni ChatFilter.kt, live recording · Event Level, Event Silver, `# LEVEL UP! #` |
| `chat.filter.network` | observed | SkyHanni ChatFilter.kt · Tournament, tipped players, Generosity |
| `chat.filter.reminders` | observed | SkyHanni ChatFilter.kt seasonal-bundles, legacyItems · Unclaimed rewards, Legacy Items |
| `chat.filter.reward_npc` | observed | SkyHanni ChatFilter.kt seasonal-bundles · `Talk to the ... in the ...!`, only right after unclaimed rewards |
| `chat.filter.visitors` | observed | SkyHanni GardenVisitorChat.kt · `Banker Broadjaw has arrived on your Garden!` |
| `chat.filter.visitor_talk` | observed | SkyHanni GardenVisitorChat.kt · `[NPC] <name>: ...`, only for a waiting visitor |

See [the recording checklist](everyday.md#chat-filter-339) for wording and line boundaries.

## Trophy fish collection (#340)

Odger menu and inventory names use SkyHanni TrophyFishApi.kt and Skyblocker TrophySpecialEffects.java. Reuse `chat.fishing.trophy_fish` for catches. A complete row
requires four distinct tiers. A cross clears that tier, while a partial row changes nothing.

| Key | Confidence | Source | Examples and groups |
| --- | --- | --- | --- |
| `menu.fishing.trophy_fish` | observed | SkyHanni TrophyFishManager.kt | `Trophy Fish`, `Trophy Fishing` |
| `menu.fishing.trophy_tier` | observed | SkyHanni TrophyFishManager.kt | `Bronze ✔ (12)`, `Diamond ✖`, `Gold ✔ (1,204)` give `tier` and optional `count` |
| `menu.fishing.trophy_rank` | unverified | no reference | `Novice Trophy Fisher`, `Master Trophy Fisher` give `rank` |
| `menu.fishing.trophy_rank_caught` | unverified | no reference | `Caught 0 / 15`, `Caught 14 / 18` give `caught` and `goal` |
| `menu.fishing.fillet` | unverified | no reference | `Fillet Trophy Fish` |

Check these against [an Odger recording](combat-fishing.md#trophy-fish-collection-340-fishingtrophy_collection).
Neither `Bronze Hunter Helmet` nor `Caught 3 / 18` is a tier line.

## Creature routes

| Key | Confidence | Source | Example |
| --- | --- | --- | --- |
| `mob.fishing.puddle_hop` | UNVERIFIED | no reference | `RIBBIT` |
| `mob.fishing.puddle_wait` | UNVERIFIED | no reference | `COME AND GET ME!` |
| `chat.fishing.puddle_last_hook` | UNVERIFIED | no reference | `Wow! You caught me!` |
| `chat.fishing.puddle_perfect` | UNVERIFIED | no reference | `Wow! You're a master jumper! Here's a bonus; on me!` |

## Trophy frogs (#640)

| Key | Confidence | Source | Examples |
| --- | --- | --- | --- |
| `chat.fishing.trophy_frog` | OBSERVED | Feesh TrophyCatchPublisher.kt (TROPHY_FROG_CATCH_PATTERN and its examples; audit 2026-12-21: any icon, optional ` x<count>`) | `TROPHY FROG! You caught a Common Frog BRONZE.`, `TROPHY FROG! You caught a Common Frog BRONZE x2!` |
| `chat.fishing.trophy_discovery` | OBSERVED | Feesh TrophyCatchPublisher.kt (NEW_FROG_DISCOVERY_PATTERN; frogs and fish share the line), Skyblocker special/TrophySpecialEffects.java (audit 2026-12-21) | `NEW DISCOVERY: Cave Frog DIAMOND`, Bronze examples from Feesh |
| `menu.fishing.trophy_frogs` | OBSERVED | Feesh InventoryItemPickupPublisher.kt (a chest title containing "Trophy Frogs") (audit 2026-12-21) | `Trophy Frogs`, `Trophy Frog` |

Reuses `menu.fishing.trophy_tier` (OBSERVED for Odger in SkyHanni TrophyFishManager.kt).
Its application to frog lore such as `Bronze ✔ (12)` and `Diamond ✖` is unverified.

## Item details

`ItemDetailPatterns` reads plain lore. Live examples come from the 2026-12-14 and
2026-12-17 recordings. Installed modules are identified by position and custom data.

| Key | Confidence | Source | Examples |
| --- | --- | --- | --- |
| `item.details.tank` | observed | live and SkyOcean DrillLoreModifier.kt | `Fuel Tank: Not Installed`, `Mithril-Infused Fuel Tank`, `Gemstone Fuel Tank`, `Perfectly-Cut Fuel Tank` |
| `item.details.tank_size` | observed | live | `10,000 Max Fuel Capacity`, `100,000 Max Fuel Capacity` |
| `item.details.tank_cooldown` | observed | live | `-2% Pickaxe Ability Cooldown`, `-10% Pickaxe Ability Cooldown` |
| `item.details.engine` | observed | live and SkyOcean DrillLoreModifier.kt | `Drill Engine: Not Installed`, `Titanium Drill Engine`, `Amber-Polished Drill Engine` |
| `item.details.engine_stat` | observed | live | `+600 Mining Speed`, `+100 Mining Fortune` |
| `item.details.module_none` | observed | live | `Upgrade Module: Not Installed` |
| `item.details.part_hint` | observed | live | `Apply Drill Parts to this Drill by` |
| `item.details.pet_candy` | observed | live and SkyOcean PetCandy.kt | `(6/10) Pet Candy Used`, `(10/10) Pet Candy Used` |
| `item.details.pet_max` | observed | live and SkyOcean PetCandy.kt | `MAX LEVEL` |
| `item.details.egg_step` | observed | Skysoft data/item_list/items.json PREHISTORIC_EGG | `4,000: 50% for a Common Armadillo!`, `10,000: 50% for an Uncommon Armadillo!`, `100,000: 100% for a Legendary Armadillo!` |
| `item.details.midas_paid` | observed | SkyOcean MidasPaidBreakdownModifier.kt (label only, amount unverified) | `Price paid: ` |

## Enchantment lore (#345)

Synthetic examples matched against plain item lore and checked against custom data.

| Key | Confidence | Source | Examples |
| --- | --- | --- | --- |
| `everyday.nearby.chumcap` | OBSERVED | SkyHanni features/fishing/ChumBucketHider.kt (suffix), Feesh features/overlays/NearbyEntitiesCounter.kt (substring). Names illustrative, full title needs recording. | `Sam's Chumcap Bucket`, `Alex_7's Chumcap Bucket` |
| `items.enchant_entry` | observed | SkyHanni EnchantParser.kt · Item lore entry | `Sharpness VI`, `Ultimate Wise V`, `Bane of Arthropods 7`, `Compact VII 152,004`, `Champion IV 612.3k`, `Bobbin' Time III`, `Triple-Strike V` |
| `items.enchant_line` | observed | SkyHanni EnchantParser.kt · Item lore line | `Ultimate Wise V, Champion VI, Cleave V`, `Critical VI, Ender Slayer VI, Execute V`, `Sharpness VII` |

## Heart of the Forest (#341)

The menu title is already verified. SkyHanni reads the Forest Whispers header. The short
`Whispers` label is a guess. Check the widget header and indented lines, plus
leading spaces and an optional `You have` before reset chat.

| Key | Confidence | Source | Examples |
| --- | --- | --- | --- |
| `menu.foraging.hotf_level` | observed | SkyHanni HotfData.kt | `Level 3/50, Level 50, Level 2/5 (+1)` |
| `menu.foraging.hotf_enabled` | observed | SkyHanni HotfData.kt | `ENABLED` |
| `menu.foraging.hotf_selected` | observed | SkyHanni HotfData.kt | `SELECTED, SELECTED!` |
| `menu.foraging.hotf_disabled` | unverified | no reference | `DISABLED, Click to select!` |
| `menu.foraging.hotf_locked` | observed | SkyHanni HotfData.kt | `Forest!, Requires Strength Boost, Requires Tier 5, Click to unlock!, LOCKED` |
| `menu.foraging.hotf_cost` | unverified | no reference | `Cost, Cost: 1,331 Forest Whispers` |
| `menu.foraging.hotf_price` | unverified | no reference | `1,331 Forest Whispers, 1,331 Desert Whispers, 1 Token of the Forest` |
| `menu.foraging.hotf_tokens` | observed | SkyHanni HotfData.kt | `Token of the Forest: 3, Tokens of the Forest: 3` |
| `menu.foraging.hotf_spent` | unverified | no reference | `Tokens Spent: 9` |
| `menu.foraging.hotf_refund` | observed | SkyHanni HotfData.kt | `- 9 Token of the Forest, - 114,060 Forest Whispers` |
| `menu.foraging.hotf_tier` | unverified | no reference | `Tier 4, Tier 4/7` |
| `menu.foraging.hotf_whispers` | observed | SkyHanni HotfData.kt | `Forest Whispers: 25,271` |
| `tab.foraging.whispers` | observed | SkyHanni TabWidget.kt | `Whispers: 25,271, Forest Whispers: 25,271` |
| `chat.foraging.hotf_reset` | observed | SkyHanni HotfData.kt | `Reset your Heart of the Forest! Your Perks and Abilities have been reset.` |

## Garden blocks per second (#352)

No new text pattern. The local `BlockBroken` IDs below are **unverified** on Hypixel.
With the `minecraft:` namespace they are `wheat`, `carrots`, `potatoes`, `sugar_cane`,
`nether_wart`, `melon`, `pumpkin`, `carved_pumpkin`, `cactus`, `cocoa`, `red_mushroom`,
`brown_mushroom`, `sunflower` (Moonflower when `garden.crop` says so) and `rose_bush`
(Wild Rose). Confirm the actual IDs, one callback per predicted hit including columns
and whether Cactus Knife breaks reach the client. The event lacks growth stage and
server confirmation. See the [lane checks](garden.md#blocks-per-second-352-gardenbps).

## Garden speed and look (#360)

| Key or read | Confidence | Examples or interpretation |
| --- | --- | --- |
| `PlayerPosition.walkSpeed()` | unverified | Divide movement speed by the vanilla sprint multiplier when present, multiply by 1000 and round. Compare with menu Speed and boots caps 155 and 400. |

## Lottery and Beekeeper

| Key | Confidence | Source | Examples |
| --- | --- | --- | --- |
| `chat.foraging.daily_perk_new_day` | observed | Skyblocker LotteryFilter.java and BeekeeperFilter.java, SkyHanni ChatFilter.kt, live | New day! Your Lottery buff changed! |
| `chat.foraging.daily_perk_buff` | observed | SkyHanni HotxPatterns.kt misc.hotx.perk.generic, live | New buff: Gain +10\uE023 Sweep. |
| `foraging.lottery_kind` | observed | SkyHanni HotfApi.kt LotteryPerk, Skyblocker LotteryFilterTest.java | Gain +50☘ Mangrove Fortune. |
| `foraging.beekeeper_kind` | observed | SkyHanni HotfApi.kt BeekeeperPerk | Honeyhives refill 20% faster. |
| `menu.foraging.daily_perk_current` | observed | SkyHanni HotxPatterns.kt misc.hotx.perk.item.before | Your Current Effect |
| `menu.foraging.daily_perk_bullet` | observed | SkyHanni HotxPatterns.kt misc.hotx.perk.generic | ■ Gain +5% ∮ Sweep. |

## Sweep (#349)

Both ∮ and U+E023 are accepted. Match the indented Stats entry after the tab reader strips indentation.

| Key | Confidence | Source | Examples |
| --- | --- | --- | --- |
| `chat.foraging.sweep_details` | observed | SkyHanni CompactSweepDetails.kt, Skyblocker SweepDetailsListener.java | `Sweep Details: 142.5∮ Sweep`, `Sweep Details: 1,204∮ Sweep`, `Sweep Details: 88 Sweep` |
| `chat.foraging.sweep_tree` | observed | SkyHanni CompactSweepDetails.kt | `  Fig Tree Toughness: 7 12.84 Logs`, `  Mangrove Tree Toughness: 50 6.95 Logs`, `  Oak Tree Toughness: 0 35 Logs` |
| `chat.foraging.sweep_penalty` | observed | SkyHanni CompactSweepDetails.kt | `  Axe throw: -50% Sweep 6.42 Logs`, `  Wrong Style: -50% Sweep 3.47 Logs Cut the trunk first!`, `  Wrong Style: -50% Sweep 1.2 Logs Cut the branches and the trunk first!` |
| `tab.foraging.sweep` | observed | Skyblocker SweepOverlay.java | `Sweep: ∮142`, `Sweep: 142.5`, `Sweep: ∮1,204` |
| `item.foraging.throwing_axe_ability` | observed | Skysoft ThrowingAxeHelper.kt, items.json lore | `Ability: Throwing Axe  RIGHT CLICK` |
| `menu.foraging.sweep_perk_level` | observed | SkyHanni HotfData.kt | `Level 13/50`, `Level 50`, `Level 2/50 (+1)` |

## Connection timing (#346)

The `network` fact closes every 20 connected client ticks, roughly once a second. Arrival
and close stamps use monotonic milliseconds with an arbitrary origin. Compare differences
only. The latest world counter and arrival belong to this window. Heartbeat gaps include
the previous window's last arrival. Consecutive duplicate ids are skipped. The first and
last ids are diagnostic. A null count means the tick hook is missing, zero means no new
heartbeats. Up to 40 passive round trips, positive own tab latency when available and the
longest client tick gap are captured too.

Optional `defaultClockTicks` is the dimension clock at window close. The existing time hook
checks for an update to this level's default clock on the client thread before sampling it.
Vanilla 26.4 advances the clock at its supplied rate between updates and corrects it on sync.
Missing sync, a missing hook and older recordings give null. In the Crystal Hollows divide
by 24,000 for the F3 day. The separate `gameTime` counter can be around 1.43 billion there. No text patterns are involved.

```json
{"tick":1200,"type":"network","fact":{"atMillis":5123456,"windowMillis":1003,"serverTicks":20,"tickGapMillis":61,"sinceTickMillis":12,"firstTickId":-3120,"lastTickId":-3101,"defaultClockTicks":288000,"gameTime":884213,"gameTimeAtMillis":5123020,"pings":[],"listedLatency":43,"clientGapMillis":55}}
```

**Unverified on Hypixel.** Record a busy Hub for two minutes with `/sbu record start`, opening the F3 network charts for
the second minute. Warp to an island and back, then try `/limbo` for 30 seconds. Ideally include
real lag in a full Hub or a Dungeon boss phase. Finish with `/sbu record stop` and scrub names.
Check for one heartbeat per tick and increasing ids, world-time packets every 20 ticks with
normal counter progress on islands, in lobbies, in dungeons and in Limbo, how accurate and
frequent own tab latency updates are, and the gap and counter jump during a warp.

## Server heartbeats (#503)

Hypixel sends one ping packet per server tick; SkyHanni, Skyblocker and Odin all count it as the
tick. The `network` fact above sums them per second. The `heartbeat` fact is one of them, in packet
order with chat, and reaches features as the experimental `ServerHeartbeat` event.

```json
{"tick":1200,"type":"heartbeat","fact":{"count":24017,"atMillis":5123456}}
```

`count` runs from joining, whether or not anyone listens. Consecutive duplicate ids count once.
`atMillis` is the arrival on the network thread, on the clock of the `network` fact. Facts are
captured only while a feature listens or `/sbu record` runs (about 20 short lines a second).
Recordings from before 2026-12-22 have none and replay with the once-a-second estimates, as the game
does when the hook is missing. `TickClock` in `features/dungeons` counts from a chat line, drops a
count with a gap and stops trusting heartbeats that disagree with world time.

**Unverified on Hypixel**: no live recording has these facts yet. Compare `count` with `gameTime` in
a dungeon recording: both should advance by 20 per world-time packet, also under lag.

## Damage numbers (#355)

| Key | Confidence | Source | Synthetic examples |
| --- | --- | --- | --- |
| `combat.damage_splash` | observed | Shared `api.world.DamageSplash`. Visible floating name, independent stars, grouped or compact amount, spaces inside the stars and a decimal comma from other mods (`✧ 3,7M ✧`), optional source glyphs | `12,345`, `987`, `✧1,234,567✧`, `✯98,765,432✯`, `5,000❤`, `✧45,210✧♞` · SBO LootshareDisplay.kt, Skyblocker CompactDamage.java, SkyHanni DamageIndicatorManager.kt · fixed · Parse k/M/B, independent stars and stacked source glyphs |

A hit may produce a drifting invisible armour stand for about a second. Normal text may be
grey, crits may run from white through yellow to red, and abilities may have distinct colours.
Check these with screenshots alongside the [recording checklist](combat-fishing.md#not-done-yet).
A nearby number alone cannot identify the attacker.

## Mob type icons (#588)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `mob.combat.shuriken` | observed | Feesh EntityUtils.kt captured `[Lv600] ♆⚙♣ Lord Jawbus 6.3M/100M❤ ✯✯Ж`. SBO OverlayExamples.kt and DianaMobDetect.kt show U+E01A. Only stars after health or hits count. |
| `mob.combat.type_icons` | observed | SkyHanni MobFilter.kt / HideMobNames.kt / DungeonLividFinder.kt, SBO OverlayExamples.kt: `[Lv1] \uE084 Graveyard Zombie 100/100❤`. |

The glyph-to-type table is data in `MobType`, inferred from the resource pack's alphabetical order with three anchors. Playtest step `mob_types` checks the rest.

## Personal secrets (#353)

Examples use plain text. See [recording checks](dungeons.md#personal-secrets-dungeonssecrets-353).

| Key | Confidence | Example and checks |
| --- | --- | --- |
| `chat.dungeon.summary_secrets` | observed | Odin ExtraStats.kt (audit 2026-12-21) · Centred `Secrets Found: 14` or `Secrets Found: 3 (NEW RECORD!)`. Check personal versus team and failed runs. |
| `chat.dungeon.chest_searched` | observed | SkyHanni DungeonChatFilter.kt — `This chest has already been searched!` after reopening a looted chest. |
| `chat.dungeon.chest_locked` | observed | SkyHanni DungeonHighlightClickedBlocks.kt `dungeons.highlightclickedblock.locked`, Odin SecretClicked.kt read only `That chest is locked!`. Also accepts `This chest is locked!` from our dungeon noise examples. |
| `chat.dungeon.lever_used` | observed | SkyHanni DungeonChatFilter.kt not-possible messages, `This lever has already been used.` |
| `chat.dungeon.lever_opened` | observed | SkyHanni DungeonHighlightClickedBlocks.kt `dungeons.highlightclickedblock.lever`, `You hear the sound of something opening...` |
| `item.dungeon.healing_potion` | observed | Odin EventDispatcher.kt `dungeonItemDrops` (five splash potion names), Skyblocker SecretWaypoint.java `SECRET_ITEMS` (Healing VIII) |
| `tab.dungeon.party_size` | observed | SkyHanni TabWidget.kt — `Party (3)` with one to five members. |
| `tab.dungeon.party_member` | observed | SkyHanni DungeonApi.kt — `[312] [MVP+] Player1 ♲ (Mage L)`, `[VIP] Player2 (Tank XL)`, `Player3 (DEAD)`, `[88] Player4 (Archer)`. Check emblems and empty slots. |
| `mob.dungeon.secret_bat` | unverified | no reference — `Bat` or `Secret Bat`. Bats may lack name tags entirely. Then this never fires and their secrets normally count for others until the summary. |

## Player trade (#351)

The existing `menu.player_trade` identifies the menu. The coin name and cancellation still need a capture.

| Key | Confidence | Source | Examples |
| --- | --- | --- | --- |
| `menu.trade.partner` | observed | SkyHanni TradeValue.kt · Title, optional rank | `You       Player`, `You          [MVP+] Player_2` |
| `menu.trade.coins` | unverified | no reference · Offer without a SkyBlock id | `1.5M coins`, `250,000 coins`, `12k Coins` |
| `menu.trade.coins_exact` | observed | SkyHanni TradeValue.kt · Matched coin item's lore | `1,500,000`, `(250,000)` |
| `chat.trade.completed` | observed | SkyHanni CarryTracker.kt · Chat, anchor `Trade completed` | `Trade completed with Player!`, `Trade completed with [VIP+] Player_2!` |
| `chat.trade.cancelled` | observed | Feesh InventoryItemPickupPublisher.kt (audit 2026-12-21) · Chat, anchor `cancelled the trade` | `You cancelled the trade!`, `Player cancelled the trade!` |

## Pickup log (#358)

The log pairs inventory changes and menu shifts with sack hover rows. It reuses
`chat.sacks.summary`, `chat.sacks.hover_row`, `chat.sacks.hover_more` and
`chat.sacks.hover_header`. All four are observed. Capture the hover layout to verify it locally.
See [the recording checklist](everyday.md#pickup-log-358).

## Commission route (#362)

No new text pattern. `CommissionTargets.open` supplies open jobs and `MiningPatterns.COMMISSION`
identifies DONE rows in the existing widget. Sidebar areas come from `SkyblockValues.AREA`.
The words in `CommissionPlaces` map already parsed names to destinations. These associations
and the [route coordinates](mining.md#commission-route-362) still need live recordings.

## Moonglade Beacon (#361)

Check the pause label and countdown in the [Galatea recording](foraging.md#moonglade-beacon-361).

| Key | Confidence | Example and checks |
| --- | --- | --- |
| `menu.foraging.beacon_tune` | observed | SkyHanni ForagingBeaconSolver.kt. `Tune Frequency` or `Upgrade Signal Strength`. Check glint and row order. |
| `menu.foraging.beacon_color` | observed | SkyHanni ForagingBeaconSolver.kt. `Current color: Light Blue`, `Current color: Red`. Compare with your pane. |
| `menu.foraging.beacon_speed` | observed | SkyHanni ForagingBeaconSolver.kt. `Current speed: 3`. Check range and wrap. |
| `menu.foraging.beacon_pitch` | observed | SkyHanni ForagingBeaconSolver.kt. `Current pitch: Low` or `Current pitch: Normal`. Compare with both rows' notes. |
| `menu.foraging.beacon_pause` | unverified | no reference. `Pause`, `Paused` or `Resume`. Check name, lore and guessed lime dye resume item. |
| `tab.foraging.beacon_cooldown` | observed | SkyHanni ForagingBeaconWarning.kt. In Moonglade Beacon widget, `Cooldown: AVAILABLE`, `Cooldown: 12m 30s`, `Cooldown: 1h 2m` or `Cooldown: 45s`. |
| `tab.foraging.beacon_widget` | observed | SkyHanni TabWidget.kt (MOONGLADE_BEACON, any "... Beacon" header) · `Moonglade Beacon` (new 2026-12-21) |

## Lasso (#374)

The [lasso HUD](foraging.md#lasso-374) reads the stamina bar structurally. Its plain name
is 8–64 spaces. The read-only styled tag observer merges adjacent spans of equal colour
and follows the shrinking one of two runs. One run means full on first sight and empty
thereafter. Blank names have no position in the mob feed. The visible cue does.

| Key | Confidence | Example and checks |
| --- | --- | --- |
| `foraging.lasso.reel` | observed | SkyHanni LassoDisplay.kt. `REEL`, `  REEL  ` or `REEL!` near the creature. Check stand ID and offset. |
| `foraging.lasso.caught` | observed | SkyHanni AttributeShardsData.kt. `You caught a Cinderbat Shard!` or `LASSO! You caught a Hideonleaf Shard!`. Extra proof only. |

## Shards (#384)

The [Shards card](foraging.md#shards-384) matches whole plain chat lines independently of
lasso and fishing. The patterns live in `api.skyblock.ShardLines`; the Pickup log and My profit read the same ones. The `name` group omits the shard suffix. Where a quantity can appear,
`count` holds just the digits and separators. A missing quantity means one.

| Key | Confidence | Example and checks |
| --- | --- | --- |
| `foraging.shards.hunt` | observed | SkyHanni AttributeShardsData.kt. `LASSO! You caught x2 Hideonleaf Shards!` Also matches `You caught x2 Bal Shards!`. |
| `foraging.shards.fishing` | observed | SkyHanni AttributeShardsData.kt. `GREAT CATCH! You caught Water Snake Shard x3!` Includes U+E025 and other catch qualities, and the doubled article in `You caught an a Shinyfish Shard!`. |
| `foraging.shards.loot_share` | observed | SkyHanni AttributeShardsData.kt, SBO Tracker.kt. `LOOT SHARE! You received 2x Birries Shards for assisting Finch!` Also accepts the from-player ending. |
| `foraging.shards.charm` | observed | SkyHanni AttributeShardsData.kt, SBO Tracker.kt. `CHARM! You charmed the Haggard and received 1 Haggard Shard!` The reward can differ from the charmed creature. |
| `foraging.shards.capture` | observed | SkyHanni AttributeShardsData.kt. `CAPTURE! You found the Hideyho, and as a reward they gave you 4x Hideyho Shard!` Also matches the caught/gained and he/she/it variants. |
| `foraging.hideyho.first_found` | observed | SkyHanni HideyhoFinder.kt first-found. `[MOB] Hideyho: Hehe, you found me!` |
| `foraging.hideyho.hiding` | observed | SkyHanni HideyhoFinder.kt begin-hiding. `[MOB] Hideyho: No peeking!` |
| `foraging.hideyho.found` | observed | SkyHanni HideyhoFinder.kt found-after-hiding. `[MOB] Hideyho: Aah! You found me!` |
| `foraging.safari.captured` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt captured-mobs. `Captured Mobs: 0`, `Captured Mobs: 14`. Also accepts thousands separators. |
| `foraging.safari.tag` | observed | Skysoft SafariCritterDetector.kt (icon first and name last), Skyblocker SafariGlowAdder.java (SPARKLING). Constructed example `\uE087 SPARKLING Gimmiegold`. Confirm glyph and word order live. |
| `foraging.shards.floor` | observed | SkyHanni AttributeShardsData.kt. `FLOOR DROP! You found Mossybit Shard on the ground!` Check single drops. |
| `foraging.shards.boss` | observed | SkyHanni AttributeShardsData.kt. `SHARD! Your contribution earned you the End Stone Protector Shard!` Check article. |
| `foraging.shards.sent` | observed | SkyHanni AttributeShardsData.kt, SBO ShardStock.kt. `You sent 6 Birries Shards to your Hunting Box.` Confirm transfers after a Bazaar buy. |
| `foraging.shards.fusion` | observed | SkyHanni AttributeShardsData.kt. `FUSION! You obtained Cinderbat Shard x2! NEW!` Check the optional NEW marker. |

### Safari encounters

For [the encounters on the Safari card](foraging.md#encounters-on-the-safari). The wiki quotes all chat lines too; no recording of ours holds one.

| Key | Confidence | Example and checks |
| --- | --- | --- |
| `foraging.safari.candle` | observed | CritterMod EncounterAlerts.java (beginning), wiki (endings). `You used the Soothing Incense to light the candle! You begin to feel uneasy.` The ending tells which candle it was. |
| `foraging.safari.summoned` | observed | CritterMod EncounterAlerts.java. `Your ritual summoned a Doomspiral into this world. Stay still.` |
| `foraging.safari.stirs` | observed | Safari Patron ChatFilter.kt. `Something stirs in the Haunted Biome...` |
| `foraging.safari.enraged` | observed | Safari Patron ChatFilter.kt. `The Doomspiral is enraged and can't be caught right now!` Also the Wumpa. |
| `foraging.safari.doomspiral_over` | observed | CritterMod, Safari Patron. `The Doomspiral retreats back underground...`, `The darkness in the Haunted Biome fades away...` |
| `foraging.safari.wumpa_near` | observed | CritterMod, Safari Patron. `You hear the sound of massive footsteps echoing through the Icy Biome... What could it be?` |
| `foraging.safari.wumpa_awake` | observed | CritterMod, Safari Patron. `The Wumpa has awoken.` |
| `foraging.safari.wumpa_over` | observed | CritterMod, Safari Patron. `The cave opens up again...` |
| `foraging.safari.gem` | observed | Safari Patron ObjectivesPanel.kt. `You placed the Lime Gem on its podium!` Also Purple and Orange. |
| `foraging.safari.chamber` | observed | CritterMod, Safari Patron. `A rumbling sound can be heard, and the door at the back of the chamber opens...` |
| `foraging.safari.scrappy_hunter` | observed | Safari Patron ScrappyFood.kt, a name tag. `Hunter Luigi`, `[NPC] Hunter Jasper` |
| `foraging.safari.trade_offer` | observed | CritterMod TraderParser.java, one wording per Hunter. `[NPC] Hunter Billy: I found this really cool Snoozle Shard on the floor around here.` |
| `foraging.safari.trade_price` | observed | CritterMod TraderParser.java, one wording per Hunter. `[NPC] Hunter Billy: I'll trade it to you in exchange for a Bag of Seeds.` |
| `foraging.safari.trade_taken` | observed | CritterMod TraderWatch.java, both seen in its logs. `You have been given a Wumpa!`, `You received a Billygoat Shard!` Never a loot share. |

## Critters (#395)

| Signal | Confidence | Notes |
| --- | --- | --- |
| Lotum on `lotus_atoll` | observed | Skysoft LotumHelper.kt. Prefer a named mob with a box. Otherwise pair each Lotum tag to one visible frog below it, closest pairs first within 1.5 blocks horizontally and six overall. |
| Lotum hops and catches | needs recording | Verify mode, tag height, stable body ID, left and right clicks, shard line and where the exhausted message appears. Only local left-clicks are observable. |
| Tadpole body | unverified | Check Birries in Galatea ponds and Moonglade Marsh. |
| Green shulker | unverified | Check Hideonleaf in the Galatea canopy and whether sites repeat. |
| Yellow shulker | unverified | Check Hideonsun in Torrhus Canyon. |
| Orange and brown shulkers, blue parrots in Torrhus Canyon, turtles and axolotls on Galatea | unverified | Skyblocker TorrhusCanyonGlowAdder and GalateaGlowAdder. Check other uses of those bodies. |
| Crit particle | unverified | Check the minecraft:crit rate near Invisibugs and nearby fights on Galatea. |
| Optional name tag | unverified | Check whether any of the three visible kinds also has a SkyBlock mob name. |

## Critter Capsules

| Signal | Confidence | Notes |
| --- | --- | --- |
| `foraging.capsule.thrown` | OBSERVED | Skysoft CapsuleHelper.kt THROW_MESSAGE has the expression but no example line. |
| `foraging.capsule.escaped` | OBSERVED | Skysoft CapsuleHelper.kt ESCAPE_MESSAGE has the expression but no example line. |
| `foraging.capsule.caught` | OBSERVED | Skysoft CapsuleHelper.kt CAPTURE_MESSAGE and SkyHanni AttributeShardsData.kt captured.shard examples. Reads the critter, excludes Hideyho rewards. |
| `foraging.capsule.tag` | OBSERVED | Only the first glyph and trailing name come from Skysoft SafariCritterDetector.kt. Skyblocker SafariGlowAdder.java checks for SPARKLING. Interior text and example layout need recording. |

## Chat coordinates (#375)

These keyed patterns identify whole player lines. All capture `sender` and `message`.
The coordinate scanner stays in code because players choose the body format.

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.world.channel_message` | observed | SkyHanni PlayerChatManager.kt, SkyHanni RareMobWaypointShare.kt, SkyHanni VanquisherWaypointShare.kt — `Guild > [VIP] Carol [Officer]: x: 12, y: 70, z: -30` captures `channel` for Party, Guild, Officer and Co-op. |
| `chat.world.private_message` | observed | SkyHanni PlayerChatManager.kt — `From [MVP+] Alice: 12 70 -30` (incoming only). |
| `chat.world.coord_format` | unverified | no reference — Strip legacy colours in player notes. |
| `chat.world.coord_space` | unverified | no reference — Collapse whitespace. |
| `chat.world.coord_edge` | unverified | no reference — Trim surrounding separators and at. |
| `chat.world.public_message` | observed | SkyHanni PlayerChatManager.kt, SkyHanni VanquisherWaypointShare.kt, SBO WaypointManager.kt — `[287] ♲ [MVP+] Alice: 12 70 -30` allows emblems and ranks. With levels hidden, use labelled axes or an Inquisitor share. Opt-in only. |
| `chat.world.inquisitor_coords` | observed | SkyHanni RareMobWaypointShare.kt — Named Inquisitor shares with an area and explicit Coords label. |
| `chat.world.sbo_coords` | observed | SBO WaypointManager.kt — Strip the [SBO] prefix from labelled shares. |

## Spirit Leap (#380)

Synthetic examples pending a [dungeon recording](dungeons.md#spirit-leap-dungeonsleap-380).
Chat accepts data repository overrides. The other three keys use feature-local expressions
until the shared catalogue supports them.

| Key | Confidence | Example and checks |
| --- | --- | --- |
| `menu.dungeon.spirit_leap` | observed | SkyHanni DungeonSpiritLeapOverlay.kt — `Spirit Leap` or `Teleport to Player`. Check both items and slot counts. |
| `menu.dungeon.leap_unavailable` | observed | Skyblocker LeapOverlay.java — `This player is dead!` or `Player2 is currently offline.` Compare full lore with ready heads. |
| `tab.dungeon.teammate` | observed | SkyHanni DungeonApi.kt — `[312] [MVP+] Player1 ♲ (Mage L)` and `Player3 (DEAD)`. Check emblems, missing levels, revival and empty slots. |
| `chat.dungeon.leaped` | observed | Odin LeapMenu.kt (audit 2026-12-21) · `You have teleported to Player2!` Confirm name and punctuation after both leap items. |

## Teammates (#392)

Synthetic examples pending a [party run](dungeons.md#teammates-dungeonsteammates-392).
Chat accepts data repository overrides. Sidebar and tab patterns are feature-local.

| Key | Confidence | Example and checks |
| --- | --- | --- |
| `sidebar.dungeon.teammate` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt — `[B] Juniper 19,625❤`, `[A] Frost_9 [Lv36]` or `[T] Dusk DEAD`. Check cleaning, suffixes, lobby levels and disconnects. |
| `chat.dungeon.fairy_killed` | observed | SkyHanni DungeonChatFilter.kt — `Yve the Fairy: You killed me! I'll revive you so that my death is not in vain!`, `Akia the Fairy: Have a great life!` |
| `chat.dungeon.revived` | unverified | no reference — `❣ Frost_9 was revived by Juniper!` or `You were revived!` Check punctuation, sources and self-revives. |
| `tab.dungeon.ult_cooldown` | observed | Skyblocker DungeonsTabPlaceholder.java (captured tab) — ` Ultimate: N/A`, `READY` or seconds; old label `Ult Cooldown:` kept as fallback (fixed 2026-12-21). READY and seconds forms still need a live check (playtest `run`). |
| `tab.dungeon.revive_stones` | observed | Skyblocker DungeonsTabPlaceholder.java — ` Revive Stones: 0`; old label `Revives:` kept as fallback (fixed 2026-12-21). |

## Crimson minibosses (#381)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.combat.crimson_miniboss_spawning` | observed | `BEWARE - Barbarian Duke X Is Spawning.` captures `name`. · SkyHanni CrimsonMinibossRespawnTimer.kt · matched · Retained and tested |
| `chat.combat.crimson_miniboss_down` | observed | `BLADESOUL DOWN!` or centred `MAGE OUTLAW DOWN!` captures `name`. · SkyHanni CrimsonMinibossRespawnTimer.kt · fixed · Allow mixed case and centred text |

## Community upgrades and Cake Counter

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `items.shop_upgrade.kind` | observed | SkyHanni UpgradeReminder.kt · lore `Account Upgrade` or `Profile Upgrade` |
| `items.shop_upgrade.duration` | observed | SkyHanni UpgradeReminder.kt · lore `Duration: ` and a length. Its form is not shown there, except `Instant!`. |
| `items.shop_upgrade.running` | observed | SkyHanni UpgradeReminder.kt, Skyblocker CommunityShopAdder.java · `Currently upgrading!`, `Click to instantly upgrade!` |
| `items.shop_upgrade.done`, `.startable` | observed | SkyHanni UpgradeReminder.kt · `Click to claim!`, `Click to start upgrade!` |
| `chat.items.shop_upgrade_started`, `chat.items.shop_upgrade_claimed` | observed | SkyHanni UpgradeReminder.kt · `You started the <upgrade> upgrade!`, `You claimed the <upgrade> upgrade!` |
| `name_tag.cake_counter.eaten`, `.souls` | observed | SkyHanni CakeCounterFeatures.kt · `Cakes Eaten: 9,453,416`, `Souls Found: 9,341` |
| `chat.cake_soul` | observed | SkyHanni CakeCounterFeatures.kt · `You found a Cake Soul!` |

## Storage preview (#379)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.storage.overview` | observed | Skyblocker BackpackPreview.java · `Storage` exactly. |
| `menu.storage.ender_page` | observed | SkyHanni StorageApi.kt · `Ender Chest (2/9)` captures `page` and `pages`. Bare `Ender Chest` means page 1. |
| `menu.storage.backpack_page` | observed | SkyHanni StorageApi.kt · `Jumbo Backpack (Slot #4)` captures `slot`; `Small Backpack ✦ (Slot #9)` from SkyHanni ChestValue.kt. |
| `menu.storage.rift_page` | observed | SkyHanni StorageApi.kt · `Rift Storage (1/2)` captures `page` and `pages`. Bare `Rift Storage` means page 1. |
| `menu.storage.hunting_toolkit` | observed | SkyHanni HuntrapMisclickPrevention.kt, SkyOcean GalateaItemStorage.kt · titles that begin with `Hunting Toolkit`. |
| `menu.storage.huntaxe` | unverified | no reference for the whole title. SkyOcean GalateaItemStorage.kt looks for the word `Huntaxe`; titles with `Recipe` are left out. |
| `menu.storage.vault` | observed | SkyHanni ChestValue.kt, live recording 2026-12-14 · `Personal Vault`, your own at the Banker (27 slots, no buttons) and another player's from their profile. |
| `menu.storage.vault_visited` | observed | live recording 2026-12-14 · `To Player1's Profile` under the Go Back arrow: another player's vault, never stored. |

The page commands are `/backpack 3` (the icon's own lore in the 2026-12-14 recording: "Also accessible via
/backpack 3") and `/enderchest 2` (Skyblocker StorageOverlayScreen.java). The slot map lives in `StorageLayout`. Use the same recording to verify Ender Chest slots 9–17,
backpacks 27–44, locked and empty panes, and page navigation in slots 0–8.
The four keys live in `StoragePatterns.ALL` in items. Remote corrections require registration
in the domain pattern catalogue, which currently has no registration hook for feature-local titles.

## Fairy Souls

| Key | Confidence | Source and plain example |
| --- | --- | --- |
| `chat.world.guide_npc` | observed | SkyHanni CrystalNucleusChatFilter.kt · `[NPC] Mort: Good luck.` |
| `chat.world.guide_ike_not_yet` | unverified | no reference (wiki) · `[NPC] Ike: Then go talk to him, bro.` · Record `new_mob_types` |
| `tab.world.guide_skill` | observed | SkyHanni SkillApi.kt skill.tab · ` Farming 35: 12.4%`, ` Farming 60: MAX` |
| `menu.world.guide_skill` | observed | SkyHanni SkillApi.kt, Your Skills · `Mining LIV` |
| `chat.world.guide_slayer_started` | observed | SkyHanni SlayerApi.kt, and our own recordings · `  SLAYER QUEST STARTED!` |
| `chat.world.guide_slayer_done` | observed | Skyblocker SlayerManager.java · `  SLAYER QUEST COMPLETE!` (also in our own recordings), `  NICE! SLAYER BOSS SLAIN!` |
| `chat.world.guide_kuudra_down` | observed | SkyHanni KuudraApi.kt · `KUUDRA DOWN!` |
| `chat.world.fairy_soul_new` | observed | Skyblocker FairySouls.java and SkyHanni misc.fairy-souls.new · `SOUL! You found a Fairy Soul!` |
| `chat.world.fairy_soul_already` | observed | Skyblocker FairySouls.java and SkyHanni misc.fairy-souls.duplicate · `You have already found that Fairy Soul!` |
| `menu.world.fairy_souls_island` | VERIFIED | live 2026-12 recordings, SkyHanni FastFairySoulsPathfinder.kt misc.fairy-souls.lore · `Fairy Souls: 11/11`, `Fairy Souls: 3/12`, `Fairy Souls: 0/81` |
| `menu.world.fairy_souls_rate` | VERIFIED | live recording 2026-12-14-menus, the Fairy Souls task in Ways to Level Up · `Per 5 Fairy Souls: +10 XP` |
| `menu.world.fairy_souls_handed` | VERIFIED | the same icon, its progress · `540/590 XP` |

Use the verified `menu.fairy_souls` type and only the first lore line. Skip and count
unknown island names. The tab line under `Area:` counts the island the
player is on (80/81 in the Hub, 12/12 in The End, recordings 2026-12-14 and -17), not all of SkyBlock.

## Enigma Souls (#382)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.rift.soul_found` | observed | SkyHanni EnigmaSoulWaypoints.kt — `SOUL! You unlocked an Enigma Soul!` |
| `chat.rift.soul_count` | unverified | no reference — `You have found 31/52 Souls in the Rift Dimension!` gives `found` and `total`. |
| `chat.rift.soul_already` | observed | SkyHanni EnigmaSoulWaypoints.kt — `You have already found this Enigma Soul!` |
| `menu.rift.enigma_souls` | observed | SkyHanni EnigmaSoulWaypoints.kt — `Wyld Woods ➜ Enigma Souls` with optional `zone`. |
| `menu.rift.soul_item` | observed | SkyHanni EnigmaSoulWaypoints.kt — only `(✔ )Enigma: <name>` items are souls; `✔ Enigma: Tough Bark` gives `name`. A soul is found unless its lore has `✖ Not completed yet!` (`menu.rift.soul_done` removed 2026-12-21). |
| `menu.rift.soul_missing` | observed | SkyHanni EnigmaSoulWaypoints.kt — `✖ Not completed yet!` anywhere in the lore. |

The import string and CSV are local formats defined by SBU.

## Wooden buttons in the Rift

| Pattern | Confidence | Source and example |
| --- | --- | --- |
| `chat.rift.button_hit` | observed | SkyHanni WoodenButtonsHelper.kt rift.area.dreadfarm.buttons.hit · `You have hit 10/56 of the wooden buttons!` gives `hit` and `total` |
| `chat.rift.button_all` | observed | SkyHanni WoodenButtonsHelper.kt (a whole line, no test line there) · `You've hit all 56 wooden buttons!` gives `total` |

## Spider's Den relics

| Pattern | Confidence | Source and example |
| --- | --- | --- |
| `chat.world.relic_found` | observed | SkyHanni SpiderDenRelicPathfinder.kt misc.spider-relic.chat.found, Skyblocker Relics.java · `+10,000 Coins! (2/28 Relics)` gives `found` and `total` |
| `chat.world.relic_already` | observed | SkyHanni SpiderDenRelicPathfinder.kt misc.spider-relic.chat.duplicate, Skyblocker Relics.java · `You've already found this relic!` |
| `chat.world.relic_all` | observed | SkyHanni SpiderDenRelicPathfinder.kt misc.spider-relic.chat.duplicate (no test line there) · `You've already found all the relics!` |

## Presents in the lobbies

`hypixel.lobby` is the location packet's lobby name in small letters without its number (`bedwarslobby3` gives `bedwarslobby`, the main lobby
is `lobby`), as in SkyHanni HypixelLocationApi.kt `lobbytype`. Absent on SkyBlock, in games and in Limbo. Needs recording.

| Pattern | Confidence | Source and example |
| --- | --- | --- |
| `chat.lobby.present` | observed | SkyHanni PresentWaypoints.kt event.lobby.waypoint.presents.found · `You found a present! (3/40)`, made from their expression: no example there |
| `chat.lobby.present_again` | observed | SkyHanni PresentWaypoints.kt event.lobby.waypoint.presents.foundalready · `You have already found this present!` |
| `chat.lobby.presents_all` | observed | SkyHanni PresentWaypoints.kt event.lobby.waypoint.presents.foundall · `Congratulations! You found all the presents in every lobby!` |

## Hoppity calls and meal egg contents

| Key | Confidence | Source and example |
| --- | --- | --- |
| `chat.abiphone.hoppity` | observed | SkyHanni HoppityCallWarning.kt hoppity.call.init.colorless · `✆ Hoppity ✆ ` |
| `chat.abiphone.other` | unverified | no reference · `✆ Maddox ✆ ` |
| `chat.abiphone.hoppity_pickup` | observed | SkyHanni HoppityCallWarning.kt hoppity.call.pickup.colorless · `[NPC] Hoppity: ✆ What's up, oBlazin?` |
| `chat.everyday.hoppity_visitor` | observed | SkyHanni HoppityEggsManager.kt hoppity.visitor.accepted · shared with the factory wait |
| `menu.hoppity.meal_egg` | observed | SkyHanni HoppityRabbitTheFishChecker.kt inventory.mealegg.name · `Chocolate Lunch Egg` |
| `item.hoppity.rabbit_the_fish` | observed | SkyHanni HoppityRabbitTheFishChecker.kt item.rabbitthefish · `Rabbit the Fish` |
| `lore.hoppity.factory` | observed | SkyHanni HoppityRabbitTheFishChecker.kt inventory.mealegg.continue · `Click to open Chocolate Factory!` |
| `chat.hoppity.rabbit_the_fish` | observed | SkyHanni HoppityEventSummary.kt rabbit.thefish · `HOPPITY'S HUNT You found Rabbit the Fish!` |

Outgoing Maddox rings in the recording lack a pickup option. A ring alone cannot identify Hoppity.
Still unverified are header order or combined rings, duration, calls outside the Hunt, egg contents
including slot 22 and whether a fish can be taken later. The optional Spring playtest covers both.
MenuChanged.reset distinguishes discarded menus on disconnect from normal closes.

## Hoppity eggs

The jingle uses `menu.hoppity.meal_egg` and positional `block.note_block.bit` at volume 1
under two blocks away (SkyHanni HoppityMuteEggSounds.kt). The Egglocator reads local
`ItemUsed`, the Hunt clock, server id and live `PetReading`. Pets menu evidence uses
the `petInfo` tier of the slot, or its rarity line, with the existing `pet.label` pattern.
Ownership evidence lasts only for the current profile in memory.

The factory wait shares `chat.hoppity.egg_found`, `chat.hoppity.hitman_egg` and
`chat.everyday.hoppity_visitor`. The existing stray and caught slot readings clear it.
No saved countdown is restored after a warp.

| Pattern | Confidence | Source and plain example |
| --- | --- | --- |
| `menu.hoppity.requirement_met` | OBSERVED | SkyHanni HoppityCollectionStats.kt rabbit.requirement.met · `✔ Requirement` |
| `world.egg_places.island` | OBSERVED | SkyHanni HoppityCollectionStats.kt rabbit.requirement.location, its lines joined · `Find 15 unique egg locations in the Deep Caverns.` |
| `chat.hoppity.egg_spawned` | OBSERVED | SkyHanni HoppityEggsManager.kt egg.spawned and ChatFilter.kt hoppity-egg-appear · `HOPPITY'S HUNT A Chocolate Lunch Egg has appeared!` |
| `chat.hoppity.egg_found` | OBSERVED | SkyHanni HoppityEggsManager.kt egg.found · `HOPPITY'S HUNT You found a Chocolate Lunch Egg on a ledge next to the stairs up!` |
| `chat.hoppity.egg_already` | OBSERVED | SkyHanni HoppityEggsManager.kt egg.alreadycollected · `You have already collected this Chocolate Breakfast Egg! Try again when it respawns!` |
| `chat.hoppity.no_eggs` | OBSERVED | SkyHanni HoppityEggsManager.kt egg.noneleft · `There are no hidden Chocolate Rabbit Eggs nearby! Try again later!` |
| `chat.hoppity.not_event` | OBSERVED | SkyHanni HoppityEggsManager.kt egg.notevent · `This only works during Hoppity's Hunt!` |
| `chat.hoppity.hunt_begun` | OBSERVED | SkyHanni ChatFilter.kt hoppity-begin · `Hoppity's Hunt has begun! Help Hoppity find his Chocolate Rabbit Eggs across SkyBlock each day during the Spring!` |
| `chat.hoppity.egg_shared_skyhanni` | OBSERVED | SkyHanni HoppityEggsShared.kt egg.shared · `CalMWolfs: [SkyHanni] Breakfast Chocolate Egg located at x: 142, y: 71, z: -453` |
| `chat.hoppity.egg_shared_skyblocker` | UNVERIFIED | Skyblocker EggFinder.java shareLocation, no reference example · `Name: [Skyblocker] Chocolate Lunch Egg found at 12, 70, -40` |
| `world.hoppity_eggs.textures` | OBSERVED | Skyblocker EggFinder.java EggType, all three on stands in our capture of 2026-12-30 · comma-separated skin hashes for 07:00, 14:00, 21:00. Game data only. |

Déjeune and Déjeuner identify the same meal. A found line retains the hint after “Egg”.
Use `world.hoppity_eggs.learned` for local import and export. Each line has
`island,x,y,z,name` with SBU island id and integer blocks. A leading `~` in the name marks
an approximate find. Remaining commas belong to the name. Visits stay in the profile tracker.
The separate attribution CSV uses `island,name,x,y,z,source,note`.


## Calculator signs (#383)

Check lines 2–4. Require both the marker and a number prompt. Search prompts take priority.
These feature-local keys use their declared examples and expressions. Live data overrides
need registration in the domain pattern catalogue.

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `sign.everyday.number_marker` | observed | SkyHanni SignUtils.kt · Six or more carets on a line, such as `^^^^^^^^^^^^^^^`. |
| `sign.everyday.number_prompt` | observed | SkyHanni SignUtils.kt · Amount, price, bid, quantity or how many, as in `Enter bid amount`. |
| `sign.everyday.search_prompt` | observed | Skyblocker LocalPlayerMixin.java · Query, search or name, as in `Enter query` or `Item name`. Excludes the sign. |

## Sack contents (#394)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.sacks.hub` | observed | Skyblocker SackOfSacksMenu.java · Whole title `Sacks` or `Sack of Sacks`. |
| `menu.sacks.sack` | observed | SkyHanni SackApi.kt · `Mining Sack` or `Large Enchanted Agronomy Sack (1/2)` gives `sack` and optional `page`, `pages`. |
| `menu.sacks.stored` | observed | SkyHanni SackDisplay.kt · `Stored: 60.5k/60.5k` gives `have` and `cap`, each with optional k, M or B. |
| `menu.sacks.gem_name` | observed | SkyHanni SackApi.kt · `Ruby Gemstones` or ` Rough Jade Gemstone` gives `gem` and optional `grade`. |
| `menu.sacks.gem_row` | observed | SkyHanni SackApi.kt · `Rough: 1,234 (1.2k)` gives `quality` and `have`. Filtered views use `Amount: 5,968` with the grade in the icon name. |

The five keys live in `SackContentPatterns.ALL` in items. Remote corrections require registration in the domain pattern catalogue, which currently has no registration hook for feature-local titles.

## Starred mobs (#399)

These feature-local keys have examples for data corrections. Applying live overrides
requires registration in the domain catalogue.

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `mob.dungeon.starred` | observed | Skyblocker DungeonGlowAdder.java, SBO DianaMobDetect.kt — Leading ✯ on a raw tag, such as `[Lv90] ✯ Zombie Soldier 450k/500k❤`. Level and health optional. |
| `mob.dungeon.miniboss` | observed | Skyblocker MobBoundingBoxes.java — Exact cleaned `name` of Lost Adventurer, Angry Archaeologist, Redstone Warrior, Shadow Assassin, King Midas or Frozen Adventurer. |
| `mob.dungeon.fel` | observed | SkyHanni DungeonMobManager.kt — Exact cleaned name `Fel` after waking, ignoring case. |

## Griffin pet check (#400)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.diana.burrow_dug` | observed | Skyblocker MythologicalRitual.java · `You dug out a Griffin Burrow! (1/4)` or `You finished the Griffin Burrow chain! (4/4)`. The counter supplies optional `index` and `length`. |
| `chat.diana.ritual_inactive` | observed | SkyHanni DianaApi.kt (ritual-not-active REGEX-TEST "The mythological ritual isn't active!") (audit 2026-12-21) · A spade reply such as `The Mythological Ritual is not currently active!` or `You can only use this during the Mythological Ritual!` |

## Rift Guide (#401)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.rift.guide` | unverified | no reference — `Rift Guide` with optional `category` on either side of a separator. Enigma Souls pages are excluded. |
| `menu.rift.guide_nav` | observed | SkyHanni EnigmaSoulWaypoints.kt — `To Rift Guide ➜ Wyld Woods` or a link in lore, optionally naming a `category`. |
| `menu.rift.guide_done` | unverified | no reference — `✓ Objective Complete!` or `Status: Completed` anywhere in lore. |
| `menu.rift.guide_missing` | observed | SkyHanni HighlightRiftGuide.kt — `✖ Not completed yet!` or `✗ Not yet complete`. Last status wins. |
| `menu.rift.guide_progress` | unverified | no reference — `Objectives: 2 / 7` gives `done` and `total`. `Progress: 37.5%` gives `percent`. |
| `menu.rift.guide_label` | unverified | no reference — `First Steps (3/5)` gives `label` without a leading status symbol or trailing count. |
| `menu.rift.guide_zone` | unverified | no reference — Accent-insensitive chapter and navigation zone names. |
| `menu.rift.guide_close` | unverified | no reference — Ignore Close. |
| `menu.rift.guide_root` | unverified | no reference — Ignore a generic Rift Guide title detail. |

## Crux Talisman (#447)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `lore.rift.crux_progress` | observed | SkyHanni CruxTalismanDisplay.kt — `IV Shadow : 17 / 90 kills` gives `tier`, `kind`, `current`, `needed`. Optional decimal, Roman I–X or dash tier, optional kills suffix and comma grouping. |
| `lore.rift.crux_maxed` | observed | SkyHanni CruxTalismanDisplay.kt — `X Shy: MAXED!` gives `tier` and `kind`. Same optional tier, case insensitive with optional exclamation point. |
| `lore.rift.crux_bonuses` | observed | SkyHanni CruxTalismanDisplay.kt — `Total Bonuses:` ends the progress rows. The colon is optional. |
| `mob.rift.shy_cue` | observed | SkyHanni ShyCruxWarnings.kt — four whole speech lines in `shyNames`. We also accept changes in case, outer spaces, curly apostrophes and missing final punctuation. |
| `mob.rift.shy` | unverified | no reference — the stripped body name may be `Shy`. Check the tag and body together in the Wyld Woods. |
| `item.rift.crux` | observed | NotEnoughUpdates-REPO item names — Accessory display name fallback when the ID is unavailable. |
| `mob.rift.volt` | unverified | no reference — Default Volt name. Custom names still use the configured list. |
| `mob.rift.crux_word` | unverified | no reference — Look for the longest whole mob name learned from lore. |

## Rift Motes (#474)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `lore.rift.motes_sell` | observed | Skyblocker McGrubberUpdater.java — Bare amount or `Sell price: 1,284.5 Motes` gives the assumed stack `amount` inside the Grubber menu. |
| `ParticleSent` for Motes orbs | observed | SkyHanni RiftMotesOrb.kt · entity effect packets feed tracking before the optional local filter suppresses creation near visible marks. Verify motion and spread on video. |
| `chat.rift.motes_orb` | observed | SkyHanni RiftMotesOrb.kt, Skyblocker McGrubberUpdater.java — ORB! Picked up +10 Motes! or a recovery suffix with ф or U+E020. `You picked up 25 Motes and 2s of Rift Time!` gives the Motes `amount`. |
| `menu.rift.motes_grubber` | observed | Skyblocker McGrubberUpdater.java — `Motes Grubber` or `The Motes Grubber` opens the sale window. |
| `tab.rift.lifetime_motes` | observed | SkyHanni MotesSession.kt — `Lifetime Motes: 1,208,480.5` under Good to know or Rift Info gives the cumulative `amount`. |
| `tab.rift.motes_widget` | observed | SkyHanni TabWidget.kt — Good to know: or Rift Info. |
| `sidebar.rift.motes_present` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt — Motes: line present. The verified sidebar.motes reader supplies the value. |

## Punchcard and Craft Room

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.rift.gecko_modifiers` | observed | SkyHanni SunGeckoHelper.kt · ACTIVE MODIFIERS! with leading spaces |
| `chat.rift.gecko_divider` | observed | SkyHanni SunGeckoHelper.kt · 64 ▬, accept 30 or more |
| `chat.rift.gecko_modifier` | unverified | No reference for a full line. SkyHanni SunGeckoHelper.kt searches for seven names. Also accept Combo Maniac for Combo Manic. |
| `menu.rift.gecko_modifiers` | observed | SkyHanni SunGeckoHelper.kt · Modifiers |
| `mob.rift.gecko` | observed | SkyHanni SunGeckoHelper.kt · Sun Gecko with a possible question mark |
| `sidebar.rift.big_damage` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt · Big damage in: 2m 59s, also minutes or seconds alone |
| `chat.rift.bacte_grow` | observed | SkyHanni BacteApi.kt, rift.colosseum.bacte.chat.name — `Bac is growing into Bact!` and `B is growing into Ba!` Only one letter at a time. |
| `chat.rift.bacte_kill_zone` | observed | SkyHanni KillZoneWarning.kt, rift.colosseum.bacte.chat.kill-zone — `⚠ Get back in the arena or you will DIE! ⚠` The examples have 1, 3, 6 or 12 exclamation marks. |
| `mob.rift.bacte` | observed | SkyHanni BacteApi.kt, rift.colosseum.bacte.name and IslandExceptions.kt — boss names B, Ba, Bac, Bact and Bacte after MobReader. |
| `chat.rift.punchcard` | observed | SkyHanni PunchcardHighlight.kt — `PUNCHCARD! You punched [MVP+] ThorQOM and both regained +25 Rift Time!` Optional rank and optional ф, U+E020 or s after the amount. |
| `chat.rift.punchcard_repeat` | observed | SkyHanni PunchcardHighlight.kt — `AWKWARD! This player has already been punched by you... somehow!` |
| `chat.rift.punchcard_limit` | observed | SkyHanni PunchcardHighlight.kt — `UH OH! You reached the limit of 20 players you can punch in one session!` |

The Craft Room uses visible bodies and existing mob data only. The room box and mirror wall from SkyHanni CraftRoomHolographicMob.kt remain unverified.

## Blood Effigies (#483)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `world.rift.effigy_respawn` | observed | SkyHanni RiftBloodEffigies.kt — `Respawn 14m59s (or click!)` gives `time`. A missing countdown uses the configured estimate. |
| `world.rift.effigy_time` | observed | SkyHanni RiftBloodEffigies.kt — 14m59s or 1s inside the respawn tag. |
| `world.rift.effigy_standing` | observed | SkyHanni RiftBloodEffigies.kt — `Break it!` marks the nearby effigy as standing. |
| `sidebar.rift.effigies` | observed | SkyHanni RiftBloodEffigies.kt — `Effigies: ⧯⧯⧯⧯⧯⧯` gives `glyphs`. Only presence is used because the sidebar loses colour. |

## Dance Room (#548)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `sidebar.rift.mirrorverse` | observed | Skyblocker Area.java · `Mirrorverse` |
| `sidebar.rift.west_village` | observed | SkyHanni RiftApi.kt (inWestVillage, scoreboard area) · `Infested House` (new 2026-12-21) |
| `sidebar.rift.stillgore` | observed | SkyHanni RiftApi.kt (inStillgoreChateau, scoreboard area) · `Stillgore Chateau` (new 2026-12-21) |
| `title.rift.dance_step` | unverified | no reference · `Move!`, `Don't jump!`, `Sneak + Jump!` or actions joined by comma, ampersand or “and” |
| `title.rift.dance_start` | unverified | no reference reads it; SkyHanni DanceRoomHelperConfig.kt only names the wording · `It's happening!` |
| `title.rift.dance_cheer` | observed | SkyHanni DanceRoomHelperConfig.kt (title wording) · `Keep it up!` |

## Mirrorverse parkour (#561)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.rift.lava_maze_fail` | observed | SkyHanni RiftLavaMazeParkour.kt · `EEK! THE LAVA OOFED YOU!` |
| `chat.rift.upside_down_fail` | observed | SkyHanni RiftUpsideDownParkour.kt, Fandom · `OH NO! THE LAVA OOFED YOU BACK TO THE START!` |

## Kloon terminals

| Pattern | Confidence | Source | Example |
| --- | --- | --- | --- |
| `menu.rift.kloon_hacking` | OBSERVED | SkyHanni KloonHacking.kt onInventoryFullyOpened | `Hacking`, `Hacking (As seen on CSI)` |
| `menu.rift.kloon_color_picker` | OBSERVED | SkyHanni KloonHacking.kt onInventoryFullyOpened | `Hacked Terminal Color Picker` |
| `chat.rift.kloon_color_set` | OBSERVED | SkyHanni KloonHacking.kt rift.area.westvillage.kloon.color and KloonTerminal.kt names | `You've set the color of this terminal to RED!` |
| `lore.rift.kloon_color` | OBSERVED | SkyHanni KloonHacking.kt looks for the colour word in the lore, whole line unknown | `Click to select RED!`, `Red` |

## Island Beacon (#408)

The feature matches these keys locally. Live data overrides would require domain catalogue registration.

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.island_beacon.title` | observed | SkyHanni BeaconPower.kt · `Beacon` with optional tier I to V |
| `menu.island_beacon.power_left` | observed | SkyHanni BeaconPower.kt · `Power Remaining: 1d 4h 20m 2s` with at least one duration part |
| `menu.island_beacon.power_off` | observed | SkyHanni BeaconPower.kt · `Status: Deactivated` or `This Beacon has no power!` |
| `menu.island_beacon.stat` | observed | SkyHanni BeaconPower.kt · `Boosted Stat: +5 ✯ Magic Find` gives `stat` |
| `menu.island_beacon.stat_menu` | observed | SkyHanni ActiveBeaconEffect.kt · `Profile Stat Upgrades` with optional Beacon prefix |
| `menu.island_beacon.stat_active` | observed | SkyHanni ActiveBeaconEffect.kt · `Currently selected!` or `Status: Active` marks the item |
| `menu.island_beacon.tier` | unverified | `Beacon IV` in title or item name gives `tier` |

## Weather (#478)

These keys are feature-local. Live data overrides still need domain catalogue registration.

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `tab.weather.widget` | unverified | `Weather` or `Weather Forecast` |
| `tab.weather.current` | unverified | `Thunderstorm II: 4m 12s`, `Tropical Rain (Heavy) - 12m 3s` or `Clear` gives `name`, optional `intensity` and `time` |
| `tab.weather.ends` | unverified | `Ends In: 4m 12s` or `Remaining: 18:40` gives `time` |
| `tab.weather.next` | unverified | `Next: Blizzard III in 22m` or `Next: Clear in 3m 5s` gives `name`, optional `intensity` and `time` |
| `tab.weather.line` | observed | Feesh WeatherTimer.kt · `Tropical Rain: for 1m 0s ☂` (new 2026-12-21) |
| `tab.weather.none` | observed | Feesh WeatherTimer.kt and a 2026-12-21 recording · `Rain: No rain!` in the Park means clear |
| `sidebar.weather.cycle` | unverified | `Rain: 12m 34s` or `☂ Thunder: 3m 2s` gives `name` and `time` |

## Hunting Box (#406)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.hunting_box.title` | observed | SkyHanni AttributeShardsData.kt. `Hunting Box` with optional `(2/5)` before or `[2/5]` after gives `page`, `pages`. |
| `menu.hunting_box.name` | observed | SBO ShardStock.kt. `Water Snake Shard x12` gives creature `name`. The suffix and quantity are optional. |
| `menu.hunting_box.owned` | observed | SkyHanni AttributeShardsData.kt, SBO ShardStock.kt. `Owned: 1,204 Shards` gives `count`. |
| `menu.hunting_box.syphon` | observed | SkyHanni AttributeShardsData.kt, Skyblocker HuntingBoxHelper.java. `Syphon 2 more shards to level up!` or `Syphon 2 more to level up!` gives `need` and `goal` (level up or unlock). |
| `menu.hunting_box.attribute` | observed | SkyHanni AttributeShardsData.kt. `Forest Wisdom VII (Foraging)` gives `attribute`, optional roman `level` and `skill`. |
| `menu.hunting_box.requires` | observed | Skyblocker HuntingBoxHelper.java. `Requires Hunting Level 15!` indicates a lock with optional `level`. |
| `menu.hunting_box.maxed` | unverified | no reference. `MAX LEVEL` or `Attribute maxed out!` indicates level X. |
| `menu.hunting_box.code` | unverified | no reference. `C12` or `Shard ID: L4` gives rarity `letter`. |
| `menu.hunting_box.rarity` | unverified | no reference. `UNCOMMON SHARD` or `LEGENDARY` gives `rarity`. |
| `menu.hunting_box.search` | observed | SkyHanni AttributeShardsData.kt. `Query: Voracious Spider` indicates filtered contents. |

These keys live in `BoxPatterns.ALL` in foraging. Feature-local menu patterns cannot yet be corrected remotely because the domain catalogue has no registration hook for them.

## Shard fusion

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.fusion.box_title` | observed | SkyHanni AttributeShardsData.kt `inventory.attributeshards.fusion-box`. Fusion Box with optional leading (1/3) or (10/13). |
| `menu.fusion.pick_title` | observed | SkyHanni AttributeShardsData.kt `inventory.attributeshards.shard-fusion`. Shard Fusion. |
| `menu.fusion.confirm_title` | observed | SkyHanni AttributeShardsData.kt `inventory.attributeshards.confirm-fusion`. Confirm Fusion. |
| `menu.fusion.required` | observed | SkyHanni AttributeShardsData.kt `inventory.attributeshards.fuse.required.colorless`, read by FusionData.kt. Required to fuse: 5. |
| `menu.fusion.result` | observed | SkyHanni ItemResolutionQuery.kt `misc.itemresolution.shard`. Condor or Condor NEW SHARD on the first lore line of a non-input. |
| `chat.fusion.pure_reptile` | observed | SkyHanni FusionDisplay.kt `attributeshards.pure-reptile-chat`. PURE REPTILE prefix only. The optional tail needs a recording. |

`FusionPatterns.ALL` supplies these feature patterns. Names, owned counts and fusion gains reuse
`menu.hunting_box.name`, `menu.hunting_box.owned` and `foraging.shards.fusion`.

## Attribute Menu

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.attribute_menu.title` | verified | SBU 2026-12-14-menus tick 16874, 16990, 17127; SkyHanni AttributeShardsData.kt attribute-menu, Skyblocker AttributeLevelHelper.java, SBO AttributeMenuReader.kt |
| `menu.attribute_menu.name` | verified | SBU 2026-12-14-menus tick 16874, 16937, 16990; SkyHanni AttributeShardsData.kt name.colorless, Skyblocker AttributeLevelHelper.java, SBO AttributeMenuReader.kt NAME_LEVEL |
| `menu.attribute_menu.category` | verified | SBU 2026-12-14-menus tick 16874 through 16990 |
| `menu.attribute_menu.source` | verified | SBU 2026-12-14-menus tick 16874; SkyHanni UtilsPatterns.kt attribute.shard.source, Skyblocker AttributesDebug.java SOURCE_PATTERN, Skysoft AttributeShardItemReader.kt |
| `menu.attribute_menu.level` | verified | SBU 2026-12-14-menus tick 16874, 16937; SBO AttributeMenuReader.kt LEVEL_LINE |
| `menu.attribute_menu.to_max` | verified | SBU 2026-12-14-menus tick 16927, 16937, 16990 |
| `menu.attribute_menu.enabled` | verified | SBU 2026-12-14-menus tick 16874; SkyHanni AttributeShardsData.kt state.colorless, Skysoft AttributeShardItemReader.kt (No observed) |
| `menu.attribute_menu.no_syphon` | verified | SBU 2026-12-14-menus tick 16981 |
| `menu.attribute_menu.summary` | verified | SBU 2026-12-14-menus tick 16874 |
| `menu.attribute_menu.filter` | verified | SBU 2026-12-14-menus tick 16874, 17127 |
| `menu.attribute_menu.advanced` | verified | SBU 2026-12-14-menus tick 16874; SBO MenuGuide.kt (OFF inferred) |
| `menu.attribute_menu.advanced_locked` | observed | SkyHanni AttributeShardsData.kt advanced.mode.colorless, Skysoft AttributeShardCatalog.kt |
| `menu.bazaar_shards.title` | observed | SkyHanni AttributeShardsData.kt inventory.attributeshards.bazaar.shards.inventory |
| `chat.attribute.syphoned` | observed | SkyHanni AttributeShardsData.kt chat.syphoned.colorless, Skysoft AttributeShardCatalog.kt, SBO AttributeMenuReader.kt SYPHONED |
| `chat.attribute.syphoned_maxed` | observed | SkyHanni AttributeShardsData.kt chat.syphoned.maxed.colorless, Skysoft AttributeShardCatalog.kt |
| `chat.attribute.more` | observed | SkyHanni AttributeShardsData.kt chat.and.more.colorless, SBO AttributeMenuReader.kt MORE |
| `chat.attribute.enabled` | observed | SkyHanni AttributeShardsData.kt chat.enabled.colorless, Skysoft AttributeShardCatalog.kt |
| `chat.attribute.disabled` | observed | SkyHanni AttributeShardsData.kt chat.disabled.colorless, Skysoft AttributeShardCatalog.kt |

`AttributePatterns.ALL` supplies these keys. Next level, rarity and search reuse
`menu.hunting_box.syphon`, `menu.hunting_box.rarity` and `menu.hunting_box.search`.
C14 reads Bogged in the recording and Sea Archer in an older example. The visible
shard name determines the product.

## Park quests

| Key | Confidence | Source | Plain example |
| --- | --- | --- | --- |
| `foraging.quest.gate_chat` | OBSERVED | SkyHanni ForagingTutorialQuest.kt onChat | `You must complete the The Rebuild Quest to use this!` |
| `foraging.quest.gate_tag` | OBSERVED | SkyHanni ForagingTutorialQuest.kt onPlayerSpawn | `Requires The Campfire Cult Quest` |
| `foraging.quest.task_done` | UNVERIFIED | no reference | ` ✔ Into the Woods` |
| `foraging.quest.task_open` | UNVERIFIED | no reference | ` ✖ Into the Woods` |
| `foraging.quest.objective_progress` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt thirdobjectiveline | `  (1/100)` |

The existing `sidebar.objective` reader supplies the objective. Only the same
section can supply progress. The task symbols need a fresh Park recording.

## Honeyhives (#589)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.foraging.honeyhive_looted` | observed | SkyHanni HoneyhiveReminder.kt. `You stick your hand into the honeyhive and feel around...`. Check whether an empty hive shows it too. |
| `chat.foraging.queen_bee` | observed | SkyHanni HoneyhiveReminder.kt. `QUEEN BEE! The Honeyhive instantly refilled with loot!` |
| `chat.foraging.beekeeper_buff` | observed | Skyblocker BeekeeperFilter.java, SkyHanni HotfApi.kt and HotxPatterns.kt. `New buff: Honeyhives refill 20% faster.` gives `perk`. |
| `chat.foraging.beekeeper_refill` | observed | SkyHanni HotfApi.kt. `Honeyhives refill 20% faster` gives `percent`. |
| `chat.foraging.beekeeper_new_day` | observed | Skyblocker BeekeeperFilter.java. `New day! Your Beekeeper buff changed!` |
| `chat.foraging.anthill_destroyed` | observed | Skysoft QueenAntWarning.kt. `You destroyed an anthill, angering the ants inside!` |
| `foraging.queen_ant.name` | observed | Skysoft QueenAntWarning.kt. `Queen Ant` |

Hives are `minecraft:bee_nest` blocks without a `minecraft:birch_fence` above (Skyblocker HoneyhiveHighlighter.java). No reference gives the refill time, so a setting and learned intervals supply it.

## Bazaar orders (#403)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.items.bazaar_orders` | observed | SkyHanni BazaarApi.kt · `Your Bazaar Orders`, `Co-op Bazaar Orders` or `(Co-op) Bazaar Orders`. |
| `items.bazaar_order_name` | observed | SkyHanni BazaarOrderApi.kt · `BUY Wheat` or `SELL Enchanted Clay` gives side and product. |
| `items.bazaar_order_amount` | observed | SkyHanni BazaarOrderApi.kt · `Order amount: 64x` or `Offer amount: 1,520x Clay`. |
| `items.bazaar_order_filled` | observed | SkyHanni BazaarOrderApi.kt · `Filled: 1.2k/1.5k (80%)` or `Filled: 64/64 100%!`. The marker confirms completion. |
| `items.bazaar_order_price` | observed | SkyHanni BazaarOrderApi.kt · `Price per unit: 5.3 coins`. |
| `items.bazaar_order_claim` | observed | SkyHanni BazaarOrderApi.kt · `To claim: 12x Wheat` or `1,234.5 coins to claim!`. |
| `items.bazaar_order_owner` | observed | SkyHanni BazaarOrderApi.kt (ownerPattern) (audit 2026-12-21) · `By: [MVP+] Player` (co-op owner); `Owner:` and `Placed by:` kept |
| `items.bazaar_order_partners` | observed | SkyHanni BazaarOrderTooltip.kt · `Vendors:`, `Single vendor:`, `Customers:`, `Single customer:` heads the list of players who traded with the order |
| `items.bazaar_order_expiry` | observed | Skyblocker BazaarHelper.java · `Expires in 6h 15m` or `Order expired!`. |
| `chat.bazaar.setup` | observed | SkyHanni BazaarApi.kt · `[Bazaar] Buy Order Setup! 64x Wheat for 320 coins!` or Sell Offer with total. |
| `chat.bazaar.instant` | observed | SkyHanni BazaarApi.kt · `[Bazaar] Bought 1x Small Storage for 3,999.5 coins!` or `[Bazaar] Sold 1x Coal for 4.2 coins!` |
| `chat.bazaar.filled` | observed | Skysoft BazaarTrackerChat.kt · `[Bazaar] Your Buy Order for 64x Wheat was filled!` |
| `chat.bazaar.claimed_buy` | observed | SkyHanni BazaarOrderApi.kt · `[Bazaar] Claimed 64x Wheat worth 320 coins bought at 5 coins each!` |
| `chat.bazaar.claimed_sell` | observed | Skysoft BazaarTrackerChat.kt · `[Bazaar] Claimed 150 coins from selling 5x Clay at 30 each!` |
| `chat.items.dark_auction_item` | observed | SkyHanni DarkAuctionItemDisplay.kt chat.darkauction.itemdisplay.next-item · first or next item and starting bid |
| `chat.items.dark_auction_sold` | observed | SkyHanni DarkAuctionItemDisplay.kt highest-bid and ShortenCoins.kt · winning amount |
| `chat.items.dark_auction_unsold` | observed | SkyHanni DarkAuctionItemDisplay.kt highest-bid · no bids, with or without a following sentence |
| `sidebar.items.dark_auction_item` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt darkauction.currentitem and 9.8.0 ScoreboardEventDarkAuction.kt · `Current Item:` followed by `Travel Scroll to Sirius` |
| `items.bazaar_tax` | observed | SkyHanni BazaarApi.kt and Skysoft BazaarTrackerParsing.kt · `Current tax: 1%` |
| `chat.bazaar.cancelled_buy` | observed | SkyHanni BazaarOrderApi.kt · `[Bazaar] Buy Order Cancelled! Refunded 320 coins!` |
| `chat.bazaar.cancelled_sell` | observed | SkyHanni ChatFilter.kt · `[Bazaar] Sell Offer Cancelled! Refunded 6x Wheat!` |
| `chat.bazaar.flipped` | observed | SkyHanni BazaarApi.kt · `[Bazaar] Flipped 64x Wheat for an expected profit of 12.8 coins!` |
| `items.bazaar_top_order` | verified | live recordings 2026-12-14 and 2026-12-17 · Skyblocker BazaarOrderTracker.java · `- 13,432,123.3 coins each \| 31x in 2 orders`, `- 13,588,999.9 coins each \| 130x from 5 offers` |

## Stonks Auction (`items.stonks`)

| Key | Confidence | Source and use |
| --- | --- | --- |
| `menu.stonks.title` | observed | SkyHanni StockOfStonkFeature.kt inventory · title and paper |
| `lore.stonks.rank` | observed | SkyHanni StockOfStonkFeature.kt top.new · top rank and count |
| `lore.stonks.everyone` | unverified | No mod reference. Fandom Richard/UI · last reward |
| `lore.stonks.minimum` | observed | SkyHanni StockOfStonkFeature.kt bid.new · minimum coins |
| `lore.stonks.bid` | observed | SkyHanni StockOfStonkFeature.kt currentbid · total or None |
| `lore.stonks.position` | unverified | No mod reference. Fandom Richard/UI · position or None |
| `lore.stonks.ends` | observed | SkyHanni StockOfStonkFeature.kt endsin · duration and precision |
| `chat.stonks.placed` | observed | SkyHanni StonksAuctionTimer.kt bid.placed · total |
| `chat.stonks.raised` | observed | SkyHanni StonksAuctionTimer.kt bid.increased · increase only |

All nine need a live recording during Stock Exchange. SkyHanni shows `x25`.
The alternative `25x` spelling and other leading symbols await confirmation.

## Quiz (#404)

[Quiz](dungeons.md#quiz-dungeonsquiz-404) dispatch uses data-repo overrides. The arrival-time
filter uses built-in expressions until feature keys join the domain catalogue. Each question
matches a phrase in a chat line. Answer rows describe whole circled options. For elimination
they identify real members, leaving one outsider. All examples await a room recording.

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.dungeon.quiz.option` | observed | Skyblocker Trivia.java — Indented `ⓐ`, `ⓑ` or `ⓒ` and answer, groups `letter`, `text` |
| `chat.dungeon.quiz.vote` | observed | SkyHanni DungeonChatFilter.kt — Oruo or Ouro the Omniscient names `player`, `letter` and `text` before confirmation |
| `chat.dungeon.quiz.correct` | observed | Skyblocker Trivia.java — Statue confirms question `number` (1–3) answered correctly |
| `chat.dungeon.quiz.done` | observed | Skyblocker Trivia.java — Statue announces all questions answered or test passed |
| `chat.dungeon.quiz.failed` | observed | Skyblocker Trivia.java — Statue reports a wrong answer or failed test |
| `chat.dungeon.quiz.start` | observed | Odin QuizSolver.kt — Oruo's greeting, the first question comes 11 seconds later |
| `chat.dungeon.quiz.more` | observed | Odin QuizSolver.kt — `2 questions left...` or `One more question!`, the next one comes 5 seconds later |
| `chat.dungeon.quiz.statue` | observed | Skyblocker Trivia.java — Any line from Oruo or Ouro the Omniscient |
| `chat.dungeon.quiz.q_watcher` | observed | Skyblocker Trivia.java — Watcher status |
| `chat.dungeon.quiz.a_watcher` | observed | Skyblocker Trivia.java — Stalker |
| `chat.dungeon.quiz.q_bonzo` | observed | Skyblocker Trivia.java — Bonzo status |
| `chat.dungeon.quiz.a_bonzo` | observed | Skyblocker Trivia.java — New Necromancer |
| `chat.dungeon.quiz.q_scarf` | observed | Skyblocker Trivia.java — Scarf status |
| `chat.dungeon.quiz.a_scarf` | observed | Skyblocker Trivia.java — Apprentice Necromancer |
| `chat.dungeon.quiz.q_professor` | observed | Skyblocker Trivia.java — Professor status |
| `chat.dungeon.quiz.a_professor` | observed | Skyblocker Trivia.java — Professor |
| `chat.dungeon.quiz.q_thorn` | observed | Skyblocker Trivia.java — Thorn status |
| `chat.dungeon.quiz.a_thorn` | observed | Skyblocker Trivia.java — Shaman Necromancer |
| `chat.dungeon.quiz.q_livid` | observed | Skyblocker Trivia.java — Livid status |
| `chat.dungeon.quiz.a_livid` | observed | Skyblocker Trivia.java — Master Necromancer |
| `chat.dungeon.quiz.q_sadan` | observed | Skyblocker Trivia.java — Sadan status |
| `chat.dungeon.quiz.a_sadan` | observed | Skyblocker Trivia.java — Necromancer Lord |
| `chat.dungeon.quiz.q_wither_lords` | observed | Skyblocker Trivia.java — Maxor, Storm, Goldor or Necron, alone or together |
| `chat.dungeon.quiz.a_wither_lords` | observed | Skyblocker Trivia.java — The Wither Lords |
| `chat.dungeon.quiz.q_rick` | observed | Skyblocker Trivia.java — Which brother lives in the Spider's Den? |
| `chat.dungeon.quiz.a_rick` | observed | Skyblocker Trivia.java — Rick |
| `chat.dungeon.quiz.q_rick_brother` | observed | Skyblocker Trivia.java — Name of Rick's brother |
| `chat.dungeon.quiz.a_rick_brother` | observed | Skyblocker Trivia.java — Pat |
| `chat.dungeon.quiz.q_glass_vendor` | observed | Skyblocker Trivia.java — Stained glass seller |
| `chat.dungeon.quiz.a_glass_vendor` | observed | Skyblocker Trivia.java — Wool Weaver |
| `chat.dungeon.quiz.q_pet_upgrader` | observed | Skyblocker Trivia.java — Pet rarity upgrader |
| `chat.dungeon.quiz.a_pet_upgrader` | observed | Skyblocker Trivia.java — Kat |
| `chat.dungeon.quiz.q_nether_lady` | observed | Skyblocker Trivia.java — Lady of the Nether |
| `chat.dungeon.quiz.a_nether_lady` | observed | Skyblocker Trivia.java — Elle |
| `chat.dungeon.quiz.q_rogue_sword` | observed | Skyblocker Trivia.java — Villager who gives the Rogue Sword |
| `chat.dungeon.quiz.a_rogue_sword` | observed | Skyblocker Trivia.java — Jamie |
| `chat.dungeon.quiz.q_minions` | observed | Skyblocker Trivia.java — Unique minions |
| `chat.dungeon.quiz.a_minions` | observed | Skyblocker Trivia.java — 69 Minions or legacy 61 |
| `chat.dungeon.quiz.q_souls_total` | observed | Skyblocker Trivia.java — Fairy Souls, total |
| `chat.dungeon.quiz.a_souls_total` | observed | Skyblocker Trivia.java — 273 or 295 |
| `chat.dungeon.quiz.q_souls_hub` | observed | Skyblocker Trivia.java — Fairy Souls, Hub |
| `chat.dungeon.quiz.a_souls_hub` | observed | Skyblocker Trivia.java — 80 or 81 |
| `chat.dungeon.quiz.q_souls_spiders_den` | observed | Skyblocker Trivia.java — Fairy Souls, Spider's Den |
| `chat.dungeon.quiz.a_souls_spiders_den` | observed | Skyblocker Trivia.java — 19 |
| `chat.dungeon.quiz.q_souls_end` | observed | Skyblocker Trivia.java — Fairy Souls, The End |
| `chat.dungeon.quiz.a_souls_end` | observed | Skyblocker Trivia.java — 12 |
| `chat.dungeon.quiz.q_souls_farming_islands` | observed | Skyblocker Trivia.java — Fairy Souls, Farming Islands |
| `chat.dungeon.quiz.a_souls_farming_islands` | observed | Skyblocker Trivia.java — 20 |
| `chat.dungeon.quiz.q_souls_crimson_isle` | observed | Skyblocker Trivia.java — Fairy Souls, Crimson Isle |
| `chat.dungeon.quiz.a_souls_crimson_isle` | observed | Skyblocker Trivia.java — 29 |
| `chat.dungeon.quiz.q_souls_park` | observed | Skyblocker Trivia.java — Fairy Souls, The Park |
| `chat.dungeon.quiz.a_souls_park` | observed | Skyblocker Trivia.java — 12 |
| `chat.dungeon.quiz.q_souls_jerry` | observed | Skyblocker Trivia.java — Fairy Souls, Jerry's Workshop |
| `chat.dungeon.quiz.a_souls_jerry` | observed | Skyblocker Trivia.java — 5 |
| `chat.dungeon.quiz.q_souls_deep_caverns` | observed | Skyblocker Trivia.java — Fairy Souls, Deep Caverns |
| `chat.dungeon.quiz.a_souls_deep_caverns` | observed | Skyblocker Trivia.java — 21 or 22 |
| `chat.dungeon.quiz.q_souls_gold_mine` | unverified | no reference — Fairy Souls, Gold Mine |
| `chat.dungeon.quiz.a_souls_gold_mine` | unverified | no reference — 12 |
| `chat.dungeon.quiz.q_souls_golemforge` | observed | Skyblocker Trivia.java — Fairy Souls, Golemforge |
| `chat.dungeon.quiz.a_souls_golemforge` | observed | Skyblocker Trivia.java — 15 |
| `chat.dungeon.quiz.q_souls_dungeon_hub` | observed | Skyblocker Trivia.java — Fairy Souls, Dungeon Hub |
| `chat.dungeon.quiz.a_souls_dungeon_hub` | observed | Skyblocker Trivia.java — 7 |
| `chat.dungeon.quiz.q_not_spiders_den` | observed | Skyblocker Trivia.java — Mob absent from Spider's Den |
| `chat.dungeon.quiz.a_not_spiders_den` | observed | Skyblocker Trivia.java — Dasher, Splitter, Weaver, Voracious, Spider Jockey, Silverfish, Gravel Skeleton, Rain Slime, Toxic Rain Slime, Broodmother, Arachne, her Brood and Keeper |
| `chat.dungeon.quiz.q_not_end_dragon` | observed | Skyblocker Trivia.java — Which is not an End dragon? |
| `chat.dungeon.quiz.a_not_end_dragon` | observed | Skyblocker Trivia.java — Protector, Old, Wise, Unstable, Young, Strong or Superior Dragon |
| `chat.dungeon.quiz.q_night_only` | observed | Skyblocker Trivia.java — Only spawns at night |
| `chat.dungeon.quiz.a_night_only` | observed | Skyblocker Trivia.java — Zombie Villager or Ghast |
| `chat.dungeon.quiz.q_year` | observed | Skyblocker Trivia.java — Current SkyBlock year, computed with a 60-second margin |

## Diana burrows (#405)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.shiny_pig.charged` | observed | SkyHanni PigFeaturesApi.kt — `SHINY! The orb is charged! Click on it for loot!` |
| `chat.shiny_pig.expired` | observed | SkyHanni PigFeaturesApi.kt — `Your Shiny Orb and associated pig expired and disappeared.` |
| `chat.shiny_pig.looted` | observed | SkyHanni PigFeaturesApi.kt — `SHINY! You received a Shiny Token and Blood God Crest from the Shiny Pig's orb!` |
| `chat.shiny_pig.reward_coins`, `reward_xp`, `reward_item` | observed | SkyHanni PigFeaturesApi.kt — `+3,000 Coins`, `+1,000 Mining XP`, `16x Enchanted Potato` |
| `chat.diana.burrows_cleared` | observed | SkyHanni GriffinBurrowHelper.kt — Poof! You have cleared your griffin burrows! |
| `chat.diana.own_death` | observed | SBO BurrowDetector.kt, SkyHanni GriffinBurrowHelper.kt — ☠ You were killed by Minos Hunter. |
| `chat.diana.markers_dug` | observed | SkyHanni GriffinBurrowHelper.kt — `You dug out a Griffin Burrow! (1/4)` or `You finished the Griffin Burrow chain!` with optional `index` and `length`. |
| `chat.diana.coins_dug` | observed | SkyHanni DianaProfitTracker.kt `diana.chat.coins.colorless` — `Wow! You dug out 1,000 coins!` |
| `chat.diana.dye_found` | observed | SBO Tracker.kt and ArchfiendHelmet.kt, Skyblocker DyeSpecialEffects.java (the same line for other dyes, with `#7` behind it). Check the player against the local name. |
| `chat.diana.myth_fish` | observed | SBO Tracker.kt: any line with `You just dug out` and `Myth the Fish`. Record the full prefix and punctuation. |
| `item.diana.spade` | unverified | no reference — Name fallback for unknown spade IDs. |

The particle mapping is unverified. We watch `minecraft:enchant` for clusters,
`minecraft:enchanted_hit` for Start, `minecraft:crit` for Mob,
`minecraft:dripping_lava` for Treasure and `minecraft:large_smoke` for removal.

| Particle | Confidence | Expected packet |
| --- | --- | --- |
| `minecraft:dust` | observed | SkyHanni and SBO ArrowGuessBurrow.kt, Skysoft DianaArrowDistance.kt. Count 0, speed 1, offsets (0,128,0), (255,255,0) or (255,0,0). Live check pending in `diana_arrow`. |

## Order terminal (#414)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.dungeon.terminal_order` | observed | Skyblocker OrderTerminal.java — `Click in order!` with optional exclamation mark and optional trailing space. |

## SkyBlock XP (#415)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `actionbar.skyblock_xp` | verified | testkit recordings/live; SkyHanni ActionBarStatsData.kt / Skyblocker SkyblockXpMessages.java · `+5 SkyBlock XP (Fairy Souls) (45/100)` with optional reason and fraction. The domain posts a gain on change or after a gap. |
| `tab.skyblock_level_progress` | observed | SkyHanni TabWidget.kt · `SB Level: [302] 45/100 XP` under Profile or as a header. Feature-local, outside the domain catalogue. |
| `menu.skyblock_level_bar.level` | observed | SkyHanni SkyBlockXPApi.kt · Level in SkyBlock Menu or SkyBlock Leveling lore, e.g. `Your SkyBlock Level: [287]` or `Level 302`. |
| `menu.skyblock_level_bar.xp` | observed | SkyHanni SkyBlockXPApi.kt · Bar filler followed by `24/100 XP` on the same item as the level. |

## Diana rare mobs (#417)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `mob.diana.rare` | observed | SkyHanni DianaApi.kt — Cleaned mob name with up to two tier words, then `kind` matching Minos Inquisitor, Sphinx, Manticore or King Minos. |
| `chat.diana.cocoon_caught` | observed | SkyHanni CocoonAPI.kt and SBO DianaMobDetect.kt — `CAUGHT! You cocooned an Enderman!` gives `name`. Rare tiers and missing articles await capture. |
| `chat.diana.creature_dug` | observed | SkyHanni GriffinBurrowHelper.kt — Short exclamation and digger-only line such as `Oh no! You dug out a Minos Inquisitor!` with creature `name`. |
| `pet.diana.griffin` | observed | SkyHanni DianaApi.kt, SkyHanni CurrentPetApi.kt — Griffin in the pet display name. |

## Slayer fight timer (#416)
## Confirmation prompts (#422)

These feature-local keys have examples for data corrections. Applying live overrides
requires registration in the domain catalogue.

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `name.combat.slayer_fight_timer` | observed | Countdown on your boss in minutes and seconds, such as `02:41`; Packmaster Soul puts its state and stacks in front, `Vulnerable (2s) 1 03:18`. · SkyHanni WolfSlayerFeatures.kt · `0:09` and `10:00` not seen, record `slayer_fight` |

## Auction comparison (#413)

These patterns are local to `items.ah_compare`. Search and purchase confirmation use
the displayed title even when the menu type is unknown.

| Key | Confidence | Example |
| --- | --- | --- |
| `menu.ah_compare.bin` | observed | SkyHanni AuctionsHighlighter.kt · `Buy it now: 3,400,000 coins` |
| `menu.ah_compare.bid` | observed | SkyHanni AuctionsHighlighter.kt · `Starting bid: 500 coins`, `Top bid: 12,500 coins` |
| `menu.ah_compare.view_price` | observed | Skyblocker AuctionViewScreen.java · `Price: 45,000 coins` |
| `menu.ah_compare.cost` | unverified | no reference · `Cost: 9,000 coins` (optional) |
| `menu.ah_compare.search_title` | observed | SkyHanni MagicalPowerDisplay.kt · `Auctions: "bow"`, `Auctions: "aspect of the dr` |
| `menu.ah_compare.confirm_title` | observed | SkyHanni OwnInventoryData.kt · `Confirm Purchase` |

## Slot labels (#432)

These feature-local keys use the compiled patterns in `SlotLabelPatterns`. They are outside the
domain catalogue and are not remotely correctable yet.

| Key | Confidence | Example |
| --- | --- | --- |
| `item.slot_label.kuudra_key` | observed | `Kuudra Key`, `Infernal Kuudra Key` · Skyblocker ChestValue.java |
| `item.slot_label.dungeon_potion` | observed | `Dungeon III Potion`, `Dungeon VII Potion` · SkyHanni ItemDisplayOverlayFeatures.kt |
| `item.slot_label.rancher_speed` | observed | `Current Speed Cap: 400` (second number wins; the `Speed: +50` stat line no longer matches, fixed 2026-12-21) · Skyblocker RancherBootsSpeedAdder.java |
| `item.slot_label.evolving_bonus` | observed | `Current Bonus: +0\ue051 Cocoa Beans Fortune` (number, then any stat text; fixed 2026-12-21) · Skyblocker EvolvingItemAdder.java, Skysoft item list |
| `item.slot_label.egg_distance` | unverified | `Blocks Walked: 950`, `Blocks Walked: 4,200` |
| `item.slot_label.larva_harvests` | observed | SkyHanni ItemDisplayOverlayFeatures.kt (harvest); line from the Skysoft item list (audit 2026-12-21) · `You may harvest 8 larvas per hook.` |
| `item.slot_label.vacuum_pests` | observed | SkyHanni ItemDisplayOverlayFeatures.kt and SkyHanni CurrencyApi.kt · `Vacuum Bag: 2,161  Pests`, `Pests in Bag: 1,234`, `Pests Stored: 39` |
| `item.slot_label.listed` | verified | `Seller: Player1`, `Buy it now: 2,000 coins` · live recording 2026-12-17 · SkyHanni ItemDisplayOverlayFeatures.kt; the trade lines have no reference |
| `menu.slot_label.skyblock_level` | observed | `SkyBlock Level: 42`, `Your SkyBlock Level: [310]` · SkyHanni ItemDisplayOverlayFeatures.kt |
| `menu.slot_label.bestiary_family` | observed | `Bestiary ➜ Hub`, `(1/2) Fishing Bestiary ➜ Sea Creatures` · SkyHanni BestiaryApi.kt |
| `menu.slot_label.bestiary_complete` | observed | `Overall Progress: 100%`, `Progress: 100.0%` · SkyHanni BestiaryApi.kt |
| `menu.slot_label.upgrade_menu` | observed | `Crop Upgrades`, `Greenhouse Upgrades` · Skyblocker GardenUpgradesAdder.java |
| `menu.slot_label.upgrade_tier` | observed | `Current Tier: 3/5`, `Current Tier: 10/10` · Skyblocker GardenUpgradesAdder.java |
| `menu.slot_label.tuning_stat` | observed | `Stat has: 3 points` · SkyHanni StatsTuning.kt, Skyblocker StatsTuningAdder.java; the other labels have no reference |
| `menu.slot_label.tuning_unassigned` | observed | `Unassigned Points: 3`, `Unassigned Tuning Points: 12` · Skyblocker StatsTuningAdder.java |
| `menu.slot_label.guide` | observed | `Guide ➜ Farming`, `Power Stones Guide` · Skyblocker SkyblockGuideAdder.java |
| `menu.slot_label.guide_mark` | verified | `✖ Donate Fossils`, `✖ Dungeon Floors` · live recording 2026-12-14 · Skyblocker SkyblockGuideAdder.java |
| `menu.slot_label.stone_learned` | observed | `Learned: Yes`, `Learned: Not Yet` · Skyblocker PowerStonesGuideAdder.java |
| `menu.slot_label.upgrade_state` | observed | `MAXED!`, `Upgrading...` · Skyblocker CommunityShopAdder.java |
| `menu.slot_label.dungeon_menu` | observed | `Dungeon Classes`, `The Catacombs`, `Dungeoneering`, `Ready Up` · Skyblocker CatacombsLevelAdder.java |
| `menu.slot_label.class_level` | observed | Skyblocker CatacombsLevelAdder.java (getBracketedLevelFromName, Dungeon Classes) (audit 2026-12-21) · `[Lvl 30] Archer`, `[Lvl 22] Mage` |
| `menu.slot_label.catacombs` | observed | `Catacombs XXX`, `The Catacombs Level: 24` · Skyblocker CatacombsLevelAdder.java |
| `menu.slot_label.level_suffix` | observed | `Zombie IX`, `Sea Walker 12` · SkyHanni BestiaryApi.kt |
| `menu.slot_label.bazaar_book` | verified | live recording 2026-12-14: a book page writes the level as a number, `Angler 6`; the roman form `Ultimate Wise IV` from Skyblocker EnchantmentLevelAdder.java. A group such as `Wisdom 1-5` is no book |
| `menu.slot_label.bestiary_kills` | observed | SkyHanni BestiaryApi.kt (kills.line) and ItemDisplayOverlayFeatures.kt (a family icon has a "Deaths: " line) · `Deaths: 3` (new 2026-12-21) |
| `menu.slot_label.chip_menu` | observed | `Manage Chips` · Skyblocker ChipLevelAdder.java |
| `menu.slot_label.chip_level` | observed | `Level 5/10`, `Level 3` (first lore line) · Skyblocker ChipLevelAdder.java |
| `menu.slot_label.essence_menu` | observed | `Your Essence`, `Essence Guide` · Skyblocker YourEssenceAdder.java |
| `menu.slot_label.essence_owned` | observed | `You currently own 2,275` (amount made up) · Skyblocker YourEssenceAdder.java |
| `menu.slot_label.choose_pet` | observed | `Choose Pet`, `(1/3) Choose Pet` · Skyblocker ChoosePetLevelAdder.java |
| `menu.slot_label.pet_level` | observed | `⭐ [Lvl 100] Bee`, `Equip: [Lvl 42] Tiger`, `[Lvl 200] [122✦] Golden Dragon` · Skyblocker ChoosePetLevelAdder.java |
| `menu.slot_label.pet_exception` | observed | `Except if:` · Skyblocker ChoosePetLevelAdder.java |
| `menu.slot_label.bingo_card` | observed | `Bingo Card` · SkyHanni ItemDisplayOverlayFeatures.kt |
| `menu.slot_label.bingo_done` | observed | `GOAL REACHED` · SkyHanni ItemDisplayOverlayFeatures.kt |
| `menu.slot_label.bingo_rank` | observed | `You were the 3rd to` (rank made up) · SkyHanni ItemDisplayOverlayFeatures.kt |
| `item.slot_label.toolkit` | observed | `Part of a Toolkit!` · Skyblocker HuntingToolkitIndicatorAdder.java |
| `item.slot_label.accessory_counter` | verified | live recording 2026-12-14 (Accessory Bag) · `Counter: 123,456`, `Charge: 200,000 Thunder`, `Relics Found: 7/28` |
| `menu.slot_label.brew_idle` | observed | any name with ` or ` (the examples are made up) · SkyHanni BrewingStandOverlay.kt |
| `menu.slot_label.brew_time` | unverified | no reference · `12s`, `Brewing... 12s`, `Time Left: 1m 5s`. Playtest `brewing`. |
| `chat.prompt.options` | observed | SkyHanni TrevorFeatures.kt, CarnivalQuickStart.kt · Click or select an option followed by two or more bracketed `choices`, separated by spaces or dashes or one a line behind an arrow. |
| `chat.prompt.yes_no` | observed | Skyblocker ConfirmationPromptHelper.java · Optional `question` and affirmative and negative brackets in either order, e.g. `Take the hunt? [No] [Yes]`. |
| `chat.prompt.call` | observed | SkyHanni AbiphoneFeatures.kt (ring line) (audit 2026-12-21) · Incoming Abiphone `caller` and a bracket to pick up, e.g. `[Abiphone] Trevor is calling! [Pick Up]`. |
| `chat.prompt.answer_yes` | observed | Skyblocker ConfirmationPromptHelper.java, SkyHanni AbiphoneFeatures.kt · Label the Yes key stands for: `YES`, `Aye sure do!`, `You guessed it!`, `Sure thing, partner!`, `PICK UP`. |
| `chat.prompt.answer_no` | observed | SkyHanni TrevorFeatures.kt · Label the No key stands for: `NO`. |
| `chat.prompt.answer_yes_guess` | unverified | no reference · `Accept`, `Confirm`, `Answer`, `Click to answer`. |
| `chat.prompt.answer_no_guess` | unverified | no reference · `Decline`, `Cancel`. |
| `chat.prompt.costly` | unverified | no reference · Words that make Yes take two presses: coins, trade, price, buy, sell, amounts such as `500k`. |
| `chat.prompt.requeue` | unverified | After-run queue offer with optional `what`, e.g. `Requeue for The Catacombs? [Click here]`. |

## Tuning (#587)

Stat points and the unassigned count reuse `menu.slot_label.tuning_stat` and `menu.slot_label.tuning_unassigned`.

| Key | Confidence | Example |
| --- | --- | --- |
| `menu.tuning.stat_name` | observed | SkyHanni MaxwellApi.kt tuning.name: `❁ Strength` |
| `menu.tuning.stat_bonus` | observed | SkyHanni MaxwellApi.kt thaumaturgy.statstuning: `You have: 1,347 + 6 ✎` |
| `menu.tuning.your_tuning` | observed | SkyHanni LoadoutApi.kt: `Your tuning:` |
| `menu.tuning.tuning_line` | unverified | SkyHanni MaxwellApi.kt reads the shape, no example: `+34❁ Strength`. Playtest `tuning`. |
| `menu.tuning.template_loading` | observed | SkyHanni StatsTuning.kt: `You are loading:` |
| `menu.tuning.template_line` | unverified | SkyHanni StatsTuning.kt reads the name only, no example: `Strength: 34`. Playtest `tuning`. |
| `menu.tuning.template_selected` | observed | SkyHanni StatsTuning.kt: `Currently selected!` |
| `menu.tuning.load_button` | observed | SkyHanni StatsTuning.kt: `Load` |
| `menu.tuning.button` | observed | SkyHanni StatsTuning.kt, Skyblocker StatsTuningAdder.java: `Stats Tuning` |
| `menu.accessory_bag.item_power` | verified | live recording 2026-12-14, `Accessory Power: +19`. Playtest `accessories`. |
| `menu.accessory_bag.slots` | unverified | no reference, recording 2026-12-14, `Current Accessory Bag Slots: 129/142`. Playtest `accessories`. |
| `menu.accessory_bag.stage` | unverified | no reference, recording 2026-12-14, `Master Game Stage`. Playtest `accessories`. |
| `menu.accessory_bag.spacer` | unverified | no reference, recording 2026-12-14, 34 spaces in item lore. Playtest `accessories`. |
| `menu.accessory_bag.enriched` | VERIFIED | recording 2026-12-14 · `This has been Enriched and will`, next line `grant an additional Tuning Point.` |
| `menu.accessory_bag.click` | unverified | no reference, recording 2026-12-14, `Left-click to remove!`. Playtest `accessories`. |
| `menu.accessory_bag.sort` | unverified | no reference, recording 2026-12-14, `▶ Game Stage`. Playtest `accessories`. |

## Power Stones (#626)

The guide reuses `menu.slot_label.guide` and `menu.slot_label.stone_learned`.
The selected power comes from `accessory.power`.

| Key | Confidence | Example |
| --- | --- | --- |
| `menu.power_stones.stone_header` | observed | SkyHanni PowerStoneGuideFeatures.kt — `Power stone:` |
| `menu.power_stones.stats_header` | verified | live recording 2026-12-14 (Select Power Stone) — `Stats:` |
| `menu.power_stones.unique_header` | verified | live recording 2026-12-14 (Select Power Stone) — `Unique Power Bonus:` |
| `menu.power_stones.stat_line` | verified | live recording 2026-12-14 (Select Power Stone) — `+743.93 Crit Damage`; a stat can be negative, `-324 Health` (NotEnoughUpdates-REPO items/VITAMIN_LIFE.json) |
| `menu.power_stones.tier` | verified | live recording 2026-12-14 (Select Power Stone) — `Master Stone Power`; `Starter Power` has no reference |
| `menu.power_stones.select_hint` | unverified | No reference — `Click to select power!`. Playtest `power_stones`. |
| `menu.power_stones.read_mp` | observed | SkyHanni MaxwellApi.kt gui.thaumaturgy.magicalpower (`Total: 419 Accessory Power`) · live recording 2026-12-14 (`You have: 1,290 Magical Power`, Select Power Stone) |
| `menu.power_stones.combat_required` | unverified | No reference — `Combat level required: XXV`, `Combat level required: 15`. Playtest `power_stones`. |

## Reforge advice (#631)

Feature-local `ReforgePatterns` reads plain text. Titles take precedence over the
generic menu type. The current modifier comes from custom data.

| Key | Confidence | Source |
| --- | --- | --- |
| `menu.reforge.blacksmith` | OBSERVED | SkyHanni ReforgeHelper.kt `reforge.menu.blacksmith` |
| `menu.reforge.hex` | OBSERVED | SkyHanni ReforgeHelper.kt `reforge.menu.hex` |
| `lore.reforge.click` | OBSERVED | SkyHanni ReforgeHelper.kt `reforge.lore.click-to-reforge`, final nonblank line |
| `chat.reforge.rolled` | OBSERVED | SkyHanni ReforgeHelper.kt `reforge.chat.success.colorless`, first alternative |
| `chat.reforge.applied` | OBSERVED | SkyHanni ReforgeHelper.kt `reforge.chat.success.colorless`, second alternative |
| `chat.reforge.wait` | OBSERVED | SkyHanni ReforgeHelper.kt `reforge.chat.fail.colorless`, both cooldown messages |
| `lore.reforge.can_reforge` | OBSERVED | SkyHanni ItemUtilsTest.kt and Skyblocker ItemUtilsTest.java |
| `lore.reforge.cost` | UNVERIFIED | no reference. Check `500 Coins` (basic, since 0.27.2) and a stone's `100,000 Coins` in playtest `reforge`. |

## Ice Fill (#423)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `tab.dungeon.water_board_puzzle` | observed | Odin DungeonEnums.kt WATER_BOARD and Skyblocker water-puzzle.json · Puzzle name `Water Board` or `Water board` |
| `tab.dungeon.ice_fill_puzzle` | observed | Odin DungeonEnums.kt (Puzzle), DungeonListener.kt (audit 2026-12-21) · Puzzle name, e.g. `Ice Fill` or `Ice fill`, in the dungeon puzzle list |
| `minecraft:ice` | unverified | Placed floor before walking |
| `minecraft:packed_ice` | unverified | Placed floor after walking |
| `minecraft:air` | unverified | Empty walking level above an unobstructed floor tile |

## Boulder (#512)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `tab.dungeon.boulder_puzzle` | observed | Odin DungeonEnums.kt (Puzzle), DungeonListener.kt (audit 2026-12-21) · `Boulder` in the dungeon puzzle list |

## Creeper Beams (#539)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `tab.dungeon.creeper_puzzle` | unverified (no reference) | `Creeper Beams` in the dungeon puzzle list |

## Ice Path (#540)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `tab.dungeon.silverfish_puzzle` | unverified (no reference) | `Ice Path` in the dungeon puzzle list |

## Teleport Maze (#550)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `tab.dungeon.teleport_puzzle` | unverified (no reference) | `Teleport Maze` in the dungeon puzzle list (trailing space noted by Skyblocker's tab widget) |

## Totem of Corruption (#424)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `fishing.totem.name` | observed | SkyHanni TotemOfCorruption.kt · Standalone `Totem of Corruption` name tag |
| `fishing.totem.remaining` | observed | SkyHanni TotemOfCorruption.kt · `Remaining: 2m 30s`, `Remaining: 5s` or `Time Remaining: 1m 42s` with `minutes` and/or `seconds` |
| `fishing.totem.owner` | observed | SkyHanni TotemOfCorruption.kt · `Owner: Alex` or `Placed by: River_7` with a 1–16 character `owner` |

## Diana creature counts (#429)

Reuses `chat.diana.creature_dug`. Check tier words on common creatures and whether any line comes from a dig that isn't yours.

## Slayer rewards (#430)

`combat.slayer_rewards` listens to keyed chat patterns and matches local menu
patterns directly against titles and lore, including menus of unknown type.

| Key | Confidence | Example |
| --- | --- | --- |
| `chat.combat.slayer_claim_hint` | observed | `➜ Talk to Maddox to claim your Wolf Slayer XP!` · SkyHanni ChatFilter.kt · matched · Retained and tested |
| `chat.combat.slayer_cancelled` | observed | `SLAYER QUEST CANCELLED!` · Skyblocker SlayerManager.java · fixed · Accept Your Slayer Quest has been cancelled! |
| `chat.combat.maddox_phone` | unverified | `[NPC] Maddox: ✆ Hello?` · no reference · Record `slayer_start` |
| `chat.combat.maddox_no_answer` | unverified | `✆ No answer.`, `It's too late now, the phone line is off! Call again!` · no reference · Record `slayer_start` |
| `chat.combat.maddox_no_reception` | unverified | `There is no reception in here!` · no reference · Record `slayer_start` |
| `menu.combat.slayer_level_rewards` | observed | `Wolf Slayer LVL Rewards` · Skyblocker RewardsHighlighter.java · matched · Retained and tested |
| `menu.combat.slayer_reward_claimable` | observed | `Click to claim!` · Skyblocker RewardsHighlighter.java · matched · Retained and tested |

## New mob types

`combat.new_mob_types` reads Ike's list once. No recording and no other mod has the menu, so a list that does not fit is not believed.

| Key | Confidence | Example |
| --- | --- | --- |
| `menu.combat.mob_type_list` | unverified | `Collected Mob Types` · no reference (heading on the wiki) · Record `new_mob_types` |
| `menu.combat.mob_type_icon` | unverified | `Undead` · no reference · Record `new_mob_types` |
| `menu.combat.mob_type_collected` | unverified | `Already claimed!` · no reference · Record `new_mob_types` |

## Boss Collection rewards

`combat.boss_rewards` reads the three menus locally. Other collections share the title forms, so every pattern names
the boss. Slot 4 of a page holds its summary. The line is gone once nothing waits.

| Key | Confidence | Example |
| --- | --- | --- |
| `menu.combat.boss_collections` | verified | `Boss Collections` · live recording 2026-12-14, SkyHanni DungeonApi.kt |
| `menu.combat.boss_collection` | verified | `Kuudra Collection`, `The Professor Collection` · live recording 2026-12-14 |
| `menu.combat.boss_collection_rewards` | verified | `Kuudra I Rewards` · live recording 2026-12-14 |
| `menu.combat.boss_collection_icon` | verified | `Kuudra I`, `Bonzo` (no tier before the first) · live recording 2026-12-14 |
| `menu.combat.boss_collection_unclaimed` | verified | `You have 3 unclaimed rewards!`, `You have 1 unclaimed reward!` · live recording 2026-12-14 |

## Blood room (#438)

The feature reuses the Blood open, spawn end and clear patterns. The Watcher tag is matched
locally against the parsed mob name.

| Key | Confidence | Example |
| --- | --- | --- |
| `chat.dungeon.blood_summon` | observed | SkyHanni BloodTimer.kt for `Let's see how you can handle this.` only; `You'll do.`, `Go, fight!` and the other summon lines have no reference (unverified, playtest `run`). |
| `chat.dungeon.blood_move` | observed | SkyHanni BloodTimer.kt — `[BOSS] The Watcher: Let's see how you can handle this.` |
| `chat.dungeon.blood_failed` | unverified | no reference — `[BOSS] The Watcher: You have failed to prove yourself, and have paid with your lives.` |
| `mob.dungeon.watcher` | observed | SkyHanni IslandExceptions.kt — `The Watcher` |

## Vanquisher (#439)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.combat.vanquisher_spawning` | observed | `A Vanquisher is spawning nearby!` with optional punctuation and surrounding spaces, no chat prefix. · SkyHanni VanquisherApi.kt · matched · Retained and tested |
| `mob.combat.vanquisher` | observed | Whole parsed mob name `Vanquisher`, case sensitive. · SkyHanni VanquisherApi.kt · matched · Retained and tested |

## Pablo, Sirih and Avorius (#776)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.combat.npc_pablo_ask` | observed | `[NPC] Pablo: ✆ Bring me that Enchanted Dandelion as soon as you can!` · Four forms with optional phone and a flower capture · SkyHanni PabloHelper.kt crimson.pablo.helper |
| `chat.combat.npc_sirih_oink` | observed | `[NPC] Sirih: ✆ Oink?` · Optional phone, period, question mark or exclamation mark · SkyHanni SirihHelper.kt crimson.sirih.helper.colorless |
| `chat.combat.npc_avorius_thirst` | observed | `[NPC] Avorius: I am quite thirsty all the time, it's a rare condition.` · Three full lines · SkyHanni AvoriusHelper.kt crimson.avorius.helper |
| `tab.combat.npc_faction` | observed | `Mage Reputation:` or `Barbarian Reputation:` with optional trailing text · SkyHanni data/model/TabWidget.kt REPUTATION |

## Rescue missions

| Key | Confidence | Example | SkyHanni source |
| --- | --- | --- | --- |
| `chat.combat.rescue_recruiter` | observed | `[NPC] Rescue Recruiter: You want to help us rescue a hostage from those filthy brutes over there?` | RescueMissionWaypoints.kt crimson.rescue.recruiter |
| `chat.combat.rescue_start` | observed | `[NPC] Undercover Agent: Here's what you need to do.` | RescueMissionWaypoints.kt crimson.rescue.start |
| `chat.combat.rescue_caught` | observed | `The guards captured you and threw you out.` | RescueMissionWaypoints.kt crimson.rescue.caught |
| `chat.combat.rescue_timeout` | observed | `You took too long and the agents found someone else.` | RescueMissionWaypoints.kt crimson.rescue.cancel.timeout |
| `chat.combat.rescue_afraid` | observed | `[NPC] Undercover Agent: It's too dangerous for you?` | RescueMissionWaypoints.kt crimson.rescue.cancel.afraid |
| `chat.combat.rescue_left` | observed | `You left the area and failed your rescue mission.` | RescueMissionWaypoints.kt crimson.rescue.cancel.run-away |
| `chat.combat.faction_quest_done` | observed | `You completed your rescue quest! Visit the Town Board to claim the rewards,` | DailyQuestHelper.kt crimson.reputationhelper.quest.chat.completed |
| `menu.combat.rescue_title` | observed | `Rescue` | RescueMissionWaypoints.kt crimson.rescue.menu |
| `menu.combat.rescue_tier` | observed | `Ⓒ Rescue Mission` | RescueMissionWaypoints.kt crimson.rescue.tier |
| `tab.combat.rescue_quest` | observed | `✖ Rescue Mission` or `✔ Rescue Mission` | CrimsonIsleReputationHelper.kt crimson.reputationhelper.tablist.quest-no-color |


## Trevor hunts

| Pattern | Confidence | Source | Example |
| --- | --- | --- | --- |
| `chat.combat.trevor_start` | observed | SkyHanni TrevorFeatures.kt and TrevorTracker.kt | `[NPC] Trevor: You can find your TRACKABLE animal near the Desert Mountain.` |
| `chat.combat.trevor_returned` | observed | SkyHanni TrevorFeatures.kt and Skyblocker CallTrevor.java | `Return to the Trapper soon to get a new animal to hunt!` |
| `chat.combat.trevor_timeout` | observed | SkyHanni TrevorFeatures.kt | `You ran out of time and the animal disappeared!` |
| `chat.combat.trevor_kill` | observed | SkyHanni TrevorTracker.kt | `Killing the animal rewarded you 3 pelts.` |
| `chat.combat.trevor_self_kill` | observed | SkyHanni TrevorTracker.kt | `Your mob died randomly, you are rewarded 3 pelts.` |
| `chat.combat.theodolite_above` | observed | SkyHanni TrevorFeatures.kt | `The target is around 40 blocks above, at a 45 degrees angle!` |
| `chat.combat.theodolite_below` | observed | SkyHanni TrevorFeatures.kt | `The target is around 15 blocks below, at a 30 degrees angle!` |
| `chat.combat.theodolite_level` | observed | SkyHanni TrevorFeatures.kt | `You are at the exact height!` |
| `tab.combat.trevor_zone` | observed | SkyHanni TrevorFeatures.kt and TrapperMobArea.kt | `Location: Mushroom Gorge` or `Oasis` |
| `tab.combat.trevor_time_left` | unverified | SkyHanni TrevorFeatures.kt checks only the prefix | `Time Left: 4m 12s` (guess) |
| `sidebar.combat.trevor_pelts` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt | `Pelts: 1,711` |
| `sidebar.combat.trevor_location` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt and 9.8.0 ScoreboardEventTrapper.kt | `Tracker Mob Location:` followed by `Mushroom Gorge` |
| `mob.combat.trevor_animal` | observed | Skyblocker MushroomDesertGlowAdder.java and SkyHanni TrevorSolver.kt | `Elusive Horse` |

## Ubik's Cube (needs recording)

| Pattern | Confidence | Source | Example |
| --- | --- | --- | --- |
| `menu.rift.ubik` | OBSERVED | SkyHanni UbikReminder.kt inventory | `Split or Steal` |
| `chat.rift.ubik_wait` | OBSERVED | SkyHanni UbikReminder.kt cooldown | `SPLIT! You need to wait 1h 23m 45s before you can play again.` Also `1h 23m`, `12m 34s`, `12m` and `12s`. |

## Barn clues

| Pattern | Confidence | Source | Example |
| --- | --- | --- | --- |
| `chat.world.treasure_hunter_hint` | observed | Skyblocker TreasureHunter.java | `[NPC] Treasure Hunter: I saw some treasure by a cow skull near the village.` |
| `chat.world.lift_operator_locked` | observed | SkyHanni DeepCavernsGuide.kt | `[NPC] Lift Operator: Venture down into the Lapis Quarry to unlock my Lift Menu!` |
| `chat.world.hungry_hiker_want` | observed | Skyblocker HungryHiker.java | `[NPC] Hungry Hiker: The food I want is from a cow.` |

Both accept ✆ after the colon and trailing spaces. The Hiker can also remind
you with `I asked for food that is made of wheat.` No reference reads either
completion line.

## Matriarch (crimson-matriarch)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `sidebar.combat.matriarch_belly` | observed | `Belly of the Beast` · Whole area · Skysoft SkyBlockLocationCatalog.kt and SkyHanni MatriarchHelper.kt |
| `sidebar.combat.matriarch_lair` | observed | `Matriarch's Lair` · Straight or curly apostrophe · Skysoft SkyBlockLocationCatalog.kt |
| `chat.combat.matriarch_cubs` | observed | `Your Matriarch Cubs attribute has granted you 1 additional Heavy Pearl!` · Count and optional plural · SkyHanni HeavyPearlAchievement.kt pearls.bonus |
| `chat.combat.matriarch_own_death` | observed | ` ☠ You burned to death.` · Own death only, optional leading space · SkyHanni PlayerDeathManager.kt chat.player.death-nocolor |

## Diana mob info (#440)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `mob.diana.tag` | observed | SBO DianaMobDetect.kt — Optional level and icons, tiered name, optional health and maximum, heart and trailing icons, e.g. `[Lv300] ✿ Empyrean King Minos 42M/100M❤ ★`. |
| `mob.diana.hits` | observed | SBO DianaMobDetect.kt — A counter such as `75 Hits` or `King Minos 30 Hits`, optionally with level and icons. |
| `mob.diana.shuriken` | observed | SBO DianaMobDetect.kt — Leading or trailing ✯ or U+E01A, plus legacy alternatives. |
| `mob.diana.type_icon` | observed | SBO DianaMobDetect.kt — Flower-like leading icon, e.g. `✿`. The pack uses U+E07E. |

## Diana sharing (#542)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.diana.share_note` | observed | SkyHanni RareMobWaypointShare.kt, SBO WaypointManager.kt — `Minos Inquisitor spawned at [ ⏣ Mountain ]!` |
| `chat.diana.share_dead` | observed | SkyHanni RareMobWaypointShare.kt, SBO RareMobKillTime.kt — `[SBO] Minos Inquisitor died ~k3pq` |
| `chat.diana.loot_report` | observed | SBO LootshareParty.kt (lootsharedRegex), Skysoft DianaLootshareReadyMessage.kt — `[SBO] Lootshared Minos Inquisitor!`, `Loot share secured!` |
| `chat.diana.spawn_share` | observed | SBO LootshareParty.kt (spawnShareRegex), SkyHanni RareMobWaypointShare.kt — `x: 1, y: 2, z: 3 \| King Minos` |
| `chat.diana.player_death` | observed | SBO WaypointManager.kt (deathRegex), SkyHanni DungeonDeathCounter.kt (form) — `☠ Alice was killed by Minos Inquisitor.` Hub wording awaits a recording. |

## Diana Sphinx questions (#779)

All keys below start with `chat.diana.sphinx.`. Dispatch accepts data repository
corrections. As with Quiz, the arrival-time mark uses built-in expressions for
feature-local keys. Questions ignore case. Answers match a complete A, B or C
option with the given text. Surrounding spaces are allowed.

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `header` | observed | `Question` — SBO SphinxChatHider.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `option` | observed | `   A) Slime`, `B) Mushroom Desert`, `C) 7` (letter, text) — SBO SphinxSolver.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `footer` | observed | `Click your response to answer!` — SBO SphinxChatHider.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `result` | observed | `Right answer! The Sphinx is intrigued by your superior intellect.` (Skysoft DianaSphinxAnswerHighlighter.kt), `Wrong answer!` prefix only (SBO SphinxChatHider.kt), verdict plus optional multiline tail |
| `q_not_a_pet` / `a_not_a_pet` | observed | Which of these is NOT a pet? → `Slime` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_fishing_festival` / `a_fishing_festival` | observed | What type of mob is exclusive to the Fishing Festival? → `Shark` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_trevor` / `a_trevor` | observed | Where is Trevor the Trapper found? → `Mushroom Desert` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_rod_parts` / `a_rod_parts` | observed | Who helps you apply Rod Parts? → `Roddy` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_gem_breaking_power` / `a_gem_breaking_power` | observed | Which type of Gemstone has the lowest Breaking Power? → `Ruby` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_after_mythic` / `a_after_mythic` | observed | Which item rarity comes after Mythic? → `Divine` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_dark_purple_dye` / `a_dark_purple_dye` | observed | How do you obtain the Dark Purple Dye? → `Dark Auction` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_chocolate_factory` / `a_chocolate_factory` | observed | Who runs the Chocolate Factory? → `Hoppity` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_catacombs_floors` / `a_catacombs_floors` | observed | How many floors are there in The Catacombs? → `7` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_first_slayer` / `a_first_slayer` | observed | What is the first type of slayer Maddox offers? → `Zombie` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_pests` / `a_pests` | observed | What item do you use to kill Pests? → `Vacuum` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_gold_essence` / `a_gold_essence` | observed | Who owns the Gold Essence Shop? → `Marigold` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_not_a_gemstone` / `a_not_a_gemstone` | observed | Which of these is NOT a type of Gemstone? → `Prismite` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_junker_joel` / `a_junker_joel` | observed | What does Junker Joel collect? → `Junk` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |
| `q_titanoboa` / `a_titanoboa` | observed | Where is the Titanoboa found? → `Backwater Bayou` — SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt |

## Buying skill levels

`SkillBuyerPatterns` reads the icon named Wisdom Stats in Stats & Equipment.

| Key | Confidence | Source | Example |
| --- | --- | --- | --- |
| `menu.skill_buyer.wisdom` | VERIFIED | 2026-12-14-menus, SkyHanni SkyblockStat.kt stats.menu.no-color.alchemy.wisdom | ` ☯ Alchemy Wisdom 49` |

## Diana odds

`MagicFind` (api, shared by dyes and drop chances) and `DianaRatePatterns` read only Miscellaneous Stats in slot 25 of Stats & Equipment
and the Stats tab widget. Both forms accept the stat glyph or its cleaned equivalent.

| Key | Confidence | Source | Example |
| --- | --- | --- | --- |
| `menu.diana.stat_magic_find` | VERIFIED | 2026-12-14-menus, SkyHanni SkyblockStat.kt stats.menu.no-color.magic.find | `  Magic Find 68.9` |
| `menu.diana.stat_tracking` | VERIFIED | 2026-12-14-menus, SkyHanni SkyblockStat.kt stats.menu.no-color.tracking | `  Tracking 17.5` |
| `tab.diana.stat_magic_find` | OBSERVED | SkyHanni SkyblockStat.kt stats.tablist.no-color.magic.find | ` Magic Find: 68.9` |
| `tab.diana.stat_tracking` | OBSERVED | SkyHanni SkyblockStat.kt stats.tablist.no-color.tracking | ` Tracking: 17.5` |

## Crown of Avarice

The counter first reads the custom-data attribute `collected_coins` (SkyHanni
`SkyBlockItemModifierUtils.kt`), which is independent of game text.

| Key | Confidence | Examples and source |
| --- | --- | --- |
| `lore.diana.crown_coins` | observed | `Coins Consumed: 0`, `Coins Consumed: 1,000,000,000`, `Coins Consumed: 482,113,950` — SBO `overlays/CrownOfAvarice.kt` getCurrentCoins and Skysoft `item_list/items.json` |
| `lore.diana.crown_magic_find` | observed | `  +0\uE01A Magic Find \uE07E`, `  +25\uE01A Magic Find \uE07E`, also without the suffix, `  +0 Magic Find`, `  +25 Magic Find `, `+9✯ Magic Find` — SBO `diana/guide/GearScan.kt` LORE_MAGIC_FIND and Skysoft `item_list/items.json` |

## Simon Says (#446)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.dungeon.p3_progress` | observed | SkyHanni DungeonBossApi.kt — Player name, activated a terminal, activated a lever or completed a device, then a count as in `Bob completed a device! (1/7)` |

## Dungeon blessings

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `tab.dungeon.blessing` | observed | SkyHanni DungeonApi.kt and Skyblocker DungeonBuffWidget.java — `Blessing of Power V`, `Blessing of Time V` |
| `tab.dungeon.blessing_none` | observed | SkyHanni DungeonApi.kt — `No Buffs active. Find them by exploring the Dungeon!` |
| `tab.dungeon.blessing_header` | observed | SkyHanni TabListReader.kt and Skyblocker DungeonBuffWidget.java — `Dungeon Buffs` |
| `chat.dungeon.blessing_found` | observed | SkyHanni DungeonChatFilter.kt — `DUNGEON BUFF! Player1 found a Blessing of Power V!`, `DUNGEON BUFF! You found a Blessing of Life II!`, `DUNGEON BUFF! A Blessing of Stone I was found!` |
| `chat.dungeon.blessing_picked` | observed | SkyHanni DungeonChatFilter.kt — `A Blessing of Power V was picked up!` |
| `chat.dungeon.blessing_obtained` | observed | SkyHanni DungeonChatFilter.kt — `[MVP+] Player1 has obtained Blessing of Wisdom II!` |
| `chat.dungeon.blessing_granted` | unverified | no reference (wiki snapshot) — `[NPC] Wizard: Granted your team a Blessing of Wisdom I` |

## Lights On terminal (#463)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.dungeon.terminal_panes` | observed | Skyblocker LightsOnTerminal.java — `Correct all the panes!` with optional exclamation mark and trailing spaces. |

## Color terminals (#482)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.dungeon.terminal_color` | observed | Skyblocker ColorTerminal.java — `Select all the LIGHT BLUE items!` with uppercase words in `colour`, single spaces, optional exclamation mark and trailing spaces. Check SILVER versus LIGHT GRAY. |
| `menu.dungeon.terminal_same_color` | observed | Skyblocker SameColorTerminal.java — `Change all to same color!` with optional exclamation mark and trailing spaces. |

## Lootshare range (#465)

| Key | Confidence | Example and checks |
| --- | --- | --- |
| `chat.fishing.loot_share` | observed | SBO DianaState.kt · `LOOT SHARE You received loot for assisting Finch!` accepts a header exclamation and optional rank before `player`. Named loot and optional final exclamation supported. Excludes foraging shards. |
| `chat.fishing.lootshare_call` | unverified | no reference · `Party > [MVP+] Finch: Lootshare!` or `Party > Finch: LS`. Optional rank, short call at the start of the message, case-insensitive with space or hyphen variants. Check real party wording. |

| `chat.fishing.party_catch_feesh` | observed | Feesh RareCatchAlert.kt, RareCatchMessage.kt · `Party > [MVP++] Finch: --> A YETI has spawned <--`, `was cocooned`, `DOUBLE HOOK! Two YETIs have spawned` |
| `chat.fishing.party_catch_skyhanni` | observed | SkyHanni SeaCreatureFeatures.kt, Feesh RareCatchAlert.kt · `Party > Finch: DOUBLE HOOK: I caught a Yeti!` |
| `chat.fishing.party_cocoon_skyhanni` | observed | SkyHanni SeaCreatureCocoonWarning.kt · `Party > Finch: My Yeti has been cocooned!` |
| `chat.fishing.party_catch_rfu` | observed | Feesh RareCatchAlert.kt · `Party > Finch: WOAH! A Water Hydra just surfaced! (Double Hook) Catch #334 after 18m 30s!`, `was cocooned!` |
| `chat.fishing.party_catch_ours` | ours | the shipped template of `fishing.share_key.catch_template` · `Party > Finch: Thunder (legendary) at Blazing Volcano \| x: -512, y: 91, z: -640` |
| `tab.fishing.slugfish_quest` | observed | SkyHanni CrimsonIsleReputationHelper.kt · `✖ Slugfish x1` |

## Warp suggestions (#464)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `world.warp.menu_title` | VERIFIED | live 2026-12 recordings, Skyblocker FastTravelMenu.java — Fast Travel or an island sub-menu such as `Hub Warps` or `Dwarven Mines Warps`, group `island` |
| `world.warp.menu_command` | VERIFIED | live 2026-12 recordings — First lore line of a warp such as `/warp castle`, group `id` |
| `world.warp.menu_locked` | VERIFIED | live 2026-12 recordings — `Warp not unlocked!`, `Scroll bought in Dark Auction!`, `Scroll bought from NPC!`; crafted, drops and found lines have no reference |
| `world.warp.locked` | observed | SkyHanni BurrowWarpHelper.kt — Refusal such as `You haven't unlocked this fast travel destination!` |

## Teleport pads (#664)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `world.pad.tag` | observed | SkyHanni TeleportPadCompactName.kt — `✦ Warp To Blue`, group `name` |
| `world.pad.tag_empty` | observed | SkyHanni TeleportPadCompactName.kt — `✦ No Destination`, group `text` |
| `world.pad.menu_title` | observed | SkyHanni TeleportPadInventoryNumber.kt — `Set Destination` |
| `world.pad.menu_item` | observed | SkyHanni TeleportPadInventoryNumber.kt — `One Teleport Pad` built from the pattern and number table, group `name`, case insensitive |
| `chat.world.pad_warped` | observed | Skyblocker TeleportPadFilterTest.java — `Warped from the Base Teleport Pad to the Minion Teleport Pad!`, groups `from` and `to`. Omitting either article is unverified. |
| `chat.world.pad_unset` | observed | Skyblocker TeleportPadFilterTest.java and SkyHanni ChatFilter.kt — `This Teleport Pad does not have a destination set!` |

## Item upgrade fields (#462)

All mappings are **unverified**. `items.value` reads the existing item view, with no new text
patterns. The first present alias in `data/items/value_upgrades.tsv` wins. Check the following
shapes against the [recording checklist](prices.md#estimated-value-parts-itemsvalue-issue).

| Custom data | Expected form |
| --- | --- |
| `modifier`, `enchantments` | Lower-case reforge id in `reforge_stones.tsv`, enchant id to actual level including stacking progress and Efficiency |
| `art_of_peace`, `jalapeno_book`, `wood_singularity`, `ethermerge`, `stats_book`, `divan_powder_coating` | Applied flag or positive count |
| `farming_for_dummies`, `bookworm_book`, `polarvoid`, `mana_disintegrator`, `transmission_tuner` | Number or numeric string, capped per upgrade |
| `ability_scroll`, `power_ability_scroll` | List of distinct blade scroll ids and one power scroll id |
| `drill_part_engine`, `drill_part_fuel_tank`, `drill_part_upgrade_module`, `rod_parts` | Installed ids, rod slot to id map or individual hook, line and sinker fields |
| `talisman_enrichment` | Stat suffix for `TALISMAN_ENRICHMENT_{value}` |
| `dye_item`, `skin`, `runes` | Cosmetic ids and rune name to level map |

## Tick breakpoints (#467)

| Pattern or read | Confidence | Expected text or form |
| --- | --- | --- |
| `tab.mining.speed` | observed | Stats line such as `Mining Speed: ⸕1,234` or `Mining Speed: 1234`, optional glyph on either side (Skyblocker BlockBreakPrediction.java) |
| `item.mining.breaking_power` | observed | Held tool lore such as `Breaking Power 9` or `Breaking Power: 7` (Skyblocker BlockBreakPrediction.java) |
| `PlayerPosition.target()` | unverified | Vanilla crosshair block registry id and integer corner within reach. Check server reach and the [block mappings](mining.md#block-table). |
| `PlayerPosition.aim(reach)` | unverified | First block surface along the view ray within 1–48 blocks. Compare with the Gyro landing point on floors and walls. |

## Fishing areas (#475)

| Key | Confidence | Example and checks |
| --- | --- | --- |
| `chat.fishing.area_drop` | observed | Skyblocker RareDropSpecialEffects.java, SkyHanni RareDropMessages.kt and GhostTracker.kt · `VERY RARE DROP! (2x Radioactive Vial) (+120% ✯ Magic Find)` or `PET DROP! Baby Yeti`. Reads `kind`, optional `count` and `item`. Check private-use icon, brackets, shard and dye wording and whether lootshare repeats this line. Only items listed for the resolved area count. |

## Fishing hotspots

| Key | Confidence | Source and example |
| --- | --- | --- |
| `fishing.hotspot.tag` | OBSERVED | Feesh HotspotNametagLoadedPublisher.kt and Skysoft FishingHotspotDetector.kt · `HOTSPOT` |
| `fishing.hotspot.bonus` | OBSERVED | SkyOcean HotspotAPI.kt HotspotType and Skysoft FishingHotspotDetector.kt · `+5α Sea Creature Chance` or constructed `+5\uE021 Sea Creature Chance` |
| `fishing.hotspot.shard` | OBSERVED | SkyOcean HotspotAPI.kt HotspotType.SHARD · constructed `Chance of Bayou Shard` |

## Auction search (#472)

These keys are local to `items.ah_search`. Result titles reuse `menu.ah_compare.search_title`.

| Key | Confidence | Example |
| --- | --- | --- |
| `menu.ah_search.prompt` | observed | Skyblocker LocalPlayerMixin.java · `Enter query`, `Search here` |
| `menu.ah_search.marks` | observed | Skyblocker AbstractSignEditScreenMixin.java · `^^^^^^^^`, `^ ^ ^ ^` |

## Livid (#473)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `mob.dungeon.livid` | observed | SkyHanni DungeonLividFinder.kt — Livid alone or with decorative brackets and heart health, as in `﴾ Livid 7M❤ ﴿` |
| `chat.dungeon.livid_intro` | observed | SkyHanni MobFinder.kt — Alternate entry beginning with `[BOSS] Livid: Oh my shadows!` |
| `chat.dungeon.entered` | observed | SkyHanni DungeonCreationCooldown.kt (`dungeon.join`) and Odin DungeonQueue.kt (`enterRegex`). Dashed lines surround `[MVP+] Chissl entered MM The Catacombs, Floor I!` in one message. Rank and MM are optional. Captures player, master and floor including Entrance. Needs recording. |
| `chat.dungeon.livid_found` | observed | SkyHanni MobFinder.kt — `[BOSS] Crimson Livid: Impossible! How did you figure out which one I was?!` with the first speaker word captured as `name` |
| `chat.dungeon.livid_wrong` | unverified | no reference — `[BOSS] Azure Livid: Wrong one!` or `Keep looking!` after the same speaker form, capturing `name` |
| `chat.saver.bonzo` | observed | SkyHanni HighlightBonzoMasks.kt — Your Bonzo's Mask saved your life! Optional star before the name |
| `chat.saver.spirit` | observed | SkyHanni HighlightBonzoMasks.kt — Second Wind! Your Spirit Mask saved your life! Optional announcement and star |
| `chat.saver.remnant` | observed | SkyOcean InvulnerabilityAnimation.kt · Your Remnant of the Eye saved you from certain death! |
| `chat.saver.phoenix` | observed | Odin InvincibilityTimer.kt (audit 2026-12-21) · Your Phoenix Pet saved you from certain death! Optional Rekindle prefix |
| `lore.saver.cooldown` | observed | Odin InvincibilityTimer.kt (mask lore line) (audit 2026-12-21) · `Cooldown: 360s` with whole seconds captured as `seconds` |
| `chat.dungeon.f7.storm_defeated` | observed | Skyblocker GoldorWaypointsManager.java — Storm says he stood no chance or his son died by your hands |
| `chat.dungeon.f7.storm_charge` | observed | Odin TickTimers.kt — Storm calls ENERGY or THUNDER, 55 ticks before the purple pillar crush |
| `chat.dungeon.f7.necron_drop` | observed | OdinLegacy TickTimers.kt — `[BOSS] Necron: I'm afraid, your journey ends now.` 60 ticks before the drop |
| `chat.dungeon.m7.dragon_counted` | observed | OdinLegacy WitherDragons.kt — `[BOSS] Wither King: Oh, this one hurts!`, `I have more of those.` or `My soul is disposable.` |
| `chat.dungeon.m7.relic_picked` | observed | NoammAddons M7Relics.kt — `Notch picked the Corrupted Green Relic!` with the colour captured |
| `chat.dungeon.f7.necron_intro` | unverified | no reference — Necron opens with “Finally, I heard so much about you” |

## Golden Fish (#517)

| Key | Confidence | Example |
| --- | --- | --- |
| `chat.fishing.golden_spawn` | observed | You spot a Golden Fish surface from beneath the lava! (optional trailing space) · SkyHanni GoldenFishTimer.kt |
| `chat.fishing.golden_hooked` | observed | The Golden Fish escapes your hook but looks weakened. · SkyHanni GoldenFishTimer.kt |
| `chat.fishing.golden_weak` | observed | The Golden Fish is weak! · SkyHanni GoldenFishTimer.kt |
| `chat.fishing.golden_gone` | observed | The Golden Fish swims back beneath the lava... (one to three dots) · SkyHanni GoldenFishTimer.kt |

## Guild bridge (#553)

| Key | Confidence | Example |
| --- | --- | --- |
| `chat.bridge.guild_line` | observed | SkyHanni PlayerChatManager.kt · `Guild > [MVP+] lrg89 [Iron]: h` |
| `chat.bridge.body` | unverified (no reference) | `Alex: hello`, `Alex » hello`, `Alex > hello` |
| `chat.bridge.link` | unverified (no reference, any web address) | `https://example.com/a?b=c` |

## Profile icons (#609)

| Key | Confidence | Example |
| --- | --- | --- |
| `tab.diana_lobby.player` | observed | SkyHanni AdvancedPlayerList.kt, TabListReader.kt · Captures `name` after the level and optional rank in `[281] [YOUTUBE] Remittal`. |
| `tab.profile_icons.player` | observed | SkyHanni AdvancedPlayerList.kt, TabListReader.kt, DungeonApi.kt, HypixelData.kt · `[290] Skirtwearer ꀾ♲` |
| `tab.profile_icons.stranded_icon` | unverified | no reference · `☀` |
| `chat.profile_icons.public` | observed | SkyHanni PlayerChatManager.kt · `[58] nea89o: haiiiii`, `[179] [MVP+] Name ♲: hi` |
| `chat.profile_icons.channel` | observed | SkyHanni PlayerChatManager.kt · `Party > nea89o: peee` |
| `chat.profile_icons.private` | observed | SkyHanni PlayerChatManager.kt · `From [MVP+] Eisengolem: Boop!` |

## Additional dungeon patterns

Feature keys use API `TextPattern` declarations. Observed means the source reads this form.
A source for one variant does not verify all aliases, counts or inferred formats.

| Pattern | Confidence | Source |
| --- | --- | --- |
| `chat.dungeon.blaze_loss` | unverified | no reference |
| `chat.dungeon.blood_done` | observed | Skyblocker DungeonScore.java |
| `chat.dungeon.blood_open` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.blood_spawned` | observed | SkyHanni DungeonCopilot.kt |
| `chat.dungeon.boss_entry` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.death` | observed | SkyHanni DungeonDeathCounter.kt |
| `chat.dungeon.key_obtained` | observed | SkyHanni DungeonCopilot.kt |
| `chat.dungeon.key_picked_up` | observed | SkyHanni DungeonCopilot.kt |
| `chat.dungeon.phase.bonzo` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.phase.giants` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.phase.goldor` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.phase.guardians` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.phase.maxor` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.phase.necron` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.phase.professor` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.phase.scarf` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.phase.storm` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.phase.terminals` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.phase.terracottas` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.puzzle_fail` | observed | SkyHanni CrashOnTttFail.kt |
| `chat.dungeon.quiz.year_value` | observed | Skyblocker Trivia.java |
| `chat.dungeon.run_end` | observed | Skyblocker DungeonSplitsWidget.java, SkyHanni DungeonApi.kt |
| `chat.dungeon.start` | observed | Skyblocker DungeonSplitsWidget.java |
| `chat.dungeon.team_score` | observed | Skyblocker DungeonManager.java |
| `chat.dungeon.tic_loss` | observed | SkyHanni CrashOnTttFail.kt |
| `chat.dungeon.weirdos.also` | observed | Skyblocker ThreeWeirdos.java, Odin WeirdosSolver.kt (audit 2026-12-21) ·  |
| `chat.dungeon.weirdos.clue` | observed | Skyblocker ThreeWeirdos.java |
| `chat.dungeon.weirdos.join` | observed | Skyblocker ThreeWeirdos.java |
| `chat.dungeon.weirdos.answer` | observed | Skyblocker ThreeWeirdos.java (PATTERN), Odin WeirdosSolver.kt (solutions) · `Both of them are telling the truth. Also, Baxter has the reward in their chest!` (new 2026-12-21) |
| `chat.dungeon.weirdos.wrong` | observed | Odin WeirdosSolver.kt (wrong) · `My chest has the reward.` (new 2026-12-21) |
| `menu.croesus.catacombs` | observed | Odin Croesus.kt · `The Catacombs` and `Master Mode The Catacombs`. Alongside `menu.croesus.opened`, check `menu.chest_profit.key` in `SkyblockState.struckLore(slot)`. Live capture of that style remains unverified. |
| `menu.croesus.completed` | observed | drt CroesusPartyParserTest.java |
| `menu.croesus.contents` | observed | Skyblocker CroesusProfit.java |
| `menu.croesus.cost` | observed | Skyblocker CroesusProfit.java |
| `menu.croesus.done` | observed | SkyHanni CroesusChestTracker.kt |
| `menu.croesus.drop` | observed | Skyblocker ChestValue.java |
| `menu.croesus.empty` | observed | SkyHanni CroesusChestTracker.kt |
| `menu.croesus.essence` | observed | Skyblocker ChestValue.java |
| `menu.croesus.expiry` | unverified | no reference |
| `menu.croesus.floor` | observed | SkyHanni CroesusChestTracker.kt |
| `menu.croesus.free` | observed | SkyHanni InstanceChestProfit.kt croesuscost |
| `chat.dungeon.rare_reward_own` | observed | Skyblocker DungeonsSpecialEffects.java |
| `chat.dungeon.chest_reward_line` | observed | Skyblocker DungeonsSpecialEffects.java |
| `chat.dungeon.rare_reward_party` | observed | SkyHanni ChatFilter.kt |
| `menu.chest_profit.chest_name` | observed | Skyblocker CroesusProfit.java |
| `menu.chest_profit.chest_title` | observed | Skyblocker ChestValue.java |
| `menu.chest_profit.cost_header` | observed | SkyOcean CroesusImpl.kt |
| `menu.chest_profit.key` | observed | SkyHanni InstanceChestProfit.kt |
| `menu.chest_profit.needs_key` | observed | SkyHanni InstanceChestProfit.kt |
| `menu.chest_profit.opened` | observed | SkyHanni InstanceChestProfit.kt |
| `menu.chest_profit.book` | observed | Skyblocker CroesusProfit.java |
| `menu.chest_profit.shard` | observed | Skyblocker ChestValue.java |
| `menu.chest_profit.pet` | observed | Skyblocker CroesusProfit.java |
| `menu.chest_profit.open_button` | observed | Skyblocker ChestValue.java |
| `menu.chest_profit.reroll_button` | observed | SkyHanni CroesusChestTracker.kt |
| `menu.chest_profit.rerolled` | observed | SkyHanni CroesusChestTracker.kt |
| `menu.croesus.master` | observed | SkyHanni CroesusChestTracker.kt |
| `menu.croesus.opened` | observed | SkyHanni CroesusChestTracker.kt |
| `menu.croesus.page` | observed | Skyblocker CroesusHelper.java |
| `menu.croesus.tier` | observed | SkyHanni CroesusChestTracker.kt |
| `menu.croesus.unit` | unverified | no reference |
| `menu.croesus.unopened` | observed | SkyHanni CroesusChestTracker.kt |
| `menu.dungeon.leap_format` | unverified | no reference |
| `menu.dungeon.leap_name` | observed | Skyblocker LeapOverlay.java |
| `menu.dungeon.terminal_prefix` | unverified | no reference |
| `mob.dungeon.weirdo` | observed | Skyblocker ThreeWeirdos.java |
| `pet.dungeon.phoenix` | unverified | no reference |
| `sidebar.dungeon.cleared` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt |
| `sidebar.dungeon.floor` | observed | SkyHanni DungeonApi.kt |
| `sidebar.dungeon.keys` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt |
| `sidebar.dungeon.time` | observed | SkyHanni DungeonApi.kt |
| `tab.dungeon.crypts` | observed | Skyblocker DungeonScore.java |
| `tab.dungeon.deaths` | observed | Skyblocker DungeonDeathWidget.java |
| `tab.dungeon.puzzle` | observed | Skyblocker DungeonScore.java |
| `tab.dungeon.puzzle_status` | observed | Skyblocker DungeonPuzzleWidget.java and DungeonScore.java |
| `tab.dungeon.puzzle_count` | observed | SkyHanni TabWidget.kt DUNGEON_PUZZLE and Skyblocker DungeonScore.java |
| `chat.dungeon.puzzle_lost` | observed | SkyHanni CrashOnTttFail.kt and DungeonArchitectFeatures.kt |
| `chat.dungeon.puzzle_quiz_lost` | observed | SkyHanni DungeonArchitectFeatures.kt |
| `chat.dungeon.puzzle_solved_ttt` | observed | SkyHanni DungeonChatFilter.kt |
| `tab.dungeon.quiz` | observed | Odin DungeonEnums.kt (Puzzle), DungeonListener.kt (audit 2026-12-21) ·  |
| `tab.dungeon.rooms` | observed | Skyblocker DungeonScore.java |
| `tab.dungeon.secrets` | observed | Skyblocker DungeonsTabPlaceholder.java |
| `tab.dungeon.secrets_pct` | observed | Skyblocker DungeonScore.java |
| `tab.dungeon.tic` | observed | Odin DungeonEnums.kt (Puzzle), DungeonListener.kt (audit 2026-12-21) ·  |
| `tab.dungeon.weirdos` | observed | Odin DungeonEnums.kt (Puzzle), DungeonListener.kt (audit 2026-12-21) ·  |

## Combat pattern audit

2026-12-17. Each row covers plain text after formatting removal. OBSERVED means a reference reads the field.
It does not certify every fallback, the placement of the text or a timing estimate. VERIFIED keeps the
existing replay status for the widget catalogue. New widget variants have synthetic replay coverage.
The last column names the playtest step for each gap. Feature constants use API TextPattern and record
confidence beside the declaration. Shared entries use the domain catalogue.

| Key | Reference | Confidence | Result | Change or playtest step |
| --- | --- | --- | --- | --- |
| `tab.combat.broodmother` | SkyHanni SpidersDenApi.kt | OBSERVED | matched | Retained and tested |
| `tab.combat.protector` | SkyHanni TabWidget.kt | widget line OBSERVED; Disturbed and Agitated VERIFIED (recording 2026-12-17), other stage words UNVERIFIED | matched | Record the widget through the other stages (words from the wiki) |
| `tab.combat.dragon_state` | SkyHanni TabWidget.kt | OBSERVED | fixed | Recognize standalone spawn and egg headers |
| `tab.combat.dragon_eyes` | SkyHanni TabWidget.kt | OBSERVED | fixed | Accept the count without /8 |
| `tab.combat.dragon` | SkyHanni TabWidget.kt | OBSERVED | fixed | Read the type in parentheses |
| `chat.combat.dragon_eye_placed` | SkyHanni DragonFeatures.kt | OBSERVED | fixed | Accept Brace yourselves! on the eighth eye |
| `chat.combat.dragon_egg` | SkyHanni DragonFeatures.kt | OBSERVED | matched | Retained and tested |
| `chat.combat.dragon_spawned` | SkyHanni DragonFeatures.kt | OBSERVED | matched | Retained and tested |
| `chat.combat.dragon_down` | SkyHanni DragonFeatures.kt | OBSERVED | matched | Retained and tested |
| `chat.combat.arachne_calling` | SkyHanni ArachneChatMessageHider.kt | OBSERVED | fixed | Accept longer names and lower-case announcements |
| `chat.combat.arachne_crystal` | SkyHanni ArachneChatMessageHider.kt | OBSERVED | fixed | Accept longer names and lower-case announcements |
| `chat.combat.arachne_spawned` | SkyHanni ArachneChatMessageHider.kt | OBSERVED | matched | Retained and tested |
| `chat.combat.arachne_down` | SkyHanni ArachneChatMessageHider.kt | OBSERVED | matched | Retained and tested |
| `sidebar.combat.slayer_fight` | SkyHanni SlayerApi.kt | OBSERVED | fixed | Use one keyed pattern for the text check |
| `sidebar.combat.slayer_quest` | SkyHanni SlayerApi.kt | OBSERVED | fixed | Use one keyed pattern for the text check |
| `sidebar.combat.slayer_boss` | SkyHanni SlayerType.kt, Skyblocker SlayerType.java | OBSERVED | fixed | Map Atoned Horror, Conjoined Brood, Packmaster Soul and Bloodfiend to existing quests (the sidebar name of the tier V wolf is not recorded) |
| `mob.combat.slayer_hits` | SkyHanni DamageIndicatorManager.kt | OBSERVED | fixed | Use one keyed pattern for the text check |
| `mob.combat.player_candidate` | no reference | UNVERIFIED | no reference | Record `slayer_fight` |
| `mob.combat.single_word` | no reference | UNVERIFIED | no reference | Record `slayer_fight` |
| `mob.combat.slayer_skull` | SkyHanni MobFilter.kt | OBSERVED | fixed | Use one keyed pattern for the text check |
| `action.combat.fire_freeze` | no reference | UNVERIFIED | no reference | Record `abilities` |
| `chat.combat.kuudra_lava` | Skyblocker Kuudra.java | OBSERVED | fixed | Key the phase message and test Elle’s full line |
| `chat.combat.kuudra_ready` | Skyblocker Kuudra.java | OBSERVED | fixed | Key the phase message and test Elle’s full line |
| `chat.combat.kuudra_lair` | Skyblocker Kuudra.java | OBSERVED | fixed | Key the phase message and test Elle’s full line |
| `chat.combat.kuudra_end` | Skyblocker Kuudra.java | OBSERVED | fixed | Recognize Elle’s POW! line |
| `item.combat.ragnarock_stat` | SkyHanni ColorfulItemStats.kt | OBSERVED | fixed | Key the lore field |
| `item.combat.ragnarock_header` | Skyblocker ItemAbility.java | OBSERVED | fixed | Key the lore field |
| `item.combat.ragnarock_gain` | no reference | UNVERIFIED | no reference | Record `abilities` |
| `action.combat.ragnarock` | no reference | UNVERIFIED | no reference | Record `abilities` |
| `menu.combat.slayer_level_button` | no reference | UNVERIFIED | no reference | Record `slayer_start` |
| `chat.combat.slayer_level` | Skyblocker SlayerManager.java | OBSERVED | matched | Retained and tested |
| `chat.combat.slayer_level_up` | Skyblocker SlayerManager.java | OBSERVED | fixed | Require levels 1 to 9 |
| `menu.combat.slayer_boss` | SkyHanni SlayerType.kt, Skyblocker SlayerType.java | OBSERVED | fixed | Map Atoned Horror, Conjoined Brood, Packmaster Soul and Bloodfiend to existing quests |
| `menu.combat.slayer_level_progress` | no reference | UNVERIFIED | no reference | Record `slayer_start` |
| `menu.combat.slayer_level_maxed` | no reference | UNVERIFIED | no reference | Record `slayer_start` |
| `menu.combat.slayer_tier_reward` | no reference | UNVERIFIED | no reference | Record `slayer_start` |
| `menu.combat.slayer_line_level` | no reference | UNVERIFIED | no reference | Record `slayer_start` |
| `menu.combat.slayer_tier_locked` | no reference | UNVERIFIED | no reference | Record `slayer_start` |
| `chat.combat.slayer_miniboss_spawned` | live recording 2026-12-17, Skyblocker SlayerMinibossSpawnFilter.java, Skysoft SlayerQuestState.kt | VERIFIED | fixed 2026-12-25 | The live line is `MINIBOSS! An Atoned Champion spawned!`; anchor `MINI` |
| `chat.combat.slayer_drop` | Skyblocker RareDropSpecialEffects.java and SkyBlockIcons.java, SkyHanni RareDropMessages.kt | OBSERVED | fixed | Keep book names and comma counts. Accept optional %, ✯ or U+E01A. "You dug out" and "You dropped" lines are no mob drops |
| `chat.combat.slayer_rng` | SkyHanni SlayerRngMeterDisplay.kt | OBSERVED | fixed | Scale fractional k/M values |
| `menu.combat.slayer_rng` | SkyHanni SlayerRngMeterDisplay.kt | OBSERVED | matched | Retained and tested |
| `menu.combat.slayer_rng_selected` | SkyHanni SlayerRngMeterDisplay.kt | OBSERVED | fixed | Allow decoration while excluding NOT SELECTED |
| `menu.combat.slayer_rng_selectable` | Our 2026-12-17 recording, SkyHanni SlayerRngMeterDisplay.kt reads the same page | OBSERVED | added | `Click to select!`. A meter page with these, no `SELECTED` and no drop on its own button has nothing selected |
| `menu.combat.slayer_rng_progress` | SkyHanni TestCopyRngMeterValues.kt | OBSERVED | fixed | Scale fractional k/M values. The selected drop has its amounts under `Progress: 10.5%` (`menu.combat.slayer_rng_percent`) |
| `menu.combat.slayer_rng_none` | SkyHanni RngMeterInventory.kt | OBSERVED | fixed 2026-12-21 | Contains-style match on the no-drop-selected line |
| `chat.combat.slayer_rng_changed` | SkyHanni SlayerRngMeterDisplay.kt | OBSERVED | added | `You set your Revenant Horror RNG Meter to drop Matcha Dye!` ends the reminder for an empty meter |
| `menu.combat.slayer_rng_chosen` | Our 2026-12-17 recording | OBSERVED | added | `Selected Drop`, the line above the drop on that button |
| `menu.combat.slayer_rng_nothing` | no reference | UNVERIFIED | no reference | `None` in place of the drop. Record `slayer_start` |
| `chat.combat.slayer_started` | SkyHanni SlayerApi.kt | OBSERVED | matched | Retained and tested |
| `chat.combat.slayer_boss_slain` | Skyblocker SlayerManager.java | OBSERVED | matched | Retained and tested |
| `chat.combat.slayer_failed` | SkyHanni SlayerApi.kt | OBSERVED | matched | Retained and tested |
| `chat.combat.vanquisher_share_note` | SkyHanni VanquisherWaypointShare.kt | OBSERVED | fixed | Key the note passed by coordinate sharing |
| `chat.combat.special_zealot` | Skyblocker TheEnd.java | OBSERVED | matched | Retained and tested |
| `mob.combat.area_miniboss` | SkyHanni AreaMiniBossFeatures.kt; live recordings of 2026-12-17 for two | OBSERVED | new | Record `area_minibosses` for Old Wolf, Soul of the Alpha and Millennia-Aged Blaze |
| `chat.combat.summoning_eye` | no reference | UNVERIFIED | no reference | Record `zealots` |
| `menu.combat.zealots` | Skyblocker EndStatsBestiaryUpdater.java | OBSERVED | matched | Retained and tested |
| `menu.combat.zealot_kills` | Skyblocker EndStatsBestiaryUpdater.java | OBSERVED | matched | Retained and tested |
| `mob.combat.special_zealot` | no reference | UNVERIFIED | no reference | Record `zealots` |
| `mob.combat.zealot_bruiser` | no reference | UNVERIFIED | no reference | Record `zealots` |
| `mob.combat.zealot` | Skyblocker TheEnd.java | OBSERVED | matched | Retained and tested |

## Everyday pattern sources

The feature uses API `TextPattern` constants. Each row names the reader for the observed form.
Additional accepted spellings and synthetic fallbacks still need a recording. Shared menu,
auction chat, sack and action bar entries appear in the domain tables above.

| Key | Confidence | Source |
| --- | --- | --- |
| `bits.compounded` | observed | SkyHanni BitsApi.kt |
| `bits.rank_up` | observed | SkyHanni BitsApi.kt |
| `bits.purse` | observed | SkyHanni BitsApi.kt |
| `bits.fame_item` | observed | SkyHanni BitsApi.kt |
| `bits.rank` | observed | SkyHanni BitsApi.kt |
| `bits.inactive` | observed | SkyHanni BitsApi.kt |
| `bits.duration` | observed | SkyHanni BitsApi.kt |
| `bits.amount` | observed | SkyHanni BitsPerCookieVisual.kt |
| `bits.stack` | observed | SkyHanni BitsPerCookieVisual.kt |
| `chat.everyday.rare_drop` | observed | SkyHanni RareDropMessages.kt, RngDropEnum.kt; Skyblocker RareDropSpecialEffects.java |
| `chat.drop.helmet_doubled` | observed | Feesh RareDropsPublisher.kt, SBO ArchfiendHelmet.kt · `JACKPOT! You just DOUBLED a [Lvl 1] Flying Fish!`, also `Your High Class Archfiend Helmet just DOUBLED ...` |
| `chat.drop.helmet_deleted` | observed | Feesh RareDropsPublisher.kt, SBO ArchfiendHelmet.kt · `WOMP WOMP! You just DELETED a Isopod Husk!` |
| `chat.drop.helmet_dye` | observed | Feesh RareDropsPublisher.kt, SBO ArchfiendHelmet.kt · `Tragically, this item was DELETED by their High Class Archfiend Helmet!` |
| `chat.drop.dye_lootshared` | observed | Feesh RareDropsPublisher.kt · `SUPER WOW! [MVP+] Finch lootshared an Iceberg Dye!` |
| `chat.everyday.pet_caught` | observed | SkyHanni RareDropMessages.kt |
| `chat.everyday.pet_claimed` | observed | SkyHanni RareDropMessages.kt |
| `chat.everyday.pet_obtained` | observed | SkyHanni RareDropMessages.kt |
| `chat.everyday.pet_oringo` | observed | SkyHanni RareDropMessages.kt |
| `chat.everyday.server_restart` | unverified | no reference |
| `effects.cleared` | observed | SkyHanni NonGodPotEffectDisplay.kt (audit 2026-12-21) ·  |
| `effects.expired` | unverified | no reference |
| `effects.moby_duck_consumed` | observed | Feesh ConsumablesPublishers.kt |
| `effects.moby_duck_expiring` | observed | Feesh ConsumablesTimer.kt |
| `effects.moby_duck_expired` | observed | Feesh ConsumablesTimer.kt |
| `effects.salt_expired` | observed | Feesh SaltExpiredAlert.kt |
| `effects.remaining` | observed | SkyHanni EffectApi.kt |
| `effects.active_count` | VERIFIED | live recording 2026-12-14 |
| `effects.infinite` | VERIFIED | live recording 2026-12-14 |
| `effects.footer_count` | observed | SkyHanni EffectApi.kt |
| `effects.footer_header` | observed | SkyHanni EffectApi.kt |
| `effects.footer_god` | VERIFIED | live recordings 2026-12-14 and -17, SkyHanni TabListReader.kt |
| `effects.footer_hint` | VERIFIED | live recordings 2026-12-14 and -17 |
| `effects.unit` | observed | SkyHanni EffectApi.kt |
| `effects.repellent` | observed | SkyHanni EffectApi.kt · read from the Garden `Pests` tab widget (fixed 2026-12-21) |
| `effects.mixin_extended` | observed | SkyHanni EffectApi.kt · mixin extension chat; extends the mixin timer (new 2026-12-21) |
| `effects.tier` | observed | SkyHanni EffectApi.kt |
| `effects.potion` | unverified | no reference |
| `chat.diana.spade` | unverified | no reference |
| `chat.diana.griffin` | observed | SBO PetReader.kt |
| `pet.combat.extinguish_wisp` | observed | SkyHanni GeorgeHelper.kt needed-pet.loreline and Skysoft pets.json (Frost Wisp, Glacial Wisp, Subzero Wisp) |
| `chat.prompt.invite` | unverified | no reference |
| `chat.prompt.npc` | observed | SkyHanni GardenVisitorChat.kt |
| `chat.prompt.player` | observed | SkyHanni PlayerChatManager.kt |
| `chat.prompt.bracket` | observed | Skyblocker ConfirmationPromptHelper.java |
| `quiver.name` | observed | SkyHanni QuiverApi.kt |
| `quiver.active` | observed | SkyHanni QuiverApi.kt |
| `quiver.select` | observed | SkyHanni QuiverApi.kt |
| `quiver.forge` | observed | SkyHanni QuiverApi.kt |
| `quiver.add` | observed | SkyHanni QuiverApi.kt |
| `quiver.fill` | observed | SkyHanni QuiverApi.kt |
| `quiver.clear` | observed | SkyHanni QuiverApi.kt |
| `quiver.reset` | observed | SkyHanni QuiverApi.kt |
| `quiver.out` | observed | SkyHanni QuiverApi.kt |
| `quiver.server_low` | observed | Skyblocker QuiverWarning.java |
| `quiver.server_empty` | observed | Skyblocker QuiverWarning.java |
| `time_tower.item` | observed | SkyHanni CFDataLoader.kt |
| `time_tower.charges` | observed | SkyHanni CFDataLoader.kt |
| `time_tower.next` | observed | SkyHanni CFDataLoader.kt |
| `time_tower.active` | observed | SkyHanni CFDataLoader.kt |
| `time_tower.inactive` | observed | SkyHanni CFDataLoader.kt |
| `time_tower.activated` | observed | Skyblocker TimeTowerReminder.java |
| `time_tower.expired` | unverified | no reference |

## Additional item patterns (2026-12-17)

The tables use plain text after formatting removal. Observed means a reference reader supports the form. Some older examples remain as compatibility cases. Feature patterns use API `TextPattern` constants and document their sources in Javadoc. Only domain registrations receive catalogue overrides.

| Key | Confidence | Source | Example |
| --- | --- | --- | --- |
| `menu.items.levelled` | observed | Skyblocker CollectionAdder.java | `Wheat IX` |
| `menu.items.storage_title` | unverified | no reference | `Personal Vault` |
| `menu.items.storage_icon` | observed | SkyOcean StoragePreview.kt, ItemHighlighter.kt (locked forms "Locked Page" and Skyblocker AbstractContainerScreenMixin "Locked Backpack Slot N" correctly stay unmatched) (audit 2026-12-21) · | `Ender Chest Page 2` |
| `items.cookie.duration_part` | observed | SkyHanni TextHelperTest.kt | `10 months, 19 days` |
| `items.cookie.inactive` | observed | SkyHanni BitsApi.kt | `Status: Not active!` |
| `items.cookie.bits_cost` | observed | Skyblocker BitsHelper.java | `5,000 Bits` |
| `items.fuel.drill` | observed | Skyblocker ItemUtils.java | `Fuel: 1,234/3k` |
| `items.fuel.pick` | unverified | no reference | `Durability: 490/2,500` |
| `menu.items.equipment_sets` | observed | Skyblocker WardrobeKeybinds.java | `(1/3) Equipment Sets` |
| `menu.ophelia` | OBSERVED | Skyblocker SellableItemsHighlighter.java | `Ophelia` |
| `item.healing_viii_splash` | OBSERVED | Skyblocker SellableItemsHighlighter.java | `Healing VIII Splash Potion` |
| `menu.items.confirm_purchase_button` | observed | SkyHanni OwnInventoryData.kt | `Confirm` |
| `menu.trade.lump_sum` | observed | SkyHanni TradeValue.kt | `Lump-sum amount` |
| `menu.items.create_buy` | observed | Skyblocker BazaarOrderTracker.java | `Create Buy Order` |
| `menu.items.create_sell` | observed | Skyblocker BazaarOrderTracker.java | `Create Sell Offer` |
| `menu.items.navigation` | observed | Skyblocker WardrobeMenu.java | `Go Back` |
| `menu.page.next` | verified | live recordings 2026-12-14 to 2026-12-21 | `Next Page` |
| `menu.page.previous` | verified | live recordings 2026-12-14 to 2026-12-21 | `Previous Page` |
| `menu.page.next_storage` | verified | live recordings 2026-12-14 to 2026-12-21 | `Next Page →` |
| `menu.page.previous_storage` | verified | live recordings 2026-12-14 to 2026-12-21 | `← Previous Page` |
| `menu.page.plain_chest` | observed | SkyHanni PageScrolling.kt | `Large Chest` |
| `items.wiki.bonus` | observed | Skyblocker EventCalendarLookup.java | `Bonus Fishing Festival` |
| `items.wiki.election` | observed | Skyblocker EventCalendarLookup.java | `Election Over!` |
| `items.bazaar.fill_inventory` | verified | live recording 2026-12-17 | `Fill my inventory!` |
| `items.bazaar.stack` | verified | live recording 2026-12-17 | `Buy a stack!` |
| `menu.loadout.label` | verified | 2026-12-14-menus.jsonl.gz (wardrobe loadout lore, "Helmet: ..." lines) (audit 2026-12-21) · | `Helmet: None` |
| `menu.minion.upgrade` | unverified | no reference | `Next Tier` |
| `tab.minions.slots` | verified | live recording 2026-12-14 (`Minions: 31/31`), SkyHanni TabWidget.kt | `31/31` |
| `items.wiki.pet` | observed | SkyHanni PetStoragePatterns.kt | `[Lvl 100] Griffin ✦` |
| `items.wiki.progress` | unverified | no reference | `Wheat (1/10)` |
| `items.wiki.count` | observed | Skyblocker ItemUtils.java | `Wheat x1,000` |
| `items.minion_id` | observed | SkyHanni MinionCraftHelper.kt | `WHEAT_GENERATOR_12` |
| `lore.items.minion_fuel` | VERIFIED | recording 2026-12-14 | `Minion Fuel` |

## Draconic Altar

| Key | Confidence | Source | Example or check |
| --- | --- | --- | --- |
| `chat.combat.sacrifice` | observed | SkyHanni DraconicSacrificeTracker.kt, ChatFilter.kt | `SACRIFICE! You turned Ender Boots into 3 Dragon Essence!` |
| `chat.combat.sacrifice_bonus` | observed | SkyHanni DraconicSacrificeTracker.kt, ChatFilter.kt | `BONUS LOOT! You also received 17x Wise Dragon Fragment from your sacrifice!` or Ritual Residue without a count |

## Dragon summons (#558)

| Key | Confidence | Source | Example or check |
| --- | --- | --- | --- |
| `chat.combat.dragon_eye_mine` | observed | SkyHanni DragonFeatures.kt, SBO PartyEventHints.kt | `☬ You placed a Summoning Eye! (2/8)` |
| `chat.combat.dragon_eye_recovered` | observed | SkyHanni DragonFeatures.kt | `You recovered a Summoning Eye!` |
| `chat.combat.dragon_eye_other` | unverified | no reference | Check other players' placements, names and rank tags |

## Treasure fishing (#557)

| Key | Confidence | Source and example |
| --- | --- | --- |
| `chat.fishing.treasure` | observed | SkyHanni FishingProfitTracker.kt, RareDropMessages.kt, AttributeShardsData.kt, ChatFilter.kt · `GREAT CATCH! You caught 133,431 Coins!` · grade from GOOD/GREAT/OUTSTANDING. OUTSTANDING appears in the pattern only. |
| `chat.fishing.dye_drop` | observed | Skyblocker DyeSpecialEffects.java · `WOW! [MVP+] Finch found a Treasure Dye #12!` · General dye format. Playtest the Treasure Dye name and whether other players' lines reach you. |

## Coordinate sharing (#556)

| Key | Confidence | Source and example |
| --- | --- | --- |
| `chat.world.share_refused` | observed | SBO ChatMessageQueue.kt · `You cannot say the same message twice!` |

The echo reuses `chat.world.channel_message` and `chat.world.public_message`.

## George (#552)

| Key | Confidence | Source or purpose |
| --- | --- | --- |
| `menu.george.title` | observed | SkyHanni GeorgeHelper.kt · `Offer Pets` |
| `menu.george.offer` | unverified (no reference) | The offer amount in George's menu |
| `menu.george.wanted` | observed | SkyHanni GeorgeHelper.kt george.taming-sixty needed-pet.loreline, slot 41 · `  Mythic Enderman` |
| `menu.your_skills.taming` | verified | Recording 2026-12-14_09-51-05 · `Taming LI` |
| `menu.your_skills.taming_xp` | verified | Recording 2026-12-14_09-51-05 · `295,729,633/4.6M` |
| `menu.your_skills.taming_cap` | verified | Recording 2026-12-14_09-51-05 · `Increase your Taming level cap by` |
| `menu.pets.page` | verified | testkit recordings/live, without a search · `(1/3) Pets`; SkyHanni also has `Pets (1/3)` |
| `menu.pets.summon` | verified | testkit recordings/live, every pet not equipped · `Left-click to summon!` |

## Pet leveling (#580)

| Key | Confidence | Source or purpose |
| --- | --- | --- |
| `chat.items.pet_level_up` | observed | SkyHanni PetXpEstimateApi.kt, Feesh PetLevelUpPublisher.kt · `Your Squid leveled up to level 19!` |

The feature reuses the verified `pets` menu type and pet item data for type, tier and XP.

## Fann pet training (needs recording)

| Key | Confidence | Source and plain text |
| --- | --- | --- |
| `menu.fann.title` | observed | SkyHanni FannCost.kt · `Training Slot 1` |
| `menu.fann.total` | observed | SkyHanni FannCost.kt · 22 · `Will earn a total of 55,000 EXP` with optional period |
| `menu.fann.daily` | observed | SkyHanni FannCost.kt · 22 · `EXP Per Day: 55,000 (+10%)` |
| `menu.fann.time` | observed | SkyHanni FannCost.kt · 22 · `Will take: 0d 0h 10m 29s` |
| `menu.fann.coins` | observed | SkyHanni FannCost.kt · 22 · `22,795.5 Coins (5% off)` |
| `menu.fann.bits` | observed | SkyHanni FannCost.kt · 22 · `5,024.3 Bits` |
| `menu.fann.mode` | observed | SkyHanni FannCost.kt · 15 · `▶ Amount of Days` or `▶ Until Specific Level` |
| `menu.fann.days` | observed | SkyHanni FannCost.kt · 24 · `▶ 1 Day`, `▶ 5 Days` |
| `menu.fann.type` | observed | SkyHanni FannCost.kt · 33 · selected type from `▶ Free` to `▶ Turbo!` |

## Superpairs (#559)

| Key | Confidence | Source or purpose |
| --- | --- | --- |
| `menu.experiment.superpairs` | observed | SkyHanni ExperimentationTableApi.kt, Skyblocker SuperpairsSolver.java · `Superpairs (Metaphysical)` |
| `menu.experiment.over` | observed | SkyHanni ExperimentationTableApi.kt · `Experiment Over` |
| `menu.experiment.card_hidden` | observed | SkyHanni ExperimentationSuperpairApi.kt, Skyblocker SuperpairsSolver.java · `Click any button!` |
| `menu.experiment.second_click` | observed | Skyblocker SuperpairsSolver.java · `Click a second button!` |
| `menu.experiment.instant_find` | observed | SkyHanni ExperimentationSuperpairApi.kt · `Next button is instantly rewarded!` |
| `menu.experiment.clicks` | observed | SkyHanni ExperimentationSuperpairApi.kt · `Remaining Clicks: 22` |
| `menu.experiment.powerup` | observed | SkyHanni ExperimentationSuperpairApi.kt · `Superpairs Powerup` |
| `menu.experiment.book_enchant` | observed | SkyHanni ExperimentationTableApi.kt · `Smite VII` |
| `menu.experiment.pet` | observed | SkyHanni ExperimentationTableApi.kt · `[Lvl 1] Guardian` |

## Experiment profit (#566)

| Key | Confidence | Source · example |
| --- | --- | --- |
| `menu.experiment.table` | observed | SkyHanni ExperimentationTableApi.kt (inventories) · `Experimentation Table` |
| `menu.experiment.addon` | observed | SkyHanni ExperimentationTableApi.kt (current-type-and-tier), Skyblocker ChronomatronSolver.java / UltrasequencerSolver.java (High example ours) · `Chronomatron (Metaphysical)` |
| `menu.experiment.bottles` | observed | SkyHanni ExperimentationTableApi.kt (inventory.bottles-of-enchanting) · `Bottles of Enchanting` |
| `menu.experiment.over_task` | observed | SkyHanni ExperimentationTableApi.kt (task type from over item name) · `Superpairs` |
| `menu.experiment.stakes` | observed | SkyHanni ExperimentationTableApi.kt (inventory.experiment-over.stakes, Supreme example ours) · `Stakes: Metaphysical` |
| `menu.experiment.rewards_start` | observed | SkyHanni ExperimentationTableApi.kt (rewards-start) · `Rewards:` |
| `menu.experiment.rewards_end` | observed | SkyHanni ExperimentationTableApi.kt (rewards-end) · `Click to claim rewards!` |
| `menu.experiment.reward` | observed | SkyHanni ExperimentationTableApi.kt (inventory.experiment-over.rewards) · ` +300,000 Enchanting Exp (Stakes)` |
| `menu.experiment.bonus_clicks` | observed | SkyHanni ExperimentationTableApi.kt (skips rewards ending "Superpairs clicks", suffix only, example ours) · `+3 Superpairs clicks` |
| `menu.experiment.ultra_rare` | observed | SkyHanni ExperimentationTableApi.kt (ultrarare, obfuscated XX survive colour removal) · `XX ULTRA-RARE BOOK! XX` |
| `text.experiment.enchanting_xp` | observed | SkyHanni ExperimentationTableApi.kt (exp), ExperimentationXPOverlay.kt (enchantingxp) · `131k Enchanting Exp` |
| `text.experiment.bottle` | observed | SkyHanni ExperimentationTableApi.kt (chat.xpbottle) · `Titanic Experience Bottle` |
| `chat.experiment.claimed` | observed | SkyHanni ExperimentationTableApi.kt (claim), CompactExperimentRewards.kt (message) · `You claimed the Superpairs rewards!` |
| `chat.experiment.drop` | observed | SkyHanni ExperimentationTableApi.kt (drop), CompactExperimentRewards.kt (drop) · ` +Metaphysical Serum` |
| `chat.experiment.bonus_charge` | observed | SkyHanni ExperimentationTableApi.kt (renew) · `☕ You bought a bonus charge for the Experimentation Table! (1/3)` |
| `menu.experiment.rng_meter` | observed | Skyblocker ItemUtils.java, SkyHanni ItemResolutionQuery.kt · `Experimentation Table RNG` |

## End Stone Protector (#562)

| Key | Confidence | Source · example |
| --- | --- | --- |
| `chat.combat.protector_tremor` | observed | Skyblocker TheEnd.java · `You feel a tremor from beneath the earth!` |
| `chat.combat.protector_rising` | observed | Skyblocker TheEnd.java · `The ground begins to shake as an End Stone Protector rises from below!` |
| `chat.combat.protector_risen` | observed | Skyblocker TheEnd.java · `BEWARE - An Endstone Protector has risen!` |
| `chat.combat.protector_down` | observed | SkyHanni DragonFeatures.kt (protector chat.end.boss) · `ENDSTONE PROTECTOR DOWN!` |
| `chat.combat.protector_zealots` | observed | SkyHanni DragonFeatures.kt (chat.end.zealot) · `Zealots Contributed: 27/100` |
| `chat.combat.end_your_damage` | observed | SkyHanni DragonFeatures.kt (chat.end.position) · `Your Damage: 88,966 (Position #5)` |
| `chat.combat.end_damager` | observed | SkyHanni DragonFeatures.kt (chat.end.place) · `1st Damager - [VIP] Jarre07 - 9,659,033` |
| `sidebar.combat.end_boss_hp` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt (bosshp) · `Protector HP: 4,600,000 ❤` |
| `sidebar.combat.end_damage` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt (bossdamage) · `Your Damage: 0` |

## Ender Nodes (#786)

| Key | Confidence | Source and example |
| --- | --- | --- |
| `chat.combat.ender_node` | observed | SkyHanni EnderNodeTracker.kt (one, multi) · `ENDER NODE! You found Enchanted Obsidian!` · `ENDER NODE! You found 5x Enchanted Ender Pearl!` · `ENDER NODE! You found Endermite Nest!` |

## Broodmother (#567)

| Key | Confidence | Source and example |
| --- | --- | --- |
| `sidebar.combat.broodmother` | observed | SkyHanni SpidersDenApi.kt · `Broodmother: Soon` |

## Arachne (#639)

| Key | Confidence | Source and examples |
| --- | --- | --- |
| `mob.combat.arachne_family` | observed | SkyHanni MobHighlight.kt and ArachneMinisNametagHider.kt · `Arachne`, `Arachne's Keeper`, `Arachne's Brood` |
| `chat.combat.arachne_start` | observed | SkyHanni ArachneKillTimer.kt · `[BOSS] Arachne: A befitting welcome!`, `[BOSS] Arachne: With your sacrifice.` |
| `chat.combat.arachne_awakening` | observed | SkyHanni ArachneChatMessageHider.kt · `[BOSS] Arachne: The Era of Spiders begins now.`, `[BOSS] Arachne: Ahhhh...A Calling...` |
| `chat.combat.arachne_venom` | observed | SkyHanni ArachneChatMessageHider.kt · `Arachne's Keeper used Venom Shot on you hitting you for 87.7 damage and infecting you with venom.`, `Arachne used Venom Shot on you hitting you for 58 damage and infecting you with venom.`, `Arachne's Brood used Venom Shot on you hitting you for 19.8 damage and infecting you with venom.` |
| `chat.combat.arachne_bored` | unverified | no reference, wiki snapshot in docs/game/combat-slayers.md · `Arachne is bored with your feeble attempt!` |
| `chat.combat.arachne_bar` | observed | SkyHanni ArachneChatMessageHider.kt · the line of 64 `▬` that closes her result |
| `chat.combat.arachne_final_blow` | unverified | no reference · `[MVP+] Alex dealt the final blow.` |

Reuses `chat.combat.arachne_calling`, `chat.combat.arachne_crystal`, `chat.combat.arachne_spawned`, `chat.combat.arachne_down`, `mob.name` and `chat.combat.end_your_damage` (added SkyHanni ArachneKillTimer.kt example `                 Your Damage: 1,155,000 (Position #1)`).

## Party (#565)

| Key | Confidence | Source · example |
| --- | --- | --- |
| `chat.party.you_joined` | observed | SkyHanni PartyApi.kt (you.joined), SBO PartyFinderManager.kt · `You have joined [MVP+] Throwpo's party!` |
| `chat.party.member_joined` | observed | SkyHanni PartyApi.kt (others.joined), SBO PartyFinderManager.kt · `[MVP+] Throwpo joined the party.` |
| `chat.party.partying_with` | observed | SkyHanni PartyApi.kt (others.inparty) · `You'll be partying with: [VIP] FungalBeatle550` |
| `chat.party.finder_joined` | observed | SkyHanni PartyApi.kt (dungeonfinder.join, kuudrafinder.join) · `Party Finder > GhostsTM joined the dungeon group! (Archer Level 9)` |
| `chat.party.finder_queued` | observed | SBO HypixelPartyFinder.kt (queued), Odin PartyUtils.kt (dungeon finder) · `Party Finder > Your party has been queued in the dungeon finder!` |
| `chat.party.finder_delisted` | observed | SBO HypixelPartyFinder.kt (de-listed) · `Party Finder > Your group has been de-listed!` |
| `chat.party.member_left` | observed | SkyHanni PartyApi.kt (others.left, others.kicked, others.disconnect), SBO PartyFinderManager.kt · `246sweets has left the party.` |
| `chat.party.member_offline` | observed | SkyHanni PartyApi.kt (others.offline), SBO PartyFinderManager.kt · `Kicked [MVP+] Throwpo because they were offline.` |
| `chat.party.disconnected` | observed | Odin PartyUtils.kt (leaderDisconnected), noammaddons PartyUtils.kt (memberDisconnected), Skysoft ChatTabMessageRouter.kt · `[MVP+] Alex has disconnected, they have 5 minutes to rejoin before they are removed from the party.` |
| `chat.party.rejoined` | observed | Odin PartyUtils.kt (leaderRejoined), noammaddons PartyUtils.kt (rejoined), Skysoft ChatTabMessageRouter.kt · `[MVP+] Alex has rejoined.` |
| `chat.party.transferred` | observed | SkyHanni PartyApi.kt (others.transfer.leave, others.transfer.voluntary), SBO PartyFinderManager.kt · `The party was transferred to [MVP+] CalMWolfs because [MVP+] Throwpo left` |
| `chat.party.leader_promoted` | observed | SBO PartyFinderManager.kt (leaderChangeRegexes) · `[MVP+] Alex has promoted [VIP] Bob to Party Leader` |
| `chat.party.role_changed` | unverified (no reference) | no reference · `[MVP+] Alex has promoted Bob to Party Moderator` |
| `chat.party.list_header` | observed | SkyHanni PartyApi.kt (members.start) · `Party Members (2)` |
| `chat.party.list_row` | observed | SkyHanni PartyApi.kt (members.list.withkind) · `Party Members: [MVP+] Throwpo ●` |
| `chat.party.name_in_list` | observed | SkyHanni PartyApi.kt (cleanPlayerName over others.inparty and members.list) · `[VIP] FungalBeatle550` |

| `chat.party.invited` | observed | SkyHanni AcceptLastPartyInvite.kt, Skyblocker AcceptRepartyTest.java · `[MVP+] STPREAPER has invited you to join their party!` |
| `chat.party.invite_expired` | observed | SkyHanni AcceptLastPartyInvite.kt · `The party invite from [MVP+] OE07 has expired.` |
| `chat.party.disbanded_by` | observed | Skyblocker AcceptRepartyTest.java · `[VIP+] KoloiYolo has disbanded the party!` |
| `chat.party.booped` | observed | SkyHanni PartyOnBoop.kt, PlayerChatManager.kt · `From [MVP+] Eisengolem: Boop!` |
| `chat.command.too_early` | observed | SkyHanni PreventEarlyCommands.kt · `You may only use this command after 4s on the server!` |

## Ready to fish (#568)

| Key | Confidence | Source · example |
| --- | --- | --- |
| `chat.fishing.bait_sack_toggle` | observed | Feesh FishingBaitSackDisabledAlert.kt · `Use Baits From Sacks are now disabled!`, `Use Baits From Sacks are now enabled!` |
| `menu.fishing.bait_sack_toggle_item` | observed | Feesh FishingBaitSackDisabledAlert.kt · `Use Baits From Sacks` |
| `lore.fishing.peace_treaty` | verified | recordings of December 2026 · `Tiered Bonus: Peace Treaty (0/2)` |
| `lore.fishing.bait_sack_toggle` | observed | Feesh FishingBaitSackDisabledAlert.kt · `Click to disable!` (`Click to enable!` is our inferred variant) |
| `lore.fishing.armor_stat` | observed | Feesh NonFishingArmorAlert.kt · `Sea Creature Chance: +4.5%`, `Fishing Speed: +30`, `Treasure Chance: +1%`, `Trophy Chance: +5%`. Trophy Fish Chance and Double Hook Chance come from docs/game. Numbers are ours. |
| `item.fishing.carnival_rod` | observed | Feesh ItemUtils.kt · `Carnival Rod` (optional Fishing is ours) |
| `lore.fishing.broken_rod` | observed | Feesh ItemUtils.kt · `This rod is broken` |
| `menu.fishing.speed_total` | verified | live 2026-12-14, Stats & Equipment and Your Stats Breakdown · `Fishing Speed 76` |
| `menu.fishing.speed_flat` | verified | live 2026-12-14, Your Stats Breakdown · `Flat: +76` |
| `menu.fishing.speed_cap` | verified | live 2026-12-14, Your Stats Breakdown · `The Hub cap: 100`, `Crimson Isle cap: 350` |
| `menu.fishing.speed_cap_else` | verified | live 2026-12-14, Your Stats Breakdown · `The cap is 300 everywhere else!` |
| `tab.fishing.speed` | observed | SkyHanni SkyblockStat.kt (tab list shape and U+E00C) · ` Fishing Speed: 76` (number is ours) |

## Rod parts (#612)

| Key | Confidence | Source · example |
| --- | --- | --- |
| `lore.fishing.rod_part` | observed | Feesh RodPartUtils.kt · `ථ Treasure Hook`, `ථ Hook NONE` (examples built from its regex) |

## Junk books (#616)

| Key | Confidence | Source · example |
| --- | --- | --- |
| `lore.fishing.book_enchant` | observed | Feesh ItemUtils.kt, Items.kt; SkyHanni EnchantParser.kt · `Corruption I`, `Corruption 1`, `Frail VI` |

## Fishing records (#581)

| Key | Confidence | Source · example |
| --- | --- | --- |
| `chat.fishing.junk_catch` | observed | Feesh TreasureCatchPublisher.kt · `GOOD JUNK CATCH! You caught a Rusty Coin!` · grades GOOD/GREAT/OUTSTANDING JUNK and MUSICAL |
| `chat.fishing.festival_ended` | observed | SkyHanni SharkFishCounter.kt, Feesh FishingFestivalTracker.kt · `FISHING FESTIVAL The festival has concluded! Time to dry off and repair your rods!` |

Also reuses `chat.fishing.treasure`, `chat.fishing.double_hook(_alt)`, `chat.fishing.species.*`, `chat.fishing.trophy_fish` and `chat.fishing.loot`.

## Crystal Nucleus profit (#571)

| Key | Confidence | Source and examples |
| --- | --- | --- |
| `chat.mining.nucleus_loot` | observed | SkyHanni CrystalNucleusApi.kt (loot.start) · `  CRYSTAL NUCLEUS LOOT BUNDLE` |
| `chat.mining.nucleus_reward` | observed | SkyHanni CrystalNucleusApi.kt with ItemUtils.kt readItemAmount · `    10x Glacite Jewel`, `    Enchanted Book (Lapidary I)` |
| `chat.mining.fossil_done` | observed | `  EXCAVATION COMPLETE` · SkyHanni FossilExcavatorApi.kt, reuses `chat.mining.nucleus_reward` and `chat.mining.chest_end` |
| `chat.mining.fossil_empty` | observed | `You didn't find anything. Maybe next time!` · SkyHanni FossilExcavatorApi.kt |
| `menu.mining.fossil_excavator` | observed | `Fossil Excavator` · SkyHanni FossilExcavatorApi.kt |
| `menu.mining.fossil_start` | observed | `Start Excavator` · SkyHanni FossilExcavatorApi.kt |
| `menu.mining.fossil_charges` | observed | `Chisel Charges Remaining: 3` · SkyHanni FossilSolverDisplay.kt and Skyblocker FossilSolver.java |
| `menu.mining.fossil_progress` | observed | `Fossil Excavation Progress: 8.3%` · SkyHanni FossilSolverDisplay.kt and Skyblocker FossilSolver.java |
| `chat.mining.professor_part` | observed | SkyHanni CrystalNucleusChatFilter.kt (precursor.submitted) · `[NPC] Professor Robot: Thanks for bringing me the FTX 3070! Bring me 2 more components to fix the giant!` |

## Wrong slayer warnings (#570)

| Key | Confidence | Source · example |
| --- | --- | --- |
| `mob.combat.slayer_line_mob` | observed | SkyHanni HideMobNames.kt (slayer.hidemobname) · `Crypt Ghoul` |
| `mob.combat.sven_pup` | observed | Skyblocker EntityRenderDispatcherMixin.java (hideSvenPupNametag) · `Sven Pup` |
| `mob.combat.sven_chief` | observed | SkyHanni WolfSlayerFeatures.kt · `Warrior Wolf`, `Ranger Wolf`, `Howling Wolf`, `Explosive Wolf` beside Packmaster Soul |
| `mob.combat.demonlord_demon` | observed | SkyHanni MobFinder.kt · `ⓆⓊⒶⓏⒾⒾ`, `ⓉⓎⓅⒽⓄⒺⓊⓈ`, in circled letters |
| `mob.combat.sven_pups` | unverified | `Sven Pup`, `Alpha Chief Pup`, `Alpha Pup` · no reference for the tags since 0.28, the names follow the boss menu · Record `sven` |
| `sidebar.combat.slayer_area` | observed | SkyHanni SlayerApi.kt (checkTypeForCurrentArea) · `Graveyard` (sidebar spellings on the `slayer_wrong` playtest step) |
| `menu.combat.slayer_not_spawnable` | observed | SkyHanni BlockNotSpawnable.kt (slayer.notspawnable) · `Doesn't exist here!` |

## Ghosts (#619)

| Key | Confidence | Source · example |
| --- | --- | --- |
| `chat.combat.ghost_drop` | observed | SkyHanni GhostTracker.kt (itemdrop) · `RARE DROP! Sorrow (+183 Magic Find)` (optional suffix needs recording) |
| `chat.combat.kill_combo_end` | observed | SkyHanni GhostTracker.kt (killcombo.end) · `Your Kill Combo has expired! You reached a 1,187 Kill Combo!` |
| `chat.combat.ghost_bag_of_cash` | observed | SkyHanni GhostTracker.kt (bagofcash) · `The ghost's death materialized 1,000,000 coins from the mists!` |
| `chat.combat.kuudra_collected` | observed | Odin KuudraUtils.kt (phase 2) · `OMG! Great work collecting my supplies!` (new 2026-12-21) |
| `tab.combat.ghost_bestiary` | observed | SkyHanni GhostTracker.kt (tablist.bestiary, tablist.bestiarymax) · ` Ghost 21: 29,614/40,000`, ` Ghost 25: MAX` |
| `sidebar.combat.ghost_area` | observed | SkyHanni GhostTracker.kt and DiscordLocationKey.kt · `The Mist` |

Also reuses `chat.sacks.summary`, `chat.sacks.hover_row`, the action-bar skill XP and the sidebar purse.
`chat.fold.ability` reads grouped combos like `1,187` too (#620).

## Supercraft max (#574)

| Key | Confidence | Source and examples |
| --- | --- | --- |
| `menu.items.recipe_title` | observed | SkyHanni SuperCraftingInventory.kt (inventory.name), Skyblocker SupercraftReminder.java · `Enchanted Redstone Recipe` |
| `menu.items.supercraft_button` | observed | SkyHanni CraftMaterialCollector.kt · `Supercraft` |
| `menu.items.crafting_table_button` | observed | SkyHanni CraftMaterialCollector.kt · `Crafting Table` |
| `lore.items.supercraft_have` | observed | SkyHanni SuperCraftingInventory.kt (crafting.resource) · `✔ 177,889/32 (5,559x) Enchanted Glowstone Dust`, `✔ 2,067/320 Enchanted Cocoa Beans` |
| `lore.items.supercraft_amount` | observed | SkyHanni SuperCraftingInventory.kt (crafting.count) · `Crafting 1,111 items into your sacks!` |
| `lore.items.recipe_locked` | observed | Skyblocker SupercraftReminder.java · `Recipe not unlocked!` |
| `lore.items.supercraft_short` | unverified | no reference · `✖ 12/32 Enchanted Cocoa Beans` |

## Craft plans

| Key | Confidence | Source and examples |
| --- | --- | --- |
| `chat.items.supercrafted` | observed | SkyHanni SuperCraftFeatures.kt (inventory.supercrafting.craft.new), Skysoft SkyBlockSupercrafts.kt · `You Supercrafted Enchanted Ender Pearl!`, `You Supercrafted Enchanted Mithril x3!` |
| `menu.items.collection_tier` | verified | recording 2026-12-14_09-51-05 · `Cactus II`, `Glacite VIII`, `Ice X` |
| `lore.items.collection_progress` | verified | recording 2026-12-14_09-51-05 · `Progress: 100%`, `Progress: 62%`, `Progress: 70.8%` |
| `lore.items.collection_count` | verified | recording 2026-12-14_09-51-05 · `176,942/250k`, `1,371,960/100` with leading spaces |
| `lore.items.collection_rewards` | verified | recording 2026-12-14_09-51-05 · `Rewards:` |
| `lore.items.collection_recipe` | verified | recording 2026-12-14_09-51-05 · `  Frozen Scythe Recipe`, `  Enchanted Cactus Green Recipe`, `  Hard Stone Minion Recipes` |
| `lore.items.collection_recipe_wrap` | verified | recording 2026-12-14_09-51-05 · `  Recipe` after `  Personal Farming Compactor 4000` |

## Anvil helper (#610)

| Key | Confidence | Source and examples |
| --- | --- | --- |
| `lore.items.exp_levels` | observed | SkyHanni XPInInventories.kt (misc.xp-in-inventory.exp-levels.new), Skyblocker ItemUtilsTest.java · `10 XP Levels`, `Apply Cost: 140 Exp Levels` |

## Evolving items and stacking progress (#615)

| Custom-data field | Meaning and source |
| --- | --- |
| `seconds_held` | Inventory seconds for general evolving stacks (SkyHanni SkyBlockItemModifierUtils) |
| `bottle_of_jyrre_seconds` | New Bottle of Jyrre seconds (SkyHanni SkyBlockItemModifierUtils) |
| `rift_discrite_seconds` | Discrite seconds in the Rift (SkyHanni SkyBlockItemModifierUtils) |
| `trainingWeightsHeldTime` | Training Weights age, assumed seconds toward 5,500 minutes (Skyblocker EvolvingItemProgressTooltip) |
| `enchantments.<id>` | Displayed level (Skyblocker StackingEnchantProgressTooltip) |
| `expertise_kills` | Expertise kills (Skyblocker StackingEnchantProgressTooltip) |
| `compact_blocks` | Compact blocks (Skyblocker StackingEnchantProgressTooltip) |
| `farmed_cultivating` | Cultivating crops (SkyHanni SkyBlockItemModifierUtils and Skyblocker StackingEnchantProgressTooltip) |
| `champion_combat_xp` | Champion Combat XP (Skyblocker StackingEnchantProgressTooltip) |
| `hecatomb_s_runs` | Hecatomb S runs (Skyblocker StackingEnchantProgressTooltip) |
| `absorb_logs_chopped` | Absorb logs (Skyblocker StackingEnchantProgressTooltip) |
| `toxophilite_combat_xp` | Toxophilite Combat XP (Skyblocker StackingEnchantProgressTooltip) |

Missing counters fall back to `items.enchant_entry` through `items.enchant_line`. Abbreviated counts yield approximate remainders.

## Compact chat (#594)

Potions reuse `effects.gained` for drinks and BUFF lines. The separate splash key
also captures the player. Direct matches request the session expression and fall
back to bundled patterns for keys outside the session catalogue. The title and
border also use raw chat dispatch. Check both unverified forms in `chat_compact`.

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.stash.count` | observed | SkyHanni StashCompact.kt · item or material count |
| `chat.stash.types` | observed | SkyHanni StashCompact.kt · matching number of types |
| `chat.stash.pickup` | observed | SkyHanni StashCompact.kt · singular and plural pickup prompts |
| `chat.stash.added` | observed | SkyHanni StashCompact.kt · inventory overflow |
| `chat.stash.from` | observed | SkyHanni PlayerChatManager.kt · one line per item picked up from the stash; an amount behind the name is a guess |
| `chat.everyday.potion_splashed_by` | observed | SkyHanni CompactSplashPotionMessage.kt · BUFF splash with an optional rank |
| `chat.everyday.bestiary_title` | observed | SkyHanni CompactBestiaryChatMessage.kt · padded BESTIARY |
| `chat.everyday.bestiary_border` | observed | SkyHanni CompactBestiaryChatMessage.kt · 64 ▬, shared with skill messages |
| `chat.everyday.bestiary_milestone` | unverified | SkyHanni CompactBestiaryChatMessage.kt · shape only, no example. Check Milestone 13➡14 in the playtest |
| `chat.everyday.player_line` | unverified | no reference · check ranked and plain player messages interrupting a block |
| `chat.everyday.coins_auction_bought` | observed | SkyHanni ShortenCoins.kt · [Auction] purchase with optional CLICK |
| `chat.everyday.coins_npc_sold` | observed | SkyHanni ShortenCoins.kt · You sold … x1 for 650,000 Coins! |
| `chat.everyday.coins_allowance` | observed | SkyHanni ShortenCoins.kt · ALLOWANCE! You earned 50,000 coins! |
| `chat.everyday.coins_bazaar_setup` | observed | SkyHanni ShortenCoins.kt · [Bazaar] Sell Offer Setup! |
| `chat.everyday.coins_dark_auction_bid` | observed | SkyHanni ShortenCoins.kt · Sirius announces the winning bid |

## Armor stacks (#629)

Skyblocker ItemUtilsTest.java provides auction fixtures for the four lore keys.
No reference reader checks these lines.

| Pattern | Confidence | Source and check |
| --- | --- | --- |
| `tab.combat.ferocity` | observed | SkyHanni SkyblockStat.kt, Skyblocker SkyBlockIcons.java · Ferocity with U+E00B |
| `item.combat.stack_bonus` | observed | Skyblocker ItemUtilsTest.java, SkyHanni FarmingFortuneDisplay.kt (audit 2026-12-21) · Playtest `armor_stacks`. |
| `item.combat.stack_symbol` | observed | Skyblocker ItemUtilsTest.java (audit 2026-12-21) · Playtest `armor_stacks`. |
| `item.combat.stack_max` | observed | Skyblocker ItemUtilsTest.java (audit 2026-12-21) · Playtest `armor_stacks`. |
| `item.combat.stack_decay` | observed | Skyblocker ItemUtilsTest.java (audit 2026-12-21) · Playtest `armor_stacks`. |

## Summons (#632)

| Key | Confidence | Source | Examples |
| --- | --- | --- | --- |
| `chat.combat.summon_spawned` | OBSERVED | SkyHanni SummoningMobManager.kt summoning.mobs.spawn | You have spawned your Tank Zombie soul! (249 Mana) |
| `chat.combat.summon_despawned` | OBSERVED | SkyHanni SummoningMobManager.kt summoning.mobs.despawn | You have despawned your monster! / You have despawned your monsters! |
| `chat.combat.summon_recalled` | OBSERVED | SkyHanni SummoningMobManager.kt summoning.mobs.seraphrecall | The Seraph recalled your 3 summoned allies! / The Seraph recalled your 10 summoned allies! |
| `mob.combat.summon_tag` | UNVERIFIED | no reference example; shape follows SkyHanni MobFilter.kt filter.summon | Synthetic examples include `Player's Tank Zombie 2.1M❤`, `Player's Tank Zombie 980k/2.1M❤`, `_Some_Name12's Master Necromancer 4.5M❤`, `Player1's Super Tank Zombie 12,000❤` |

The spawn reader also accepts comma-separated mana. Check that extension and the
synthetic tag examples in the Summons playtest, including levels and heart glyphs.

## Cocoons

| Key | Confidence | Source | Plain examples |
| --- | --- | --- | --- |
| `chat.combat.cocoon_caught` | OBSERVED | SkyHanni CocoonAPI.kt combat.cocoon.spawn, SBO DianaMobDetect.kt cocoonedMobRegex | `CAUGHT! You cocooned a Crypt Ghoul!`, `CAUGHT! You cocooned a Enderman!`, `CAUGHT! You cocooned an Enderman!` |
| `chat.combat.cocoon_slayer` | OBSERVED | SkyHanni SlayerApi.kt cocooned.colorless, Skyblocker SlayerManager.java | `  YOU COCOONED YOUR SLAYER BOSS`, `YOU COCOONED YOUR SLAYER BOSS` |

The larva head texture is unverified. It is learned or configured outside the text catalogue.

## Extra stats (#637)

| Key or read | Confidence | Source and check |
| --- | --- | --- |
| `tab.everyday.speed` | observed | Skyblocker DungeonsTabPlaceholder.java shows ` Speed: ✦319`. SkyHanni SkyblockStat.kt supplies the U+E022 shape. Check the current Stats widget against the menu. |
| `actionbar.vitality` | verified | testkit recordings/live · `138/138\ue028` (Skyblocker StatusBarTracker.java VITALITY_STATUS) |
| `PlayerPosition.vitals()` | unverified | Vanilla health, max health, absorption hearts, air supply, max air and eyes underwater. Compare with gold health and bubbles during a dive. |

## Compactor and Deletor (#642)

| Key or read | Confidence | Source and check |
| --- | --- | --- |
| `item.compactor.id` | observed | Skyblocker CompactorDeletorPreview.java and SkyHanni PersonalCompactorOverlay.kt read device type and numeric tier. |
| `item.compactor.slot_field` | observed | Skyblocker CompactorDeletorPreview.java and SkyHanni PersonalCompactorOverlay.kt read numbered compact and deletor slots. |
| `item.compactor.active_field` | unverified | Compactor has no reference. Deletor observed in SkyHanni SkyBlockItemModifierUtils.kt and Skyblocker CompactorDeletorPreview.java. Playtest `compactor`. |

## Rift vermin and McGrubber

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.rift.vermin_vacuumed` | observed | SkyHanni VerminTracker.kt — `You vacuumed a Fly!` gives the kind, also Silverfish and Spider. |
| `menu.rift.vermin_bin` | observed | SkyHanni VerminTracker.kt — `Vermin Bin`. |
| `lore.rift.vermin_bin_line` | observed | SkyHanni VerminTracker.kt — `Vermin Bin: 27 Silverfishes` and `Vermin Bin: 19 Flies` give count and kind. |
| `chat.rift.grubber_stacks` | observed | SkyHanni ShowMotesNpcSellPrice.kt — `You have 3 Grubber Stacks`. |
| `menu.rift.consumable_items` | observed / verified | Skyblocker McGrubberUpdater.java — `Miscellaneous ➜ Consumable Items`, allowing other arrows or `>`. Recording 2026-12-14 — `Tasks ➜ Consumables` with `MCGRUBBER_BURGER` at 0%. |
| `menu.rift.guide_tick` | observed | SkyHanni EnigmaSoulWaypoints.kt ("✔ Enigma: Woods Flower Pot") · `✔ Visit the Wizard` (new 2026-12-21) |
| `lore.rift.burger_progress` | observed | Skyblocker McGrubberUpdater.java — `Total Progress: 60%` on `MCGRUBBER_BURGER`. |

Our singular forms `Vermin Bin: 1 Spider` and `You have 1 Grubber Stack`, the accepted 0–5 range
and our mapping of `mosquito` to Fly in vacuum data still need live verification.

Larva and Odonata marks use head skin hashes and held item IDs outside the text catalogue.
SkyHanni RiftLarva.kt and RiftOdonata.kt and Skysoft items.json identify `LARVA_HOOK` and
`EMPTY_ODONATA_BOTTLE`. The Larva skin defaults to Skysoft mobs.json `LARVA_MONSTER` and the
Odonata skin is learned. Both skins remain unverified until a recording.

Living Metal and defense blocks use server block changes (`minecraft:lapis_ore`,
air to `minecraft:diamond_block` or any stained glass colour) and the existing
sidebar area Living Cave or Living Stillness. SkyHanni `LivingCaveLivingMetalHelper.kt`,
`LivingCaveDefenseBlocks.kt` and `RiftApi.kt` inform these reads. No new text
pattern is needed. Block IDs and hurt NPC ownership await a recording.

Living Metal Snake uses the existing sidebar area Living Cave or Living Stillness,
placed `minecraft:lapis_block` heads and changes to a learned body block (initial
watch `minecraft:blue_stained_glass` from the independent wiki). SkyHanni
`LivingCaveSnakeFeatures.kt` and the wiki inform these reads. No new text pattern.
Block IDs and timing await a recording.

## Chronomatron

| Key | Confidence | Source · example |
| --- | --- | --- |
| `menu.experiment.chrono_watch` | OBSERVED | Skyblocker ChronomatronSolver.java and SkyHanni ExperimentsAddonsHelper.kt · `Remember the pattern!` |
| `menu.experiment.chrono_timer` | OBSERVED | SkyHanni ExperimentsAddonsHelper.kt and Skyblocker ChronomatronSolver.java (prefix) · `Timer: 3s`, `Timer: 10s` |
| `menu.experiment.chrono_round` | OBSERVED | SkyHanni ExperimentsAddonsHelper.kt · `Round: 1`, `Round: 2` |
| `menu.experiment.stakes_menu` | OBSERVED | SkyHanni SuperpairsClicksAlert.kt (suffix only) · our example `Chronomatron ➜ Stakes` |
| `menu.experiment.chain_goal` | OBSERVED | SkyHanni SuperpairsClicksAlert.kt (Chain form) · `Chain of 9:` with our example number |

## Visitor log

| Key | Confidence | Source · example |
| --- | --- | --- |
| `chat.garden.visitor_accepted` | OBSERVED | SkyHanni GardenVisitorDropStatistics.kt and GardenVisitorCompactChat.kt · `OFFER ACCEPTED with Duke (UNCOMMON)` |
| `garden.visitor.bonus_amount` | OBSERVED | SkyHanni GardenVisitorDropStatistics.kt and GardenVisitorCompactChat.kt · `+18.2k Farming XP`, `+2 Pelts` |
| `menu.garden.logbook` | OBSERVED | SkyHanni LogBookStats.kt and Skyblocker VisitorLookup.java · `(10/11) Visitor's Logbook` |
| `menu.garden.logbook_visited` | OBSERVED | SkyHanni LogBookStats.kt · `Times Visited: 22` |
| `menu.garden.logbook_accepted` | OBSERVED | SkyHanni LogBookStats.kt · `Offers Accepted: 21` |
| `menu.garden.visitor_charmed` | OBSERVED | SkyHanni GardenCharmedVisitors.kt · `This Visitor has been Charmed! ❤` |

The thousands example `1,204` is ours for both counters. Refusal chat, tab lag,
partial request changes and never-met entries remain UNVERIFIED (no reference).

## Bestiary (#654)

Feature-local patterns use stripped text. Only Ghost has reference tab examples. Other tab
families and tierless live readings are unverified (no reference recording).

| Key | Confidence | Source | Meaning |
| --- | --- | --- | --- |
| `menu.combat.bestiary_title` | OBSERVED | SkyHanni BestiaryApi.kt | Root or paged parent and category |
| `menu.combat.bestiary_search` | OBSERVED | SkyHanni BestiaryApi.kt | Search Results needs lore evidence |
| `menu.combat.bestiary_family` | OBSERVED | SkyHanni BestiaryApi.kt | Name and optional tier |
| `menu.combat.bestiary_variant` | OBSERVED | SkyHanni BestiaryApi.kt | Level-prefixed variant and its name |
| `mob.combat.name_modifier` | OBSERVED | Skysoft SkyBlockMobNames.kt | Modifier before a mob's name, for whole-name highlights |
| `mob.combat.dungeon_attribute` | VERIFIED | live recording 2026-12-29 (F5) | Attribute before a dungeon mob's name, for whole-name highlights: `Healthy Crypt Dreadlord` |
| `mob.fishing.corrupted` | OBSERVED | Feesh EntityUtils.kt (captured tag) | Name of a corrupted creature between its marks: `aCorrupted Squida` |
| `menu.combat.bestiary_next` | OBSERVED | SkyHanni BestiaryApi.kt | Next tier and progress |
| `menu.combat.bestiary_overall` | OBSERVED | SkyHanni BestiaryApi.kt | Overall progress and MAX marker |
| `menu.combat.bestiary_fraction` | OBSERVED | SkyHanni BestiaryApi.kt | Current and required amounts after a heading |
| `menu.combat.bestiary_kills` | OBSERVED | SkyHanni BestiaryApi.kt | Family kill count |
| `menu.combat.bestiary_locked` | OBSERVED | SkyHanni BestiaryApi.kt | Locked family |
| `menu.combat.bestiary_families` | OBSERVED | SkyHanni BestiaryApi.kt | Families found or completed |
| `menu.combat.bestiary_hidden` | OBSERVED | SkyHanni BestiaryData.kt | Hidden overall progress |
| `menu.combat.bestiary_milestone` | OBSERVED | SkyHanni BestiaryAchievement.kt | Milestone number |
| `menu.combat.bestiary_tiers` | VERIFIED | recording 2026-12-14 (not committed) | All tiers unlocked, on the milestone icon: `Total Tiers Unlocked: 2,937` |
| `menu.combat.bestiary_cap` | OBSERVED | SBO BestiaryReader.kt | Tier cap |
| `menu.combat.bestiary_magic_find` | OBSERVED | SBO BestiaryReader.kt | Current Magic Find |
| `tab.combat.bestiary_family` | OBSERVED | SkyHanni GhostTracker.kt | Ghost tier and counts or MAX |

## Island names (#663)

`SkyblockValues.ISLAND` holds Hypixel's live mode: `dynamic` on the private island, `combat_3` in The
End, `kuudra`, `foraging_1` in The Park (the recordings confirm `dynamic` and `foraging_1`). Our data
files use readable ids. Compare through `Islands.id(...)`, list both names in a feature's `islands`
scope, and use the live mode in tests: tests that fed our ids hid this mistake in 21 classes.

## Farming Fortune

| Key | Confidence | Source · example |
| --- | --- | --- |
| `tab.garden.fortune` | OBSERVED | SkyHanni FarmingFortuneDisplay.kt tablist.universal-no-color · ` Farming Fortune: \uE051297` |
| `tab.garden.bonus_pest_chance` | VERIFIED | Garden recording 2026-12-14 · ` Bonus Pest Chance: \uE019118` |
| `tab.garden.crop_fortune` | OBSERVED | SkyHanni FarmingFortuneDisplay.kt tablist.cropspecific-no-color, CropType.kt · ` Wheat Fortune: \uE051123` |
| `menu.garden.farming_stats` | UNVERIFIED | no reference, Garden recording 2026-12-14 · `Farming Stats` |
| `menu.garden.fortune_total` | UNVERIFIED | no reference, Garden recording 2026-12-14 · ` \uE051 Farming Fortune 506.6` |
| `menu.garden.unique_brackets` | verified | Garden recording 2026-12-14 · `Unique Brackets Reached` |
| `menu.garden.crop_brackets` | verified | Garden recording 2026-12-14 · `\u25CF\u25CF\u25CF\u25CC\u25CC Wheat` |
| `menu.garden.fortune_detail` | UNVERIFIED | no reference, Garden recording 2026-12-14 · `Total Fortune: +57.5\uE051` |
| `menu.garden.crop_upgrade_tier` | OBSERVED | Skyblocker GardenUpgradesAdder.java TIER_PATTERN · `Current Tier: 5/9` |
| `menu.garden.crop_upgrades` | OBSERVED | SkyHanni CropUpgrades.kt · `Crop Upgrades` |
| `menu.garden.crop_upgrade_fortune` | UNVERIFIED | no reference, Garden recording 2026-12-14 · `Wheat Fortune: +25\uE051` |
| `menu.garden.anita_fortune` | OBSERVED | SkyHanni AnitaExtraFarmingFortune.kt farmingfortune · `You have: +12\uE051 Farming Fortune` |
| `menu.garden.anita_tickets` | OBSERVED | SkyHanni AnitaExtraFarmingFortune.kt realamount.new · `Jacob's Ticket x100` |
| `menu.garden.anita_extra` | OBSERVED | SkyHanni AnitaExtraFarmingFortune.kt · `Extra Farming Fortune` |
| `menu.garden.anita_gain` | UNVERIFIED | no reference, Garden recording 2026-12-14 · `Permanently gain +4\uE051 Farming` |
| `menu.garden.bestiary_fortune` | UNVERIFIED | no reference, Garden recording 2026-12-14 · `+57.6\uE051 Farming Fortune` |
| `menu.garden.bestiary_garden` | UNVERIFIED | no reference, Garden recording 2026-12-14 · `The Garden` |
| `menu.garden.bestiary_bonus` | UNVERIFIED | no reference, Garden recording 2026-12-14 · `Garden Bonus` |
| `menu.garden.bonus_pest_chance` | UNVERIFIED | no reference, Garden recording 2026-12-14 · ` \uE019 Bonus Pest Chance 118%` |
| `menu.garden.infestation` | UNVERIFIED | no reference, Garden recording 2026-12-14 · ` \uE07F (0-3) 0-4 Pests SAFE` |

## Vacuum bag

| Key | Confidence | Source · example |
| --- | --- | --- |
| `garden.level.menu` | observed | SkyHanni GardenLevelDisplay.kt · Desk, Farming Skill, Garden Levels or SkyBlock Menu |
| `garden.level.name` | observed | SkyHanni GardenLevelDisplay.kt · Garden Desk, Garden Levels, Garden Level 17 or Garden Level XV |
| `garden.level.icon` | observed | Live recording 2026-12-14_09-51-05 (not in the repository) · Earn Garden experience by |
| `garden.level.tab` | observed | SkyHanni TabWidget.kt GARDEN_LEVEL and recording 2026-12-14_09-51-05 · Even indented, Garden Level: XV starts a temporary widget |
| `garden.level.progress` | observed | SkyHanni GardenLevelDisplay.kt · Progress to Level 15: 78.9% or Roman XV |
| `garden.level.bar` | observed | SkyHanni GardenLevelDisplay.kt · 7,891/10k after a progress bar |
| `garden.level.max` | observed | SkyHanni GardenLevelDisplay.kt · Max level reached! |
| `garden.level.overflow` | observed | SkyHanni GardenLevelDisplay.kt · 62,438 on the max bar |
| `garden.level.gain` | observed | SkyHanni GardenLevelDisplay.kt · Four spaces before +15 Garden Experience, whole line |
| `menu.garden.toolkit` | observed | SkyHanni GardenApi.kt · Farming Toolkit |
| `garden.stereo.menu` | observed | SkyHanni PestApi.kt · Stereo Harmony |
| `garden.stereo.playing` | observed | SkyHanni PestApi.kt · Now Playing: Wings of Harmony (Moth) or None |
| `garden.stereo.active` | observed | SkyHanni PestApi.kt · PLAYING |
| `garden.stereo.pest` | observed | Skyblocker StereoHarmonyHelper.java · When playing, Moth Pests… on menu buttons without an ID |
| `garden.stereo.stop` | observed | Skyblocker VacuumCache.java · Click to stop playing! |
| `garden.vacuum_bag` | VERIFIED | SkyHanni ItemDisplayOverlayFeatures.kt (vacuum), CurrencyApi.kt (pests.amount), SBU raw recording 2026-12-14_09-51-05 (not committed) ("Vacuum Bag: 205 \uE07F Pests") (audit 2026-12-21) · SkyHanni ItemDisplayOverlayFeatures.kt (vacuum) and CurrencyApi.kt (pests.amount) · `Vacuum Bag: 1,652 Pests` |
| `tab.garden.pest_bonus` | OBSERVED | SkyHanni FarmingFortuneDisplay.kt (pestfortunebuff-no-color) · `+200 5m 2s`, Garden recording 2026-12-14 · `INACTIVE` |

## Terminal times

| Key | Confidence | Source | Example |
| --- | --- | --- | --- |
| `menu.dungeon.terminal_melody` | observed | Odin TerminalTypes.kt (audit 2026-12-21) · | Click the button on time! |

## Goldor tasks

| Key | Confidence | Source | Example |
| --- | --- | --- | --- |
| `chat.dungeon.f7.gate_destroyed` | observed | Skyblocker GoldorWaypointsManager.java, Odin TerminalsStatus.kt | The gate has been destroyed! |
| `nametag.dungeon.f7.open_terminal` | observed | Odin TerminalsStatus.kt | Inactive Terminal |
| `nametag.dungeon.f7.open_device` | observed | Odin TerminalsStatus.kt | Inactive |
| `nametag.dungeon.f7.device_active` | observed | Odin ArrowsDevice.kt | Active |
| `nametag.dungeon.f7.open_lever` | observed | Odin TerminalsStatus.kt | Not Activated |

Reuses `chat.dungeon.p3_progress`, `chat.dungeon.phase.storm`, `chat.dungeon.f7.storm_defeated`, `chat.dungeon.phase.terminals`, `chat.dungeon.boss_entry` and `chat.dungeon.run_end`.

## King relics

No new text patterns. Reuses `sidebar.dungeon.floor`, `chat.dungeon.boss_entry` and
`chat.dungeon.run_end`. The five relic item IDs and [cauldron corners](dungeons.md#king-relics-dungeonsrelics)
come from Odin `KingRelics.kt` (BSD-3-Clause). A block use followed by the item leaving inventory
indicates placement. All relic observations remain unverified until an M7 recording.

## Cancelled Bazaar orders

Key | Confidence | Source · example
--- | --- | ---
`menu.items.bazaar_order_options` | OBSERVED | SkyHanni BazaarCancelledBuyOrderClipboard.kt and BazaarApi.kt, Skyblocker ReorderHelper.java · `Order options`
`items.bazaar_cancel_button` | OBSERVED | SkyHanni BazaarCancelledBuyOrderClipboard.kt · `Cancel Order`
`items.bazaar_cancel_missing` | OBSERVED | SkyHanni BazaarCancelledBuyOrderClipboard.kt · `from 50x missing items.`, `22x missing items.`, `coins from 2,000x missing items.`
`items.bazaar_cancel_items` | OBSERVED | Skyblocker ReorderHelper.java · `64x items.`, `1,520x items.` (examples inferred from its regex)
`items.bazaar_cancel_blocked` | OBSERVED | SkyHanni BazaarCancelledBuyOrderClipboard.kt · `Cannot cancel order while there are`
`menu.items.bazaar_offer_price` | OBSERVED | SkyHanni BazaarApi.kt · `At what price are you selling?`
`items.bazaar_sign_amount` | OBSERVED | SkyHanni SignUtils.kt isBazaarSign · `Enter amount`
`items.bazaar_sign_side` | OBSERVED | SkyHanni SignUtils.kt isBazaarSign · `to order`, `to sell`

## Contest rewards

| Key | Confidence | Source · example |
| --- | --- | --- |
| `menu.garden.contests_title` | OBSERVED | SkyHanni FarmingContestApi.kt · `Your Contests`, `(1/2) Your Contests` |
| `menu.garden.contest_date` | OBSERVED | SkyHanni FarmingContestApi.kt · `Spring 31st, Year 494` |
| `menu.garden.contest_crop` | OBSERVED | SkyHanni FarmingContestApi.kt · `Carrot Contest` |
| `menu.garden.contest_score` | UNVERIFIED | no reference · shape from the reference, example constructed · SkyHanni JacobFarmingContestsInventory.kt · `Your score: 1,240,000` |
| `menu.garden.contest_placed` | OBSERVED | SkyHanni JacobFarmingContestsInventory.kt and Skyblocker JacobMedalBackground.java · `You placed in the BRONZE bracket!` |
| `menu.garden.contest_threshold` | OBSERVED | SkyHanni ContestBracket.kt · example built from its pattern · `GOLD (Top 5%): 123,000` |
| `menu.garden.contest_claim` | OBSERVED | SkyHanni JacobFarmingContestsInventory.kt · `Click to claim reward!` |
| `chat.garden.contest_claim_open` | observed | SkyHanni CompactJacobClaim.kt · `  FARMING CONTEST REWARDS CLAIMED` |
| `chat.garden.contest_claim_contest` | observed | SkyHanni CompactJacobClaim.kt · `   » Melon Slice Contest on Early Spring 17th, Year 473` |
| `chat.garden.contest_claim_rewards` | observed | SkyHanni CompactJacobClaim.kt · `  REWARDS` |
| `chat.garden.contest_claim_ticket` | observed | SkyHanni CompactJacobClaim.kt · `    Jacob's Ticket x271` |
| `chat.garden.contest_claim_book` | observed | SkyHanni CompactJacobClaim.kt · `    4x Turbo-Wheat I Book` |
| `chat.garden.contest_claim_medal` | observed | SkyHanni CompactJacobClaim.kt · `    +1 gold medal` |
| `chat.garden.contest_claim_bits` | observed | SkyHanni CompactJacobClaim.kt · `    +2,293 Bits` |
| `chat.garden.contest_claim_overclocker` | observed | SkyHanni CompactJacobClaim.kt · `    Overclocker 3000 x4` |
| `chat.garden.contest_best_new` | OBSERVED | SkyHanni FarmingPersonalBestGain.kt · `[NPC] Jacob: You collected 1,400,694 items! PERSONAL BEST!` |
| `chat.garden.contest_best_old` | OBSERVED | SkyHanni FarmingPersonalBestGain.kt · `[NPC] Jacob: Your previous Personal Best was 1,176,372.` |
| `chat.garden.contest_best_fortune` | OBSERVED | SkyHanni FarmingPersonalBestGain.kt · `[NPC] Jacob: Your Personal Bests perk is now granting you +46.69 Potato Fortune!` |

### Contest pace

Only the Jacob's Contest sidebar section and the matching tab widget are read during the calendar window.
The sidebar crop time comes from examples. The tab examples are constructed from Skyblocker's pattern.

| Key | Confidence | Source · example |
| --- | --- | --- |
| `sidebar.garden.contest_title` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt farming.jacobscontest and Skyblocker GardenGlowAdder.java · `Jacob's Contest` |
| `sidebar.garden.contest_crop` | OBSERVED | SkyHanni FarmingContestApi.kt sidebarcrop.colorless and 9.8.0 ScoreboardEventJacobContest.kt, Skyblocker GardenGlowAdder.java · ` ○ Cocoa Beans 15m14s`, cleaned glyph variant `  Wheat 18m17s` |
| `sidebar.garden.contest_collected` | UNVERIFIED | no reference · SkyHanni 9.8.0 ScoreboardEventJacobContest.kt display sample only · ` Collected 8,264` |
| `sidebar.garden.contest_bracket` | UNVERIFIED | no reference · constructed · ` GOLD with 1,240,000` |
| `tab.garden.contest_top` | OBSERVED | Skyblocker JacobsContestWidget.java CROP_PATTERN · `○ Wheat ◆ Top 1.5%` |

## Composter upgrade costs

| Key | Confidence | Source · example |
| --- | --- | --- |
| `menu.garden.composter_upgrade_cost` | OBSERVED | SkyHanni GardenComposterInventoryFeatures.kt · `Upgrade Cost:` |
| `menu.garden.composter_upgrade_ready` | OBSERVED | SkyHanni GardenComposterInventoryFeatures.kt · `Click to upgrade!` |
| `menu.garden.composter_upgrade_currency` | OBSERVED | SkyHanni GardenComposterInventoryFeatures.kt and SkyblockCurrency.kt · `250 Copper`, `1,400 Copper`. SBU sidebar supplies the word in `250 Brass` |
| `menu.garden.composter_upgrade_item` | OBSERVED | SkyHanni ItemUtils.readItemAmount, ItemUtilsTest.kt examples from other menus · `Jacob's Ticket x32`, `1x Enchanted Sugar Cane`, `Hoe of Greatest Tilling`. Also accepts `Enchanted Hay Bale x1,024` |

## Mantid and Garden sound inputs

`garden` is both the live mode and the island id. Mantid reuses the OBSERVED
`chat.garden.pest_loot` (SkyHanni PestApi.kt, chat.pest-death). PestLedger groups different
items from the same pest within a second of the previous reward. A repeated item starts another
kill. Armor comes from the four worn slots’ `reforge()`, crop activity from local crop breaks.

UNVERIFIED on the current server, from SkyHanni MantidKillDisplay.kt, PestApi.kt and MuteHoeLevelUp.kt

- One stack per kill, newest 20, independent ten-minute lifetimes and reset on world change.
- Vacuum shots use `minecraft:entity.wither.shoot`. A held vacuum is evidence of use, not proof
  of the sound source. Another matching shot nearby can also be suppressed.
- Hoe level up uses `minecraft:block.portal.travel` within 0.0005 of pitch 94/63. Only individual
  positional plays are suppressed. Missing playback hooks leave audio unchanged.

## Garden shops

| Key | Confidence | Source · example |
| --- | --- | --- |
| `menu.garden.shop_anita` | OBSERVED | SkyHanni AnitaMedalProfit.kt · `Anita` |
| `menu.garden.shop_skymart` | OBSERVED | SkyHanni 9.8.0 SkyMartCopperPrice.kt · prefix only, wiki example `SkyMart Pests` |
| `menu.garden.shop_pesthunter` | OBSERVED | SkyHanni PesthunterProfit.kt · `Pesthunter's Wares` |
| `menu.garden.shop_click` | OBSERVED | SkyHanni LoreCostUtils.kt trade.click · `Click to trade!` |
| `menu.garden.shop_brass` | OBSERVED | SkyHanni SkyblockCurrency.kt utils.currency.amount · `250 Copper`. The word `Brass` comes from our sidebar reading |
| `menu.garden.shop_pests` | OBSERVED | SkyHanni SkyblockCurrency.kt utils.currency.amount · `40 Pests` |
| `menu.garden.shop_medal` | OBSERVED | SkyHanni LoreCostUtils.kt, ItemUtilsTest.kt, SkyblockCurrency.kt and SkyOcean IngredientParser.kt · `Gold medal x2` |
| `menu.garden.shop_coins` | OBSERVED | SkyHanni SkyblockCurrency.kt utils.currency.amount · `29.1 Coins` |
| `menu.garden.shop_item` | OBSERVED | SkyHanni UtilsPatterns.kt item.amount.front and item.amount.behind, ItemUtilsTest.kt · `Jacob's Ticket x32` |
| `sidebar.garden.medals` | OBSERVED | SkyHanni CurrencyApi.kt medal.amount and 9.8.0 ScoreboardPattern.kt medals · `SILVER medals: 1,154` |

## Chocolate Shop

| Key | Confidence | Source · example |
| --- | --- | --- |
| `menu.chocolate_shop.title` | OBSERVED | SkyHanni CFShopPrice.kt shop.title · `Chocolate Shop` |
| `menu.chocolate_shop.options` | OBSERVED | SkyHanni UtilsPatterns.kt inventory.shopoptions · `Shop Trading Options` |
| `menu.chocolate_shop.back` | OBSERVED | SkyHanni CFShopPrice.kt back button lore · `To Chocolate Shop` |
| `menu.hoppity_shop.title` | OBSERVED | SkyHanni HoppityApi.kt hoppity.inventory · `Hoppity` |
| `menu.chocolate_shop.cost` | OBSERVED | SkyHanni SkyblockCurrency.kt utils.currency.amount and Skyblocker ChocolateFactorySolver.java · `46,559,892,200 Chocolate` |
| `menu.chocolate_shop.spent` | OBSERVED | SkyHanni CFShopPrice.kt shop.spent · `Chocolate Spent: 0` |
| `menu.chocolate_factory.balance` | VERIFIED | Recording 2026-12-14_09-51-05 slot 13, Skyblocker ChocolateFactorySolver.java and SkyHanni CFDataLoader.kt · `55,517,206,796 Chocolate` |
| `menu.chocolate_factory.rate` | VERIFIED | Recording 2026-12-14_09-51-05 slot 13 and SkyHanni CFDataLoader.kt chocolate.persecond · `31,737.78 per second` |
| `chat.chocolate_shop.bought` | OBSERVED | SkyHanni CFShopPrice.kt shop.bought · `You bought Supreme Chocolate Bar x5!` |
| `menu.chocolate_factory.all_time` | VERIFIED | recording 2026-12-14_09-51-05 slot 13 and SkyHanni CFDataLoader.kt chocolate.alltime · `All-time Chocolate: 379,343,228,937` |
| `menu.chocolate_factory.stray` | OBSERVED | SkyHanni CFDataLoader.kt rabbit.clickme and Skyblocker ChocolateFactorySolver.java getStrayRabbitHighlight · `CLICK ME!` |
| `menu.chocolate_factory.stray_golden` | OBSERVED | SkyHanni CFDataLoader.kt rabbit.clickme.golden, SkyHanni HoppityApi.kt rabbit.sidedish and Skyblocker ChocolateFactorySolver.java getStrayRabbitHighlight · `Golden Rabbit - Stampede` |
| `menu.chocolate_factory.stray_caught` | OBSERVED | SkyHanni CFStrayTracker.kt stray.caught · `Zero CAUGHT!` |
| `menu.chocolate_factory.stray_reward` | OBSERVED | SkyHanni CFStrayTracker.kt stray.loreinfo · `You caught a stray Mandy and gained +283,574 Chocolate!` |
| `menu.chocolate_factory.stray_golden_reward` | OBSERVED | SkyHanni CFStrayTracker.kt stray.goldenrawchoc · `You caught a stray Golden Rabbit! You gained +13,566,571 Chocolate!` |
| `menu.chocolate_factory.stray_dorado` | OBSERVED | SkyHanni CFStrayTracker.kt stray.dorado · `You caught a stray Golden Rabbit! You caught a glimpse of El Dorado, but he escaped and left behind 313,780 Chocolate!` |
| `menu.chocolate_factory.stray_hoard` | OBSERVED | SkyHanni CFStrayTracker.kt stray.hoard · `You caught a stray Golden Rabbit! A hoard of Stray Rabbits has appeared!` |
| `menu.chocolate_factory.stray_golden_click` | OBSERVED | SkyHanni CFStrayTracker.kt stray.goldenclick · `You caught a stray Golden Rabbit! You gained +5 Chocolate until the end of the SkyBlock year!` |
| `menu.chocolate_factory.stray_fish` | OBSERVED | SkyHanni CFStrayTracker.kt stray.fish · `You caught a stray Fish the Rabbit! You have already found Fish the Rabbit, so you received 55,935,257 Chocolate!` |
| `menu.chocolate_factory.hitman_eggs` | VERIFIED | recording 2026-12-14_09-51-05 slot 51 and SkyHanni CFDataLoader.kt hitman.availableeggs and Skyblocker ChocolateFactorySolver.java AVAILABLE_EGGS_PATTERN · `Available eggs: 15` |
| `menu.chocolate_factory.hitman_slots` | VERIFIED | recording 2026-12-14_09-51-05 slot 51 and SkyHanni CFDataLoader.kt hitman.purchasedslots and Skyblocker ChocolateFactorySolver.java PURCHASED_SLOTS_PATTERN · `Purchased slots: 15/28` |
| `menu.chocolate_factory.hitman_slot_cooldown` | OBSERVED | SkyHanni CFDataLoader.kt hitman.slotcooldown · `Slot cooldown: 8m 6s` |
| `menu.chocolate_factory.hitman_all_slots` | OBSERVED | SkyHanni CFDataLoader.kt hitman.allslotscooldown · `All slots in: 8h 8m 6s` |
| `menu.rabbit_hitman.title` | OBSERVED | SkyHanni HoppityApi.kt hitman.inventory · `Rabbit Hitman` |
| `menu.rabbit_hitman.slot_cost` | OBSERVED | SkyHanni HitmanSlots.kt hitman.slotcost · `Hitman can store more eggs you miss! Cost 20,000,000 Coins Click to purchase!` |
| `chat.hoppity.hitman_egg` | OBSERVED | SkyHanni HoppityEggsManager.kt egg.found.hitman · `HOPPITY'S HUNT You found a Hitman Egg!` |
| `menu.chocolate_milestones.title` | OBSERVED | SkyHanni HoppityApi.kt inventory.misc and CFApi.kt inventory.name · `Chocolate Factory Milestones` |
| `menu.chocolate_milestones.name` | OBSERVED | SkyHanni HoppityApi.kt rabbit.milestone · `1st Chocolate Milestone` |
| `menu.chocolate_milestones.all_time` | OBSERVED | SkyHanni HoppityApi.kt milestone.alltime · `Reach 300B Chocolate all-time to` |
| `menu.chocolate_milestones.shop` | OBSERVED | SkyHanni HoppityApi.kt milestone.shop · `Spend 150B Chocolate in the` |
| `menu.chocolate_milestones.claimable` | OBSERVED | SkyHanni HoppityApi.kt milestone.claimable · `Click to claim!` |

## Chocolate Factory

Items reads the names and plain lore in `chocolate_factory`. Balance, rate and cost use
the Chocolate Shop keys above. Descriptions and maxed messages span wrapped lines.
The tower's temporary contribution uses the source in `part` plus Everyday's active timer.

| Key | Confidence | Evidence and example |
| --- | --- | --- |
| `menu.chocolate_factory.employee` | verified | Recording 2026-12-14_09-51-05 and SkyHanni CFDataLoader.kt rabbit.amount, rabbit.unemployed and CFApi.kt item.name.employee · `Rabbit Bro - [230] Board Member` |
| `menu.chocolate_factory.tier` | verified | Recording 2026-12-14_09-51-05 and Skyblocker ROMAN_LEVEL_PATTERN and SkyHanni upgradetier · `Chocolate Factory VI` |
| `menu.chocolate_factory.production` | verified | Recording 2026-12-14_09-51-05 · `Chocolate Production` |
| `lore.chocolate_factory.produces` | verified | Recording 2026-12-14_09-51-05 and Skyblocker CPS_INCREASE_PATTERN · `Rabbit Bro is a Board Member. They are on the Board of Rabbits and produce +230 Chocolate per second!` |
| `lore.chocolate_factory.coach` | verified | Recording 2026-12-14_09-51-05 and Skyblocker MULTIPLIER_INCREASE_PATTERN · `by granting +0.2x Chocolate per second!` |
| `lore.chocolate_factory.tower_boost` | verified | Recording 2026-12-14_09-51-05 and Skyblocker TIME_TOWER_MULTIPLIER_PATTERN · `When active, this ancient building increases the production of your Chocolate Factory by +2.2x for 1h.` |
| `lore.chocolate_factory.place` | observed | SkyHanni CFDataLoader.kt leaderboard.place · `You are #5,139 in all-time Chocolate.` |
| `lore.chocolate_factory.barn` | verified | Recording 2026-12-14_09-51-05 and SkyHanni CFDataLoader.kt barn.amount · `Your Barn: 386/398 Rabbits` |
| `lore.chocolate_factory.upgrade` | verified | Recording 2026-12-14_09-51-05 and SkyHanni CFApi.kt item.lore.upgrade · `UPGRADE ➜ Rabbit Barn CXCI` |
| `lore.chocolate_factory.next_rate` | unverified | Skyblocker ChocolateFactorySolver.java, no example strings · `+231 Chocolate per second` |
| `lore.chocolate_factory.maxed` | verified | Recording 2026-12-14_09-51-05 · `Rabbit Bro has climbed as far as the corporate ladder will allow!` |
| `lore.chocolate_factory.total_rate` | verified | Recording 2026-12-14_09-51-05 and Skyblocker CPS_PATTERN · `31,737.78 Chocolate per second` |
| `lore.chocolate_factory.base` | verified | Recording 2026-12-14_09-51-05 · `Base Chocolate: 7,174 per second` |
| `lore.chocolate_factory.multiplier` | verified | Recording 2026-12-14_09-51-05 and SkyHanni chocolate.multiplier and Skyblocker TOTAL_MULTIPLIER_PATTERN · `Total Multiplier: 4.424x` |
| `lore.chocolate_factory.part` | verified | Recording 2026-12-14_09-51-05 · `+854 (Hoppity's Collection)` |
| `lore.chocolate_factory.this_prestige` | verified | Recording 2026-12-14_09-51-05 and SkyHanni chocolate.thisprestige and Skyblocker PRESTIGE_REQUIREMENT_PATTERN · `Chocolate this Prestige: 318,538,727,732` |
| `lore.chocolate_factory.prestige_needs` | observed | SkyHanni chocolate.forprestige and Skyblocker PRESTIGE_REQUIREMENT_PATTERN · `Requires 4B Chocolate this Prestige!` |
| `lore.chocolate_factory.prestige_state` | verified | Recording 2026-12-14_09-51-05 and Skyblocker addPrestigeTimerToLore · `You have reached max prestige!` |
| `lore.chocolate_factory.max_chocolate` | verified | Recording 2026-12-14_09-51-05 and SkyHanni chocolate.max · `Max Chocolate: 100B` |

## Ultrasequencer

| Key | Confidence | Source · example |
| --- | --- | --- |
| `menu.experiment.ultra_number` | OBSERVED | Skyblocker UltrasequencerSolver.java and SkyHanni ExperimentsAddonsHelper.kt · `1`, `12` (second ours) |
| `menu.experiment.ultra_stakes` | OBSERVED | SkyHanni ExperimentationTableApi.kt inventories ending · `Ultrasequencer ➜ Stakes` (full example ours) |
| `menu.experiment.series_goal` | OBSERVED | SkyHanni SuperpairsClicksAlert.kt · `Series of 9:`, `Chain of 9:` (numbers ours) |

Reuses `menu.experiment.addon`, `menu.experiment.chrono_watch`, `menu.experiment.chrono_timer` and `menu.experiment.over`.

## Kuudra splits

| Key | Confidence | Source · example |
| --- | --- | --- |
| `sidebar.dungeon.kuudra_tier` | OBSERVED | SkyHanni KuudraApi.kt · `⏣ Kuudra's Hollow (T5)` |
| `chat.dungeon.kuudra_start` | OBSERVED | Skyblocker Kuudra.java · `[NPC] Elle: ARGH! All of the supplies fell into the lava! You need to retrieve them quickly!` |
| `chat.dungeon.kuudra_ready` | OBSERVED | Skyblocker Kuudra.java · `[NPC] Elle: Phew! The Ballista is finally ready! It should be strong enough to tank Kuudra's blows now!` |
| `chat.dungeon.kuudra_lair` | OBSERVED | Skyblocker Kuudra.java · `[NPC] Elle: What just happened!? Is this Kuudra's real lair?` |
| `chat.dungeon.kuudra_down` | OBSERVED | SkyHanni KuudraApi.kt · `KUUDRA DOWN!` |
| `menu.dungeon.kuudra_chest` | OBSERVED | SkyHanni KuudraApi.kt (kuudrachest), Skyblocker ChestValue.java · `Paid Chest`, `Paid Chest Chest`, `Free Chest`, `Free Chest Chest` |
| `chat.dungeon.kuudra_supplies_done` | observed | Odin SplitsManager.kt, KuudraUtils.kt (audit 2026-12-21) · `[NPC] Elle: OMG! Great work collecting my supplies!` |
| `chat.dungeon.kuudra_stunned` | observed | Odin SplitsManager.kt (pods), Elle's line has no reference · `Player1 destroyed one of Kuudra's pods!` |

## Kuudra spots

`combat.kuudra_spots` adds no patterns. It reads `sidebar.combat.kuudra_tier`,
`mob.combat.kuudra_drop_open` (unverified), `mob.combat.kuudra_drop_done` and the existing
`chat.combat.kuudra_` keys `elle`, `lava`, `collected`, `ready`, `lair`, `end` and `supply_recovered`.

## Kuudra keys (#768)

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `menu.combat.emissary_shop` | observed | `Mage Shop` or `Barbarian Shop` · Skyblocker Kuudra.java |
| `menu.combat.key_cost_coins` | observed | `500,000 Coins` · Skyblocker Kuudra.java and ChestValue.java, SkyHanni InstanceChestProfit.kt |
| `menu.combat.key_cost_item` | observed | `Gold medal x2`, `8x Enchanted Pork`, `Enchanted Pork` · SkyHanni LoreCostUtils.kt and UtilsPatterns.kt, generic form only |
| `tab.combat.reputation_header` | observed | `Barbarian Reputation:` or `Mage Reputation:` · SkyHanni TabWidget.kt |
| `tab.combat.reputation_count` | observed | `19,130` or `635` · SkyHanni CrimsonIsleReputationApi.kt |

Reuses `items.essence_cost_label` and `sidebar.combat.kuudra_tier`.

## Kuudra chest salvage

On `kuudra` (`kuudras_hollow`), use the stack ID and stars from `upgrade_level`
or legacy `dungeon_item_level`. On `crimson_isle`, Vesuvius rewards use the
existing chest patterns and price name lookup. `menu.combat.kuudra_profit.star_token`
is OBSERVED in Odin Vesuvius.kt (gold §6 ✪ counts one, light purple §d ✪ counts
two). Colour retention in plain lore is UNVERIFIED. Uncoloured stars alone give no estimate.

`ItemUpgrades.salvages` reads Hypixel's base returns. Only ESSENCE rows for
CRIMSON count. Without catalogue returns, Odin's UNVERIFIED base armor estimates
for 0–7 stars are 120, 138, 158, 182, 210, 240, 272 and 308. Salvage bonuses
and starred catalogue yields remain UNVERIFIED. Direct drops use pet history
and `foraging.attr_table` → `SHARD_LAVA_LEECH` (Skysoft pets.json and
attribute_shards.json, Crimson and Essence of Crimson).

## Faction quests

| Key | Confidence | Source and examples |
| --- | --- | --- |
| `tab.combat.faction_quest` | observed | SkyHanni CrimsonIsleReputationHelper.kt · `✖ Rescue Mission`, `✔ Digested Mushrooms x20`, `✖ Slugfish x1` |
| `tab.combat.faction_quest_kuudra` | observed | SkyHanni KuudraTier.kt · `Kill Kuudra Basic Tier`, `Kill Kuudra Fiery Tier` |
| `menu.combat.faction_quest_page` | verified | recording 2026-12-30; SkyHanni QuestLoader.kt and QuestCategory.kt · Fishing, Rescue, Miniboss, Fetch, Dojo, Kuudra |
| `menu.combat.faction_quest_complete` | verified | recording 2026-12-30; SkyHanni DailyQuestHelper.kt · `COMPLETE` |
| `menu.combat.faction_quest_miniboss` | verified | recording 2026-12-30; SkyHanni DailyQuestHelper.kt · `Kill the Ashfang miniboss 2 times!`, `miniboss 1 time!` |

## Guardians

| Key | Confidence | Source and examples |
| --- | --- | --- |
| `mob.dungeon.f3_guardian` | observed | Skyblocker GuardianHealth.java and SkyHanni 9.8.0 ScoreboardPattern.kt (floor3guardians) · `Healthy Guardian 1.2M❤`, `Reinforced Guardian 900k❤`, `Laser Guardian 1M❤`, `Chaos Guardian 120M❤` |
| `mob.dungeon.f3_professor` | observed | Skyblocker GuardianHealth.java · `﴾ The Professor 3M❤ ﴿`, `﴾ The Professor 600M❤ ﴿` |
| `sidebar.dungeon.f3_guardian` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt (floor3guardians) · `- Chaos 1`, `- Healthy 1.2M❤`, `- Laser 850k`, `- Reinforced` |

Reuses `chat.dungeon.boss_entry`, `chat.dungeon.phase.guardians` and `chat.dungeon.run_end`.

## Class milestones

| Key | Confidence | Source and examples |
| --- | --- | --- |
| `chat.dungeon.class_milestone` | observed | SkyHanni DungeonMilestonesDisplay.kt (`dungeon.milestone.colorless`) · `Mage Milestone ❷: You have dealt 300,000 Total Damage so far! 07s`, `Tank Milestone ❷: You have tanked and dealt 180,000 Total Damage so far! 16s`. Wiki only · `Healer Milestone ①: You have healed 500 total damage this run!` |
| `tab.dungeon.milestone` | observed | Skyblocker DungeonsTabPlaceholder.java and DungeonDeathWidget.java · `Your Milestone: ?`, `☠⓿` and `☠❷` to `☠❾` in the recording of 2026-12-29. |
| `tab.dungeon.team_damage` | observed | Skyblocker DungeonsTabPlaceholder.java and DungeonDeathWidget.java · `Team Damage Dealt: 0❤` |
| `tab.dungeon.team_healing` | observed | Skyblocker DungeonsTabPlaceholder.java and DungeonDeathWidget.java · `Team Healing Done: 0❤` |
| `chat.dungeon.summary_damage` | observed | Odin ExtraStats.kt damageRegex · matching example `Total Damage as Mage: 1,234,567` |
| `chat.dungeon.summary_healing` | observed | Odin ExtraStats.kt healRegex · matching example `Ally Healing: 1,234 (NEW RECORD!)` |
| `chat.dungeon.no_milestone` | observed | Odin ExtraStats.kt cancel list · `+0 Experience (No Class Milestone Reached)` |

Reuses `chat.dungeon.boss_entry` and `chat.dungeon.run_end`.

## Jerry's Workshop

| Key | Confidence | Source and example |
| --- | --- | --- |
| `chat.winter.reindrake` | OBSERVED | SkyHanni WinterApi.kt, Feesh ReindrakeSummonedPublisher.kt · `WOAH! [VIP] Georeek summoned a Reindrake from the depths!` |
| `chat.winter.reindrake_caught` | OBSERVED | Skyblocker SeaCreature.java · `A Reindrake forms from the depths.` |
| `everyday.warp_alias.refused` | OBSERVED | SkyHanni BurrowWarpHelper.kt, ForagingTutorialQuest.kt · `You haven't unlocked this fast travel destination!` |
| `chat.season_locked` | OBSERVED | SkyHanni SeasonLockedChat.kt · `Jerry's Workshop is only available during the season of Late Winter!` |
| `tab.winter.closes_in` | OBSERVED label | SkyHanni TabWidget.kt, Feesh JerryWorkshopTracker.kt · `Island closes in: 1h` (sample time only) |
| `sidebar.winter.event_start` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt · `Event Start: 2:38` |
| `sidebar.winter.next_wave` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt · `Next Wave: Soon!`, `Next Wave: 0:32` |
| `sidebar.winter.wave` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt · `Wave 5` |
| `sidebar.winter.magma_left` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt · `Magma Cubes Left: -4` |
| `sidebar.winter.total_damage` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt · `Your Total Damage: 13,804 (#` |
| `sidebar.winter.cube_damage` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt · `Your Cube Damage: 303` |

## Wilted Berberis

| Area or signal | Confidence | Source |
| --- | --- | --- |
| `Dreadfarm` | OBSERVED | SkyHanni RiftApi.kt inDreadfarm |
| `West Village`, `Infested House` | OBSERVED | SkyHanni RiftApi.kt inWestVillage |
| `FARMING_WAND`, `WILTED_BERBERIS` | needs recording | Skysoft items.json, SkyHanni RiftApi.kt for the wand |
| `minecraft:firework`, `minecraft:happy_villager` | needs recording | SkyHanni RiftWiltedBerberisHelper.kt |
| `minecraft:dead_bush` and `minecraft:air` transitions | needs recording | SkyHanni RiftWiltedBerberisHelper.kt for breaks, regrowth assumed |
| `minecraft:entity.donkey.death`, `minecraft:entity.donkey.hurt` | needs recording | SkyHanni RiftWiltedBerberisHelper.kt |
## Advent Calendar menu

No reference mod reads it. All four are from our live recording 2026-12-14-menus.

| Key | Confidence | Source | Whole title, item name or cleaned lore line |
| --- | --- | --- | --- |
| `menu.advent.title` | OBSERVED | SBU live recording 2026-12-14-menus | `SkyBlock Advent Calendar 2026` |
| `menu.advent.day` | OBSERVED | same | `December 1st` |
| `lore.advent.gift` | OBSERVED | same | ` 1st Gift ✔`, ` 2nd Gift ✖` |
| `lore.advent.open` | OBSERVED | same | `Click to open!` |

## Century Raffle menus

| Key | Confidence | Source | Whole title or cleaned lore line |
| --- | --- | --- | --- |
| `menu.raffle.tasks_title` | OBSERVED | Skyblocker RaffleTaskHighlight.java, SkyHanni SkyblockGuideHighlightFeature.kt (century.inventory) | `Raffle Tasks` |
| `menu.raffle.previous_title` | OBSERVED | Skyblocker RaffleRewardHighlight.java | `Previous Raffles` |
| `lore.raffle.task_state` | OBSERVED | Skyblocker RaffleTaskHighlight.java, SkyHanni SkyblockGuideHighlightFeature.kt (century.condition) | `COMPLETE`, `INCOMPLETE` |
| `lore.raffle.prize_claimed` | OBSERVED | Skyblocker RaffleRewardHighlight.java | `You claimed your prize!`, `You've claimed this raffle!` |
| `lore.raffle.prize_waiting` | OBSERVED | Skyblocker RaffleRewardHighlight.java | `Click to reveal your prize!` |

## Timite mining

| Area or signal | Confidence | Source |
| --- | --- | --- |
| Continuum, The Mountaintop, Trial Grounds, Time-Torn Isles, Wizardman Bureau, Wizard Brawl, Walk of Fame, Time Chamber | OBSERVED | SkyHanni RiftApi.kt inMountainTop, Skysoft SkyBlockLocationCatalog.kt |
| `TIME_GUN` | OBSERVED | SkyHanni TimiteHelper.kt, Skysoft items.json |
| `ANTI_SENTIENT_PICKAXE` through Youngite, `EON_PICKAXE` through Timite, `CHRONO_PICKAXE` through Obsolite | OBSERVED IDs | SkyHanni TimiteTracker.kt timiteItems, reach from Skysoft items.json lore |
| `YOUNGITE`, `TIMITE`, `OBSOLITE` | OBSERVED | SkyHanni TimiteTracker.kt validItems, Skysoft items.json |
| `minecraft:light_blue_stained_glass_pane` (Youngite), `minecraft:blue_stained_glass_pane` (Timite) | OBSERVED | SkyHanni TimiteHelper.kt |
| `minecraft:purple_stained_glass_pane` (Obsolite) | UNVERIFIED | no reference, check in Timite mining |
| Highlite from 32 Youngite, 32 Timite and 16 Obsolite | UNVERIFIED | no reference in code, check recipe |
| Holds 2000 and 1800 ms, expiry 31000 ms | OBSERVED defaults, learned locally | SkyHanni TimiteHelper.kt |
## New Year Cakes

Recording evidence uses the observed registration path. The bag bonus was read in
slot 28 of `(2/6) Accessory Bag`. The Health glyph may disappear during cleaning.

| Key | Confidence | Source | Example |
| --- | --- | --- | --- |
| `item.everyday.cake_name` | OBSERVED | SkyHanni CakeTracker.kt cake.name, Skyblocker NewYearCakesHelper.java | `New Year Cake (Year 360)` |
| `chat.everyday.cake_purchased` | OBSERVED | SkyHanni CakeTracker.kt cake.purchased, Skyblocker NewYearCakesHelper.java | `You purchased New Year Cake (Year 143) for 2,000,000 coins!` |
| `chat.everyday.cake_claimed` | OBSERVED | SkyHanni CakeTracker.kt cake.baker.claimed, NewYearCakeReminder.kt | `You claimed a New Year Cake!` |
| `menu.everyday.cake_bag_title` | OBSERVED | Skyblocker NewYearCakeBagHelper.java, SkyHanni CakeTracker.kt cake.container | `New Year Cake Bag` |
| `menu.everyday.cake_ender_page` | VERIFIED | SBU 2026-12-14-menus, SkyHanni StorageApi.kt, CakeTracker.kt cake.container | `Ender Chest (5/5)` |
| `menu.everyday.cake_backpack` | VERIFIED | SBU 2026-12-14-menus, SkyHanni StorageApi.kt, CakeTracker.kt cake.container | `Jumbo Backpack (Slot #3)` |
| `menu.everyday.cake_chest` | OBSERVED | SkyHanni CakeTracker.kt cake.container | `Chest` |
| `menu.everyday.baker_title` | OBSERVED | SkyHanni NewYearCakeReminder.kt | `Baker` |
| `lore.everyday.cake_bag_bonus` | VERIFIED | SBU 2026-12-14-menus tick 12019 NEW_YEAR_CAKE_BAG | `Current Bonus: +51 Health` |

## Dungeon Party Finder

| Key | Confidence | Source |
| --- | --- | --- |
| `menu.dungeon.catacombs_gate` | observed | SkyHanni DungeonFinderFeatures.kt catacombs.gate |
| `lore.dungeon.class_selector` | observed | SkyHanni detect.dungeon.class |
| `lore.dungeon.selected_class` | observed | SkyHanni get.dungeon.class |
| `menu.dungeon.pf_party` | observed | SkyHanni check.if.party |
| `lore.dungeon.pf_dungeon` | observed | SkyHanni floor.dungeon and floor.mastermode |
| `lore.dungeon.pf_floor` | observed | SkyHanni floor.number and entrance.colorless |
| `lore.dungeon.pf_member` | observed | SkyHanni member.colorless |
| `lore.dungeon.pf_requirement` | observed | Skyblocker PartyEntry.java trailing minimum |
| `lore.dungeon.pf_note` | observed | SkyHanni note |
| `lore.dungeon.pf_blocked` | observed | SkyHanni ineligible |
| `lore.dungeon.pf_carry` | observed | SkyHanni carry |
| `lore.dungeon.pf_price` | observed | SkyHanni price |
| `lore.dungeon.pf_nonpug` | observed | SkyHanni nonpug |

SkyHanni keys above refer to DungeonFinderFeatures.kt. See [recording checks](dungeons.md#party-finder-dungeonsparty_finder).

## Dojo

Shared `DojoPatterns` uses plain text and shares the seven names and Undead glyph with Faction quests
and mob types. The goal reuses `tab.combat.faction_quest`. No reference reads a final grade line.

| Key | Confidence | Source and example |
| --- | --- | --- |
| `chat.combat.dojo_start` | observed | Skyblocker DojoManager.java START_MESSAGE · `[NPC] Master Tao: Ahhh, here we go! Let's get you into the Arena.` |
| `chat.combat.dojo_test` | observed | Skyblocker DojoManager.java TEST_OF_PATTERN · `Test of Force OBJECTIVES` |
| `chat.combat.dojo_end` | observed | Skyblocker DojoManager.java CHALLENGE_FINISHED_REGEX · `CHALLENGE COMPLETED` |
| `sidebar.combat.dojo_area` | observed | Skyblocker Area.java DOJO (Arena suffix UNVERIFIED) · `Dojo` |
| `sidebar.combat.dojo_challenge` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt dojochallenge · `Challenge: Force` |
| `sidebar.combat.dojo_difficulty` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt dojodifficulty · `Difficulty: Easy` |
| `sidebar.combat.dojo_points` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt dojopoints (negative UNVERIFIED, no reference example) · `Points: 0` |
| `sidebar.combat.dojo_time` | observed | SkyHanni 9.8.0 ScoreboardPattern.kt dojotime (minutes UNVERIFIED) · `Time: 20s` |
| `menu.combat.dojo_menu` | observed | SkyHanni DojoRankDisplay.kt inventoryName · `Challenges` |
| `menu.combat.dojo_test_item` | observed | SkyHanni DojoRankDisplay.kt inventory.dojo.rankdisplay.name · `Test of Force` |
| `menu.combat.dojo_rank` | observed | SkyHanni DojoRankDisplay.kt inventory.dojo.rankdisplay.rank · `Your Rank: S (1043)` |
| `nametag.combat.dojo_points` | observed | SkyHanni MobFilter.kt filter.dojo (negative UNVERIFIED, no reference example) · `10 pts` |
| `nametag.combat.dojo_sword` | observed | Skyblocker DisciplineTestHelper.java SWORD_TO_NAME_LOOKUP · `U+E084 Wood` |
| `chat.combat.dojo_protection` | unverified | no reference · four wiki protection lines, only departure ends a run |

| Data | Source | Recording status |
| --- | --- | --- |
| F/D/C/B/A/S at 0/200/400/600/800/1,000 | SkyHanni DojoQuest.kt | Check negative scores and failed runs |
| White/Yellow/Green/Blue/Brown/Black at 0/1,000/2,000/4,000/6,000/7,000 | [Dojo wiki notes](game/crimson-kuudra-rift.md) | Check against belt rewards |
| Force 10.1 s, Mastery 6.55 s and 60 blocks/s | Skyblocker ForceTestHelper and MasteryTestHelper | Unverified |
| Chiseled stone bricks, walls ≥13 blocks and five high | Skyblocker StaminaTestHelper | Unverified |
| Lime, yellow, red and orange wool | Skyblocker MasteryTestHelper, SwiftnessTestHelper and wiki | Unverified |
| Wither skeleton and flame particle | Skyblocker ControlTestHelper and TenacityTestHelper | Unverified |
## Carnival

Feature TextPattern declarations use the following keys. Examples are plain text.
The area comes through SkyblockValues.AREA. Catch a Fish's centred end, zero bombs,
x30 tickets and time variants 1:05 and 45s have no reference example. The two wiki-only
keys need recordings. The shared Time Left line is read only alongside a game title.

| Key | Confidence | Reader | Example |
| --- | --- | --- | --- |
| `sidebar.everyday.carnival_area` | OBSERVED | Skyblocker Area.java Hub.CARNIVAL | `⏣ Carnival` |
| `sidebar.everyday.carnival_game` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt carnival.tasks | `Fruit Digging` |
| `sidebar.everyday.carnival_tokens` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt carnival.tokens | `Carnival Tokens: 129` |
| `sidebar.everyday.carnival_score` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt carnival.score | `Score: 600` |
| `sidebar.everyday.carnival_fruits` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt carnival.fruits | `Fruits: 2/10` |
| `sidebar.everyday.carnival_streak` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt carnival.catchstreak | `Catch Streak: 0` |
| `sidebar.everyday.carnival_accuracy` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt carnival.accuracy | `Accuracy: 81.82%` |
| `sidebar.everyday.carnival_kills` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt carnival.kills | `Kills: 8` |
| `sidebar.everyday.carnival_time_left` | OBSERVED | SkyHanni 9.8.0 ScoreboardPattern.kt timeleft | `Time Left: 11` |
| `chat.everyday.carnival_fruit_start` | OBSERVED | SkyHanni CarnivalFruitDigging.kt fruitdigging.started | `[NPC] Carnival Pirateman: Good luck, matey!` |
| `chat.everyday.carnival_shootout_start` | OBSERVED | SkyHanni CarnivalZombieShootout.kt shootout.start | `[NPC] Carnival Cowboy: Good luck, pal!` |
| `chat.everyday.carnival_end` | OBSERVED | SkyHanni CarnivalFruitDigging.kt fruitdigging.end and CarnivalZombieShootout.kt shootout.end | `                               Fruit Digging` |
| `chat.everyday.carnival_game_complete` | UNVERIFIED | no reference | `Zombie Shootout game complete` |
| `chat.everyday.carnival_fruit_treasure` | OBSERVED | SkyHanni CarnivalFruitDigging.kt fruitdigging.treasure | `TREASURE! There is a Durian nearby.` |
| `chat.everyday.carnival_fruit_none` | OBSERVED | SkyHanni CarnivalFruitDigging.kt fruitdigging.nofruitsnearby | `TREASURE! There are no fruits nearby!` |
| `chat.everyday.carnival_fruit_mines` | OBSERVED | SkyHanni CarnivalFruitDigging.kt fruitdigging.mines | `MINES! There is 1 bomb hidden nearby.` |
| `nametag.everyday.carnival_fruit` | OBSERVED | SkyHanni CarnivalFruitDigging.kt fruitdigging.reveal | `Pomegranate (+300)` |
| `chat.everyday.carnival_tickets_claimed` | OBSERVED | SkyHanni CarnivalReminder.kt carnival.tickets.claimed | `You claimed Carnival Ticket x25!` |
| `chat.everyday.carnival_tickets_already` | OBSERVED | SkyHanni CarnivalReminder.kt carnival.tickets.already | `[NPC] Carnival Leader: You've already claimed your Carnival Tickets for today, but I'm happy to answer any questions you might have.` |
| `menu.everyday.carnival_goals` | OBSERVED | SkyHanni CarnivalGoal.kt event.carnival.goals.inventory | `Carnival Goals` |
| `menu.everyday.carnival_goal_lore` | OBSERVED | SkyHanni CarnivalGoal.kt lore | `Play 3 games of Fruit Digging.` |
| `menu.everyday.carnival_goal_done` | OBSERVED | SkyHanni CarnivalGoal.kt complete | `COMPLETE` |
| `chat.everyday.carnival_goal` | OBSERVED | SkyHanni CarnivalGoal.kt chat | `Play 3 games of Fruit Digging.` |
| `chat.everyday.carnival_goals_complete` | UNVERIFIED | no reference | `CARNIVAL GOALS COMPLETE` |
| `menu.everyday.carnival_perks` | OBSERVED | SkyHanni CarnivalShopHelper.kt carnival.overviewinventories | `Souvenir Shop`, `Carnival Perks` |
| `menu.everyday.carnival_perk` | OBSERVED | SkyHanni EssenceShopHelper.kt essence.upgrade | `Forbidden Speed III` |
| `menu.everyday.carnival_tokens_item` | OBSERVED | SkyHanni CurrencyApi.kt carnivaltoken.item | `Carnival Tokens` |
| `menu.everyday.carnival_tokens_owned` | OBSERVED | SkyHanni CurrencyApi.kt carnivaltoken.amount | `Your Tokens: 2,136` |
| `menu.everyday.carnival_perk_cost` | UNVERIFIED | Built from SkyHanni SkyblockCurrency.kt and LoreCostUtils.kt | `Cost: 1,000 Carnival Tokens` |

| Game data, all UNVERIFIED until playtest | Source |
| --- | --- |
| Fruit board x −112…−106, y 72, z 19…25. 15 digs, sandstone dug, stairs emptied | SkyHanni CarnivalFruitDigging |
| Points × count. Bomb 0×10, Rum 0×5, Mango 300×10, Apple 100×8, Watermelon 100×4, Pomegranate 200×4, Coconut 200×3, Cherry 200×2, Durian 800×2, Dragonfruit 1200×1 | SkyHanni CarnivalFruitDigging |
| Apple +100 and Cherry +300 per prior dig of that type. Next dig after Pomegranate ×1.5, Durian ×0.5, Coconut protected. Fruits fraction meaning unknown | SkyHanni CarnivalFruitDigging, ScoreboardPattern |
| Fish box (−87,65,25)…(−69,84,52), yellow skin `360f4f99c78adddeab276ebdf6ab9a0fcffabd49f0b543e1981ac7bd3d55b18a` | Skyblocker CatchAFish, HeadTextures |
| Shootout box (−102,70,43)…(−100,75,45) and 12 lamp coordinates in ShootoutMarks.LAMPS | Skyblocker ZombieShootout |
| Leather 30/8s, iron 50/7s, gold 80/6s, diamond 120/5s. Lit lamp 6s. Helmet then chestplate | SkyHanni CarnivalZombieShootout, Skyblocker ZombieShootout |
| 25 daily tickets, UTC date. Goal year from SkyblockCalendar | SkyHanni CarnivalReminder, CarnivalGoal |
| 5 tickets per game, 1 token per 100 score | [Community wiki snapshot](game/islands-events-mayors.md) |
## Dungeon map (#954)

- OBSERVED in Skyblocker DungeonMapUtils, Room and DungeonManager and Odin RoomData, MapScan and
  DungeonScan. The 128² picture has up to 6×6 tiles, width 16 or 18, pitch width + 4. Entrance 30,
  normal 63, puzzle 66, trap 62, miniboss 74, fairy 82, Blood 18, unopened 85. Check white 34,
  green 30, failed 18. Black 119 denotes a Wither door and red 18 a Blood door. Odin also uses
  119 for a question mark. Decoration coordinate = signed byte / 2 + 64, rotation step 22.5°.
- UNVERIFIED floor fallback from Odin DungeonScan.initClient. F0–3 width 18, higher 16.
  Starts (x,y) are (22,22) on Entrance, (22,11) on 1, (11,11) on 2–3, (5,16) on 4 and
  (5,5) above. Fairy door 82 is Odin DungeonDoor only, UNVERIFIED.
- UNVERIFIED self-only fallback when the frame is absent. Origin (−200,−200), 32 blocks per
  tile. Skyblocker snaps Mort with offset 8 and Odin WorldScan uses +201 and −185. The one-block
  disagreement needs a live check. No block or entity scan.
- Reuses `chat.dungeon.start`, `chat.dungeon.boss_entry`, `sidebar.dungeon.floor` and
  `tab.dungeon.puzzle_status` through SplitCues, DungeonRun and PuzzleStatus. No new patterns.
## Farming weight

Plain whole-line feature patterns. The 2026-12-14 recording covers the menus except
Garden bestiary. Numeric Farming and the Garden-specific bestiary layout need a recording.

| Key | Confidence | Source and example |
| --- | --- | --- |
| `menu.garden.weight_skill` | OBSERVED | SkyHanni SkillApi.kt skill.menu.name · `Farming LIV` |
| `menu.garden.weight_counter` | OBSERVED | SkyHanni CollectionApi.kt counter.new · `3,511,280.1/5.5M` |
| `menu.garden.weight_total` | OBSERVED | SkyHanni CollectionApi.kt singlecounter.new · `Total Collected: 1,371,960` |
| `menu.garden.weight_coop` | OBSERVED | SkyHanni CollectionApi.kt · `Co-op Contributions:` |
| `menu.garden.weight_member` | OBSERVED | SkyHanni CollectionApi.kt playercounter.new · `[MVP+] Steve: 1.4M` |
| `menu.garden.weight_minion` | OBSERVED | SkyOcean MinionStorage.kt · `Wheat Minion` |
| `menu.garden.weight_minion_tier` | OBSERVED | Skyblocker MinionWidget.java, SkyOcean MinionStorage.kt · `✔ Tier XII` |
| `menu.garden.weight_pest` | OBSERVED | SkyHanni BestiaryApi.kt, PestType.kt · `Beetle` |
| `menu.garden.weight_kills` | OBSERVED | SkyHanni BestiaryApi.kt · `Kills: 1,234` |

## Dungeonbreaker

Read only `DUNGEONBREAKER` lore, stopping at the first charge line under 100 characters.

| Key | Confidence | Source and examples |
| --- | --- | --- |
| `lore.dungeons.breaker_charges` | VERIFIED | our recording (Auctions Browser), Odin BreakerDisplay.kt chargesRegex · `Charges: 17/20⸕`. Also accepts U+E015, either glyph spaced, or no glyph. |
| `chat.dungeons.breaker_empty` | OBSERVED | Skyblocker DungeonBreakerFilter.java · `You don't have enough charges to break this block right now!` |
| `chat.dungeons.breaker_forbidden` | OBSERVED | Skyblocker DungeonBreakerFilter.java · `A mystical force prevents you digging there!`, also `from digging that block` and `digging in this room` |
| `lore.dungeons.breaker_recharge` | VERIFIED | our recording (Auctions Browser) · `10s. 2⸕ charges are regenerated each`, not used for the estimate. |
## Rabbit collection

| Key | Confidence | Source and plain example |
| --- | --- | --- |
| `chat.everyday.hoppity_rabbit` | OBSERVED | SkyHanni HoppityEggsManager.kt rabbit.found · `HOPPITY'S HUNT You found Arnie (COMMON)!` |
| `chat.everyday.hoppity_new` | observed | SkyHanni HoppityEggsManager.kt rabbit.found.new · `NEW RABBIT! +2 Chocolate and +0.003x Chocolate per second!` |
| `chat.everyday.hoppity_duplicate` | OBSERVED | SkyHanni HoppityEggsManager.kt rabbit.duplicate · `DUPLICATE RABBIT! +6,759,912 Chocolate` |
| `chat.everyday.hoppity_crushed` | observed | SkyHanni CFBarnManager.kt rabbit.crushed · `BARN FULL! Arnie got crushed! +1,234 Chocolate` |
| `chat.everyday.hoppity_egg` | OBSERVED | SkyHanni HoppityEggsManager.kt egg.found · `HOPPITY'S HUNT You found a Chocolate Lunch Egg near the Diamond Essence Shop!` |
| `chat.everyday.hoppity_hitman` | OBSERVED | SkyHanni HoppityEggsManager.kt egg.found.hitman · `HOPPITY'S HUNT You found a Hitman Egg!` |
| `chat.everyday.hoppity_bought` | OBSERVED | SkyHanni HoppityEggsManager.kt egg.bought · `You bought Casanova for 970,000 Coins!` |
| `chat.everyday.hoppity_visitor` | OBSERVED | SkyHanni HoppityEggsManager.kt hoppity.visitor.accepted · `[NPC] Hoppity: Simply exquisite! I don't think I'll ever get tired of chocolate.` |
| `menu.everyday.hoppity_collection_title` | OBSERVED | SkyHanni HoppityCollectionStats.kt page.current · `(1/17) Hoppity's Collection` |
| `menu.everyday.hoppity_duplicates` | OBSERVED | SkyHanni HoppityCollectionStats.kt duplicates.found · `Duplicates Found: 9` |
| `menu.everyday.hoppity_not_found` | OBSERVED | SkyHanni HoppityCollectionStats.kt rabbit.notfound · `You have not found this rabbit yet!` |
| `menu.everyday.hoppity_progress` | VERIFIED | Recording 2026-12-14_09-51-05 · `386/577` |
| `menu.everyday.hoppity_found_percent` | VERIFIED | Recording 2026-12-14_09-51-05 · `Rabbits Found: 66.9%` |
| `menu.everyday.hoppity_boost` | VERIFIED | Recording 2026-12-14_09-51-05 · `+854 Chocolate per second` |
| `menu.everyday.hoppity_rarity` | UNVERIFIED | no reference · `COMMON RABBIT` |
| `menu.everyday.hoppity_milestones` | OBSERVED | SkyHanni HoppityApi.kt inventory.misc · `Chocolate Factory Milestones` |
| `menu.everyday.hoppity_requirement` | OBSERVED | SkyHanni HoppityCollectionStats.kt rabbit.requirement.notmet.amount · `✖ Requirement 6/20` |
| `menu.everyday.hoppity_resident` | OBSERVED | SkyHanni HoppityCollectionStats.kt rabbit.requirement.resident · `The Farming Islands Resident` |
| `menu.everyday.hoppity_hotspot` | OBSERVED | SkyHanni HoppityCollectionStats.kt rabbit.hotspot · `Current Hotspot: The End` |

### Time away

`hypixel.limbo` is true only while the Mod API server name equals `limbo` ignoring case.
Other locations and connection changes withdraw it. SkyHanni HypixelLocationApi.kt
and LimboTimeTracker.kt use the server name. No Limbo chat is inferred. Needs recording.

| Key | Plain chat examples | Confidence · source |
| --- | --- | --- |
| `chat.everyday.kicked` | `You were kicked while joining that server!`, `A kick occurred in your connection, so you were put in the SkyBlock lobby!`, `An exception occurred in your connection, so you were put in the SkyBlock Lobby!` | OBSERVED · SkyHanni SkyBlockKickDuration.kt `misc.kickduration.kicked`, Odin DungeonQueue.kt `kickedJoiningRegex` (first line) |
| `chat.everyday.bank_moved` | `You have withdrawn 10.5k coins! You now have 991.1M coins in your account!`, `Deposited 15.7M coins! There's now 47.4M coins in the account!` | OBSERVED · SkyHanni ShortenCoins.kt (solo withdrawal), LocalTransactionLedger BankDetection.kt (deposits and co-op wording) |
| `chat.everyday.bank_interest` | `You have just received 812,345 coins as interest in your co-op bank account!` | OBSERVED · SkyHanni ChatFilter.kt, LocalTransactionLedger BankInterestDetection.kt |
| `chat.everyday.join_problem` | `There was a problem joining SkyBlock, try again in a moment!` | OBSERVED · SkyHanni SkyBlockKickDuration.kt `misc.kickduration.problemjoining` |

### Profile net worth

| Pattern | Confidence | Source and examples |
| --- | --- | --- |
| `everyday.networth.bag` | OBSERVED (Potion Bag, Fishing Bag), UNVERIFIED (Bait Bag, page numbers) | live recording 2026-12-14 (Potion Bag), Feesh BaitUtils.kt (Fishing Bag) · `Potion Bag`, `Fishing Bag`, `Bait Bag`, `(1/2) Potion Bag` |
| `everyday.networth.soulbound` | OBSERVED | SkyHanni ItemUtils.kt (isSoulbound, isCoopSoulbound) · `* Soulbound *`, `* Co-op Soulbound *` |

### Diana gear

World's `DianaGearPatterns.ALL` is covered by `WorldPatternExamplesTest`.
The domain catalogue has no feature registration hook for remote corrections.

| Key | Confidence | Source and examples |
| --- | --- | --- |
| `menu.diana.flat_more` | VERIFIED | SBO StatsMenuReader.readOverview and live 8647, `And 6 more...` |
| `menu.diana.flat_title` | VERIFIED | SBO StatsMenuReader.kt and live 3140, `(1/2) Magic Find ➜ Flat Bonuses`, `Tracking ➜ Flat Bonuses` |
| `menu.diana.flat_value` | VERIFIED | SBO StatsMenuReader.VALUE and ADDS_UP, `Value: +0.5` |
| `menu.diana.flat_part` | VERIFIED | SBO StatsMenuReader.SOURCE and live 3132, ` +19 Combat Skill` |
| `menu.diana.perk` | VERIFIED | SBO EventTasksReader.LINE and live 8647, `✖ Storied Stinger (3/5)` |
| `menu.diana.storage` | VERIFIED | SkyHanni StorageApi.kt and ChestValue.kt, `Ender Chest (1/9)`, `Jumbo Backpack (Slot #2)`, `Personal Vault` |
| `lore.diana.burrow_tracking` | OBSERVED | Skysoft item_list/items.json, `Grants +15 Tracking on Griffin Burrows.` |
| `lore.diana.mythological_find` | VERIFIED | Skysoft item_list/items.json and live Griffin and fish, `Grants +9.2 Magic Find on  Mythological mobs.` |
| `lore.diana.bestiary_tiers` | VERIFIED | Skysoft item_list/items.json and live blade 2026-12-17, ` Mythological Bestiary Tiers: 129` |
| `lore.diana.chain_length` | VERIFIED | Skysoft item_list/items.json and live Deific, `Maximum Burrow Chain Length: 8` |
| `menu.network_relay` | observed | SkyHanni TiaRelayHelper.kt, title containing Network Relay |
| `lore.tia.hear` | observed | SkyHanni TiaRelayHelper.kt, Hear! |
| `lore.tia.done` | observed | SkyHanni TiaRelayHelper.kt, Done! |
| `chat.tia.finished` | observed | SkyHanni TiaRelayWaypoints.kt, maintenance completed |
| `chat.tia.relay_1` | observed | SkyHanni Relay.kt, fairy pond tree |
| `chat.tia.relay_2` | observed | SkyHanni Relay.kt, castle ruins |
| `chat.tia.relay_3` | observed | SkyHanni Relay.kt, Royal Palace |
| `chat.tia.relay_4` | observed | SkyHanni Relay.kt, highest spike |
| `chat.tia.relay_5` | observed | SkyHanni Relay.kt, Odger |
| `chat.tia.relay_6` | observed | SkyHanni Relay.kt, Scarleton |
| `chat.tia.relay_7` | observed | SkyHanni Relay.kt, shack roof |
| `chat.tia.relay_8` | observed | SkyHanni Relay.kt, dungeon hub statue |
| `chat.tia.relay_9` | observed | SkyHanni Relay.kt, Auction House |
| `lore.diana.tiered` | VERIFIED | Skysoft item_list/items.json and live Mythos, `Tiered Bonus: Unearthed (0/8)` |

## Private island chest observations

`skyblock.guest` is absent until a nonblank sidebar title arrives for this world.
SkyHanni HypixelData.kt looks for GUEST anywhere in it, since a mode symbol can follow. A Guests tab widget says
nothing about the viewer. Only `dynamic` (`private_island` via `Islands.id`) and a false
guest flag permit reads, checks or marks. Co-op members are expected to qualify. Verify
this and the full guest title with the optional island chest playtest.

A visit has the same live mode as the player's own island or Garden. A feature that reads, saves or announces
the state of that place rests on a visit: `@RegisterFeature(islands = ..., ownOnly = true)`, or `Islands.own(values, id)`
where it also runs elsewhere. The tab list can arrive two ticks before the title, so on these two islands the session
holds it until the title is there, two seconds at most. `OwnGardenScopeTest` asks every new Garden feature to decide.

`BlockUsed.otherHalf` follows chest type and facing. The next menu within three seconds
must have type `storage_chest` and 27 or 54 slots matching that state. Ordinary chests
remain outside the SkyBlock menu allowlist (`Menu.known()` is false). Both chest and
trapped chest blocks qualify with Chest or Large Chest. A separate Trapped Chest title
is unverified and excluded. The existing unverified Minion Chest matcher invalidates
an overlapping entry. The platform ignores initial blank chest slots until a full
container update or a populated snapshot, then checks for a final move on close.

Breaking either half invalidates the whole entry. Once per second at home, request only
unchecked remembered positions within 40 blocks. Missing reads leave the record alone.
Checks stop after a complete read and resume on approach or after a warp. Replacement
by another chest while away cannot be distinguished without opening it.

## Chat reward sequences

`PayoutPatterns` shares the existing chest discovery, opening, loot and item keys,
all Garden contest claim rows and the experiment claim, drop and XP keys. Chest display
uses the 64-character Tree Gift border. Rabbit display uses the existing collection
patterns. Only successful display callbacks continue rolling summaries. The underlying
chat readers receive every original independently.

Chat and mining share `NucleusPatterns` for crystal headers, names, placements, bundles
and Robot receipts. The display checks the end of the acknowledgement so extra task text
stays intact. The vault prompt completes a run notice inside the 64-character borders.
Record the exact border order and the end of a claim without Bits on the optional Garden
and Hollows steps. No timeout counts as an end.

**UNVERIFIED** until recorded in game are chest line order and spacing, loot chest
layout, private-use gem icons, purchase and barn-full ordering, the interval between
Hitman finds and whether drops can precede the experiment claim. Unmatched rows stay visible.
### Gummy Polar Bear

Observed `effects.gummy` from SkyHanni NonGodPotEffect.SMOLDERING and `item.combat.slayer_weapon` from Skysoft item_list/items.json and recorded Combat Wisdom lore. Worn Habanero Tactics comes from enchantment data. The Re-Heated spelling, expiry wording and completeness of tab and footer lists remain unverified.

### Enderman audio

The End (`combat_3` or `the_end`) uses positional `minecraft:entity.enderman.` sounds from Skyblocker MuteEndermenSounds.java. Relative playback bypasses filtering. Whether Hypixel uses it here needs a live check.

### Magma Chamber sidebar

SkyHanni 9.8.0 ScoreboardPattern.kt supplies seven OBSERVED keys under `sidebar.combat.magma_`
(`boss`, `soaked`, `magmas`, `bar`, `forming`, `health`, `last`). Both the live mode and data
id are `crimson_isle`. Cleaned lines identify the headers and final health even when
the private-use heart disappears. `Sidebar.barPercent()` indexes whole segment rows by
line number. It counts explicitly coloured segments other than grey (§7) as filled,
rejects missing colours and makes colour-only changes observable. Only the very next
line can supply a bar or health reading. A missing phase or fallback to just Boss gets
one update of grace, capped at six ticks. A chamber exit clears immediately.

### Party outlines

Player tags read the official party snapshot and PartyChanged replies. Activation and changes to the Party widget request a refresh. A changed widget clears the old roster pending a reply. Only UUIDs from PartyInfo.others() and real loaded player profiles are compared.

### Pet identity and calendar cells

Menu captures keep the pet's tier, equipped flag and owned UUID from `petInfo` in the same slot as
its name and lore. Scrub pet UUIDs consistently before sharing a recording. Old recordings lack
this optional field. Prefer `uniqueId` to `uuid` as in SkyHanni SkyBlockItemModifierUtils.kt.
The stack UUID belongs to the item. Active flags and the existing despawn prompt identify the
equipped pet. A UUID can follow it across pages. Without one, match a single name, level and
rarity using the Pets reading or the everyday pet values. A profile change or warp clears the match.
Pocket Sacks use the existing numeric `sack_pss` attribute. No additional lore is parsed.

Calendar annotations use the menu snapshot time. Each changed cell gets a new reading. Other cells
keep their original targets. SkyBlock dates use the epoch in `SkyblockCalendar`. Duration lines
such as `Event lasts for 1d 7h!` have no target time and receive no annotation.

### Piggy Bank damage and opened minions

| Pattern | Confidence | Expected text or form |
| --- | --- | --- |
| `chat.piggy.damage` | observed | SkyHanni GFSPiggyBank.kt and SkyOcean PiggyBankRepairHelper.kt · `You died and your piggy bank cracked!`, `You died, lost 50,000 coins and your piggy bank broke!` |

`chat.piggy.damage` matches the whole line after stripping colors. The loss accepts decimals.
`Piggy:` identifies the purse label only. Health drops, local player replacement and attacks
delay the line. Without health readings, elapsed quiet time is the fallback.

On `dynamic` (`private_island`), the first menu after an `EntityUsed` must have the existing
`minion` type within one second. A block use cancels the pending match. Server and island
changes discard the positions. Check both features in the optional **Opened minions and Piggy Bank** step.

### Century party and cake

Read in SkyHanni CenturyPartyInvitation.kt and Year400Features.kt, whole lines without colours. The team is the
colour of the part with ⛃: pink `FF55FF`, blue `5555FF`, yellow `FFFF55`, green `55FF55`, red `FF5555`.

| Pattern | Confidence | Example |
| --- | --- | --- |
| `lore.century.party_missing` | observed | `Level colors missing:`, `Level color missing:` |
| `lore.century.party_color` | observed | `[80] - [119] Yellow`, `[480]+ Dark Red` |
| `nametag.century.player` | observed | `[172] _Player2 ⛃`, `[29] player4 ⛃♲` |
| `nametag.century.team` | observed | `⛃` |
| `chat.century.cake_full` | observed | `This person has had too much cake today!` |
### Bingo Card

Read in SkyHanni BingoCardReader.kt, BingoCardTips.kt and BingoNextStepHelper.kt, or with no reference mod (community
wiki "Bingo Card/UI" and the goal texts in Hypixel's public Bingo resource). Stat symbols are gone from menu lore.

| Pattern | Confidence | Example |
| --- | --- | --- |
| `menu.bingo.title` | observed | `Bingo Card` |
| `lore.bingo.type` | observed | `Personal Goal`, `Community Goal` |
| `lore.bingo.done` | observed | `GOAL REACHED` |
| `lore.bingo.top` | observed | `  Top 5%` (not the reward rows `Top 1% - 5 Bingo Points`) |
| `lore.bingo.next_hint` | observed | `The next hint will unlock in 3h 12m 5s` (time made up) |
| `lore.bingo.unrevealed` | observed | `This goal will be revealed when it hits Tier IV.` |
| `menu.bingo.row` | observed | `Row #4` |
| `chat.bingo.goal_complete` | observed | `BINGO GOAL COMPLETE! A Real Head Scratcher` |
| `lore.bingo.goal_skill` | observed | `Obtain level 10 in the Foraging Skill.` |
| `menu.bingo.column`, `menu.bingo.diagonal` | no reference | `Column #2`, `Diagonal` |
| `lore.bingo.bonus_open`, `lore.bingo.points` | no reference | `INCOMPLETE`, `5 Bingo Points` |
| `lore.bingo.tier` | no reference | `Progress to Goblin Slayer V: 45.2%` |
| `lore.bingo.goal_health`, `lore.bingo.goal_souls`, `lore.bingo.goal_minions` | no reference | `Reach 500 Health.`, `Obtain 50 Fairy Souls.`, `Obtain 25 unique Minions.` |

Level-ups between two borders, from SkyHanni CompactBingoChat.kt and SkillProgress.kt:

| Pattern | Confidence | Example |
| --- | --- | --- |
| `chat.level_up.skill` | observed | `  SKILL LEVEL UP Farming III➜IV` |
| `chat.level_up.skyblock` | observed | `  SKYBLOCK LEVEL UP Level 11➜12`; in Marc's recordings the heading stands alone |
| `chat.level_up.skyblock_level` | observed | `     Level 402 ➡ [403]`, the message after that heading · Marc's recordings 2026-12-30 |
| `text.level_up.step` | observed | `Farming III➜IV` |
| `chat.level_up.collection` | observed | `  COLLECTION LEVEL UP Cobblestone III➜IV` |
| `chat.level_up.unlock` | observed | `   Access to Bazaar` |
| `chat.level_up.recipe` | observed | `   Recipe` |

### Fruit Bowl

Read in SkyHanni FruitBowlFeatures.kt (`misc.fruit-bowl`), whole lines without colours.

| Pattern | Confidence | Example |
| --- | --- | --- |
| `chat.fruit_bowl.asked` | observed | `FRUIT BOWL! [MVP+] L1nker01's profile name is Grapes!` |
| `chat.fruit_bowl.duplicate` | observed | `You already found this profile name in your bowl!` |
| `chat.fruit_bowl.added` | observed | `Grapes has been added to the fruit bowl!` |
| `chat.fruit_bowl.complete` | observed | `FRUITALICIOUS! You completed your fruit bowl!` |
| `lore.fruit_bowl.missing` | observed | `Names missing:`, `Name missing:` |
| `lore.fruit_bowl.names` | observed | `Papaya`, `Lime, Mango`, `Blueberry, Cucumber, Grapes, Kiwi, Lime, Mango,` |

A comma at the end of a line means the next line has more names; any other line ends the list.

### Witches Stew

Read in SkyHanni StewHelper.kt (`event.year-of-the-witch`), whole lines without colours. No other
reference mod reads this menu.

| Pattern | Confidence | Example |
| --- | --- | --- |
| `menu.witches_stew` | observed | `Witches Stew` |
| `lore.witches_stew.requires` | observed | `Requires:` |
| `lore.witches_stew.item` | observed | `Warmed Flakes x64` |
| `lore.witches_stew.eaten` | observed | `You've already eaten this stew!` (last line) |
| `lore.witches_stew.ready` | observed | `Click to give ingredients!` (last line) |

Ingredients run from `Requires:` to a blank line or the last line. SkyHanni reads one line only, so a longer
block and amounts such as `x1,024` are our reading. Any other last line means ingredients are missing.
### Coral's Fish Family

Read in SkyHanni CoralFishHelper.kt (`misc.coral.fish.*`). A missing fish is a gray dye (the item, not its lore).
The backwards name is Frog the Fish, `GORF_THE_FISH` in Skysoft's items.json. Needs a recording.

| Pattern | Confidence | Example |
| --- | --- | --- |
| `menu.coral_fish` | observed | `(1/31) Fish Family`, `(15/31) Fish Family` |
| `lore.coral_fish.shown` | observed | `Fish Shown: 15/31`, in slot 4 |
| `lore.coral_fish.name` | observed | `Nope the Fish`, `Herring the Fish`, `hsiF ehT gorF`; an item name |

### Island NPCs

Read in SkyHanni HighlightPlaceableNpcs.kt (`stranded.highlightplacement.*`). That file has patterns
but no example strings, so the examples are ours and each source says "pattern only". Needs a recording.

| Pattern | Confidence | Example |
| --- | --- | --- |
| `menu.island_npcs` | observed | `Island NPCs` |
| `lore.island_npcs.location` | observed | `Location: [12, 100, 7]`; signs and thousands separators are ours |
| `lore.island_npcs.set` | observed | `Click to set the location of this NPC!` |
| `lore.island_npcs.spawn` | observed | `location!`, the last line of a wrapped sentence |

## Collection progress and SkyBlock XP left (#29)

| Key | Status | Source and example |
| --- | --- | --- |
| `menu.everyday.collection_name` | verified | recording 2026-12-14 · `Sand VII` |
| `lore.everyday.collection_next` | verified | recording 2026-12-14 · `Progress to Sand VIII: 57.5%` |
| `lore.everyday.collection_count` | verified | recording 2026-12-14 · `14,375/25k` |
| `lore.everyday.collection_total` | verified | recording 2026-12-14 · `Total Collected: 51,304` |
| `lore.everyday.collection_coop` | verified | recording 2026-12-14 · `Co-op Contributions:` |
| `lore.everyday.collection_member` | verified | recording 2026-12-14 · `[MVP+] Player15: 1.4M` |
| `lore.everyday.collection_rewards` | verified | recording 2026-12-14 · `Sand VIII Rewards:` |
| `menu.everyday.level_tasks` | verified | recording 2026-12-14 · `Tasks ➜ Core` |
| `menu.everyday.food_tasks` | verified | recording 2026-12-14 · `Tasks ➜ Consumables` (page one) |
| `menu.everyday.food_summary` | verified | recording 2026-12-14 · `Consumables Tasks` in slot 4 |
| `menu.everyday.food_next` | verified | recording 2026-12-14 · `Next Page` in slot 44 |
| `lore.everyday.food_xp` | verified | recording 2026-12-14 · `Gain +10 XP by eating a Reaper`, `Gain +5 XP per Brain Food consumed.`, `Gain +2 XP for consuming the Very` |
| `lore.everyday.level_task` | verified | recording 2026-12-14 · `▶ Skill Level Up` |
| `lore.everyday.level_task_xp` | verified | recording 2026-12-14 · `7,580/8,710 XP` |
| `lore.everyday.level_category` | verified | recording 2026-12-14 · `Progress to Complete Category: 76.7%` |
| `lore.items.switch_off` | observed | `Click to enable!` SkyblockTweaks MenuHighlights.java (Toggle Potion Effects); recorded 2026-12-14 on other switches. |
| `lore.items.switch_on` | observed | `Click to disable!` The same sources. |
| `lore.items.task_done` | observed | `Total Progress: 100%`, `Progress to Complete Category: 100%`, `You have completed this task!` Recorded 2026-12-14 in Ways to Level Up, its category pages and the SkyBlock Guide. |

### Farming alerts

| Pattern | Confidence | Source · example |
| --- | --- | --- |
| `tab.garden.visitor_queue_full` | observed | SkyHanni GardenVisitorTimer.kt and our recording of 2026-12-14 · `Queue Full!` |
| `tab.garden.visitors_locked` | observed | SkyHanni GardenVisitorTimer.kt · `Not Unlocked!` |
| `tab.garden.pest_cooldown` | observed | SkyHanni PestSpawnTimer.kt · `READY`, `1m 58s`, `1m`, `58s`, `MAX PESTS` (the last also in our recording) |
| `item.garden.filter_season` | observed | Our recording of 2026-12-14 · `✦ Winter`, `✧ Spring` |
| `item.garden.filter_perk` | observed | Our recording of 2026-12-14 · `Grants +25 Farming Fortune.`, `Earn +5% Brass from Visitors.` |

## Bazaar pages

Many menus are called "X ➜ Y". A title in one of the Bazaar's own sections is trusted; any other is a Bazaar page
(`bazaar_item`) once its items show it. Seen in our recordings of 2026-12-14 and 2026-12-17 and read the same way by
SkyHanni `BazaarApi.kt`.

| Key | Confidence | Text |
| --- | --- | --- |
| `menu.bazaar.section` | observed | `Farming ➜ …` and the five other sections, with or without a page number, and `… ➜ Instant Buy` |
| `menu.bazaar.button` | observed | `Buy Instantly`, `Sell Instantly`, `Create Buy Order`, `Create Sell Offer` |
| `menu.bazaar.back` | observed | First line under Go Back: `To Bazaar` or `To Enchantments` |

## Quests and island chapters (#1687)

Read by `world.quests`; how it is used: [quests.md](quests.md).

| Key | Confidence | Source |
| --- | --- | --- |
| `menu.world.chapters` | observed | Our recording of 2026-12-14 · `Chapters` |
| `menu.world.quest_log` | observed | Our recordings of 2026-12-14 and 2026-12-30 · `Quest Log` |
| `menu.world.chapter` | observed | Our recording of 2026-12-14 · `Chapter IV` on the menu of its island |
| `lore.world.chapter_count` | observed | Our recording of 2026-12-14 · `28/38` |
| `lore.world.chapters_closed` | observed | Our recording of 2026-12-14 · `Talk to Golemsmith Gabriel in the` |
| `lore.world.quest_step` | observed | Our recordings of 2026-12-14 and 2026-12-30 · ` ✖ Kill an Arachne's Keeper.`; the mark decides, a done step can read `(0/512)` |
| `lore.world.quest_step_more` | observed | Our recordings of 2026-12-14 and 2026-12-30 · the rest of a long step, indented further |
| `lore.world.quest_started` | observed | Our recordings of 2026-12-14 and 2026-12-30 · `Started:` |
| `chat.world.quest_objective_done` | observed | Our recording of 2026-12-30 · `  OBJECTIVE COMPLETE` |
| `chat.world.quest_objective_name` | observed | Our recording of 2026-12-30 · `Quest: Smeltin' Time`, first line under the mouse, then the steps |
| `menu.world.quests_completed` | unverified | no reference; only its button was recorded |
| `lore.world.chapter_task_done` | unverified | no reference for the page of one chapter; `CLAIMED` from a video of the release day |
