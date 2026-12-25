package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

final class WikiTitles {
    /** @param plain the page on the old official wiki, where an enchantment's page is only its name */
    record WikiTarget(String title, String query, String plain) {
        WikiTarget(String title, String query) { this(title, query, title); }
    }

    /** Source: SkyHanni PetStoragePatterns.kt; OBSERVED */
    static final TextPattern PET = TextPattern.of("items.wiki.pet",
            "⭐? *\\[Lvl [0-9,]+\\] (?:\\[[^]]+] )?(?<pet>.+?)(?: ✦)?",
            "[Lvl 8] Squid", "[Lvl 100] Hermit Crab", "[Lvl 200] [122✦] Golden Dragon", "[Lvl 67] T-Rex",
            " [Lvl 100] Hedgehog", " [Lvl 68] Blaze", " [Lvl 51] Kuudra", " [Lvl 100] Flying Fish",
            " [Lvl 100] Chicken ✦", " [Lvl 200] [122✦] Golden Dragon", " [Lvl 67] T-Rex", "[Lvl 100] Griffin ✦",
            "⭐ [Lvl 1] Bee", "[Lvl 100] Golden Dragon", "[Lvl 1] [Skin] Bee");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern PROGRESS = TextPattern.of("items.wiki.progress",
            "(?<base>.*?) \\([^()]*\\)", "Wheat (1/10)");
    /** Source: Skyblocker ItemUtils.java; OBSERVED */
    static final TextPattern COUNT = TextPattern.of("items.wiki.count",
            "(?<base>.+) x[0-9,]+", "Wheat x64", "Wheat x1,000");
    private static final Set<String> FILLERS = Set.of("", "filler", "glass pane");

    private WikiTitles() {}

    static String clean(ItemKeyPressed event) {
        var text = new StringBuilder();
        String name = event.name();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '§') {
                i++;
            } else if (c != '✪' && c != '★' && (c < '➊' || c > '➎')) {
                if (!Character.isWhitespace(c)) text.append(c);
                else if (!text.isEmpty() && text.charAt(text.length() - 1) != ' ') text.append(' ');
            }
        }
        String result = text.toString().strip();
        if (result.startsWith("✔ ") || result.startsWith("✖ ")) result = result.substring(2);
        int space = result.indexOf(' ');
        if (space > 0 && result.substring(0, space).equalsIgnoreCase(
                event.item().flatMap(SkyblockItem::reforge).orElse(""))) {
            result = result.substring(space + 1);
        }
        for (var pattern : new TextPattern[]{COUNT, PROGRESS, COUNT}) {
            var match = pattern.compiled().matcher(result);
            if (match.matches()) result = match.group("base");
        }
        return result;
    }

    static Optional<WikiTarget> resolve(ItemKeyPressed event, Function<String, Optional<String>> catalog) {
        String query = clean(event);
        String lower = query.toLowerCase(Locale.ROOT);
        String id = event.item().map(SkyblockItem::id).orElse("");
        if (ItemPatterns.NAVIGATION.compiled().matcher(query).matches() || FILLERS.contains(lower) || lower.endsWith(" glass pane") || id.equals("SKYBLOCK_MENU")
                || id.equals("GLASS_PANE") || id.endsWith("STAINED_GLASS_PANE")) {
            return Optional.empty();
        }
        var pet = PET.compiled().matcher(query);
        String title;
        String plain = null;
        if (pet.matches()) {
            title = pet.group("pet") + " Pet";
        } else if (event.item().flatMap(SkyblockItem::pet).isPresent()) {
            title = query + " Pet";
        } else if (id.equals("ENCHANTED_BOOK")) {
            var keys = event.item().orElseThrow().enchantments().keySet();
            title = "Enchanted Book";
            if (keys.size() == 1) {
                String key = keys.iterator().next();
                String name = EnchantBooks.load().find(key).map(EnchantBooks.Book::name)
                        .orElseGet(() -> ProductNames.enchantmentName(key));
                title = name + " Enchantment";
                // The other Wisdom is a stat. Source: NotEnoughUpdates-REPO items, the link of ULTIMATE_WISDOM.
                plain = name.equals("Wisdom") ? "Wisdom (Enchantment)" : name;
            }
        } else if (!id.isEmpty()) {
            title = catalog.apply(id).filter(s -> !s.isBlank()).orElse(query);
        } else {
            var bonus = ItemPatterns.BONUS.compiled().matcher(query);
            title = bonus.matches() ? bonus.group("event") : query;
            if (ItemPatterns.ELECTION.compiled().matcher(title).matches()) title = "Mayor";
        }
        return Optional.of(new WikiTarget(title, query, plain == null ? title : plain));
    }
}
