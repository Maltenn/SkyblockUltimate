package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MenuFocusPatterns.any;
import static io.github.maltenn.skyblockultimate.features.items.MenuFocusPatterns.is;

import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Predicate;

final class MenuFocusRules {
    private MenuFocusRules() {}

    interface PriceFacts {
        boolean loaded();
        boolean product(String id);
        /** The Bazaar product a stack sells as: books trade per enchantment and level, not by item id. */
        default String key(SkyblockItem item) { return item.id(); }
        /** Whether Hypixel's item list, which holds the NPC and Motes prices, knows this id. */
        default boolean listed(String id) { return false; }
        default OptionalDouble npc(String id) { return OptionalDouble.empty(); }
        /** Changes when Hypixel's item list or the kind of profile does: both come without an event. */
        default long version() { return 0; }
        /** What Hypixel's item list says, empty when it says nothing. */
        default Optional<Boolean> auctionable(String id) { return Optional.empty(); }
        default Optional<Boolean> tradeable(String id) { return Optional.empty(); }
        /** Whether Hypixel's item list says this can be salvaged. */
        default boolean salvages(String id) { return false; }
        default OptionalDouble motes(String id) { return OptionalDouble.empty(); }
        /** Coins for one at the Bazaar, empty on profiles that cannot sell there. */
        default OptionalDouble market(SkyblockItem item) { return OptionalDouble.empty(); }
    }

    enum Reason {
        AUCTION_BOUND("Soulbound: can't be auctioned"),
        TRADE_BOUND("Soulbound: can't be traded"),
        AUCTION_PRODUCT("Bazaar items can't be auctioned"),
        AUCTION_SACK("Sacks can't be auctioned"),
        TRADE_SACK("Sacks can't be traded"),
        AUCTION_REFUSED("Can't be auctioned"),
        TRADE_REFUSED("Can't be traded"),
        STORAGE_REFUSED("Can't go in storage"),
        NON_PRODUCT("Not sold at the Bazaar"),
        NON_ACCESSORY("Not an accessory"),
        NON_SACK("Not a sack"),
        NPC_REFUSES("The NPC doesn't buy this"),
        NPC_CHEAP("Sells for far more at the Bazaar"),
        DONATED_SELL("In your Museum: can't be sold"),
        DONATED_SALVAGE("In your Museum: can't be salvaged"),
        RECOMBOBULATED("Recombobulated: worth keeping"),
        NON_GEAR("Not gear"),
        NON_WEARABLE("Can't be worn"),
        CHEST_BOUND("Soulbound: can't go in a chest"),
        NON_POTION("Not a potion"),
        NON_SEED("Not a seed"),
        NON_WART("Not Nether Wart"),
        NON_CANDY("Not Spooky Candy"),
        NO_ATTRIBUTES("No attributes"),
        NO_COMPOST("Can't be composted"),
        NO_MOTES("No Motes for this"),
        NO_RIFT("Can't cross the Rift"),
        NON_EXCAVATOR("Not a chisel or scrap"),
        NON_FOSSIL("Not a fossil"),
        NON_BIRD_FOOD("Not bird food"),
        MENU("The SkyBlock Menu stays put");

        final String text;

        Reason(String text) {
            this.text = text;
        }
    }

    enum Group { AUCTION, BAZAAR, TRADE, ACCESSORY_BAG, SACK_OF_SACKS, NPC_SHOP, SALVAGE, STORAGE, ISLAND_CHEST,
        POTION_BAG, SEED_BASKET, WART_POUCH, CANDY_BAG, EQUIPMENT, FUSION, COMPOSTER, MOTES, RIFT_CHEST,
        EXCAVATOR, RESEARCH, BIRDFEEDER, OTHER }

    /** Ids as SkyHanni HideNotClickableItemsFeature.kt lists them; Cocoa Beans carry the old data value. */
    private static final Set<String> SEEDS = Set.of("SEEDS", "CARROT_ITEM", "POTATO_ITEM", "PUMPKIN_SEEDS", "SUGAR_CANE",
            "MELON_SEEDS", "CACTUS", "INK_SACK:3", "INK_SACK-3", "DOUBLE_PLANT", "MOONFLOWER", "WILD_ROSE");
    private static final Set<String> BIRD_FOOD = Set.of("BAG_OF_SEEDS", "WRIGGLEWORM", "YOGI_BERRY");
    private static final List<String> WEARABLE = List.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "NECKLACE",
            "BELT", "CLOAK", "GLOVES", "BRACELET", "CARNIVAL MASK", "HATCESSORY");
    private static final List<String> GEAR = List.of("SWORD", "BOW", "AXE", "HOE", "DRILL", "GAUNTLET", "SHOVEL",
            "WAND", "ROD", "WEAPON", "SHEARS", "ACCESSORY");
    /** A stack must gain this much at the Bazaar, and at least double, before selling it to an NPC looks wrong. */
    private static final double MARKET_GAIN = 10_000;

    /** The group of an open menu, with what only its contents or the island tell. */
    static Group group(Menu menu, String island) {
        return group(menu, island, MenuItemPatterns::shop);
    }

    /** @param shop as {@link MenuItemPatterns#shop} */
    static Group group(Menu menu, String island, Predicate<Menu> shop) {
        Group group = group(menu.type(), menu.title());
        if (group != Group.OTHER) return group == Group.MOTES && !rift(island) ? Group.OTHER : group;
        if (island.equals("private_island") && CHEST_TITLE.test(menu.title().strip())) return Group.ISLAND_CHEST;
        if (menu.known() || !shop.test(menu)) return Group.OTHER;
        return rift(island) ? Group.MOTES : Group.NPC_SHOP;
    }

    private static boolean rift(String island) {
        return island.equals("the_rift");
    }

    private record Titled(TitleMatch title, Group group) {
        Titled(TextPattern pattern, Group group) {
            this(new TitleMatch(pattern), group);
        }
    }

    private static final List<Titled> TITLES = List.of(new Titled(StoragePatterns.OVERVIEW, Group.STORAGE),
            new Titled(StoragePatterns.ENDER, Group.STORAGE), new Titled(StoragePatterns.BACKPACK, Group.STORAGE),
            new Titled(MenuFocusPatterns.POTION_BAG, Group.POTION_BAG),
            new Titled(MenuFocusPatterns.SEED_BASKET, Group.SEED_BASKET),
            new Titled(MenuFocusPatterns.WART_POUCH, Group.WART_POUCH),
            new Titled(MenuFocusPatterns.CANDY_BAG, Group.CANDY_BAG), new Titled(MenuFocusPatterns.FUSION, Group.FUSION),
            new Titled(MenuFocusPatterns.MOTES, Group.MOTES), new Titled(MenuFocusPatterns.RIFT_CHEST, Group.RIFT_CHEST),
            new Titled(MenuFocusPatterns.EXCAVATOR, Group.EXCAVATOR),
            new Titled(MenuFocusPatterns.RESEARCH, Group.RESEARCH),
            new Titled(MenuFocusPatterns.BIRDFEEDER, Group.BIRDFEEDER));
    private static final TitleMatch CHEST_TITLE = new TitleMatch(MenuFocusPatterns.CHEST);

    private static Group titled(String title) {
        String text = title.strip();
        for (int i = 0; i < TITLES.size(); i++) {
            if (TITLES.get(i).title().test(text)) return TITLES.get(i).group();
        }
        return Group.OTHER;
    }

    static Group group(String menuType, String title) {
        return switch (menuType) {
            case "auction_house", "create_bin_auction", "create_auction" -> Group.AUCTION;
            case "bazaar_category", "bazaar_item" -> Group.BAZAAR;
            case "player_trade" -> Group.TRADE;
            case "accessory_bag" -> Group.ACCESSORY_BAG;
            case "sack" -> MenuFocusPatterns.SACK_OF_SACKS.compiled().matcher(title).matches()
                    ? Group.SACK_OF_SACKS : Group.OTHER;
            case "salvage" -> Group.SALVAGE;
            case "equipment_and_stats" -> Group.EQUIPMENT;
            case "composter" -> Group.COMPOSTER;
            default -> titled(title);
        };
    }

    static Optional<Reason> reason(SkyblockItem item, String menuType, String title, PriceFacts prices) {
        return reason(item, group(menuType, title), prices);
    }

    static Optional<Reason> reason(SkyblockItem item, Group group, PriceFacts prices) {
        String id = item.id();
        if (id.isBlank() || group == Group.OTHER) return Optional.empty();
        if (id.equals("SKYBLOCK_MENU")) return Optional.of(Reason.MENU);
        boolean sack = id.endsWith("_SACK");
        switch (group) {
            case AUCTION, TRADE -> {
                boolean auction = group == Group.AUCTION;
                var bound = ItemPatterns.SOULBOUND.compiled().matcher("");
                for (String line : item.lore()) {
                    if (bound.reset(line).matches()) {
                        return Optional.of(auction ? Reason.AUCTION_BOUND : Reason.TRADE_BOUND);
                    }
                }
                var allowed = auction ? prices.auctionable(id) : prices.tradeable(id);
                // Hypixel's own yes beats everything we only conclude.
                if (allowed.orElse(false)) break;
                if (sack) return Optional.of(auction ? Reason.AUCTION_SACK : Reason.TRADE_SACK);
                // Before the plain refusal: it says where the item does sell.
                if (auction && prices.loaded() && prices.product(id)) return Optional.of(Reason.AUCTION_PRODUCT);
                if (allowed.isPresent()
                        || (auction ? MenuFocusItems.NOT_AUCTIONED : MenuFocusItems.NOT_TRADED).contains(id)) {
                    return Optional.of(auction ? Reason.AUCTION_REFUSED : Reason.TRADE_REFUSED);
                }
            }
            case BAZAAR -> {
                // A shard's item id does not say which product it is, so it stays unknown.
                if (prices.loaded() && !id.equals("ATTRIBUTE_SHARD") && !prices.product(prices.key(item))) return Optional.of(Reason.NON_PRODUCT);
            }
            case ACCESSORY_BAG -> {
                String type = item.type();
                if (!type.isBlank() && !type.endsWith("ACCESSORY") && !type.endsWith("HATCESSORY")) {
                    return Optional.of(Reason.NON_ACCESSORY);
                }
            }
            case SACK_OF_SACKS -> {
                if (!sack) return Optional.of(Reason.NON_SACK);
            }
            case NPC_SHOP -> {
                if (MuseumTooltip.donated(item)) return Optional.of(Reason.DONATED_SELL);
                if (item.recombobulated()) return Optional.of(Reason.RECOMBOBULATED);
                var npc = prices.npc(id);
                // The shop's own line proves a sale the item list does not know about.
                if (npc.isEmpty() && !any(MenuFocusPatterns.SELLABLE, item.lore())
                        && (id.equals("PET") || prices.listed(id))) return Optional.of(Reason.NPC_REFUSES);
                if (npc.isPresent()) {
                    int count = Math.max(1, item.count());
                    double here = npc.getAsDouble() * count;
                    double there = prices.market(item).orElse(0) * count;
                    if (there >= here * 2 && there - here >= MARKET_GAIN) return Optional.of(Reason.NPC_CHEAP);
                }
            }
            case SALVAGE -> {
                if (MuseumTooltip.donated(item)) return Optional.of(Reason.DONATED_SALVAGE);
                if (item.recombobulated()) return Optional.of(Reason.RECOMBOBULATED);
                // Gear on neither list stays bright: both lack some that can be salvaged, such as Kuudra armor.
                if (material(item) && !MenuFocusItems.SALVAGED.contains(id) && !prices.salvages(id)) {
                    return Optional.of(Reason.NON_GEAR);
                }
            }
            case ISLAND_CHEST -> {
                if (any(MenuFocusPatterns.OWN_SOULBOUND, item.lore())) return Optional.of(Reason.CHEST_BOUND);
            }
            case POTION_BAG -> {
                if (!id.equals("POTION") && !is(MenuFocusPatterns.POTION, item.name())) return Optional.of(Reason.NON_POTION);
            }
            case SEED_BASKET -> {
                if (!SEEDS.contains(id)) return Optional.of(Reason.NON_SEED);
            }
            case WART_POUCH -> {
                if (!id.equals("NETHER_STALK")) return Optional.of(Reason.NON_WART);
            }
            case CANDY_BAG -> {
                if (!is(MenuFocusPatterns.CANDY, item.name())) return Optional.of(Reason.NON_CANDY);
            }
            case EQUIPMENT -> {
                if (material(item) || !item.type().isBlank() && !ends(item.type(), WEARABLE)) {
                    return Optional.of(Reason.NON_WEARABLE);
                }
            }
            case FUSION -> {
                if (item.attribute("attributes").isEmpty()) return Optional.of(Reason.NO_ATTRIBUTES);
            }
            case COMPOSTER -> {
                // Only a Bazaar product proves what an unlisted item is not: a crop or fuel we never heard of stays bright
                // until the Bazaar sells it, and so does anything with a listed crop in its recipe.
                if (ends(item.type(), WEARABLE) || ends(item.type(), GEAR)
                        || prices.loaded() && prices.product(id) && !MenuFocusItems.COMPOSTED.contains(id)) {
                    return Optional.of(Reason.NO_COMPOST);
                }
            }
            case MOTES -> {
                if (prices.motes(id).isEmpty() && prices.listed(id)) return Optional.of(Reason.NO_MOTES);
            }
            case RIFT_CHEST -> {
                if (!any(MenuFocusPatterns.RIFT_ITEM, item.lore())) return Optional.of(Reason.NO_RIFT);
            }
            case EXCAVATOR -> {
                if (!id.equals("SUSPICIOUS_SCRAP") && (material(item) || !item.type().isBlank()
                        && !item.type().endsWith("CHISEL"))) return Optional.of(Reason.NON_EXCAVATOR);
            }
            case RESEARCH -> {
                if (!id.equals("HELIX") && !id.endsWith("_FOSSIL")) return Optional.of(Reason.NON_FOSSIL);
            }
            case BIRDFEEDER -> {
                if (!BIRD_FOOD.contains(id)) return Optional.of(Reason.NON_BIRD_FOOD);
            }
            case STORAGE -> {
                if (MenuFocusItems.NOT_STORED.contains(id)) return Optional.of(Reason.STORAGE_REFUSED);
            }
            case OTHER -> { }
        }
        return Optional.empty();
    }

    /** A rarity line without a type: materials and the like. Without the line nothing is known. */
    private static boolean material(SkyblockItem item) {
        return item.rarity().isPresent() && item.type().isBlank();
    }

    private static boolean ends(String type, List<String> kinds) {
        for (String kind : kinds) {
            if (type.endsWith(kind)) return true;
        }
        return false;
    }
}
