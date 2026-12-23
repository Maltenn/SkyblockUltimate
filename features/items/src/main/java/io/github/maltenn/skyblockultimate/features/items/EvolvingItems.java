package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Map;
import java.util.Optional;

final class EvolvingItems {
    private EvolvingItems() {}

    private record Counter(String field, long span) {}

    // Source: SkyHanni SkyBlockItemModifierUtils.kt (fields), Skyblocker EvolvingItemProgressTooltip.java (spans, Training Weights)
    private static final long HOURS_300 = 300 * 3600;
    private static final Counter DEFAULT = new Counter("seconds_held", HOURS_300);
    private static final Map<String, Counter> SPECIAL = Map.of(
            "NEW_BOTTLE_OF_JYRRE", new Counter("bottle_of_jyrre_seconds", HOURS_300),
            "DISCRITE", new Counter("rift_discrite_seconds", HOURS_300),
            "TRAINING_WEIGHTS", new Counter("trainingWeightsHeldTime", 5500 * 60));

    record Progress(String id, String name, long held, long span) {
        double percent() { return 100.0 * Math.min(held, span) / span; }
        long left() { return Math.max(0, span - held); }
        boolean ready() { return held >= span; }
    }

    static Optional<Progress> read(SkyblockItem item) {
        String id = item.id();
        if (id.equals("MOBY_DUCK") || id.equals("MOBY_DUCK_COLLECTOR_EDITION")
                || id.equals("BOTTLE_OF_JYRRE")) return Optional.empty();
        Counter counter = SPECIAL.getOrDefault(id, DEFAULT);
        // Nearly every stack ends here, on every inventory change.
        if (!(item.attributes().get(counter.field()) instanceof Number held)) return Optional.empty();
        return Optional.of(new Progress(id, item.name().strip(), Math.max(0, held.longValue()), counter.span()));
    }

    static String label(long held, long span) {
        if (held >= span) return "MAX";
        long tenths = held * 1000 / span;
        return tenths < 100 ? tenths / 10.0 + "%" : tenths / 10 + "%";
    }

    record Best(Progress progress, long count) {}

    static Optional<Best> best(Map<Integer, SkyblockItem> slots) {
        Progress best = null;
        int slot = -1;
        long count = 0;
        for (var entry : slots.entrySet()) {
            var p = read(entry.getValue()).orElse(null);
            if (p == null) continue;
            count++;
            if (best == null || p.percent() > best.percent()
                    || (p.percent() == best.percent() && entry.getKey() < slot)) {
                best = p;
                slot = entry.getKey();
            }
        }
        return best == null ? Optional.empty() : Optional.of(new Best(best, count));
    }
}
