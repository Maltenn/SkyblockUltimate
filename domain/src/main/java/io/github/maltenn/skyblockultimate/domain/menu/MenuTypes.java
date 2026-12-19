package io.github.maltenn.skyblockultimate.domain.menu;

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

    /** Every built-in type, in matching order. */
    public static final List<Type> ALL = List.of(
            observed("terminal_starts_with", "Skyblocker StartsWithTerminal.java", "What starts with: '(?<detail>[A-Za-z])'\\?",
                    "What starts with: 'A'?", "What starts with: 'S'?"),
            verified("skyblock_menu", "SkyBlock Menu", "SkyBlock Menu"),
            verified("your_skills", "Your Skills", "Your Skills"),
            verified("skill", "(?<detail>\\w+) Skill", "Hunting Skill", "Farming Skill"),
            observed("chocolate_factory", "Skyblocker ChocolateFactorySolver.java / SkyHanni HoppityApi.kt", "Chocolate Factory", "Chocolate Factory"),
            verified("collections", "Collections", "Collections"),
            verified("collection_category", "(?<detail>[^➜]+) Collections", "Farming Collections", "Boss Collections"),
            verified("collection", "(?<detail>[^➜]+?) Collection(?: (?<tier>[IVXL]+))?",
                    "Carrot Collection", "Chili Pepper Collection IX"),
            verified("bestiary", "(?:\\(\\d+/\\d+\\) )?Bestiary(?: ➜ (?<detail>.+))?",
                    "Bestiary", "Bestiary ➜ Fishing", "(1/2) Bestiary ➜ Critter Safari"),
            verified("crafted_minions", paged("Crafted Minions"), "Crafted Minions"),
            verified("minion", "(?<detail>[\\w ]+ Minion) (?<tier>[IVX]+|[0-9]+)",
                    "Cobblestone Minion I", "Snow Minion XI", "Inferno Minion 1", "Inferno Minion II",
                    "Inferno Minion IX", "Inferno Minion VIII", "Inferno Minion I", "Chicken Minion XI", "Redstone Minion IV"),
            verified("bazaar_category", "Bazaar ➜ (?<detail>.+)", "Bazaar ➜ Farming"),
            verified("bazaar_item", "(?<category>[^➜]+) ➜ (?<detail>.+)", "Farming ➜ Wheat"),
            observed("create_bin_auction", "SkyHanni AuctionHouseCopyUnderbidPrice.kt, HideNotClickableItemsFeature.kt", "Create BIN Auction", "Create BIN Auction"),
            observed("create_auction", "SkyHanni HideNotClickableItemsFeature.kt", "Create Auction", "Create Auction"),
            verified("auction_house", "(?:Co-op )?Auction House", "Auction House", "Co-op Auction House"),
            verified("auctions_browser", "Auctions Browser", "Auctions Browser"),
            observed("your_bids", "SkyHanni OwnInventoryData.kt", paged("Your Bids"), "Your Bids", "(1/2) Your Bids"),
            observed("manage_auctions", "SkyHanni AuctionsHighlighter.kt", paged("Manage Auctions"), "Manage Auctions", "Manage Auctions (1/2)"),
            observed("auction_view", "SkyHanni OwnInventoryData.kt", "(?:BIN )?Auction View", "Auction View", "BIN Auction View"),
            verified("bank", "(?:Personal|Co-op) Bank Account", "Personal Bank Account"),
            verified("bank_deposit", "Bank Deposit", "Bank Deposit"),
            verified("bank_withdrawal", "Bank Withdrawal", "Bank Withdrawal"),
            observed("effects", "SkyHanni EffectApi.kt", paged("Active Effects"), "Active Effects", "(1/2) Active Effects"),
            verified("booster_cookie", "Booster Cookie", "Booster Cookie"),
            verified("community_shop", "Community Shop", "Community Shop"),
            verified("calendar", "Calendar and Events", "Calendar and Events"),
            verified("fast_travel", "Fast Travel", "Fast Travel"),
            observed("sack", "SkyHanni SackApi.kt / SBO DianaState.kt", "(?:.+ Sack|Sack of Sacks)", "Large Mining Sack", "Sack of Sacks"),
            verified("hub_selector", "SkyBlock Hub Selector", "SkyBlock Hub Selector"),
            verified("slayer_rng", "(?<detail>Slayer|[\\w ]+) RNG Meter", "Slayer RNG Meter", "Revenant Horror RNG Meter"),
            verified("slayer", "Slayer", "Slayer"),
            observed("quiver", "SkyHanni QuiverApi.kt", paged("Quiver"), "Quiver", "(1/2) Quiver", "Quiver (2/2)"),
            verified("pets", paged("Pets(?:: \"[^\"]*\")?"), "Pets", "Pets (1/3)", "Pets: \"e\" (1/2)"),
            verified("wardrobe", paged("(?:Wardrobe|Armor Sets)"), "Wardrobe (1/2)"),
            verified("accessory_bag", paged("Accessory Bag"), "Accessory Bag", "Accessory Bag (2/3)"),
            observed("your_bags", "SkyHanni MaxwellApi.kt", "Your Bags", "Your Bags"),
            observed("thaumaturgy", "SkyHanni MaxwellApi.kt", paged("Accessory Bag Thaumaturgy"), "Accessory Bag Thaumaturgy", "(1/2) Accessory Bag Thaumaturgy"),
            observed("stats_tuning", "SkyHanni MaxwellApi.kt", "Stats Tuning", "Stats Tuning"),
            verified("equipment_and_stats", paged("(?:Equipment Sets|Your Equipment(?: and Stats)?|Stats & Equipment)"),
                    "Your Equipment and Stats", "Your Equipment", "Stats & Equipment", "(1/2) Equipment Sets"),
            verified("profile_management", "Profile Management", "Profile Management"),
            verified("skyblock_leveling", "SkyBlock Leveling", "SkyBlock Leveling"),
            verified("museum", "Your Museum", "Your Museum"),
            verified("fairy_souls", "Fairy Souls Guide", "Fairy Souls Guide"),
            verified("enchant_item", "Enchant Item", "Enchant Item"),
            verified("anvil", "Anvil", "Anvil"),
            new Type("salvage", GuardMenus.SALVAGE, Confidence.OBSERVED, "SkyHanni HideNotClickableItemsFeature.kt / Skyblocker SalvageHelper.java"),
            new Type("player_trade", GuardMenus.TRADE, Confidence.OBSERVED, "SkyHanni TradeValue.kt"),
            new Type("craft_item", GuardMenus.CRAFT_ITEM, Confidence.OBSERVED, "SkyHanni QuickCraftFeatures.kt"),
            new Type("quick_crafting", GuardMenus.QUICK_CRAFTING, Confidence.OBSERVED, "SkyHanni QuickCraftFeatures.kt"),
            verified("croesus", "(?:\\((?<page>\\d+/\\d+)\\) )?Croesus", "Croesus", "(1/3) Croesus"),
            observed("vesuvius", "Skyblocker CroesusHelper.java", "(?:\\((?<page>\\d+/\\d+)\\) )?Vesuvius", "Vesuvius", "(2/2) Vesuvius"),
            observed("dungeon_rewards", "SkyHanni InstanceChestAPI.kt", "(?:Master )?Catacombs - Flo(?:or (?<detail>[IV]+)|.*)",
                    "Catacombs - Floor VII", "Master Catacombs - Floor VII", "Master Catacombs - Flo",
                    "Master Catacombs - Floor II", "Catacombs - Floor V"),
            observed("kuudra_rewards", "SkyHanni InstanceChestAPI.kt", "Kuudra - (?<detail>.+)", "Kuudra - Infernal Tier", "Kuudra - Infernal"),
            verified("party_finder", "Party Finder", "Party Finder"),
            verified("contacts", paged("(?:Contacts Directory|Abiphone(?: Flip[+])?(?:: [A-Za-z0-9 -]+)?)"), "Contacts Directory"),
            verified("composter", "Composter", "Composter"),
            verified("composter_upgrades", "Composter Upgrades", "Composter Upgrades"),
            verified("garden_upgrades", "Garden Upgrades", "Garden Upgrades"),
            observed("crop_milestones", "SkyHanni GardenCropMilestoneInventory.kt", paged("Crop Milestones"), "Crop Milestones"),
            verified("heart_of_the_forest", "Heart of the Forest", "Heart of the Forest"),
            observed("heart_of_the_mountain", "SkyHanni HotmData.kt", "Heart of the Mountain", "Heart of the Mountain"),
            verified("melody", "Melody(?: ♫)?", "Melody", "Melody ♫"),
            verified("harp", "Harp - (?<detail>.+)", "Harp - Hymn to the Joy"),
            verified("loadouts", paged("Loadouts?"), "(1/3) Loadouts", "(2/3) Loadouts", "(1/3) Loadout"),
            verified("confirm", "Confirm", "Confirm"));

    // Current pages precede the title. Older screens placed them after it.
    private static String paged(String title) {
        return "(?:\\((?<page>\\d+/\\d+)\\) " + title + "|" + title + "(?: \\((?<detail>\\d+/\\d+)\\))?)";
    }

    private MenuTypes() {
    }

    public static void register(PatternCatalog catalog) {
        GuardMenus.registerButtons(catalog);
        LorePatterns.register(catalog);
        for (Type type : ALL) {
            catalog.add(type.pattern(), type.confidence(), type.source());
        }
    }

    /** The type of a cleaned menu title, with its detail, or empty if no type matches. */
    public static Optional<Recognised> recognise(PatternCatalog catalog, String title) {
        for (Type type : ALL) {
            Matcher matcher = catalog.compiled(type.pattern()).matcher(title.strip());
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

    private static Type verified(String id, String regex, String... examples) {
        return new Type(id, TextPattern.of("menu." + id, regex, examples), Confidence.VERIFIED, LiveEvidence.SOURCE);
    }

    private static Type observed(String id, String source, String regex, String... examples) {
        return new Type(id, TextPattern.of("menu." + id, regex, examples), Confidence.OBSERVED, source);
    }
}
