# Missing parity jobs

22 December 2026 · SBU `fbcc8878e` · [Manager backlog](../parity.md)

**97 distinct candidates** across 17 areas, including **63 options** inside existing or scheduled features. 16 are high value. The [first ten](#first-ten) prioritize mistakes a player can avoid, then time saved. Starlyn contest messages and the Fusion Machine and tree sound mutes already assigned to `forage-contest` are outside these totals.

| Snapshot | Key | Source files scanned | Excluded files¹ | Existing rows² | Of those marked done | Gap credits | Of those options |
| --- | --- | --- | --- | --- | --- | --- | --- |
| SkyHanni-9.8.0 | SH | 1542 | 55 | 351 | 338 | 70 | 43 |
| Skyblocker-main | SB | 902 | 12 | 276 | 263 | 4 | 4 |
| SBO-dev | SBO | 403 | 15 | 61 | 55 | 2 | 2 |
| odin | Odin | 249 | 5 | 29 | 21 | 4 | 4 |
| skyocean | SO | 516 | 15 | 33 | 29 | 4 | 3 |
| skysoft | SS | 1034 | 10 | 45 | 36 | 8 | 6 |
| feesh | Feesh | 269 | 6 | 20 | 18 | 8 | 3 |
| coleweight | CW | 84 | 8 | 20 | 13 | 3 | 2 |

¹ The source scan covered 4,999 Java, Kotlin and JavaScript files with test directories omitted. SH includes 1,009 feature and 533 configuration files with 3,142 `@ConfigOption` annotations. SB covers skyblock and config packages. The other snapshots include support files. Exclusions count whole files set aside in the first pass. Mixed files also contain excluded switches.

² Existing rows are the 619 backlog entries grouped by the mods credited in their source column, including blocked and skipped work. “Done” is the manager’s state for the parent row. Each contributing mod gets credit for a shared gap. These columns measure different things and should not be added together.

**Coverage limit.** This is a file inventory and a reviewed shortlist. The scan did not yield an individual have, row or gap verdict for every switch. The 126 whole-file exclusions are a lower bound. No live server behaviour or reference data was tested.

<details><summary>Checks, matches and exclusions</summary>

For each proposed job I compared the behaviour with the parent feature and then checked for another implementation using its inputs or output, including catalogue keys, event subscriptions, menu names, item fields, sound IDs and particle types. A row covers only the behaviour it describes. For example, a claim ledger and a chat filter do different jobs.

Examples of existing coverage use SBU feature or setting IDs for **have** and backlog IDs for **row**.

- **SH** already has counterparts in `combat.deployables.remind`, `dungeons.teammates.low_alert`, `dungeons.invincibility.item_bar`, `performance.clutter` for XP orbs and `foraging.shards` for hunting income. Tia and Bingo already have `nav-tia` and `event-bingo`.
- **SB** post-dungeon arrow checks run through `everyday.quiver` on `dungeon.run_finished`. The TIMBER notification is in `foraging.tree_progress` and unclaimed raffle prizes in `everyday.raffle.prizes`. Storage and room previews already have `item-storage` and `dungeon-room-preview`.
- **SBO** crown income is switchable in `world.diana_loot.crown_coins_profit`. `world.diana_sphinx` includes a chat filter. Clips and party checks have `qol-clips` and `qol-party-check`.
- **Odin** mask recovery and inventory cooldown marks are in `dungeons.invincibility`. Party finder and terminal timings have `dungeon-party` and `dungeon-term-times`.
- **SO** perk affordability alerts already exist for the Forest in `foraging.hotf.afford_alert`. The separate Mountain calculation lacks a watched-perk alert. Stereo Pants are covered by `performance.stereo`.
- **SS** lobby crowd changes map to `world.diana_lobby` and thrown-axe cleanup to `forage-axe-clean`.
- **Feesh** hotspot perk filters are in `fishing.hotspots.wanted`, bait-sack state in `fishing.ready_check` and Salt expiry in `everyday.effects`.
- **CW** repeat lobbies map to `everyday.server_history`, alignment to `combat.cells_alignment` and the M3 reminder to `combat.fire_freeze`.

Excluded file counts cover SH achievements, developer settings, chroma, party commands and auto-join. SB excludes debug and config plumbing, automatic actions and author-hosted services. SBO excludes achievements, debug, themes, migrations, party automation, socket and fast teleport. Odin excludes theme, developer, socket and sprint files. SO excludes data generation, debug and config patches. SS excludes sprint, migrations, party commands and chroma. Feesh excludes party commands and migrations. CW excludes hosted alloy and ranking services, grief tracking, automation and hidden-object markers. Screen styling, progression, automated input and through-wall or hidden information were also dropped inside mixed features.

</details>

## Reading the tables

**Option** means the narrow behaviour is missing. The last column gives the main dependency. “Nothing” means no special prerequisite surfaced. “New API” flags a likely capture or rendering change. “Data we may not copy” calls for independent sourcing. “Marc” means settle the input boundary before implementing a local guard. None of these jobs should send an action, reveal hidden objects or draw through walls.

Source names are file stems in the snapshots above. “Same” points to the named feature file in that row. Keys can be pattern identifiers, literal checks or local keys under a pattern group. A non-text signal is identified directly. Use the original reader and its examples before registering any game text.

## Everyday/HUD

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `hud-exp-sharing` | Track which shared pets are earning XP, including slots disabled when the extra-slot perk lapses. | SH PetStorageExpShare, CurrentPetDisplay + SS PetStorageExpSharing, PetExpShareTooltip | PetStorageExpShare EXP_SHARING_INVENTORY_NAME, empty-slot literal and pet UUID | `everyday.pet` reports the active pet | high | M | new API |
| `hud-clock-boost` | Show which Enchanted Clock boosts are available and remind when each cooldown expires, including forge and pet training. | SH EnchantedClockHelper | Same misc.eclock inventory.name, chat.boostused, boost.status, boost.cooldown | nothing | high | M | a recording |
| `hud-custom-profit` | Define a personal profit tracker with an item list, a price source per item and island or area limits. Reuse SBU’s pickup and sack reconciliation. | SS CustomProfitTrackerConfig, ProfitTracker | none directly, area context and inventory changes | `everyday.pickup_log` lists gains without per-area baskets | high | L | nothing |
| `hud-city-project` | List missing contribution materials and remind once when another contribution becomes available. | SH CityProjectFeatures | Same fame.projects.contribute, completed and component button literal | nothing | med | M | a recording |
| `hud-pet-level-ping` | **Option** · Announce intermediate level gains, with a minimum level filter to avoid spam. | Feesh PetLevelUpAlert | PetLevelUpPublisher PATTERN | `items.pet_leveling` handles max level | low | S | nothing |
| `hud-chicken` | **Option** · Time the five-second Chicken Head cooldown from an observed egg and optionally hide its chat line. | SH ChickenHeadTimer | Same egg-laid literal and CHICKEN_HEAD equipment | `everyday.cooldowns` lacks an egg trigger | low | S | nothing |
| `hud-in-water` | Show Stranded players whether their body is in water, independent of the bobber. | SH InWaterDisplay | none, local player water flag | nothing | low | S | new API |

## Chat

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `chat-stash-summary` | **Option** · Collapse repeated stash warnings by type and amount, allow a threshold and reset suppression on world change. | SH StashCompact | Same stash.compact material.count, differing.materials.count, pickup.stash, generic | `everyday.chat_filter` lacks stash state | high | M | nothing |
| `chat-jacob-claim` | **Option** · Turn the contest payout block into a single line with medal, tickets, books, bits and overclockers. | SH CompactJacobClaim | Same opening.colorless, contest.specific, rewards.colorless, medals.colorless, tickets.colorless, book.colorless, bits.colorless, overclocker | `garden.contest_rewards` tracks claims | med | S | nothing |
| `chat-burrow-noise` | **Option** · Independently mute repeated spade hints, obstruction and no-target messages while retaining useful loot. | SBO MessageHider | Same SpadeMessage.ARROW_HINT, BLOCKS_IN_WAY and no-burrow rule | `everyday.chat_filter` covers generic cooldowns | med | S | nothing |
| `chat-experiment-payout` | **Option** · Collapse the actual multi-line experiment reward burst into one summary after a claim, leaving unrelated chat alone. | SH CompactExperimentRewards | Same inventories, message and drop | `items.experiment_profit.claim_summary` adds a report | med | S | nothing |
| `chat-rabbit-summary` | **Option** · Combine rabbit finds into a receipt, including duplicate chocolate and multi-egg Hitman claims. | SH HoppityEggsCompactChat | HoppityEggsManager egg.found, egg.found.hitman, rabbit.found.new, rabbit.duplicate and Claim All title in HoppityEggsCompactChat | `everyday.hoppity_collection` counts finds | med | S | nothing |
| `chat-powder-loot` | **Option** · Separately suppress common powder chest rewards, individual gems and tool warnings while keeping rare finds. | SH PowderMiningChatFilter | Same reward.powder, reward.gemstone, reward.goblineggs, reward.essence, warning.breakingpower | `everyday.chat_filter` has no powder category | med | M | nothing |
| `chat-nucleus` | **Option** · Shorten crystal collection, placement and component hand-ins while retaining completion and missing counts. | SH CrystalNucleusChatFilter | Same crystal.collected.count, crystal.placed, precursor.submitted, component.list, run.completed | `everyday.chat_compact` lacks run messages | med | M | nothing |
| `chat-arachne` | **Option** · Suppress summon and fight chatter outside Arachne’s Sanctuary. Keep it visible inside. | SH ArachneChatMessageHider | Same calling, crystal, spawn, venom | `combat.arachne.compact_venom` shortens one attack | low | S | nothing |
| `chat-radio` | **Option** · Filter Blazetekk radio strength, loss and interference chatter. | SO BlazetekkHider | Same messages literal set | `everyday.chat_filter` lacks radio | low | S | nothing |
| `chat-viewstash` | **Option** · Complete the two stash type arguments when typing the view command. | SB ViewstashAutocomplete + SH StashCompact | none, command arguments in both files | nothing | low | S | nothing |

## Items & inventory

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `item-guardian-check` | **Option** · Warn on opening the experiment table without a Guardian. Recheck briefly for a delayed pet switch. | SH GuardianReminder | Same table title, ExperimentationTableApi guardianPetNamePattern | `items.experiment_profit` counts Guardian rewards | high | S | nothing |
| `item-island-chests` | **Option** · Remember contents and positions of personally opened island chests. Join double halves and invalidate changed blocks. Show last-seen time on search results. | SO ChestTracker | Same container.chest translation prefix and Minion Chest check | `items.storage_preview` covers portable storage | high | L | new API |
| `item-pet-gear` | **Option** · Add a slot label for the held pet item, so identical pets can be distinguished before hovering. | SH PetItemDisplay | none, held item in pet data | `items.slot_text` has pet level | med | S | nothing |
| `item-calendar-time` | **Option** · Convert a hovered event countdown or calendar day into local date and time. | SB DateCalculatorTooltip | Same TIMER_PATTERN, Events title and Calendar.PATTERN | `everyday.event_timers` handles reminders | med | S | nothing |
| `item-pocket-sacks` | **Option** · Put the number of Pocket Sack upgrades on each sack slot. | SH PocketSackInASackDisplay | SkyBlockItemModifierUtils sack_pss data, no text | `items.slot_text` lacks expansion count | med | S | nothing |
| `item-pet-active` | **Option** · Mark the equipped pet by UUID in the pet menu, even among identical pets. | SH HighlightCurrentPet + SS ActivePetHighlighter | PetStoragePatterns mainPetMenuNamePattern and petMenuPetStackNamePattern, owned UUID | `everyday.pet` tracks identity and level | med | M | new API |
| `item-enchant-duplicates` | **Option** · Remove a vanilla enchantment line from a tooltip only when the matching line also appears in server lore. | SS DuplicateEnchantmentTooltipFix | none, vanilla enchantment components compared with lore | `items.enchant_lore` rewrites server lore | med | M | new API |
| `item-fish-upgrade` | **Option** · Flag rarity-upgraded fishing drops in their slots. Avoid claiming how the upgrade happened. | Feesh AutoRecombFlag | Same fishing-item checks and rarity_upgrades data | `items.slot_text` lacks this marker | low | S | nothing |
| `item-harp-lanes` | Number the harp lanes during songs and suppress distracting note tooltips. Keep input manual. | SH HarpFeatures | Same harp.inventory and harp.menu | `items.gui_scale` covers scale | low | S | nothing |
| `item-brewing-labels` | **Option** · Label the Brewing Stand input, active progress and output using their slot names, skipping idle instructions. | SH BrewingStandOverlay | Same Brewing Stand title and progress name guard | `items.slot_text` lacks brewing | low | S | nothing |
| `item-shortbow-overlay` | **Option** · Suppress the vanilla cooldown overlay on instant-shot shortbows only. | SS ShortbowCooldownHider | Same SHORTBOW_LORE_MARKER | `items.cooldown_slots` adds timers | low | S | new API |
| `item-stranded-npcs` | Mark NPCs that can be placed on a Stranded island. Exclude those with a location already set. | SH HighlightPlaceableNpcs | Same Island NPCs title and stranded.highlightplacement location, clicktoset and clicktospawn | nothing | low | S | nothing |
| `item-coop-collections` | Remember former members from the historic roster and optionally omit their contributions from the collection tooltip. | SH HideExCoopMembers | Same inventory.historic and CollectionApi collectionInventoryPattern | nothing | low | M | a recording |

## Prices & bazaar/AH

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `price-npc-limit` | Track observed NPC sale proceeds per reset day. Label partial days and distinguish shop sales from Bazaar fills. | SH NpcDayLimitTracker | Same misc.npcdaylimit.sold | `items.npc_shop` prices purchases, `items.bazaar_limit` tracks Bazaar | high | M | a recording |
| `price-coral-fish` | List missing fish in the Coral collection menu by lowest purchase price, separating unavailable quotes. | SH CoralFishHelper | Same misc.coral.fish inventory, name.colorless, shown | nothing | low | M | a recording |

## Slayers

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `slayer-gummy` | **Option** · Warn when a slayer weapon calls for Smoldering Polarization in the Tomb or Wasteland, or with Habanero Tactics equipped. | SH GummyWarning | Same slayer.gummy.smoldering-area and NonGodPotEffectDisplay SMOLDERING status | `combat.slayer_wrong` checks area, `everyday.effects` tracks durations | med | S | nothing |

## Combat & mobs

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `combat-enderman-audio` | **Option** · Mute ambient, stare, hurt, scream and death sounds in the End independently of active slayer quests. | SB MuteEndermenSounds | none, ENDERMAN sound events | `combat.slayer_cleanup` targets active slayers | med | S | nothing |
| `combat-party-outline` | **Option** · Outline visible members of the current party outside dungeons without manually tagging each player. | SH PartyMemberOutlines | none directly, PartyApi roster and visible player identities | `combat.player_tags` stores manual choices | med | M | nothing |
| `combat-brood-tags` | **Option** · Suppress only Brood name tags while keeping the Arachne boss and Keeper labels. | SH ArachneMinisNametagHider | Same Brood name literal | `combat.arachne.outline_brood` marks enemies | low | S | nothing |

## Fishing

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `fish-air` | Alert once as breath runs low in Moonglade Marsh or Torrhus Canyon. Rearm after surfacing. | Feesh OutOfAirAlert | none, current and maximum air | `everyday.extra_stats` tracks SkyBlock stats | high | M | new API |
| `fish-chum-pickup` | Alert when the server retrieves the chum bucket so the player knows to place another. | Feesh ChumBucketAutoPickupAlert | Same CHUM_BUCKET_PICKED_UP_MESSAGE | `fishing.clutter` controls bucket visibility | med | S | nothing |
| `fish-banshee` | **Option** · Silence only the Banshee pitches of entity.ghast.ambient while fishing. | SH MuteBanshee | none, bansheePitches | `fishing.mute` covers Jade Dragon, gifts and Dolphin | med | S | a recording |
| `fish-light-change` | Notify at the morning and evening transitions, optionally only in a fishing area after a recent cast. | Feesh DayNightStartedAlert | Same TIME_LINE_REGEX, DAY_PREFIX, NIGHT_PREFIX | nothing | med | S | nothing |
| `fish-flay-effects` | **Option** · Filter nearby Flay and Whip dust trails by colour, speed and count without suppressing other dust signals. | SH FlamingFlayHider | none, DUST and ParticleType.check | `performance.particles` controls general dust | med | M | a recording |
| `fish-tadgang` | **Option** · Hide level-one Tadgang name tags in the Marsh without hiding other creatures or higher levels. | Feesh HideTadgangNametags | Same level literal and SeaCreatureNames.TADGANG | `fishing.clutter` lacks this tag filter | low | S | a recording |
| `fish-worm-catch` | Notify once per nearby Worm the Fish item while holding the Dirt Rod. Do not assert ownership. | Feesh WormTheFishCaughtAlert | Same WORM_THE_FISH_NAME | nothing | low | S | a recording |

## Mining

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `mine-chest-audio` | **Option** · Mute discovery and opening separately. Gate level-up, chest-open and XP sounds by pitch, volume and a short time window. | SH PowderChestTimer | none, onPlaySound sound checks | `mining.treasure_chests` shows chest timers | high | S | a recording |
| `mine-perk-reminder` | **Option** · Pin a desired HotM upgrade per powder type and alert when the balance first covers its next level. | SO HotmHelper | Same Level and insufficient-powder tooltip tests, HotmAPI perk levels | `mining.hotm_cost` shows affordability | high | M | nothing |
| `mine-heat-audio` | Silence wolf panting only at high heat deep in the Hollows, matching pitch and volume. | SH HighHeatSound | MiningApi heatPattern | nothing | med | S | a recording |
| `mine-detector-audio` | **Option** · Mute the harp pings while actively using the Mines of Divan detector. | SH MetalDetectorMute + CW metalDetectorSolver | none, held detector and block.note_block.harp | `mining.metal` solves distance | med | S | a recording |
| `mine-donor-audio` | **Option** · Stop Organ Donor harp pings only once all corpses are accounted for. Reset on world change. | SH MuteOrganDonor | none directly, CorpseFoundEvent and block.note_block.harp | `mining.mineshaft_marks` tracks corpses | med | S | a recording |
| `mine-pristine-sizes` | **Option** · Sound on chosen proc sizes or large multiples, adjusted for Mining Fiesta. | CW procLow | Same anonymous PRISTINE chat criterion | `mining.gem_profit.pristine_min` is a lower bound | low | S | nothing |
| `mine-fossil-tooltip` | **Option** · Hide dirt tooltips in the Excavator while keeping meaningful tiles readable. Allow hiding all board tooltips separately. | SH ExcavatorTooltipHider | Same excavator.dirt.name | nothing | low | S | nothing |

## Foraging & hunting

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `forage-tree-gifts` | **Option** · Track Tree Gift contribution and loot, separating bonus drops and compacting duplicate lines. Count rewards once across hover and chat. | SH ForagingTrackerLegacy + SS ProfitDropMessages | ForagingTrackerLegacy header, contribution-percentage, rewards-gained, hover-reward, bonus-gift.reward and bonus-gift.enchanted-book. ProfitDropMessages FORAGING_BONUS_GIFT_PATTERN | `foraging.tree_progress` uses the header to confirm a fell | high | M | a recording |
| `forage-frog-mask` | Display today’s Frog Mask region and warn at a limited rate when chopping in the wrong part of the Park. | SH FrogMaskFeatures | Same misc.frogmask.description.active | nothing | med | S | nothing |
| `hunt-local-species` | **Option** · Identify visible Shellwise and Coralot in the Marsh and blue variant parrots as Blue Jays in the Canyon. | SB GalateaGlowAdder, TorrhusCanyonGlowAdder | none, turtle, axolotl and parrot variant | `foraging.critters` covers other species | med | M | new API |
| `forage-treecap` | Estimate Treecapitator cooldown from log breaks and Monkey level. Verify modern cooldowns before using this old mechanic. | CW treecapTimer | Same Autopet chat criterion and log break | `everyday.cooldowns` reads ability signals | low | M | a recording |

## Garden & farming

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `farm-visitor-guard` | **Option** · Offer a bypassable local warning that stops an accidental refusal of a rare or first visitor, or acceptance above a chosen loss. Never click on behalf of the player. | SH VisitorRewardWarning | VisitorApi visitorNamePattern and VisitorRewardWarning accept/refuse slots, GardenVisitorTooltip copperPattern | `garden.visitor_world.refuse_tint` only changes the warning, `garden.visitor_value` prices the offer | high | M | Marc |
| `farm-income-sources` | **Option** · Include optional Bountiful coins, Mooshroom Cow mushrooms, seeds and rare crops in hourly comparisons. Show the components to avoid counting them twice. | SH CropMoneyDisplay, MoneyPerHourConfig | CropMoneyDisplay crop rates and tool state, no new text directly | `garden.farming` prices the primary crop | high | M | a recording |
| `farm-stereo` | Show which disc is playing and its pest and crop. Mark the active disc in the selection menu. | SH StereoHarmonyDisplay, StereoHarmonyDiscReplacer | PestApi stereo.inventory, stereo.playing and stereo.playing.item | nothing | med | S | nothing |
| `farm-mantid` | **Option** · Show the active Mantid bonus and group pest-kill stacks due to expire together over the next ten minutes. | SH MantidKillDisplay | PestApi chat.pest-death and armor reforge data | `garden.fortune` lacks Mantid expiry | med | S | nothing |
| `farm-vacuum-audio` | **Option** · Mute the wither shooting sound while vacuuming pests, preserving combat audio elsewhere. | SH PestApi | none, entity.wither.shoot | `garden.vacuum` tracks bag contents | med | S | a recording |
| `farm-season-perk` | Display the Atmospheric Filter perk for the current season, optionally off the Garden. | SH AtmosphericFilterDisplay | none, AtmosphericFilterDisplay season.getPerk and date | nothing | med | S | data we may not copy |
| `farm-kernel-value` | **Option** · Value Kernels through the chosen redeemable item and account for the discounted cost and rounding. | SS FarmingKernelProfit | none, FarmingKernelProfitItem exchange costs and market prices | `garden.shops` lacks Kernel conversion | med | S | data we may not copy |
| `farm-tool-level` | Show held hoe XP, overclock requirement and overflow capsule progress per tool. | SH HoeLevelDisplay | Same hoe.levels.levelup-nocolor plus tool data | nothing | med | M | a recording |
| `farm-garden-xp` | Track Garden level, XP remaining and overflow from menu progress and visitor gains, independently of Farming XP. | SH GardenLevelDisplay | Same garden.level inventory.nextxp, inventory.name, inventory.levelprogress, inventory.max.new, inventory.overflow and chat.increase | nothing | med | M | nothing |
| `farm-replant-cost` | **Option** · Subtract Replenish planting costs only alongside the matched positive harvest, including crops that consume a different item. | SS ProfitReplenishCosts, ProfitTracker | none, broken block and inventory deltas | `garden.farming` calculates gross income | med | M | a recording |
| `farm-tool-audio` | Mute only the portal-travel pitch used when a hoe levels up. | SH MuteHoeLevelUp | none, block.portal.travel with pitch test | nothing | low | S | a recording |

## Dungeons

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `dungeon-meter` | Identify floors with no RNG drop chosen and mark the selected reward when opening a floor. | SH RngMeterInventory | Same rngmeterinventory.floor.name, Catacombs title, unset and selected lore literals | `combat.slayer` handles slayers only | high | M | nothing |
| `dungeon-draft` | **Option** · After a failed puzzle or quiz, show whether the player has an Architect’s First Draft in sacks. | SH DungeonArchitectFeatures | Same dungeon.architectsdraft puzzle.fail.normal and puzzle.fail.quiz | `dungeons.puzzle_status` tracks failure | med | S | nothing |
| `dungeon-claimed` | **Option** · Let players suppress already opened entries in chest results, accounting separately for second openings with a key. | Odin Croesus | Same croesusScreenRegex, chestStatusRegex and chestOpenedRegex | `dungeons.croesus` tracks counts | med | S | nothing |
| `dungeon-term-audio` | **Option** · Use different sounds for a successful terminal click and a completed terminal. Preserve gate and core notifications. | Odin TerminalSounds | Same gateRegex and coreRegex, NOTE_BLOCK_PLING pitch and volume | `dungeons.terminal_hud` tracks completion | med | M | a recording |
| `dungeon-mage-beam` | **Option** · Recognize visible Mage Beam trails by tick and direction and suppress their firework particles selectively. | Odin MageBeam | none, FIREWORK particle samples | `performance.particles` filters generic effects | low | M | a recording |

## Kuudra & Crimson Isle

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `kuudra-salvage` | **Option** · Compare selling Kuudra gear with salvaging it for Crimson Essence, including the pet and Lava Leech bonuses. Keep the two valuations separate. | Odin Vesuvius | Same chestRegex, salvageItemsRegex and previewEssenceRegex | `combat.kuudra_profit` prices direct essence drops | high | M | a recording |
| `crimson-magma-phase` | Show Magma Boss stage, damage soaked and reforming state using visible sidebar changes. | SH ScoreboardEventMagmaBoss | ScoreboardPattern magmaBossPattern, damageSoakedPattern, killMagmasPattern and reformingPattern | `combat.crimson_minibosses` tracks respawn | med | M | a recording |

## Rift

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `rift-agaricus` | Time the targeted Agaricus mushroom’s colour changes with the Rift farming tool held and cue the harvest window. | SH RiftAgaricusCap | none, brown and red mushroom blocks and RiftApi.farmingTool | nothing | med | S | a recording |
| `rift-splatter` | Make the brief Stillgore Splatter heart burst easier to see at its observed position. Expire it immediately after the burst. | SH SplatterHearts | none, HEART count three and zero speed | nothing | low | S | a recording |
| `rift-horsezooka` | Hide horse models in the Rift while holding a Horsezooka and restore them on swap. | SH RiftHorsezookaHider | none, HORSEZOOKA and horse entity type | nothing | low | S | new API |

## Events (Diana/mythological, Jerry, Spooky, etc.)

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `diana-spade-reminder` | **Option** · After finishing a chain, prompt for another spade use only when no known burrow or guess is within the chosen distance. | SBO BurrowDetector, Spade | BurrowDetector anonymous chain-finished handler, Spade.chainEndTitleDistance | `world.diana_burrows` offers cast positioning and failure advice | med | S | nothing |
| `hoppity-egg-audio` | **Option** · Mute the meal egg jingle or restore the eating cue around the egg menu only. | SH HoppityMuteEggSounds | HoppityRabbitTheFishChecker mealEggInventoryPattern, HoppityMuteEggSounds isEggSound | `world.hoppity_eggs` tracks meal eggs | med | S | a recording |
| `hoppity-rabbit-pet` | **Option** · When the player uses an Egglocator, warn if a Mythic Rabbit is missing. Rate-limit repeated checks. | SH HoppityEggLocator, MythicRabbitPetWarning | none directly, EGGLOCATOR use and CurrentPetApi identity | `world.hoppity_eggs` tracks egg timing | med | S | a recording |
| `hoppity-call` | **Option** · Alert during the short Hoppity Abiphone call window and stop on pickup or a world change. | SH HoppityCallWarning | Same hoppity.call.init.colorless and hoppity.call.pickup.colorless | `everyday.hoppity_collection` tracks the hunt | med | S | nothing |
| `hoppity-fish-check` | **Option** · Flag Rabbit the Fish in a meal egg before the player continues to the factory. Keep the warning advisory. | SH HoppityRabbitTheFishChecker | Same inventory.mealegg.name, item.rabbitthefish and inventory.mealegg.continue | `world.hoppity_eggs` tracks unclaimed meals | med | S | nothing |
| `hoppity-stray-timer` | **Option** · Show the 30-second factory wait after a qualifying find. Reset on close and clear on a stray or island change. | SH CFStrayTimer | Same factory title and HoppityEggsManager egg.found, egg.found.hitman and hoppity.visitor.accepted | `items.hoppity_rabbits` warns once visible | med | S | a recording |
| `hoppity-stray-close` | **Option** · Give a local confirmation before closing the factory with a visible stray rabbit. Allow immediate bypass. | SH CFStrayWarning | CFDataLoader clickMeRabbitPattern and clickMeGoldenRabbitPattern, CFApi caughtRabbitPattern | `items.hoppity_rabbits` warns on appearance | med | M | Marc |
| `event-treat-prices` | Rank shop exchanges by resale value per Fishy Treat after other costs. | SH FishyTreatProfit | Same inventoryNamePattern and trade lore check | nothing | low | S | a recording |
| `event-zoo-pet` | **Option** · Add the expected Traveling Zoo pet to the calendar using year and season. Verify the rotation independently. | SH TravelingZooPetInCalendar | CalendarApi calendarSeasonPattern and eventLinePattern | `everyday.event_timers` covers event timing | low | S | data we may not copy |
| `event-witch-stew` | List ingredients still needed for uneaten stews and compare with sack counts. | SH StewHelper | Same event.year-of-the-witch stew-item and stew-inventory | nothing | low | M | a recording |
| `event-beach-ball` | Track normal and giant ball scores and Fishy Treat yields. Show a landing hint for a visible normal ball. | SH BeachBallTracker, BeachBallCatchHelper | BeachBallTracker result.normal, result.giant and start | nothing | low | M | a recording |
| `event-cake-soul` | **Option** · Track island cake consumption and souls from visible counters across visits, with an alert for another player’s soul find. | SH CakeCounterFeatures | Same placed.colorless, removed.colorless, cakeseaten.colorless, soulsfound.colorless and misc.cakesoul.found.colorless | `everyday.cakes` tracks New Year Cake years | low | M | a recording |
| `hoppity-warp-count` | **Option** · Show egg locations collected per island on Fast Travel entries and hide completed islands. Use independently surveyed locations. | SH WarpMenuUniques | Same Fast Travel title and inventory.warpmenu.island.name | `world.hoppity_eggs` tracks locations | low | M | data we may not copy |

## Waypoints & navigation

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `nav-deep-caverns` | **Option** · Guide the next descent from the Gunpowder Mines when a lift destination is locked. Survey the route independently. | SH DeepCavernsGuide | Same features.mining.deepcavernsguide.notunlocked | `world.areas` lacks that unlock route | med | M | data we may not copy |
| `nav-carrolyn` | **Option** · Offer local directions to Carrolyn when hovering an item with her delivery instructions. | SH CarrolynHelper | Same garden.carrolyn.lore | `world.areas` provides general directions | low | S | a recording |

## Misc QoL

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `qol-hub-occupancy` | Mark crowded and quiet Hub Selector entries by current players versus capacity, with adjustable cutoffs. | SH HubSelectorCapacityHighlight | Same inventory.hubselector title and lobby.players | nothing | high | S | nothing |
| `qol-piggy-repair` | After a Piggy Bank cracks or breaks, show a repair reminder with the required pork. Do not send a command. | SH GFSPiggyBank + SO PiggyBankRepairHelper | GFSPiggyBank misc.piggybank.cracked and broke, PiggyBankRepairHelper regex | nothing | med | S | nothing |
| `qol-last-minion` | **Option** · Briefly mark the last opened minion to avoid checking it twice when working through a row. | SH MinionFeatures | Same minion.title and clicked entity position | `items.minion_helper` handles the menu | med | M | new API |
| `qol-drop-outline` | **Option** · Outline visible dropped items by rarity, respecting any existing server glow and occlusion. | SH GlowingDroppedItems | none, item rarity and existing glow | `performance.drop_size` changes scale | med | M | new API |
| `qol-fruit-bowl` | Track remaining Fruit Bowl profile names and duplicate encounters using held-item lore and chat. | SH FruitBowlFeatures | Same misc.fruit-bowl chat-message.clicked-player, duplicate, found-missing, found-all and item-lore.missing-name-line | nothing | low | M | nothing |
| `qol-dice-ledger` | Record actual costs and payouts for both Archfiend Dice tiers with session and total net results. | Feesh ArchfiendDiceProfitTracker | Same ARCHFIEND_DICE_ROLL_MESSAGE and HIGH_CLASS_ARCHFIEND_DICE_ROLL_MESSAGE | nothing | low | M | a recording |

## Performance

| Suggested ID | What it does | Mod and file | Game text or other signal | What we have today | Value | Effort | Needs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `perf-lesser-orb` | **Option** · Hide the obstructing Lesser Orb model only when its visible held skull matches a separately verified texture. | SH LesserOrbHider | none, LESSER_TEXTURE and held skull | `performance.clutter` has no specific orb rule | low | M | data we may not copy |

## First ten

1. `item-guardian-check` — A two-second recheck can save a daily experiment on the wrong pet.
2. `price-npc-limit` — A reset-aware tally gives routine sellers time to stop before a sale fails. Start with a sale recording.
3. `mine-perk-reminder` — The next-level cost calculation already exists, so miners can stop reopening HotM after every powder gain.
4. `chat-stash-summary` — Keep the changed count visible without repeating a wall of text on each transfer.
5. `qol-hub-occupancy` — A small menu reader saves repeated lobby changes when choosing a quiet Hub.
6. `dungeon-meter` — A visible empty selection can prevent several runs with the wrong meter setup.
7. `hud-clock-boost` — One cooldown model covers four recurring activities, including offline time.
8. `farm-income-sources` — An explicit breakdown makes crop comparisons useful to players with different tools and pets.
9. `kuudra-salvage` — The better disposal method can change whether opening a paid chest is worthwhile.
10. `fish-air` — A rearming warning helps players watching a bobber instead of their air bar. The API addition is small.
