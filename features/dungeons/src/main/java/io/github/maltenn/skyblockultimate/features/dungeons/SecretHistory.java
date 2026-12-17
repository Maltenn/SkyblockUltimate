package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.stream.Collectors;

record SecretHistory(Tracker tracker) {
    private static OptionalInt count(String text) {
        try {
            int n = Integer.parseInt(text);
            if (n >= 0) return OptionalInt.of(n);
        } catch (NumberFormatException ignored) {
            // Keep the other entries in a damaged label.
        }
        return OptionalInt.empty();
    }

    private List<Integer> history(String floor) {
        List<Integer> runs = new ArrayList<>();
        for (String entry : tracker.label(floor + ".history").orElse("").split(",")) {
            count(entry).ifPresent(runs::add);
            if (runs.size() == 20) break;
        }
        return runs;
    }

    OptionalInt best(String floor) {
        return count(tracker.label(floor + ".best").orElse(""));
    }

    OptionalDouble average(String floor) {
        return history(floor).stream().mapToInt(Integer::intValue).average();
    }

    boolean record(String floor, int mine) {
        var previous = best(floor);
        if (mine > previous.orElse(-1)) tracker.setLabel(floor + ".best", Integer.toString(mine));
        var runs = history(floor);
        runs.addFirst(mine);
        tracker.setLabel(floor + ".history", runs.stream().limit(20).map(String::valueOf)
                .collect(Collectors.joining(",")));
        tracker.add("runs", 1);
        tracker.add("secrets", mine);
        tracker.add("runs_" + floor, 1);
        tracker.add("secrets_" + floor, mine);
        return mine > previous.orElse(mine);
    }
}
