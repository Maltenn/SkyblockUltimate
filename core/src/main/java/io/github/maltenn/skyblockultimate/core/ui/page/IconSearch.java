package io.github.maltenn.skyblockultimate.core.ui.page;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/** Finds an item to draw by the words of its name: "aspect end" is the Aspect of the End. */
public final class IconSearch {
    /** As many as fit beside the list on the smallest screen. */
    static final int MOST = 12;
    static final int STEP = 18;
    static final IconSearch NONE = new IconSearch(Map::of);

    /** @param id what the painter draws, as {@code minecraft:compass} or {@code ASPECT_OF_THE_END} */
    public record Icon(String id, String name) {}

    private record Entry(Icon icon, String words) {}

    private final Supplier<Map<String, String>> items;
    private List<Entry> entries;

    /** @param items id to name, asked for once, when somebody first searches */
    public IconSearch(Supplier<Map<String, String>> items) {
        this.items = items;
    }

    /** The best matches, the plainest names first. Nothing typed finds nothing. */
    public List<Icon> find(String typed) {
        String text = words(typed);
        if (text.isEmpty()) return List.of();
        if (entries == null) {
            var all = new ArrayList<Entry>();
            items.get().forEach((id, name) -> all.add(new Entry(new Icon(id, name), " " + words(name) + " " + words(id) + " ")));
            entries = List.copyOf(all);
        }
        String[] parts = text.split(" ");
        return entries.stream().filter(entry -> {
            for (String part : parts) if (!entry.words.contains(part)) return false;
            return true;
        }).sorted(Comparator.comparingInt((Entry entry) -> rank(entry, text))
                .thenComparingInt(entry -> entry.icon.name.length())
                .thenComparing(entry -> entry.icon.id)).limit(MOST).map(Entry::icon).toList();
    }

    private static int rank(Entry entry, String text) {
        if (words(entry.icon.name).equals(text) || words(entry.icon.id).equals(text)) return 0;
        if (entry.words.startsWith(" " + text)) return 1;
        return entry.words.contains(" " + text) ? 2 : 3;
    }

    private static String words(String text) {
        String plain = text.strip().toLowerCase(Locale.ROOT);
        if (plain.startsWith("minecraft:")) plain = plain.substring(10);
        return plain.replace("'", "").replaceAll("[^a-z0-9]+", " ").strip();
    }
}
