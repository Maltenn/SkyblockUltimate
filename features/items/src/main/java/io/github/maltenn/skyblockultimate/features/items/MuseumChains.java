package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MuseumEntry;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.*;

final class MuseumChains {
    record Entry(String id, int xp, String skill, boolean special, boolean bound, List<String> pieces) {}

    final Map<String, Entry> entries = new HashMap<>();
    private final Map<String, List<String>> memberships = new HashMap<>();
    private final Map<String, Set<String>> children = new HashMap<>();
    private final Map<String, String> sets = new HashMap<>();
    private final Map<String, String> aliases = new HashMap<>();
    private Map<String, Set<String>> named;
    private long version;

    MuseumChains(List<MuseumEntry> source) {
        var groups = new HashMap<String, List<MuseumEntry>>();
        for (var item : source) {
            String key = item.set().orElse(item.id());
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(item);
            memberships.computeIfAbsent(item.id(), ignored -> new ArrayList<>()).add(key);
            item.set().ifPresent(set -> sets.put(normalize(set), key));
            item.mapped().forEach(alias -> aliases.put(alias, item.id()));
            item.upgradeTo().ifPresent(parent -> children.computeIfAbsent(parent, ignored -> new HashSet<>()).add(key));
        }
        groups.forEach((id, parts) -> {
            var first = parts.getFirst();
            entries.put(id, new Entry(id, first.xp(), first.skillCategory(), first.special(),
                    parts.stream().anyMatch(MuseumEntry::soulbound),
                    parts.stream().map(MuseumEntry::id).distinct().sorted().toList()));
        });
    }

    private static String normalize(String name) {
        return name.strip().toUpperCase(Locale.ROOT).replace(' ', '_');
    }

    /**
     * The set a menu name stands for. The menu says "Necron's Armor" where the catalogue has
     * POWER_WITHER, so the words the piece names share come first, then the ID without its suffix.
     */
    String set(String name, Prices prices) {
        String exact = sets.get(normalize(name));
        if (exact != null) return exact;
        var match = MuseumPatterns.SET.compiled().matcher(name.strip());
        if (!match.matches() || prices.idForName(name).isPresent()) return null;
        String stem = normalize(match.group("of") != null ? match.group("of") : match.group("stem"));
        if (named == null || version != prices.catalogVersion()) {
            version = prices.catalogVersion();
            named = pieceNames(prices);
        }
        var byPieces = named.get(stem);
        if (byPieces != null) return byPieces.size() == 1 ? byPieces.iterator().next() : null;
        return sets.getOrDefault(stem, stem.endsWith("'S") ? sets.get(stem.substring(0, stem.length() - 2)) : null);
    }

    /** Sets by the leading words that all their piece names share. */
    private Map<String, Set<String>> pieceNames(Prices prices) {
        var result = new HashMap<String, Set<String>>();
        for (String set : sets.values()) {
            String[] shared = null;
            int count = 0;
            for (String piece : entries.get(set).pieces()) {
                String[] words = normalize(prices.nameForId(piece).orElse("")).split("_");
                if (shared == null) {
                    shared = words;
                    count = words.length - 1; // The last word names the piece itself.
                }
                int same = 0;
                while (same < Math.min(count, words.length) && words[same].equals(shared[same])) same++;
                count = same;
            }
            if (count > 0) result.computeIfAbsent(String.join("_", Arrays.copyOf(shared, count)),
                    ignored -> new HashSet<>()).add(set);
        }
        return result;
    }
    String base(String id) { return aliases.getOrDefault(id, id); }
    List<String> keys(String id) { return memberships.getOrDefault(base(id), List.of()); }

    Set<String> covered(String id) {
        var result = new HashSet<String>();
        var queue = new ArrayDeque<String>();
        queue.add(id);
        while (!queue.isEmpty()) {
            for (String child : children.getOrDefault(queue.remove(), Set.of())) {
                if (result.add(child)) queue.add(child);
            }
        }
        result.remove(id);
        return result;
    }
}
