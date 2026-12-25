package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Bazaar product ids for the names its menus print, books and shards included. */
final class BazaarNames {
    /** Books whose id is an older name. Source: SkyHanni-REPO Enchants.json and SkyHanni RareDropMessages.kt. */
    private static final Map<String, String> RENAMED = Map.ofEntries(Map.entry("DUPLEX", "ULTIMATE_REITERATE"),
            Map.entry("PRISMATIC", "PRISTINE"), Map.entry("DRAIN", "SYPHON"), Map.entry("LOOTING", "LOOTING_NEW"),
            Map.entry("GRAVITY", "DRAGON_HUNTER"), Map.entry("WOODSPLITTER", "ARCANE"), Map.entry("PYROCLASM", "MAGMARIZER"),
            Map.entry("DRAGON_TRACER", "AIMING"), Map.entry("STRONG_VITALITY", "STRONG_MANA"),
            Map.entry("HARDENED_VITALITY", "HARDENED_MANA"), Map.entry("VAMPIRIC_VITALITY", "MANA_VAMPIRE"),
            Map.entry("VIVACIOUS_VITALITY", "FEROCIOUS_MANA"), Map.entry("TURBO_CACTI", "TURBO_CACTUS"),
            Map.entry("TURBO_COCOA", "TURBO_COCO"));

    private BazaarNames() {}

    /** Without the icon glyph a gemstone's name starts with. */
    static String plain(String shown) {
        return shown.replaceFirst("^[^\\p{L}\\p{N}]+", "").strip();
    }

    /** Empty for a name we cannot price for certain. */
    static Optional<String> id(String shown, Prices prices) {
        String name = plain(shown);
        var listed = prices.idForName(name);
        if (listed.isPresent()) return listed;
        var book = book(name, prices);
        if (book.isPresent()) return book.map(BookRoutes.Book::key);
        if (!name.endsWith(" Shard")) return Optional.empty();
        return Optional.of("SHARD_" + key(name.substring(0, name.length() - 6))).filter(id -> traded(id, prices));
    }

    /** "Legion V": the enchantment and level, when the Bazaar trades it at any level. */
    static Optional<BookRoutes.Book> book(String name, Prices prices) {
        int space = name.lastIndexOf(' ');
        if (space <= 0) return Optional.empty();
        int level = 0;
        for (int i = 1; i <= 10; i++) if (Format.roman(i).equals(name.substring(space + 1))) level = i;
        if (level == 0) return Optional.empty();
        String id = key(name.substring(0, space));
        for (String candidate : new String[] {RENAMED.getOrDefault(id, id), "ULTIMATE_" + id}) {
            var book = new BookRoutes.Book(candidate, level);
            // A level nobody offers has no price, its neighbours do.
            for (int i = 1; i <= 10; i++) if (traded(book.at(i).key(), prices)) return Optional.of(book);
        }
        return Optional.empty();
    }

    private static boolean traded(String id, Prices prices) {
        return prices.bazaarBuy(id).isPresent() || prices.bazaarSell(id).isPresent();
    }

    private static String key(String name) {
        return name.toUpperCase(Locale.ROOT).replaceAll("['’]", "").replaceAll("[^A-Z0-9]+", "_");
    }
}
