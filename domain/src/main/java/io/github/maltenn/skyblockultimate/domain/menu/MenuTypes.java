package io.github.maltenn.skyblockultimate.domain.menu;

import io.github.maltenn.skyblockultimate.api.item.CityProjectPatterns;
import io.github.maltenn.skyblockultimate.api.item.CoralFishPatterns;
import io.github.maltenn.skyblockultimate.api.item.IslandNpcPatterns;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.LevelTasksPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.RelayPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.StewPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.item.LorePatterns;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.LiveEvidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;

/**
 * Known SkyBlock menus, recognised by their title. The type id is the part of the pattern key after
 * {@code menu.}; the optional {@code detail} group is the varying part of the title (an item name,
 * a page counter). The first matching type wins, so specific titles come before general ones.
 *
 * <p>Each title has either live replay evidence or a named reader in a reference mod.
 */
public final class MenuTypes {
    /** One menu type. */
    public record Type(String id, TextPattern pattern, Confidence confidence, String source) {
        public Type {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(pattern, "pattern");
        }
    }

    // Storage is a separate allowlist. Ordinary chests must stay unknown to SkyBlock menu features.
    static final Type CHEST = observed("storage_chest", "SkyHanni PageScrolling.kt; InventoryUtils.kt isInNormalChest",
            "(?:Large )?Chest", "Chest", "Large Chest");

    /**
     * Many menus are called "X ➜ Y" (Museum, the Hex, Rift Guide). Only these sections are the Bazaar's by their
     * title alone; any other title is a Bazaar page once {@link #bazaarPage its items} say so.
     */
    static final TextPattern BAZAAR_SECTION = TextPattern.of("menu.bazaar.section",
            "(?:\\(\\d+/\\d+\\) )?(?:Farming|Mining|Combat|Woods & Fishes|Oddities|Enchantments) ➜ .+|.+ ➜ Instant Buy",
            "Farming ➜ Wheat & Seeds", "(1/2) Woods & Fishes ➜ Baits", "(1/4) Enchantments ➜ Normal Enc",
            "Oddities ➜ Booster Cookie", "Cobblestone ➜ Instant Buy");
    /** A product's own buttons. */
    static final TextPattern BAZAAR_BUTTON = TextPattern.of("menu.bazaar.button",
            "Buy Instantly|Sell Instantly|Create Buy Order|Create Sell Offer",
            "Buy Instantly", "Sell Instantly", "Create Buy Order", "Create Sell Offer");
    /** The first line under "Go Back" on a page of products. */
    static final TextPattern BAZAAR_BACK = TextPattern.of("menu.bazaar.back", "To (?:Bazaar|Enchantments)",
            "To Bazaar", "To Enchantments");
    private static final List<Type> STORAGE = List.of(
            CHEST,
            observed("ender_chest", "SkyHanni StorageApi.kt", "Ender Chest(?: \\(\\d+/\\d+\\))?",
                    "Ender Chest", "Ender Chest (1/9)", "Ender Chest (4/5)"),
            observed("backpack", "SkyHanni StorageApi.kt, ChestValue.kt", ".+ Backpack(?: ✦)? \\(Slot #\\d+\\)",
                    "Jumbo Backpack (Slot #2)", "Small Backpack (Slot #12)", "Small Backpack ✦ (Slot #9)"));

    /** Every built-in type, in matching order. */
    public static final List<Type> ALL = List.of(
            observed("enchanted_clock", "SkyHanni EnchantedClockHelper.kt", "Enchanted Time Clock", "Enchanted Time Clock"),
            observed("witches_stew", "SkyHanni StewHelper.kt event.year-of-the-witch.stew-inventory", "Witches Stew", "Witches Stew"),
            observed("island_npcs", "SkyHanni HighlightPlaceableNpcs.kt", "Island NPCs", "Island NPCs"),
            observed("coral_fish", "SkyHanni CoralFishHelper.kt misc.coral.fish.inventory",
                    "\\((?<detail>\\d+/\\d+)\\) Fish Family", "(1/31) Fish Family", "(15/31) Fish Family"),
            observed("network_relay", "SkyHanni TiaRelayHelper.kt", ".*Network Relay.*", "Network Relay"),
            /* Source: Skyblocker StartsWithTerminal.java; OBSERVED */
            observed("terminal_starts_with", "Skyblocker StartsWithTerminal.java", "What starts with: '(?<detail>[A-Za-z])'\\?",
                    "What starts with: 'A'?", "What starts with: 'S'?"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("skyblock_menu", "SkyBlock Menu", "SkyBlock Menu"),
            /* Source: live recording 2026-12-14; VERIFIED */
            observed("exp_sharing", "SkyHanni PetStorageExpShare.kt", "Exp Sharing", "Exp Sharing"),
            observed("pet_sitter", "Feesh GuiUtils.kt", ".*Pet Sitter.*", "Pet Sitter"),
            verified("your_skills", "Your Skills", "Your Skills"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("skill", "(?<detail>\\w+) Skill", "Hunting Skill", "Farming Skill"),
            /* Source: Skyblocker ChocolateFactorySolver.java / SkyHanni HoppityApi.kt; OBSERVED */
            observed("chocolate_factory", "Skyblocker ChocolateFactorySolver.java / SkyHanni HoppityApi.kt", "Chocolate Factory", "Chocolate Factory"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("collections", "Collections", "Collections"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("collection_category", "(?<detail>[^➜]+) Collections", "Farming Collections", "Boss Collections"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("collection", "(?<detail>[^➜]+?) Collection(?: (?<tier>[IVXL]+))?",
                    "Carrot Collection", "Chili Pepper Collection IX"),
            /* Source: live recording 2026-12-14; VERIFIED. Before bestiary and bazaar_item: "A ➜ B" is their title too. */
            verified("xp_tasks", "Ways to Level Up|Skill Related Tasks|Tasks ➜ (?<detail>.+)",
                    "Ways to Level Up", "Skill Related Tasks", "Tasks ➜ Slaying", "Tasks ➜ Essence Shop"),
            /* Source: SkyHanni SkyblockGuideHighlightFeature.kt; OBSERVED. "Mining ➜ Iron" stays a Bazaar page. */
            observed("xp_task", "SkyHanni SkyblockGuideHighlightFeature.kt",
                    "(?:(?:Core|Event|Dungeon|Essence Shop|Slaying|Miscellaneous|Story|Complete Dungeons) ➜ "
                            + "|Mining ➜ (?=Rock Milestones)|Fishing ➜ (?=Dolphin Milestones))(?<detail>.+)",
                    "Core ➜ Fast Travels Unlocked", "Dungeon ➜ Complete Dungeons", "Slaying ➜ Defeat Slayers",
                    "Miscellaneous ➜ Abiphone Contac", "Mining ➜ Rock Milestones"),
            /* Source: live recording 2026-12-14; VERIFIED. Fishing sub-pages ("Fishing ➜ Lava") from
               Skyblocker BestiaryLevelAdder.java; other examples from SkyHanni REGEX-TESTs. Before bazaar_item. */
            verified("bestiary", "(?:\\(\\d+/\\d+\\) )?(?:Bestiary(?: ➜ |$)|(?=Fishing ➜ ))(?<detail>.+)?",
                    "Bestiary", "Bestiary ➜ Fishing", "(1/2) Bestiary ➜ Critter Safari", "(1/2) Bestiary ➜ The Catacombs",
                    "Bestiary ➜ Dwarven Mines", "Bestiary ➜ Spider's Den", "Fishing ➜ Lava"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("crafted_minions", paged("Crafted Minions"), "Crafted Minions"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("minion", "(?<detail>[\\w ]+ Minion) (?<tier>[IVX]+|[0-9]+)",
                    "Cobblestone Minion I", "Snow Minion XI", "Inferno Minion 1", "Inferno Minion II",
                    "Inferno Minion IX", "Inferno Minion VIII", "Inferno Minion I", "Chicken Minion XI", "Redstone Minion IV"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("bazaar_category", "Bazaar ➜ (?<detail>.+)", "Bazaar ➜ Farming"),
            /* Source: live recording 2026-12-14; VERIFIED. Stats, SkyBlock XP tasks, guides, The Hex, minion
               collections and experiments use the same arrow: titles from our recordings, SkyHanni and Skyblocker.
               Outside the Bazaar's own sections the open menu also needs a Bazaar page's items (needsProof). */
            verified("bazaar_item", "(?!(?:\\(\\d+/\\d+\\) )?(?:(?:Stats|Tasks|(?:Rift )?Guide|Core|Event|Story|Slaying"
                            + "|Miscellaneous|Essence Shop|Dungeon|Complete Dungeons|The Hex|Superpairs|Chronomatron"
                            + "|Ultrasequencer) ➜ |.+ ➜ (?:Flat Bonuses|Additive Buffs|Minions|.+ Milestones)$))"
                            + "(?<category>[^➜]+) ➜ (?<detail>.+)",
                    "Farming ➜ Wheat", "Cobblestone ➜ Instant Buy", "Arachnids ➜ Enchanted String",
                    "Oddities ➜ Essence", "Oddities ➜ Events"),
            /* Source: SkyHanni AuctionHouseCopyUnderbidPrice.kt, HideNotClickableItemsFeature.kt; OBSERVED */
            observed("create_bin_auction", "SkyHanni AuctionHouseCopyUnderbidPrice.kt, HideNotClickableItemsFeature.kt", "Create BIN Auction", "Create BIN Auction"),
            /* Source: SkyHanni HideNotClickableItemsFeature.kt; OBSERVED */
            observed("create_auction", "SkyHanni HideNotClickableItemsFeature.kt", "Create Auction", "Create Auction"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("auction_house", "(?:Co-op )?Auction House", "Auction House", "Co-op Auction House"),
            /* Source: live recording 2026-12-14; VERIFIED */
            // Search results ("Auctions: \"term\"", cut off when long) from SkyHanni AuctionHouseCopyUnderbidPrice.kt, CakeTracker.kt.
            verified("auctions_browser", "Auctions Browser|Auctions: \"(?<detail>.*?)\"?", "Auctions Browser",
                    "Auctions: \"aaa\"", "Auctions: \"hyperion\"", "Auctions: \"New Year C", "Auctions: \"\"sugoma\"\""),
            /* Source: SkyHanni OwnInventoryData.kt; OBSERVED */
            observed("your_bids", "SkyHanni OwnInventoryData.kt", paged("Your Bids"), "Your Bids", "(1/2) Your Bids"),
            /* Source: SkyHanni AuctionsHighlighter.kt; OBSERVED */
            observed("manage_auctions", "SkyHanni AuctionsHighlighter.kt", paged("Manage Auctions"), "Manage Auctions", "Manage Auctions (1/2)"),
            /* Source: SkyHanni OwnInventoryData.kt; OBSERVED */
            observed("auction_view", "SkyHanni OwnInventoryData.kt", "(?:BIN )?Auction View", "Auction View", "BIN Auction View"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("bank", "(?:Personal|Co-op) Bank Account", "Personal Bank Account"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("bank_deposit", "Bank Deposit", "Bank Deposit"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("bank_withdrawal", "Bank Withdrawal", "Bank Withdrawal"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("bank_upgrades", "Bank Account Upgrades", "Bank Account Upgrades"),
            /* Source: SkyHanni EffectApi.kt; OBSERVED */
            observed("effects", "SkyHanni EffectApi.kt", paged("Active Effects"), "Active Effects", "(1/2) Active Effects"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("booster_cookie", "Booster Cookie", "Booster Cookie"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("community_shop", "Community Shop", "Community Shop"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("calendar", "Calendar and Events", "Calendar and Events"),
            new Type("calendar_month", MenuItemPatterns.CALENDAR_MONTH, Confidence.VERIFIED,
                    "live recording 2026-12-14, Skyblocker DateCalculatorTooltip.java, SkyHanni CalendarApi.kt"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("fast_travel", "Fast Travel|(?<detail>.+) Warps", "Fast Travel", "Hub Warps", "Dwarven Mines Warps"),
            observed("stash", "Skyblocker ChestValue.java", "(?i)View Stash", "View Stash"),
            /* Source: SkyHanni SackApi.kt / SBO DianaState.kt; OBSERVED */
            observed("sack", "SkyHanni SackApi.kt / SBO DianaState.kt", "(?:.+ Sack|Sack of Sacks)", "Large Mining Sack", "Sack of Sacks",
                    "Fishing Sack", "Enchanted Agronomy Sack", "Runes Sack", "Gemstones Sack", "Trophy Fishing Sack"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("hub_selector", "(?i)SkyBlock Hub Selector", "SkyBlock Hub Selector", "Skyblock Hub Selector"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("slayer_rng", "(?<detail>Slayer|[\\w ]+) RNG Meter", "Slayer RNG Meter", "Revenant Horror RNG Meter"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("slayer", "Slayer", "Slayer"),
            /* Source: SkyHanni QuiverApi.kt; OBSERVED */
            observed("quiver", "SkyHanni QuiverApi.kt", paged("Quiver"), "Quiver", "(1/2) Quiver", "Quiver (2/2)"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("pets", paged("Pets(?:: \"[^\"]*\")?"), "Pets", "Pets (1/3)", "Pets: \"e\" (1/2)"),
            /* Source: live recording 2026-12-14; VERIFIED */
            // live/2026-12-14-guide-1.jsonl
            verified("wardrobe", paged("(?:Wardrobe|Armor Sets)"), "Wardrobe (1/2)", "(1/3) Armor Sets", "(3/3) Armor Sets"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("accessory_bag", paged("Accessory Bag"), "Accessory Bag", "Accessory Bag (2/3)"),
            /* Source: SkyHanni MaxwellApi.kt; OBSERVED */
            observed("your_bags", "SkyHanni MaxwellApi.kt", "Your Bags", "Your Bags"),
            /* Source: SkyHanni MaxwellApi.kt; OBSERVED */
            observed("thaumaturgy", "SkyHanni MaxwellApi.kt", paged("Accessory Bag Thaumaturgy"), "Accessory Bag Thaumaturgy", "(1/2) Accessory Bag Thaumaturgy"),
            /* Source: SkyHanni MaxwellApi.kt; OBSERVED */
            observed("stats_tuning", "SkyHanni MaxwellApi.kt", "Stats Tuning", "Stats Tuning"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("equipment_and_stats", paged("(?:Equipment Sets|Your Equipment(?: and Stats)?|Stats & Equipment)"),
                    "Your Equipment and Stats", "Your Equipment", "Stats & Equipment", "(1/2) Equipment Sets"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("profile_management", "Profile Management", "Profile Management"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("skyblock_leveling", "SkyBlock Leveling", "SkyBlock Leveling"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("museum", "Your Museum", "Your Museum"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("fairy_souls", "Fairy Souls Guide", "Fairy Souls Guide"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("enchant_item", "Enchant Item", "Enchant Item"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("anvil", "Anvil", "Anvil"),
            /* Source: SkyHanni BrewingStandOverlay.kt; OBSERVED */
            observed("brewing_stand", "SkyHanni BrewingStandOverlay.kt", "Brewing Stand", "Brewing Stand"),
            /* Source: SkyHanni HideNotClickableItemsFeature.kt / Skyblocker SalvageHelper.java; OBSERVED (pattern in GuardMenus) */
            new Type("salvage", GuardMenus.SALVAGE, Confidence.OBSERVED, "SkyHanni HideNotClickableItemsFeature.kt / Skyblocker SalvageHelper.java"),
            /* Source: SkyHanni TradeValue.kt; OBSERVED (pattern in GuardMenus) */
            new Type("player_trade", GuardMenus.TRADE, Confidence.OBSERVED, "SkyHanni TradeValue.kt"),
            /* Source: SkyHanni QuickCraftFeatures.kt; OBSERVED (pattern in GuardMenus) */
            new Type("craft_item", GuardMenus.CRAFT_ITEM, Confidence.OBSERVED, "SkyHanni QuickCraftFeatures.kt"),
            /* Source: SkyHanni QuickCraftFeatures.kt; OBSERVED (pattern in GuardMenus) */
            new Type("quick_crafting", GuardMenus.QUICK_CRAFTING, Confidence.OBSERVED, "SkyHanni QuickCraftFeatures.kt"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("croesus", "(?:\\((?<page>\\d+/\\d+)\\) )?Croesus", "Croesus", "(1/3) Croesus"),
            /* Source: Skyblocker CroesusHelper.java; OBSERVED */
            observed("vesuvius", "Skyblocker CroesusHelper.java", "(?:\\((?<page>\\d+/\\d+)\\) )?Vesuvius", "Vesuvius", "(2/2) Vesuvius"),
            /* Source: SkyHanni InstanceChestAPI.kt; OBSERVED */
            observed("dungeon_rewards", "SkyHanni InstanceChestAPI.kt", "(?:Master )?Catacombs - Flo(?:or (?<detail>[IV]+)|.*)",
                    "Catacombs - Floor VII", "Master Catacombs - Floor VII", "Master Catacombs - Flo",
                    "Master Catacombs - Floor II", "Catacombs - Floor V"),
            /* Source: SkyHanni InstanceChestAPI.kt; OBSERVED */
            observed("kuudra_rewards", "SkyHanni InstanceChestAPI.kt", "Kuudra - (?<detail>.+)", "Kuudra - Infernal Tier", "Kuudra - Infernal"),
            /* Source: live recording 2026-12-14; VERIFIED */
            /* Source: SkyHanni DungeonFinderFeatures.kt catacombs.gate; OBSERVED */
            new Type("catacombs_gate", TextPattern.of("menu.dungeon.catacombs_gate", "Catacombs Gate",
                    "Catacombs Gate"), Confidence.OBSERVED, "SkyHanni DungeonFinderFeatures.kt catacombs.gate"),
            verified("party_finder", "Party Finder", "Party Finder"),
            // The title and its floor names are proven, the lore (completions, best score) is not.
            observed("catacombs_profile", "Catharsis repo/guis/npc/mort/catacombs_profile/catacombs_profile.json",
                    "Catacombs Profile", "Catacombs Profile"),
            // The name of its button (docs/game/mining.md); nobody has captured the page.
            new Type("commission_milestones", TextPattern.of("menu.commission_milestones", "Commission Milestones",
                    "Commission Milestones"), Confidence.UNVERIFIED, "no reference"),
            /* Source: live recording 2026-12-14; VERIFIED */
            // Abiphone model names ("Abiphone X Plus") from SkyHanni MagicalPowerDisplay.kt, which reads them as item names:
            // a title equal to the model name is not proven (playtest: open an Abiphone, note its title).
            verified("contacts", paged("(?:Contacts Directory|Abiphone(?!.*\\b(?:Repair|Shop)\\b)(?: [A-Za-z0-9+ ]+?)?(?:: [A-Za-z0-9 -]+)?)"), "Contacts Directory",
                    "Abiphone Flip+", "Abiphone X Plus", "Abiphone XII Mega Color", "Abiphone X Plus Special Edition"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("composter", "Composter", "Composter"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("composter_upgrades", "Composter Upgrades", "Composter Upgrades"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("garden_upgrades", "Garden Upgrades", "Garden Upgrades"),
            /* Source: SkyHanni GardenCropMilestoneInventory.kt; OBSERVED */
            observed("crop_milestones", "SkyHanni GardenCropMilestoneInventory.kt", paged("Crop Milestones"), "Crop Milestones"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("heart_of_the_forest", "Heart of the Forest", "Heart of the Forest"),
            /* Source: SkyHanni HotmData.kt; OBSERVED */
            observed("heart_of_the_mountain", "SkyHanni HotmData.kt", "Heart of the Mountain", "Heart of the Mountain"),
            /* Source: SkyHanni DeepCavernsGuide.kt; OBSERVED */
            observed("lift", "SkyHanni DeepCavernsGuide.kt", "Lift", "Lift"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("melody", "Melody(?: ♫)?", "Melody", "Melody ♫"),
            /* Source: SkyHanni HarpFeatures.kt harp.inventory; OBSERVED (one song recorded) */
            observed("harp", "SkyHanni HarpFeatures.kt harp.inventory", "Harp - ?(?<detail>.*)",
                    "Harp - Amazing Grace", "Harp - Hymn to the Joy"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("loadouts", paged("Loadouts?"), "(1/3) Loadouts", "(2/3) Loadouts", "(1/3) Loadout"),
            /* Source: live recording 2026-12-14; VERIFIED */
            verified("confirm", "Confirm", "Confirm"));

    // Current pages precede the title. Older screens placed them after it.
    private static String paged(String title) {
        return "(?:\\((?<page>\\d+/\\d+)\\) " + title + "|" + title + "(?: \\((?<detail>\\d+/\\d+)\\))?)";
    }

    public static boolean isStorage(PatternCatalog catalog, String title) {
        for (Type type : STORAGE) {
            if (catalog.compiled(type.pattern()).matcher(title).matches()) return true;
        }
        return false;
    }

    /** A vanilla chest, Ender Chest or Backpack by its built-in titles: its slots are the player's own items. */
    public static boolean isStorage(String title) {
        return STORAGE.stream().anyMatch(type -> type.pattern().compiled().matcher(title.strip()).matches());
    }

    /** A placed chest, which is a container of the game and no SkyBlock menu. */
    public static boolean isChest(String title) {
        return CHEST.pattern().compiled().matcher(title.strip()).matches();
    }

    private static final List<Type> BID_MENUS = ALL.stream()
            .filter(type -> type.id().equals("auction_view") || type.id().equals("your_bids")).toList();

    public static boolean isBidMenu(String title) {
        return BID_MENUS.stream().anyMatch(type -> type.pattern().compiled().matcher(title.strip()).matches());
    }

    private MenuTypes() {
    }

    public static void register(PatternCatalog catalog) {
        GuardMenus.registerButtons(catalog);
        for (var pattern : LevelTasksPatterns.ALL) {
            catalog.add(pattern, Confidence.VERIFIED, "live recording 2026-12-14-menus.jsonl.gz (Ways to Level Up and Tasks)");
        }
        catalog.observed("SkyHanni CityProjectFeatures.kt", CityProjectPatterns.PROJECT, CityProjectPatterns.OPEN,
                CityProjectPatterns.READY, CityProjectPatterns.COMPLETE, CityProjectPatterns.AGAIN,
                CityProjectPatterns.SOON, CityProjectPatterns.TIME, CityProjectPatterns.BITS);
        catalog.observed("SkyHanni LoreCostUtils.kt", CityProjectPatterns.HEADER);
        catalog.observed("SkyHanni SlayerApi.kt, live recording 2026-12-17", CityProjectPatterns.FIGHT);
        catalog.unverified(CityProjectPatterns.COST);
        catalog.observed("SkyHanni CalendarApi.kt, live recording 2026-12-14", MenuItemPatterns.CALENDAR_DAY);
        catalog.observed("Skyblocker DateCalculatorTooltip.java, SkyHanni CalendarApi.kt, Marc calendar recordings",
                MenuItemPatterns.CALENDAR_TIMER);
        LorePatterns.register(catalog);
        ProgressState.register(catalog);
        // Their file has patterns only, no example strings.
        catalog.observed(
                "SkyHanni HighlightPlaceableNpcs.kt stranded.highlightplacement.location (pattern only, no example strings)",
                IslandNpcPatterns.LOCATION);
        catalog.observed(
                "SkyHanni HighlightPlaceableNpcs.kt stranded.highlightplacement.clicktoset (pattern only, no example strings)",
                IslandNpcPatterns.SET);
        catalog.observed(
                "SkyHanni HighlightPlaceableNpcs.kt stranded.highlightplacement.clicktospawn (pattern only, no example strings)",
                IslandNpcPatterns.SPAWN);
        catalog.observed("SkyHanni CoralFishHelper.kt misc.coral.fish.shown", CoralFishPatterns.SHOWN);
        catalog.observed("SkyHanni CoralFishHelper.kt misc.coral.fish.name.colorless; Skysoft items.json (GORF_THE_FISH)",
                CoralFishPatterns.NAME);
        catalog.observed("SkyHanni TiaRelayHelper.kt", RelayPatterns.HEAR, RelayPatterns.DONE);
        catalog.observed("SkyHanni StewHelper.kt event.year-of-the-witch.stew-item", StewPatterns.ITEM);
        catalog.observed("SkyHanni StewHelper.kt", StewPatterns.REQUIRES, StewPatterns.EATEN, StewPatterns.READY);
        catalog.observed("SkyHanni BazaarApi.kt, live recordings 2026-12-14 and 2026-12-17", BAZAAR_SECTION,
                BAZAAR_BUTTON, BAZAAR_BACK);
        for (Type type : STORAGE) {
            catalog.add(type.pattern(), type.confidence(), type.source());
        }
        for (Type type : ALL) {
            catalog.add(type.pattern(), type.confidence(), type.source());
        }
    }

    /** The type of a cleaned menu title, with its detail, or empty if no type matches. */
    public static Optional<Recognised> recognise(PatternCatalog catalog, String title) {
        String text = title.strip();
        for (Type type : ALL) {
            Matcher matcher = catalog.match(type.pattern(), text);
            if (matcher != null) {
                String detail = matcher.pattern().namedGroups().containsKey("detail") ? matcher.group("detail") : null;
                if (detail == null && matcher.pattern().namedGroups().containsKey("page")) {
                    detail = matcher.group("page");
                }
                return Optional.of(new Recognised(type.id(), Optional.ofNullable(detail)));
            }
        }
        return Optional.empty();
    }

    /** Whether that title, recognised as a Bazaar page, still needs its items to prove it. */
    static boolean needsProof(PatternCatalog catalog, Recognised recognised, String title) {
        return recognised.type().equals("bazaar_item")
                && !catalog.compiled(BAZAAR_SECTION).matcher(title.strip()).matches();
    }

    /** Whether these are the items of a Bazaar product, or of a page of products. */
    static boolean bazaarPage(PatternCatalog catalog, List<MenuItem> items) {
        for (MenuItem item : items) {
            if (catalog.compiled(BAZAAR_BUTTON).matcher(item.name()).matches()
                    || item.name().equals("Go Back") && !item.lore().isEmpty()
                    && catalog.compiled(BAZAAR_BACK).matcher(item.lore().getFirst().strip()).matches()) {
                return true;
            }
        }
        return false;
    }

    /** A recognised title. */
    public record Recognised(String type, Optional<String> detail) {
    }

    /** Type ids, for docs and tests. */
    public static List<String> ids() {
        List<String> ids = new ArrayList<>();
        ALL.forEach(type -> ids.add(type.id()));
        return ids;
    }

    private static Type verified(String id, String regex, String... examples) {
        return new Type(id, TextPattern.of("menu." + id, regex, examples), Confidence.VERIFIED, LiveEvidence.SOURCE);
    }

    private static Type observed(String id, String source, String regex, String... examples) {
        return new Type(id, TextPattern.of("menu." + id, regex, examples), Confidence.OBSERVED, source);
    }
}
