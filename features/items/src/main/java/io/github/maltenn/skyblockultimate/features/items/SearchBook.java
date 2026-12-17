package io.github.maltenn.skyblockultimate.features.items;

import java.util.*;

record SearchBook(List<String> saved, List<String> recent) {
    enum Source { SAVED, RECENT, NAME }
    record Entry(String text, Source source) {}

    SearchBook(String saved, String recent) {
        this(parse(saved), parse(recent));
    }

    static String plain(String text) {
        return text.replace("§", "").replace('\n', ' ').replace('\r', ' ').strip();
    }

    private static String clean(String text) {
        String value = plain(text.replace(';', ' '));
        return value.substring(0, Math.min(40, value.length())).stripTrailing();
    }

    private static List<String> parse(String text) {
        Set<String> seen = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        return Arrays.stream(text.split(";")).map(SearchBook::clean)
                .filter(s -> !s.isEmpty() && seen.add(s)).toList();
    }

    String formatRecent() {
        return String.join("; ", recent);
    }

    SearchBook remember(String query, int limit) {
        String value = clean(query);
        if (limit == 0 || value.isEmpty()) return this;
        var updated = new ArrayList<String>();
        updated.add(value);
        for (String s : recent) {
            if (updated.size() == limit) break;
            if (!s.equalsIgnoreCase(value)) updated.add(s);
        }
        return new SearchBook(saved, List.copyOf(updated));
    }

    List<Entry> entries(Collection<String> names) {
        Map<String, Entry> unique = new LinkedHashMap<>();
        add(unique, saved, Source.SAVED);
        add(unique, recent, Source.RECENT);
        add(unique, names, Source.NAME);
        return List.copyOf(unique.values());
    }

    private static void add(Map<String, Entry> entries, Collection<String> values, Source source) {
        for (String value : values) entries.putIfAbsent(value.toLowerCase(Locale.ROOT), new Entry(value, source));
    }

    List<Entry> numbered() {
        return entries(List.of()).stream().limit(9).toList();
    }

    List<Entry> best(String prefix, Collection<String> names) {
        if (prefix.length() == 2 && prefix.startsWith("#")) {
            int index = prefix.charAt(1) - '1';
            var options = numbered();
            if (index >= 0 && index < 9) return index < options.size() ? List.of(options.get(index)) : List.of();
        }
        String key = prefix.toLowerCase(Locale.ROOT);
        record Match(Entry entry, boolean containsOnly) {}
        var top = new ArrayList<Match>();
        var order = Comparator.comparing(Match::containsOnly).thenComparing(m -> m.entry().source())
                .thenComparingInt(m -> m.entry().text().length());
        for (Entry entry : entries(names)) {
            int pos = entry.text().toLowerCase(Locale.ROOT).indexOf(key);
            if (pos < 0) continue;
            var match = new Match(entry, pos > 0);
            int i = 0;
            while (i < top.size() && order.compare(top.get(i), match) <= 0) i++;
            if (i < 4) top.add(i, match);
            if (top.size() > 4) top.removeLast();
        }
        return top.stream().map(Match::entry).toList();
    }
}
