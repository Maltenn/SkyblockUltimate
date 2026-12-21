# Glyph audit, 2026-12-21

Hypixel now draws stat and icon symbols with private-use font glyphs (U+E000 to U+E0FF) where older text
had ❤ ✎ ❈ ⏣ ☯ and the rest. This audit maps the glyphs, shows where they really appear, and sweeps
`features/` (except `fishing` and `foraging`, done by another worker) and `api/` for patterns that would
miss them. `domain/` was audited separately (`domain.md`).

## Where the glyphs appear, and what our code sees

Evidence: Marc's raw recordings (2026-12-14 and 2026-12-17, not committed) and the testkit live
recordings, counted per channel, plus the reference mods.

| Channel | Live text | What features receive |
| --- | --- | --- |
| Chat | glyphs (`RARE DROP! Carrot (+130\uE01A Magic Find)`, `New buff: Gain +10\uE023 Sweep.`) | raw, glyphs kept |
| Action bar | glyphs for health, defense, mana, overflow, vitality, area (`5,580/5,205\uE010  924\uE008  747/747\uE003 400\uE017  138/138\uE028`) | raw |
| Name tags | mob type icons are glyphs (`[Lv33] \uE084 Crypt Ghoul 2,000/2,000❤`); health is still ❤ on most mobs, \uE010 on some bosses and Rift mobs (SkyHanni MobFilter.kt, BacteApi.kt); damage splashes keep ✧ and ✯ | raw |
| Tooltip lore (item reader) | glyphs | raw |
| Sidebar, tab list, menu titles, menu lore | glyphs (` \uE067 Village`, ` Strength: \uE00D1099`, ` \uE00D Strength 1,099.55`) | **glyphs removed** by `CleanText`, often leaving a double space (`Grants +8  Mana`) |

Symbols that did **not** change in the recordings: ☯ (wisdom), ⸎ (Soulflow), ✪ (stars), ☠ in death
messages and slayer boss tags, ✦ on pads, pets and puzzle states, ❤ on most mob tags, ❄ in the Cold
sidebar line (SkyHanni MiningApi.kt says so), profile emblems after player names, ⚔ in combat gem slots.

## Mapping table

Glyph codepoints from Skyblocker `SkyBlockIcons.java`, SkyHanni `SkyblockStat.kt`, Skysoft
`SkyBlockStatGlyph.kt` and `MobIcons.kt` in SkyOcean; "seen" means the glyph is in Marc's recordings.
The old symbols are the ones our patterns and the references' older examples use; the references no
longer list them, so the less common ones (Respiration, Pressure, Spread, Fear, Rift) are not confirmed
by a source.

| Meaning | Old symbol | Glyph | Source | Seen live in |
| --- | --- | --- | --- | --- |
| Health | ❤ | U+E010 | Skyblocker, SkyHanni, Skysoft, Odin | action bar, lore, tab, some name tags |
| Defense | ❈ | U+E008 | Skyblocker, SkyHanni, Odin | action bar, lore |
| True Defense | ❂ | U+E027 | Skyblocker, SkyHanni | lore |
| Strength | ❁ | U+E00D | Skyblocker, SkyHanni | lore, tab |
| Crit Chance | ☣ | U+E02C | Skyblocker, SkyHanni | lore, tab |
| Crit Damage | ☠ | U+E007 | Skyblocker, SkyHanni | lore, tab |
| Attack Speed | ⚔ | U+E001 | Skyblocker, SkyHanni | lore, tab |
| Ferocity | ⫽ | U+E00B | Skyblocker, SkyHanni | lore |
| Swing Range | Ⓢ | U+E024 | SkyHanni, Skysoft | lore |
| Intelligence / Mana | ✎ | U+E003 | Skyblocker, SkyHanni, Odin | action bar, lore |
| Overflow Mana | ʬ | U+E017 | Skyblocker, Odin | action bar |
| Ability Damage | ๑ | U+E002 | Skyblocker, SkyHanni | lore |
| Health Regen | ❣ | U+E011 | SkyHanni, Skysoft | lore |
| Vitality | ♨ | U+E028 | Skyblocker, Odin | action bar, lore |
| Mending | ☄ | U+E014 | SkyHanni | lore |
| Breaking Power | Ⓟ | U+E005 | SkyHanni | lore |
| Mining Speed | ⸕ | U+E015 | Skyblocker, SkyHanni | lore |
| Mining Spread | ▚ | U+E016 | SkyHanni | lore |
| Gemstone Spread | ▚ | U+E00F | SkyHanni | lore |
| Pristine | ✧ | U+E01C | Skyblocker, SkyHanni | lore |
| Mining Fortune (Ore, Block, Gemstone) | ☘ | U+E053 | Skyblocker, SkyHanni | lore |
| Farming Fortune (and every crop fortune) | ☘ | U+E051 | Skyblocker, SkyHanni | lore, tab |
| Foraging Fortune (Fig, Mangrove) | ☘ | U+E054 | Skyblocker, SkyHanni | chat, lore |
| Bonus Pest Chance | ൠ | U+E019 | SkyHanni | lore, tab |
| Overbloom | (new) | U+E02B | Skyblocker, SkyHanni | lore |
| Sweep | ∮ | U+E023 | Skyblocker, SkyHanni | chat, lore |
| Timber | (new) | U+E02E | SkyHanni | lore |
| Fishing Speed | ☂ | U+E00C | Skyblocker, SkyHanni | lore, name tags |
| Sea Creature Chance | α | U+E021 | SkyHanni | lore, name tags |
| Double Hook Chance | ⚓ | U+E009 | SkyHanni | lore, name tags |
| Trophy Fish Chance | ♔ | U+E02A | SkyHanni | chat, lore |
| Treasure Chance | ⛃ | U+E025 | SkyHanni | chat, lore |
| Speed | ✦ | U+E022 | Skyblocker, SkyHanni | lore, tab |
| Magic Find | ✯ | U+E01A | Skyblocker, SkyHanni, SBO, Feesh | chat, lore, starred mob tags |
| Pet Luck / Pet Growth | ♣ | U+E013 | SkyHanni | lore |
| Heat Resistance | ♨ | U+E012 | SkyHanni | lore |
| Cold Resistance | ❄ | U+E006 | SkyHanni | chat (campfire), lore |
| Respiration | ⚶ | U+E01D | SkyHanni | lore |
| Pressure Resistance | ❍ | U+E01B | SkyHanni | lore |
| Fear | ☠ | U+E00A | SkyHanni | (not seen) |
| Tracking | (new) | U+E077 | SkyHanni | lore |
| Pull | (new) | U+E02D | SkyHanni | (not seen) |
| Hunting Fortune | ☘ | U+E05B | SkyHanni | lore |
| Damage (weapon) | ❁ | U+E050 | SkyHanni | lore |
| Rift Time / Rift area | ф | U+E020 | Skyblocker, SkyHanni | sidebar, lore |
| Rift Damage | ❁ | U+E01E | SkyHanni | (not seen) |
| Hearts (Rift) | ❤ | U+E01F | SkyHanni | (not seen) |
| Area (sidebar, action bar, chat) | ⏣ | U+E067 | Skyblocker, SkyHanni, Skysoft | sidebar, action bar, chat, lore |
| Pest | ൠ | U+E07F (older U+E018) | SkyHanni, Skysoft | sidebar, lore |
| Mob types | ⚓ ♃ ✿ ☮ ♆ … | U+E070 to U+E088 (Airborne E070, Animal E071, Aquatic E072, Arcane E073, Arthropod E074, Construct E075, Cubic E076, Elusive E077, Ender E078, Frozen E079, Glacial E07A, Humanoid E07B, Infernal E07C, Magmatic E07D, Mythological E07E, Shielded E080, Skeletal E081, Spooky E082, Subterranean E083, Undead E084, Wither E085, Woodland E086, Critter E087, Timid E088) | SkyOcean MobIcons.kt, SkyHanni HideMobNames.kt | name tags, lore |
| Accessory marker in lists | (new) | U+E068 | (none) | lore |
| Weather (tab) | ☂ … | U+E091, U+E096, U+E09A | (none) | tab |

Old symbols with more than one meaning (☘ ♨ ✦ ☠ ❤) are resolved by the stat name next to them.

Gemstone prefixes follow the stat of the gem (Marc's recording): Ruby E010, Amethyst E008, Jade E053,
Sapphire E003, Amber E015, Topaz E01C, Jasper E00D, Opal E027, Onyx E007, Aquamarine E00C, Citrine E054,
Peridot E051. SkyHanni's `SackApi.kt` REGEX-TEST lines have Amber and Topaz the other way round; our
`item.mining.gem_name` examples copied that and are corrected.

## Method

A throwaway probe (scratchpad, not committed) loaded every compiled `TextPattern` in `api` and the eight
feature modules and, for every example holding an old stat symbol:

- in raw channels (chat, mob, item, other keys) swapped the symbol for its glyph,
- in cleaned channels (`sidebar.`, `tab.`, `menu.`) removed it, as `CleanText` does,
- in raw channels also inserted the glyph between a number and a stat name (`+130 Magic Find` to
  `+130\uE01A Magic Find`),

and reported every variant the pattern no longer matches. It also listed every regex that contains an
old symbol, with or without glyph acceptance. Each hit was then checked against the recordings and the
reference mods. A text search covered `contains`, `equals`, `indexOf`, `case` and list literals.

## Counts

- Patterns probed: 996 (`api` and features except fishing and foraging).
- Patterns with an old stat symbol in their examples: 37. Regexes holding an old symbol: 50 (19 already
  accept the glyph, 31 hold symbols that did not change: ☠ deaths, ✦ pads and puzzles, ♨ Fire Sales,
  ☬ dragons, ❣ revives, ✯ Fallen Star and others).
- Already correct before this audit (the earlier per-module audits had added glyph acceptance): all but
  the fixes below.
- Fixed (regex changed): 8 patterns. New pattern: 1. Hidden game-text reads fixed: 3.
- Glyph or cleaned-form examples added: 14 patterns.
- UNVERIFIED to VERIFIED: `menu.tuning.tuning_line` (live line in the 2026-12-17 recording).
- Intentionally left alone: `sidebar.mining.cold` (SkyHanni says the sidebar keeps ❄, and a test
  requires the icon), `combat.damage_splash` (splashes in the recordings still use ✧ and ✯).

## Fixes

| Key / place | What was wrong | Reference | Change |
| --- | --- | --- | --- |
| `menu.tuning.stat_name` | required an icon before the stat name; live the icon is a glyph that menu cleaning removes, so Stats Tuning read nothing | Marc's recording: `\uE00D Strength 1,099.55` | icon optional; without one only the eight tunable stat names match (so buttons stay out) |
| `menu.tuning.stat_bonus` | required the trailing icon (`You have: 1,347 + 6 ✎`) | SkyHanni MaxwellApi.kt, recording | icon optional |
| `menu.tuning.tuning_line` | required the icon (`+34❁ Strength`); live `+50.1\uE001 Attack Speed` reaches us as `+50.1 Attack Speed` | recording 2026-12-17 | icon optional; VERIFIED |
| `TuningReading`, `TuningCard` | null icon would have crashed `TuningBook` saving (`writeUTF(null)`); glyph icons would draw as boxes in our font | none | icon defaults to ""; cards show the name alone for a missing or private-use icon |
| `mob.combat.vampire_steak` | only ❤; Rift name tags can end in U+E010 | SkyHanni BacteApi.kt REGEX-TEST (`800/1,000\uE010`) | `[❤\x{e010}]`, glyph example |
| `mob.diana.tag` | health heart only ❤ or ♥ | SkyHanni MobFilter.kt (boss tags with U+E010) | accepts U+E010, glyph example |
| `sidebar.mining.raid_kills` | required ☠ after the kills; a glyph there would be cleaned away | SkyHanni ScoreboardPattern.kt | ☠ optional, cleaned example |
| `item.combat.stack_bonus` | worn and total limited to 0-4 and 1-4; live sets have 2, 5 and 8 pieces (`Arachne's Faithful (0/8)`, `Static Charge (0/5)`) | recording 2026-12-17 | `[0-9]/[1-9]` |
| `item.combat.stack_decay` | needed the whole sentence on one line; live lore wraps it and starts the line with the stack name (`ᝐ Dominus. Lose 1 stack after 10s of not`) | recording 2026-12-17 | tail optional, leading stack name allowed |
| `item.combat.stack_symbol_first` (new) | current lore names the stack `ᝐ Dominus.` instead of `Each Dominus ᝐ stack`, so armor stacks fell back to defaults | recording 2026-12-17 | new pattern; `StackSets` reads it and reads decay on its own (it shares the line) |
| `performance` `Exceptions.starred`, `DistancePlan`, `PerformanceLimits.ALWAYS_KEEP` | kept a name tag only for ✯; starred dungeon mobs now carry U+E01A | SBO DianaMobDetect.kt (`mf rework update changed the shuriken icon`) | U+E01A kept too |
| `item.mining.gem_name` examples | Amber and Topaz glyphs swapped (copied from SkyHanni) | recording | corrected |

Glyph examples added (the regex already accepted them): `chat.mining.metal_found`,
`chat.mining.corpse_reward`, `chat.mining.gem_pristine`, `chat.mining.chest_reward`,
`chat.mining.nucleus_reward`, `chat.combat.rune_drop`, `chat.combat.summoning_eye`,
`chat.mining.pet_drop`, `mining.sky_mall_kind`, `chat.mining.sky_mall_buff`; cleaned forms added:
`menu.mining.sky_mall_bullet`, `menu.island_beacon.stat`, the three tuning patterns.

## What domain still needs (for the domain worker or the lead)

The domain audit ran in parallel and reports (`domain.md`) that `MobReader` takes U+E010, action bar
patterns take the glyphs, the sidebar area is read from the line after the time, and lore mana cost
now accepts U+E003. Left over, seen in the recordings:

- Menu lore keeps double spaces where a glyph was (`Grants +8  Mana`, `  Strength 1,099.55`).
  `CleanText` could collapse them, or every lore pattern needs ` +`.
- The action bar shows `\uE067 <area>` when the area changes (325 lines); nothing reads it.
- The tab list now has weather glyphs after the timers (`Rain: in 29m \uE09A`); they are removed by
  cleaning, so only the text before them is reliable.

## Still UNVERIFIED (playtest steps)

- `menu.tuning.stat_name` and `menu.tuning.stat_bonus` without icon: open `/sbmenu` then Stats Tuning
  and check the Tuning card lists every stat with points and bonus.
- `item.combat.stack_symbol_first` and the new decay form: wear a full Crimson set and check the armor
  stack display says Dominus, 10 stacks, 10 s decay (not the 4 s default).
- `mob.combat.vampire_steak` with U+E010: Riftstalker Bloodfiend, get it into the steak phase.
- `mob.diana.tag` with U+E010: dig a Diana mob and check the Diana info card shows its health.

## Live risks unit tests cannot catch

- Channel: a pattern written for chat that is reused on menu lore sees the glyph removed, and the other
  way round. The key prefix is the only guide; `item.` patterns can be fed both ways.
- Our UI font has no Hypixel glyphs: any feature that copies game text into a HUD (icons, mob names)
  shows boxes unless it strips private-use characters first.
- Hypixel keeps moving symbols to glyphs (Cold, damage splashes, ☠ death lines may follow). Where a
  regex requires an old symbol in a cleaned channel, the line goes silent with no error.
- Name tags: health is ❤ on most mobs and U+E010 on some; patterns that require one form miss the other.
