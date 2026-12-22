package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MuseumEntry;
import java.util.*;

final class MuseumChains {
    record Entry(String id, int xp, String skill, boolean special, boolean bound, List<String> pieces) {}

    final Map<String, Entry> entries = new HashMap<>();
    private final Map<String, List<String>> memberships = new HashMap<>();
    private final Map<String, Set<String>> children = new HashMap<>();
    private final Map<String, String> sets = new HashMap<>();
    private final Map<String, String> aliases = new HashMap<>();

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

    String set(String name) { return sets.get(normalize(name)); }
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
