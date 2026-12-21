# Domain reader audit, 2026-12-21

Second pass over `domain/`: chat, action bar, sidebar, tab list, profile, items and lore, pets, menus, mob name
tags, bite markers and command completion. The ground truth was the testkit live recordings (2026-12-14) and Marc's raw
recordings of 2026-12-14 and 2026-12-17. Every pattern was run against them. The raw recordings were not committed, and
every example taken from them has its player names and ids removed. Reference regexes were run against our examples,
and ours against every REGEX-TEST and test-file string the reference has.

## Counts

| | |
| --- | --- |
| Pattern fields in domain (all now carry a `Source: ...; LABEL` comment) | 106, plus the `MenuTypes.ALL` rows |
| OBSERVED confirmed in the named reference | about 70 |
| Fixed (regex or examples changed) | 24 |
| Relabelled | 9 Weirdos clauses (OBSERVED to UNVERIFIED), `chat.dungeon.weirdos.failed` (to OBSERVED, Odin) |
| UNVERIFIED to OBSERVED | `chat.keep.friend_request`, `chat.keep.guild_invite` (Skysoft, wording only) |
| Newly VERIFIED from live recordings | `actionbar.vitality`, `actionbar.skyblock_xp`, `chat.fold.separators`, `.travel`, `.presence`, `.lobby`, `.ads`, `.sky_mall`, `tab.pet.header` |
| New keys | `actionbar.ragnarock` (posts the new api event `RagnarockCast`), `item.lore.not_rarity` |
| Still UNVERIFIED | see below |
| Hidden game-text reads | none left in domain (the literals found are NBT keys, our own platform keys or user input) |

## Fixes

| Key | What was wrong | Reference | Change |
| --- | --- | --- | --- |
| `chat.channel.public` | Private-island ranks and the guest mark (`♫ [Buddy ツ] [MVP+] Name: hi`, `[✌] [Gamer]`) were not matched | SkyHanni PlayerChatManager.kt | Allows up to two island-rank brackets and an optional profile badge after the name |
| `chat.keep.guild_invite` | Missed the form `You have been invited to join X's guild!` | Skysoft ChatTabMessageRouter.kt | Any short text before `guild` |
| `chat.fold.lobby` | `spooked into` and `slid into` the lobby were not matched. A profile id in `You are playing on profile:` failed. `Request join for Hub (...)` was too strict | SkyHanni ChatFilter.kt | All three now match |
| `chat.fold.ability` | Decimal heals (`18.3 health`) were not matched, nor the pad with no destination or the Autopet ` (N)` count | Skyblocker HealFilterTest, TeleportPadFilterTest; SkyHanni PetStoragePatterns.kt | Added all three |
| `chat.keep.rare_drop`, `chat.fold.sky_mall`, `chat.fold.presence`, `chat.fold.sacks`, `chat.channel.guild` | Examples only | SkyHanni, Skyblocker, live | Added live and reference strings |
| `actionbar.skill_xp`, `actionbar.skyblock_xp`, `actionbar.vitality` | Examples only; vitality had synthetic examples | live, SkyHanni SkillApi.kt | Live strings (`138/138` + U+E028) |
| `item.lore.mana_cost` | Current lore ends with U+E003 (`Mana Cost: 20`+glyph), so it never matched | live recording | Optional ✎ or U+E003 |
| `item.lore.cooldown` | `Cooldown: 2s (per <glyph> Bloodfrenzy)` failed | live recording | Optional `(per ...)` |
| `item.lore.gem_slots` | `Gemstones: [✎] [⚔]` prefix | SkyHanni ItemUtilsTest.kt | Optional prefix |
| `item.rarity_line` (behaviour) | `ItemReader` stopped at the first non-rarity line from the bottom, so items in Auction House, shop and Bazaar menus had no rarity (rarity backgrounds, undercut, Magical Power, reforge advice) | SkyHanni ItemUtils.kt, Skyblocker ItemUtils.java | Scans the last 14 lines; `RARE CROP` excluded (new `item.lore.not_rarity`) |
| `chat.pet.autopet` | ` (N)` count after VIEW RULE | SkyHanni PetStoragePatterns.kt | Optional count |
| `menu.auctions_browser` | Search results title `Auctions: "term` was missing | SkyHanni AuctionHouseCopyUnderbidPrice.kt | Added |
| `menu.bestiary` | `Fishing ➜ Lava` pages fell through to `bazaar_item` | Skyblocker BestiaryLevelAdder.java | Added |
| `menu.contacts` | Only `Abiphone` / `Abiphone Flip+` were accepted | SkyHanni MagicalPowerDisplay.kt | Model names, but not `Repair`/`Shop` |
| `menu.npc_shop`, `menu.sack`, `menu.player_trade`, `menu.salvage` | Examples | SkyHanni ShiftClickNpcSell.kt, SackApi | Added |
| `mob.name` | The Livid intro label with two spaces slipped through as a mob | SkyHanni MobFilter.kt | Spaces and the glyph heart are tolerated in the exclusion |
| `world.fishing.bite_marker` | Grey two-digit stands (`36`, `72`) were read as countdowns | SkyHanni FishingHookDisplay.kt REGEX-FAIL | Needs decimals or one digit |
| `autocomplete.stored` | Indented ` Amount: 5,968` was not read | SkyHanni SackApi | Leading whitespace |
| `SkyblockCompletions` (scope) | Compared catalogue island ids with the Mod API mode, so only hub/garden-style ids worked | | Compares through `Islands.id` |

`PatternCatalogTest` now accepts OBSERVED sources from Odin, Skysoft, feesh and Coleweight as well, not only
SkyHanni, Skyblocker and SBO. About 120 reference and live examples were added to
`domain/src/test/resources/reader-examples.tsv`.

## Still UNVERIFIED (playtest steps)

| Key | Feature | Step |
| --- | --- | --- |
| `chat.keep.trade_request` | chat keep | Send a `/trade` to a friend and receive one |
| `chat.keep.warning` | chat keep | Fill your inventory, and watch for a server restart notice |
| `chat.dungeon.weirdos.clause.*` | Three Weirdos | Run a dungeon with the Three Weirdos room and note each NPC's full sentence |
| `pet.rarity` | pets | `/pets`: hover a pet and see whether a lore line reads like `LEGENDARY PET` |
| `autocomplete.warp`, `autocomplete.lock` | warp hints | Open `/warp` and hover a locked and an unlocked destination |
| `autocomplete.control` | `/call` hints | Open the Abiphone contacts and note the control item names |
| `menu.contacts` model titles | contacts | Right-click an Abiphone and note the menu title |
| `menu.salvage_button` | protection | Open `/salvage` and note the button's name |
| `menu.protection_excluded` | protection | Live recording already contains it (coverage report): the next pass can mark it verified |
| `menu.player_trade` "Trading with", `menu.visitor_offer_button` "Decline Offer" | trade, visitors | Open a player trade and a Garden visitor |

## Live risks unit tests can't catch

- `CleanText` drops private-use glyphs for the sidebar, tab list, menu titles and menu lore (`MenuState`). Tooltip
  lore, chat, the action bar and name tags keep them. Cleaned menu lore leaves double spaces (`Grants +8  Mana`), and
  gem slots become `[]`, which `item.lore.gem_slots` does not match in that path.
- `ItemReader` uses `.compiled()` for `item.rarity_line`, `item.pet_level` and `item.lore.not_rarity`, so data-repo
  overrides never reach them. The fix would need a signature change through platform ItemBridge.
- `item.name_stars` cannot count Crimson stars 6 to 10 from plain text; use `upgrade_level`.
- `menu.bazaar_item` (`X ➜ Y`) still catches other two-level titles (`The End ➜ Zealot`, `Guide ➜ ...`).
- `mob.name` keeps the Corrupted, Runic and attribute prefixes inside `name`.
- `actionbar.ragnarock` is matched per segment. If Hypixel puts the words inside another segment, the 32-character
  margins may not be enough.
- `chat.dungeon.weirdos.solved`/`.failed` take a bare `\w+` player; SkyHanni's `(.*)` hints that a rank may come first.
  This is in api WeirdoPatterns, which the dungeons area owns.
- `menu.chocolate_factory`, `.effects`, `.sack`, `.quiver`, `.your_bags`, `.craft_item`, `.crop_milestones` and
  `chat.sacks.summary` appear in the live recordings (coverage report). MenuTypes registers menus with its own
  confidence, so their promotion to VERIFIED is left to the lead.

## Shared files touched outside domain

- `api/.../skyblock/RagnarockCast.java`: a new experimental event that combat can subscribe to.
- `docs/game-state.md`: only the confidence rows that `GameStateDocTest` requires for the relabels and new keys.
