package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.Map;
import java.util.Optional;

/**
 * Where an item was, as a short text that is saved. Never a title of a menu: those can hold the name
 * of another player.
 */
final class LostPlace {
    static final String CARRIED = "with_you";
    static final String AUCTIONS = "auctions";
    static final String PETS = "pets";
    /** Closed before anybody saw what lies in it. */
    static final String CHEST_UNREAD = "other_chest";
    private static final String PAGE = "page:", CHEST = "chest:";

    /** What each place is called after "last seen 2h ago". */
    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry(CARRIED, "with you"),
            Map.entry(AUCTIONS, "in the Auction House"),
            Map.entry(PETS, "in your Pets menu"),
            Map.entry("wardrobe", "in your wardrobe"),
            Map.entry("equipment", "in your equipment"),
            Map.entry("accessories", "in your Accessory Bag"),
            Map.entry("hunting", "in your hunting tools"),
            Map.entry("kat", "with Kat"),
            Map.entry("stash", "in your stash"),
            Map.entry("anvil", "in the Anvil"),
            Map.entry("craft", "in a crafting menu"),
            Map.entry("museum", "in the Museum"),
            Map.entry("minion", "in a minion"),
            Map.entry(CHEST_UNREAD, "in a chest"));

    /** Menus that keep items on pages or in sets of their own, by menu type. */
    private static final Map<String, String> KEEPS = Map.of("wardrobe", "wardrobe", "loadouts", "wardrobe",
            "equipment_and_stats", "equipment", "accessory_bag", "accessories", "pets", PETS, "pet_sitter", "kat", "stash", "stash");
    /** Menus an item can disappear in without a word. */
    private static final Map<String, String> SWALLOWS = Map.of("anvil", "anvil", "craft_item", "craft", "quick_crafting", "craft",
            "museum", "museum", "minion", "minion", "storage_chest", CHEST_UNREAD);

    private LostPlace() {}

    static String page(PageId id) { return PAGE + id.key(); }

    static String chest(Vec3 corner) { return CHEST + (int) corner.x() + " " + (int) corner.y() + " " + (int) corner.z(); }

    static boolean chest(String place) { return place.startsWith(CHEST); }

    /**
     * Where an item is that went into one of two places. When a look at the wrong one would call it gone, a place that is
     * never looked at in full stands for both.
     */
    static String either(String one, String two) {
        if (one.isEmpty() || one.equals(two)) return two;
        return !proves(one) ? one : !proves(two) ? two : CHEST_UNREAD;
    }

    private static boolean proves(String place) { return place.startsWith(PAGE) || chest(place); }

    static Optional<String> keeps(Menu menu) {
        String kept = KEEPS.get(menu.type());
        return kept != null ? Optional.of(kept) : HuntingTools.place(menu.title()).map(tool -> "hunting");
    }

    static Optional<String> swallows(Menu menu) { return Optional.ofNullable(SWALLOWS.get(menu.type())); }

    /** Empty for what is no place, such as a damaged save. */
    static Optional<String> label(String place) {
        if (place.startsWith(PAGE)) {
            return PageId.of(place.substring(PAGE.length())).filter(id -> id.kind() != Kind.RIFT).map(id -> "in "
                    + (id.kind() == Kind.VAULT ? "your " : "") + id.label());
        }
        if (chest(place)) {
            String corner = place.substring(CHEST.length());
            return corner.matches("-?\\d{1,8} -?\\d{1,8} -?\\d{1,8}") ? Optional.of("in the chest at " + corner) : Optional.empty();
        }
        return Optional.ofNullable(LABELS.get(place));
    }
}
