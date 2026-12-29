# Shared domain readers

## Audit of 2026-12-17

The session registers 198 keys. Of those, 72 have replay evidence, 108 have reference evidence
and 18 need recordings. [Game state](game-state.md#pattern-catalogue) lists confidence and examples.
The table below names a supporting reader per key where available. A live replay takes
precedence over reference evidence. A match refers to the pattern, not
every spelling accepted by a composite rule. Existing fallbacks are retained.

The test factory checks each key with its built-in examples and the additional plain-text
[fixtures](../domain/src/test/resources/reader-examples.tsv). It checks evidence labels too.
The reference mods supply different parts of the coverage. For example, the same action-bar
reader now handles Skyblocker's healing suffix and SkyHanni's compact skill targets alongside
our recorded private-use glyphs. SBO's empty pet text clears the active pet, while an absent
widget leaves the last reading intact.

For missing evidence the last column names the step in the [playtest route](../domain/src/main/resources/skyblockultimate/playtest.json).
Record naturally occurring requests and outcomes. No sale, purchase or failed puzzle is required.
An unlevelled decorated boss label stays independent of a nearby player, so dungeon features
can edit the label without highlighting the player.
The standalone item decoder uses the declared expressions because it has no session catalogue.

| Key | Reference or replay | Result | Change or recording step |
| --- | --- | --- | --- |
| `sidebar.plain_title` | SBO World.kt | fixed | Catalogue normal title for mode resets |
| `tab.pet.header` | SkyHanni TabWidget.kt | fixed | Catalogue widget name |
| `sidebar.server` | SkyHanni ScoreboardPattern.kt, DungeonApi.kt, MiningApi.kt | fixed | The line was not read in dungeons and mineshafts, where a room follows the id |
| `sidebar.mineshaft_layout` | SkyHanni MineshaftDetection.kt | added | Record one mineshaft sidebar |
| `sidebar.date` | SkyHanni ScoreboardPattern.kt | fixed | Allow days without ordinals |
| `sidebar.time` | SkyHanni ScoreboardPattern.kt | fixed | Rain, lightning and attached symbols |
| `sidebar.area` | SkyHanni ScoreboardPattern.kt | matched | Kept wording |
| `sidebar.area_after_time` | testkit recordings/live | matched | Kept wording |
| `sidebar.profile_mode` | SkyHanni ScoreboardPattern.kt | fixed | Use the catalogue for the title too |
| `sidebar.purse` | SkyHanni PurseApi.kt | fixed | Signed balance changes |
| `sidebar.bits` | testkit recordings/live | matched | Kept wording |
| `sidebar.copper` | SkyHanni ScoreboardPattern.kt | matched | Kept wording |
| `sidebar.motes` | SkyHanni ScoreboardPattern.kt | matched | Kept wording |
| `sidebar.north_stars` | SkyHanni ScoreboardPattern.kt | matched | Kept wording |
| `sidebar.objective` | SkyHanni ScoreboardPattern.kt | fixed | Quest heading |
| `sidebar.footer` | SkyHanni ScoreboardPattern.kt | matched | Kept wording |
| `tab.players_header` | SkyHanni TabWidget.kt and Skyblocker PlayerListManager.java | fixed | Island column |
| `tab.info_header` | SkyHanni TabWidget.kt | matched | Kept wording |
| `tab.known_widget` | SkyHanni TabWidget.kt and Skyblocker PlayerListManager.java | fixed | Weather, dungeon, fishing and foraging headers |
| `tab.area` | SkyHanni TabWidget.kt | matched | Kept wording |
| `tab.profile` | SkyHanni TabWidget.kt | fixed | Adjacent mode icons |
| `tab.skyblock_level` | SkyHanni TabWidget.kt | matched | Kept wording |
| `tab.gems` | SkyHanni TabWidget.kt | matched | Kept wording |
| `tab.fairy_souls` | SkyHanni TabWidget.kt | matched | Kept wording |
| `tab.bank` | SkyHanni TabWidget.kt | matched | Kept wording |
| `menu.npc_shop` | Skyblocker ItemProtection.java | matched | Kept wording |
| `menu.sell_all` | Skyblocker ItemProtection.java | matched | Kept wording |
| `menu.visitor_offer_button` | SkyHanni VisitorRewardWarning.kt, VisitorListener.kt | matched | Kept wording |
| `menu.quick_craft_click` | SkyHanni QuickCraftFeatures.kt | matched | Kept wording |
| `menu.quick_craft_empty` | SkyHanni QuickCraftFeatures.kt | matched | Kept wording |
| `item.rarity_line` | SkyHanni UtilsPatterns.kt | fixed | Catalogue shiny, rarity prefix and shard IDs |
| `item.pet_level` | SkyHanni PetStoragePatterns.kt | fixed | Catalogue comma levels |
| `menu.salvage_button` | live recording 2026-12-29 | matched | `Salvage Items`, then `Confirm Salvage` |
| `menu.protection_excluded` | no reference | no reference | Record in `time` |
| `menu.terminal_starts_with` | Skyblocker StartsWithTerminal.java | matched | Kept wording |
| `menu.skyblock_menu` | testkit recordings/live | matched | Kept wording |
| `menu.your_skills` | SkyHanni SkillApi.kt | matched | Kept wording |
| `menu.skill` | testkit recordings/live | matched | Kept wording |
| `menu.chocolate_factory` | Skyblocker ChocolateFactorySolver.java / SkyHanni HoppityApi.kt | matched | Kept wording |
| `menu.collections` | SkyHanni CollectionApi.kt | matched | Kept wording |
| `menu.collection_category` | SkyHanni CollectionApi.kt | fixed | Allow multiword names and punctuation |
| `menu.collection` | SkyHanni CollectionApi.kt | fixed | Allow multiword names and punctuation |
| `menu.bestiary` | SkyHanni BestiaryApi.kt | fixed | Recognise subpages before the Bazaar arrow rule |
| `menu.crafted_minions` | SkyHanni MinionCraftHelper.kt | matched | Kept wording |
| `menu.minion` | SkyHanni MinionCraftHelper.kt | matched | Kept wording |
| `menu.bazaar_category` | SkyHanni BazaarApi.kt | matched | Kept wording |
| `menu.bazaar_item` | testkit recordings/live | matched | Kept wording |
| `menu.create_bin_auction` | SkyHanni AuctionHouseCopyUnderbidPrice.kt, HideNotClickableItemsFeature.kt | matched | Kept wording |
| `menu.create_auction` | SkyHanni HideNotClickableItemsFeature.kt | matched | Kept wording |
| `menu.auction_house` | testkit recordings/live | matched | Kept wording |
| `menu.auctions_browser` | SkyHanni AuctionHouseCopyUnderbidPrice.kt | matched | Kept wording |
| `menu.your_bids` | SkyHanni OwnInventoryData.kt | matched | Kept wording |
| `menu.manage_auctions` | SkyHanni AuctionsHighlighter.kt | matched | Kept wording |
| `menu.auction_view` | SkyHanni OwnInventoryData.kt | matched | Kept wording |
| `menu.bank` | testkit recordings/live | matched | Kept wording |
| `menu.bank_deposit` | testkit recordings/live | matched | Kept wording |
| `menu.bank_withdrawal` | testkit recordings/live | matched | Kept wording |
| `menu.effects` | SkyHanni EffectApi.kt | fixed | Paged effects |
| `menu.booster_cookie` | testkit recordings/live | matched | Kept wording |
| `menu.community_shop` | testkit recordings/live | matched | Kept wording |
| `menu.calendar` | SkyHanni CalendarApi.kt | matched | Kept wording |
| `menu.fast_travel` | testkit recordings/live | matched | Kept wording |
| `menu.sack` | SkyHanni SackApi.kt / SBO DianaState.kt | matched | Kept wording |
| `menu.hub_selector` | SkyHanni HubSelectorCapacityHighlight.kt | matched | Kept wording |
| `menu.slayer_rng` | testkit recordings/live | matched | Kept wording |
| `menu.slayer` | testkit recordings/live | matched | Kept wording |
| `menu.quiver` | SkyHanni QuiverApi.kt | matched | Kept wording |
| `menu.pets` | SkyHanni PetStoragePatterns.kt | fixed | Search text and pages |
| `menu.wardrobe` | SkyHanni ArmorWardrobeApi.kt | matched | Kept wording |
| `menu.accessory_bag` | SkyHanni AccessoryBagApi.kt | matched | Kept wording |
| `menu.your_bags` | SkyHanni MaxwellApi.kt | matched | Kept wording |
| `menu.thaumaturgy` | SkyHanni MaxwellApi.kt | matched | Kept wording |
| `menu.stats_tuning` | SkyHanni MaxwellApi.kt | matched | Kept wording |
| `menu.equipment_and_stats` | SkyHanni EquipmentWardrobeApi.kt | matched | Kept wording |
| `menu.profile_management` | testkit recordings/live | matched | Kept wording |
| `menu.skyblock_leveling` | SkyHanni SkyBlockXPApi.kt | matched | Kept wording |
| `menu.museum` | testkit recordings/live | matched | Kept wording |
| `menu.fairy_souls` | SkyHanni FastFairySoulsPathfinder.kt | matched | Kept wording |
| `menu.enchant_item` | testkit recordings/live | matched | Kept wording |
| `menu.anvil` | SkyHanni AnvilApi.kt | matched | Kept wording |
| `menu.salvage` | SkyHanni HideNotClickableItemsFeature.kt / Skyblocker SalvageHelper.java | matched | Kept wording |
| `menu.player_trade` | SkyHanni TradeValue.kt | matched | Kept wording |
| `menu.craft_item` | SkyHanni QuickCraftFeatures.kt | matched | Kept wording |
| `menu.quick_crafting` | SkyHanni QuickCraftFeatures.kt | matched | Kept wording |
| `menu.croesus` | Skyblocker CroesusHelper.java | fixed | Multiple page digits |
| `menu.vesuvius` | Skyblocker CroesusHelper.java | fixed | Multiple page digits |
| `menu.dungeon_rewards` | SkyHanni InstanceChestAPI.kt | fixed | Truncated floor titles |
| `menu.kuudra_rewards` | SkyHanni InstanceChestAPI.kt | matched | Kept wording |
| `menu.party_finder` | testkit recordings/live | matched | Kept wording |
| `menu.contacts` | testkit recordings/live | matched | Kept wording |
| `menu.composter` | testkit recordings/live | matched | Kept wording |
| `menu.composter_upgrades` | SkyHanni ComposterUpgradesData.kt | matched | Kept wording |
| `menu.garden_upgrades` | testkit recordings/live | matched | Kept wording |
| `menu.crop_milestones` | SkyHanni GardenCropMilestoneInventory.kt | matched | Kept wording |
| `menu.heart_of_the_forest` | SkyHanni HotfData.kt | matched | Kept wording |
| `menu.heart_of_the_mountain` | SkyHanni HotmData.kt | matched | Kept wording |
| `menu.melody` | testkit recordings/live | matched | Kept wording |
| `menu.harp` | SkyHanni HarpFeatures.kt | matched | Kept wording |
| `menu.loadouts` | SkyHanni LoadoutApi.kt | matched | Kept wording |
| `menu.confirm` | testkit recordings/live | matched | Kept wording |
| `chat.profile.joined` | SkyHanni HypixelData.kt | matched | Kept wording |
| `chat.profile.id` | SkyHanni ChatFilter.kt | matched | Kept wording |
| `actionbar.skyblock_xp` | SkyHanni ActionBarStatsData.kt / Skyblocker SkyblockXpMessages.java | fixed | Broader reasons and numeric targets |
| `actionbar.ability_used` | Skyblocker StatusBarTracker.java, StatusBarTrackerTest.java | matched | Kept wording |
| `actionbar.room_secrets` | Skyblocker Room.java, Odin ActionBarListener.kt, NoammAddons ActionBarParser.kt | new | Found anywhere in the bar |
| `actionbar.treasure_distance` | SkyHanni MetalDetectorSolver.kt | fixed | Trailing decimal point |
| `actionbar.health` | Skyblocker StatusBarTrackerTest.java | fixed | Heart and healing suffix |
| `actionbar.defense` | Skyblocker StatusBarTrackerTest.java | fixed | Legacy symbol and Defense label |
| `actionbar.mana` | Skyblocker StatusBarTrackerTest.java | fixed | Legacy mana and overflow symbols |
| `actionbar.skill_xp` | SkyHanni SkillApi.kt | fixed | Scale k, M and B before publishing |
| `actionbar.rift_time` | Skyblocker StatusBarTracker.java, StatusBarTrackerTest.java | fixed | Grouped seconds |
| `world.deployable.timer` | SkyHanni Deployable.kt | matched | Kept wording |
| `foraging.tree.progress` | SkyHanni TreeProgressDisplay.kt | matched | Kept wording |
| `mob.name` | SkyHanni MobFilter.kt | fixed | Compact health, rune suffix, boss brackets and hit shields. Keep Slayer tiers in raw tags and exclude the Livid intro |
| `world.deployable.owner` | Feesh DeployablesTimer.kt, live capture 2026-12-17 | fixed | `Spawned by: ` under a Black Hole |
| `foraging.tree.cutters` | Skyblocker TreeBreakProgressHud.java | matched | Reference added by module audit · Record in `trees` |
| `mob.spawned_by` | SkyHanni MobFilter.kt | fixed | Possessive SLAYER BOSS tags. Record the older Spawned by wording in `slayer_fight` |
| `world.fishing.bite_marker` | SkyHanni FishingHookDisplay.kt | fixed | Whole and fractional countdowns |
| `chat.dungeon.weirdos.npc` | Skyblocker ThreeWeirdos.java | matched | Kept wording |
| `chat.dungeon.weirdos.solved` | SkyHanni DungeonChatFilter.kt | matched | Kept wording |
| `chat.dungeon.weirdos.failed` | no reference | no reference | Record in `puzzles` |
| `chat.dungeon.weirdos.clause.self_holds` | Skyblocker ThreeWeirdos.java | matched | Kept wording |
| `chat.dungeon.weirdos.clause.self_not` | Skyblocker ThreeWeirdos.java | matched | Kept wording |
| `chat.dungeon.weirdos.clause.other_holds` | Skyblocker ThreeWeirdos.java | matched | Kept wording |
| `chat.dungeon.weirdos.clause.other_not` | Skyblocker ThreeWeirdos.java | matched | Kept wording |
| `chat.dungeon.weirdos.clause.none_hold` | Skyblocker ThreeWeirdos.java | matched | Kept wording |
| `chat.dungeon.weirdos.clause.other_truthful` | no reference | no reference | Record in `puzzles` |
| `chat.dungeon.weirdos.clause.other_lying` | no reference | no reference | Record in `puzzles` |
| `chat.dungeon.weirdos.clause.both_truthful` | Skyblocker ThreeWeirdos.java | matched | Kept wording |
| `chat.dungeon.weirdos.clause.all_truthful` | Skyblocker ThreeWeirdos.java | matched | Kept wording |
| `chat.dungeon.weirdos.clause.some_liar` | Skyblocker ThreeWeirdos.java | matched | Kept wording |
| `chat.dungeon.weirdos.clause.one_truthful` | no reference | no reference | Record in `puzzles` |
| `chat.dungeon.weirdos.clause.self_truthful` | Skyblocker ThreeWeirdos.java | matched | Kept wording |
| `chat.channel.party` | SkyHanni PlayerChatManager.kt | fixed | Shared rank and emblem handling |
| `chat.channel.coop` | SkyHanni PlayerChatManager.kt | fixed | Shared rank and emblem handling |
| `chat.channel.guild` | SkyHanni PlayerChatManager.kt | fixed | Shared rank and emblem handling |
| `chat.channel.private_from` | SkyHanni PlayerChatManager.kt | fixed | Exclude From stash |
| `chat.channel.private_to` | SkyHanni PlayerChatManager.kt | fixed | Shared rank and emblem handling |
| `chat.channel.public` | SkyHanni PlayerChatManager.kt | fixed | Allow emblems without a level |
| `chat.channel.officer` | SkyHanni VanquisherWaypointShare.kt | fixed | Shared rank and emblem handling |
| `chat.channel.speaker` | SkyHanni DungeonChatFilter.kt, PhantomleafSolver.kt, HideyhoFinder.kt, Skyblocker Trivia.java | matched | Kept wording |
| `chat.channel.npc` | SkyHanni CrystalNucleusChatFilter.kt | matched | Kept wording |
| `chat.keep.party_invite` | SkyHanni AcceptLastPartyInvite.kt | fixed | Shared rank and emblem handling |
| `chat.keep.rare_drop` | SkyHanni RareDropMessages.kt | matched | Kept wording |
| `chat.fold.separators` | SkyHanni ChatFilter.kt | matched | Kept wording |
| `chat.fold.lobby` | SkyHanni ChatFilter.kt | fixed | Transfer token warp |
| `chat.fold.travel` | SkyHanni ChatFilter.kt | matched | Kept wording |
| `chat.fold.presence` | SkyHanni ChatFilter.kt | fixed | Event EXP alone |
| `chat.fishing.loot` | SkyHanni FishingProfitTracker.kt, ChatFilter.kt, RareDropMessages.kt, AttributeShardsData.kt | fixed | Found wording, outstanding catches, pet levels and shard counts |
| `chat.fold.ability` | Skyblocker AbilityFilterTest.java / SkyHanni ChatFilter.kt | fixed | Fractional recharge, short combos |
| `chat.fold.ads` | Skyblocker AdFilter.java | fixed | Trade offers, BIN and repeated characters |
| `chat.fold.sky_mall` | Skyblocker SkyMallFilterTest.java | fixed | Optional terminal punctuation |
| `chat.auction.outbid` | SkyHanni AuctionOutbidWarning.kt | matched | Kept wording |
| `chat.auction.collected` | SkyHanni PurseApi.kt | matched | Kept wording |
| `chat.auction.bid_placed` | no reference | no reference | Record in `auction` |
| `chat.auction.sold` | SkyHanni ShortenCoins.kt | matched | Reference added by module audit · Record in `auction` |
| `chat.keep.trade_request` | no reference | no reference | Shared rank and emblem handling · Record in `trade` |
| `chat.keep.friend_request` | no reference | no reference | Shared rank and emblem handling · Record in `chat` |
| `chat.keep.guild_invite` | no reference | no reference | Shared rank and emblem handling · Record in `chat` |
| `chat.keep.warning` | no reference | no reference | Record in `chat` |
| `chat.fold.sacks` | SkyHanni SackApi.kt | matched | Kept wording |
| `autocomplete.player` | SkyHanni AdvancedPlayerList.kt | matched | Kept wording |
| `autocomplete.stored` | SkyHanni SackApi.kt | fixed | Capture the full compact amount |
| `autocomplete.warp` | live recording 2026-12-14 | matched | Seen on every page of Fast Travel |
| `autocomplete.lock` | live recording 2026-12-14 | matched | `Click to warp!`, `Warp not unlocked!` |
| `autocomplete.callable` | live recording 2026-12-17 | matched | Replaces a list of guessed phone buttons |
| `chat.sacks.summary` | SBO Pickuplog.kt, Skyblocker SackMessagePrice.java, SkyHanni SackApi.kt | matched | Kept wording |
| `chat.sacks.hover_row` | SkyHanni SackApi.kt | matched | Kept wording |
| `chat.sacks.hover_more` | SkyHanni SackApi.kt | matched | Kept wording |
| `chat.sacks.hover_header` | Skyblocker SackMessagePrice.java | matched | Kept wording |
| `chat.mining.corpse_loot` | SkyHanni CorpseLoot.kt | matched | Kept wording |
| `chat.mining.corpse_end` | SkyHanni CorpseLoot.kt | matched | Kept wording |
| `chat.mining.corpse_key_saved` | SkyHanni CorpseLoot.kt | matched | Kept wording |
| `chat.mining.corpse_reward` | SkyHanni CorpseLoot.kt | matched | Kept wording |
| `chat.mining.crystal_found_header` | SkyHanni CrystalNucleusChatFilter.kt | matched | Kept wording |
| `chat.mining.crystal_found_name` | SkyHanni CrystalNucleusChatFilter.kt | matched | Kept wording |
| `chat.mining.crystal_placed` | SkyHanni CrystalNucleusChatFilter.kt | matched | Kept wording |
| `chat.mining.crystal_keeper` | SkyHanni CrystalNucleusChatFilter.kt | matched | Kept wording |
| `chat.mining.structure_npc` | SkyHanni CrystalNucleusChatFilter.kt | matched | Kept wording |
| `chat.mining.metal_found` | SkyHanni MetalDetectorSolver.kt | matched | Kept wording |
| `chat.mining.nucleus_bundle` | SkyHanni CrystalNucleusApi.kt | matched | Reference added by module audit · Record in `hollows` |
| `chat.mining.coords_share` | no reference | no reference | Record in `hollows` |
| `tab.mining.crystal_status` | Skyblocker WishingCompassSolver.java | matched | Reference added by module audit · Record in `hollows` |
| `items.essence_shop_title` | SkyHanni EssenceShopHelper.kt | fixed | Multiword essence types |
| `items.essence_shop_owned` | SkyHanni EssenceShopHelper.kt | fixed | Multiword essence types |
| `items.essence_perk_done` | Skyblocker EssenceShopAdder.java / SkyHanni EssenceShopHelper.kt | fixed | Prefixed UNLOCKED |
| `items.essence_cost` | Skyblocker EssenceShopPrice.java | fixed | Multiword essence types |
| `items.essence_tab` | SkyHanni CurrencyApi.kt | observed | Multiword essence types · Record in `hotm` |
| `items.essence_cost_label` | Skyblocker EssenceShopPrice.java | matched | Reference added by module audit · Record in `hotm` |
| `chat.pet.autopet` | Skyblocker AutopetFilterTest.java | fixed | Grouped levels |
| `chat.pet.summon` | SkyHanni CurrentPetApi.kt | fixed | Grouped levels |
| `chat.pet.despawn` | SBO PetReader.kt | fixed | Grouped levels |
| `tab.pet.none` | SBO PetReader.kt | fixed | No pet selected |
| `menu.pet.active` | SBO PetReader.kt | fixed | Optional exclamation mark |
| `pet.label` | SkyHanni PetStoragePatterns.kt | fixed | Grouped levels |
| `pet.item` | SkyHanni PetStoragePatterns.kt | fixed | Equip prefix |
| `pet.max` | SkyHanni PetStoragePatterns.kt | matched | Kept wording |
| `pet.xp` | SkyHanni PetStoragePatterns.kt | fixed | Total XP, bar marker and compact amounts |
| `pet.progress` | SkyHanni PetStoragePatterns.kt | matched | Kept wording |
| `pet.rarity` | no reference | no reference | Record in `hud` |
| `mob.keeper` | Skyblocker MetalDetector.java | fixed | Catalogue standalone keeper names |
