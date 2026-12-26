package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Which of the six parts for Professor Robot the player has: found in chests, carried or in the sacks. */
final class RobotParts {
    static final Map<String, String> IDS = NucleusCosts.PARTS.stream().collect(Collectors.toUnmodifiableMap(
            name -> name, name -> name.toUpperCase(Locale.ROOT).replace(' ', '_')));

    private static final String HAVE = "parts", HANDED = "parts_handed";
    private final Tracker tracker;
    private final Map<String, Long> have = new HashMap<>();
    private final Set<String> handed = new HashSet<>();
    private Map<String, Long> carried = Map.of();

    RobotParts(Tracker tracker) {
        this.tracker = tracker;
        reload();
    }

    /** Reads this profile's parts. A saved name nobody knows is dropped. */
    void reload() {
        have.clear();
        handed.clear();
        tracker.label(HAVE).ifPresent(text -> text.lines().filter(NucleusCosts.PARTS::contains)
                .forEach(name -> have.merge(name, 1L, Long::sum)));
        tracker.label(HANDED).ifPresent(text -> text.lines().filter(NucleusCosts.PARTS::contains).forEach(handed::add));
    }

    void found(String name, long count) {
        if (!NucleusCosts.PARTS.contains(name)) return;
        have.merge(name, Math.min(count, 64), (a, b) -> Math.min(64, a + b));
        save();
    }

    /** Professor Robot took a part. The line for the last one no longer names it. */
    void professor(TextMatch line) {
        String part = line.group("part");
        if (part != null) {
            if (NucleusCosts.PARTS.contains(part) && handed.add(part)) take(part);
        } else if (line.group("all") != null) {
            // Only a hand-in seen from its start says which one was the last.
            if (handed.size() == NucleusCosts.PARTS.size() - 1) {
                for (String name : NucleusCosts.PARTS) if (!handed.contains(name)) take(name);
            }
            handed.clear();
        } else {
            handed.clear();
        }
        save();
    }

    private void take(String part) {
        have.computeIfPresent(part, (name, count) -> count > 1 ? count - 1 : null);
    }

    static String partName(SkyblockItem item) {
        for (var part : IDS.entrySet()) {
            if (part.getValue().equals(item.id())) return part.getKey();
        }
        String name = item.name().strip();
        return IDS.containsKey(name) ? name : null;
    }

    void inventory(InventorySnapshot snapshot) {
        var now = new HashMap<String, Long>();
        for (var item : snapshot.slots().values()) {
            String name = partName(item);
            if (name != null) now.merge(name, (long) item.count(), Long::sum);
        }
        carried = now;
    }

    /** A sack that says exactly how many there are settles it, together with what is carried. */
    boolean has(String part, Optional<SackStock> sacks) {
        long hand = carried.getOrDefault(part, 0L);
        if (hand > 0) return true;
        var stored = sacks.flatMap(stock -> stock.forName(part));
        if (stored.isPresent() && (stored.get().exact() || stored.get().amount() > 0)) return stored.get().amount() > 0;
        return have.getOrDefault(part, 0L) > 0;
    }

    List<String> missing(Optional<SackStock> sacks) {
        return NucleusCosts.PARTS.stream().filter(part -> !has(part, sacks)).toList();
    }

    private void save() {
        var text = new StringBuilder();
        for (String name : NucleusCosts.PARTS) {
            for (long i = 0; i < have.getOrDefault(name, 0L); i++) text.append(name).append('\n');
        }
        label(HAVE, text.toString());
        label(HANDED, String.join("\n", handed));
    }

    private void label(String key, String text) {
        if (text.isEmpty()) tracker.removeLabel(key);
        else tracker.setLabel(key, text);
    }
}
