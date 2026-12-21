package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.*;
import java.util.stream.Collectors;

/** Per-profile, newest first. Unknown floors never contribute to either difficulty. */
record TerracottaLengths(Tracker tracker) {
    private static final int HISTORY = 5;
    private static final int SPREAD = 60;

    private List<Long> read(String floor) {
        var samples = new ArrayList<Long>();
        tracker.label(floor + ".ticks").stream().flatMap(String::lines).limit(HISTORY).forEach(line -> {
            try {
                long ticks = Long.parseLong(line);
                if (ticks > 0) samples.add(ticks);
            } catch (NumberFormatException ignored) {
                // Keep the remaining samples if one is damaged.
            }
        });
        return samples;
    }

    void save(String floor, long ticks) {
        if (floor.isEmpty() || ticks <= 0) return;
        var samples = read(floor);
        samples.addFirst(ticks);
        tracker.setLabel(floor + ".ticks", samples.stream().limit(HISTORY)
                .map(String::valueOf).collect(Collectors.joining("\n")));
    }

    long estimate(String floor) {
        if (floor.isEmpty()) return 0;
        var samples = read(floor);
        // Largest agreeing group, favouring the most recent member on ties.
        List<Long> best = List.of();
        for (long low : samples) {
            var group = samples.stream().filter(n -> n >= low && n - low <= SPREAD).toList();
            if (group.size() > best.size() || group.size() == best.size()
                    && samples.indexOf(group.getFirst()) < samples.indexOf(best.getFirst())) best = group;
        }
        if (best.size() < 2) return 0;
        var sorted = best.stream().sorted().toList();
        int middle = sorted.size() / 2;
        long low = sorted.get((sorted.size() - 1) / 2);
        return low + (sorted.get(middle) - low) / 2;
    }
}
