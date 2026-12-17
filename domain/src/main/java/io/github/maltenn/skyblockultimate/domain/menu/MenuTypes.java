package io.github.maltenn.skyblockultimate.domain.menu;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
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
 * <p>Titles come from the wiki's {@code /UI} pages (docs/game/) and are unverified until a recording
 * contains them, except where the reference mods' own tests show the same title.
 */
public final class MenuTypes {
    private static final String WIKI = "wiki /UI pages (docs/game)";
    private static final String REFERENCE = "reference-mod pattern tests";

    /** One menu type. */
    public record Type(String id, TextPattern pattern, Confidence confidence, String source) {
        public Type {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(pattern, "pattern");
        }
    }

    /** Every built-in type, in matching order. */
    public static final List<Type> ALL = List.of(
            referenced("Skyblocker StartsWithTerminal.java", "terminal_starts_with", "What starts with: '(?<detail>[A-Za-z])'\\?",
                    "What starts with: 'A'?", "What starts with: 'S'?"),
            observed("skyblock_menu", "SkyBlock Menu", "SkyBlock Menu"),
            observed("your_skills", "Your Skills", "Your Skills"),
            wiki("skill", "(?<detail>\\w+) Skill", "Hunting Skill", "Farming Skill"),
            referenced("Skyblocker ChocolateFactorySolver.java", "chocolate_factory", "Chocolate Factory", "Chocolate Factory"),
            wiki("collections", "Collections", "Collections"),
            observed("collection_category", "(?<detail>\\w+) Collections", "Farming Collections", "Boss Collections"),
            observed("collection", "(?<detail>[\\w' ]+?) Collection(?: (?<tier>[IVXL]+))?",
                    "Carrot Collection", "Chili Pepper Collection IX"),
            referenced("SkyHanni BestiaryApi.kt", "bestiary", "Bestiary", "Bestiary"),
            observed("crafted_minions", paged("Crafted Minions"), "Crafted Minions"),
            wiki("minion", "(?<detail>[\\w ]+ Minion) (?<tier>[IVX]+|[0-9]+)",
                    "Cobblestone Minion I", "Snow Minion XI", "Inferno Minion 1", "Inferno Minion II",
                    "Inferno Minion IX", "Inferno Minion VIII", "Inferno Minion I", "Chicken Minion XI", "Redstone Minion IV"),
            wiki("bazaar_category", "Bazaar ➜ (?<detail>.+)", "Bazaar ➜ Farming"),
            wiki("bazaar_item", "(?<category>[^➜]+) ➜ (?<detail>.+)", "Farming ➜ Wheat"),
            referenced("SkyHanni AuctionHouseCopyUnderbidPrice.kt", "create_bin_auction", "Create BIN Auction", "Create BIN Auction"),
            referenced("SkyHanni HideNotClickableItemsFeature.kt", "create_auction", "Create Auction", "Create Auction"),
            wiki("auction_house", "(?:Co-op )?Auction House", "Auction House", "Co-op Auction House"),
            wiki("auctions_browser", "Auctions Browser", "Auctions Browser"),
            referenced("SkyHanni OwnInventoryData.kt", "your_bids", paged("Your Bids"), "Your Bids", "(1/2) Your Bids"),
            referenced("SkyHanni AuctionsHighlighter.kt", "manage_auctions", paged("Manage Auctions"), "Manage Auctions", "Manage Auctions (1/2)"),
            referenced("SkyHanni OwnInventoryData.kt", "auction_view", "(?:BIN )?Auction View", "Auction View", "BIN Auction View"),
            wiki("bank", "(?:Personal|Co-op) Bank Account", "Personal Bank Account"),
            wiki("bank_deposit", "Bank Deposit", "Bank Deposit"),
            wiki("bank_withdrawal", "Bank Withdrawal", "Bank Withdrawal"),
            referenced("SkyHanni EffectApi.kt", "effects", paged("Active Effects"), "Active Effects", "(1/2) Active Effects"),
            wiki("booster_cookie", "Booster Cookie", "Booster Cookie"),
            wiki("community_shop", "Community Shop", "Community Shop"),
            wiki("calendar", "Calendar and Events", "Calendar and Events"),
            wiki("fast_travel", "Fast Travel", "Fast Travel"),
            referenced("SkyHanni SackApi.kt", "sack", "(?:.+ Sack|Sack of Sacks)", "Large Mining Sack", "Sack of Sacks"),
            wiki("hub_selector", "SkyBlock Hub Selector", "SkyBlock Hub Selector"),
            wiki("slayer_rng", "(?<detail>Slayer|[\\w ]+) RNG Meter", "Slayer RNG Meter", "Revenant Horror RNG Meter"),
            wiki("slayer", "Slayer", "Slayer"),
            referenced("SkyHanni QuiverApi.kt", "quiver", paged("Quiver"), "Quiver", "(1/2) Quiver", "Quiver (2/2)"),
            wiki("pets", paged("Pets"), "Pets", "Pets (1/3)"),
            wiki("wardrobe", paged("(?:Wardrobe|Armor Sets)"), "Wardrobe (1/2)"),
            wiki("accessory_bag", paged("Accessory Bag"), "Accessory Bag", "Accessory Bag (2/3)"),
            referenced("SkyHanni MaxwellApi.kt", "your_bags", "Your Bags", "Your Bags"),
            referenced("SkyHanni MaxwellApi.kt", "thaumaturgy", paged("Accessory Bag Thaumaturgy"), "Accessory Bag Thaumaturgy", "(1/2) Accessory Bag Thaumaturgy"),
            referenced("SkyHanni MaxwellApi.kt", "stats_tuning", "Stats Tuning", "Stats Tuning"),
            wiki("equipment_and_stats", paged("(?:Equipment Sets|Your Equipment(?: and Stats)?|Stats & Equipment)"),
                    "Your Equipment and Stats", "Your Equipment", "Stats & Equipment", "(1/2) Equipment Sets"),
            wiki("profile_management", "Profile Management", "Profile Management"),
            wiki("skyblock_leveling", "SkyBlock Leveling", "SkyBlock Leveling"),
            wiki("museum", "Your Museum", "Your Museum"),
            wiki("fairy_souls", "Fairy Souls Guide", "Fairy Souls Guide"),
            wiki("enchant_item", "Enchant Item", "Enchant Item"),
            wiki("anvil", "Anvil", "Anvil"),
            new Type("salvage", GuardMenus.SALVAGE, Confidence.OBSERVED, "SkyHanni HideNotClickableItemsFeature.kt"),
            new Type("player_trade", GuardMenus.TRADE, Confidence.OBSERVED, "SkyHanni TradeValue.kt"),
            new Type("craft_item", GuardMenus.CRAFT_ITEM, Confidence.OBSERVED, "SkyHanni QuickCraftFeatures.kt"),
            new Type("quick_crafting", GuardMenus.QUICK_CRAFTING, Confidence.OBSERVED, "SkyHanni QuickCraftFeatures.kt"),
            referenced("SkyHanni CroesusChestTracker.kt", "croesus", "(?:\\((?<page>\\d+/\\d+)\\) )?Croesus", "Croesus", "(1/3) Croesus"),
            referenced("Skyblocker CroesusHelper.java", "vesuvius", "(?:\\((?<page>\\d+/\\d+)\\) )?Vesuvius", "Vesuvius", "(2/2) Vesuvius"),
            referenced("SkyHanni InstanceChestAPI.kt", "dungeon_rewards", "(?:Master )?Catacombs - Floor (?<detail>[IV]+)",
                    "Catacombs - Floor VII", "Master Catacombs - Floor VII",
                    "Master Catacombs - Floor II", "Catacombs - Floor V"),
            referenced("SkyHanni InstanceChestAPI.kt", "kuudra_rewards", "Kuudra - (?<detail>.+)", "Kuudra - Infernal Tier", "Kuudra - Infernal"),
            wiki("party_finder", "Party Finder", "Party Finder"),
            wiki("contacts", paged("(?:Contacts Directory|Abiphone(?: Flip[+])?(?:: [A-Za-z0-9 -]+)?)"), "Contacts Directory"),
            wiki("composter", "Composter", "Composter"),
            wiki("composter_upgrades", "Composter Upgrades", "Composter Upgrades"),
            wiki("garden_upgrades", "Garden Upgrades", "Garden Upgrades"),
            new Type("crop_milestones", TextPattern.of("menu.crop_milestones", paged("Crop Milestones"),
                    "Crop Milestones"), Confidence.OBSERVED, "SkyHanni GardenCropMilestoneInventory.kt"),
            wiki("heart_of_the_forest", "Heart of the Forest", "Heart of the Forest"),
            new Type("heart_of_the_mountain", TextPattern.of("menu.heart_of_the_mountain", "Heart of the Mountain", "Heart of the Mountain"),
                    Confidence.OBSERVED, "SkyHanni HotmData.kt"),
            wiki("melody", "Melody(?: ♫)?", "Melody", "Melody ♫"),
            observed("harp", "Harp - (?<detail>.+)", "Harp - Hymn to the Joy"),
            observed("loadouts", paged("Loadouts?"), "(1/3) Loadouts", "(2/3) Loadouts", "(1/3) Loadout"),
            wiki("confirm", "Confirm", "Confirm"));

    // Current pages precede the title. Older screens placed them after it.
    private static String paged(String title) {
        return "(?:\\((?<page>\\d+/\\d+)\\) " + title + "|" + title + "(?: \\((?<detail>\\d+/\\d+)\\))?)";
    }

    private MenuTypes() {
    }

    public static void register(PatternCatalog catalog) {
        GuardMenus.registerButtons(catalog);
        for (Type type : ALL) {
            String key = type.pattern().key().value();
            catalog.add(type.pattern(), LiveEvidence.confidence(key, type.confidence()), LiveEvidence.source(key, type.source()));
        }
    }

    /** The type of a cleaned menu title, with its detail, or empty if no type matches. */
    public static Optional<Recognised> recognise(PatternCatalog catalog, String title) {
        for (Type type : ALL) {
            Matcher matcher = catalog.compiled(type.pattern()).matcher(title);
            if (matcher.matches()) {
                String detail = matcher.pattern().namedGroups().containsKey("detail") ? matcher.group("detail") : null;
                if (detail == null && matcher.pattern().namedGroups().containsKey("page")) {
                    detail = matcher.group("page");
                }
                return Optional.of(new Recognised(type.id(), Optional.ofNullable(detail)));
            }
        }
        return Optional.empty();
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

    private static Type referenced(String source, String id, String regex, String... examples) {
        return new Type(id, TextPattern.of("menu." + id, regex, examples), Confidence.OBSERVED, source);
    }

    private static Type wiki(String id, String regex, String... examples) {
        return new Type(id, TextPattern.of("menu." + id, regex, examples), Confidence.UNVERIFIED, WIKI);
    }

    private static Type observed(String id, String regex, String... examples) {
        return new Type(id, TextPattern.of("menu." + id, regex, examples), Confidence.OBSERVED, REFERENCE);
    }
}
