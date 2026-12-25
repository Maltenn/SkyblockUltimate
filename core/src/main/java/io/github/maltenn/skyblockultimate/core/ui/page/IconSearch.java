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

    /** Everything about an item that one typed letter asks for, made once. */
    private record Entry(Icon icon, String name, String id, String words) {}

    private record Hit(Entry entry, int rank) {}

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
            items.get().forEach((id, name) -> {
                String byName = words(name), byId = words(id);
                all.add(new Entry(new Icon(id, name), byName, byId, " " + byName + " " + byId + " "));
            });
            entries = List.copyOf(all);
        }
        String[] parts = text.split(" ");
        return entries.stream().filter(entry -> {
            for (String part : parts) if (!entry.words.contains(part)) return false;
            return true;
        }).map(entry -> new Hit(entry, rank(entry, text))).sorted(Comparator.comparingInt(Hit::rank)
                .thenComparingInt(hit -> hit.entry.icon.name.length())
                .thenComparing(hit -> hit.entry.icon.id)).limit(MOST).map(hit -> hit.entry.icon).toList();
    }

    private static int rank(Entry entry, String text) {
        if (entry.name.equals(text) || entry.id.equals(text)) return 0;
        if (entry.words.startsWith(" " + text)) return 1;
        return entry.words.contains(" " + text) ? 2 : 3;
    }

    private static String words(String text) {
        String plain = text.strip().toLowerCase(Locale.ROOT);
        if (plain.startsWith("minecraft:")) plain = plain.substring(10);
        return plain.replace("'", "").replaceAll("[^a-z0-9]+", " ").strip();
    }
}
