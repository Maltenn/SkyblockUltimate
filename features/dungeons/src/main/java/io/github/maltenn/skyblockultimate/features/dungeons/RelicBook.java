package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class RelicBook {
    record Result(long previous, long best, double median, boolean recorded) {
        boolean improved() { return previous > 0 && best < previous; }
    }

    private final Tracker tracker;

    RelicBook(Tracker tracker) { this.tracker = tracker; }

    private static boolean valid(long ms) { return ms >= 200 && ms <= 60_000; }

    // Fastest ever followed by up to twenty samples, newest first.
    private List<Long> history(String key) {
        var label = tracker.label(key);
        if (label.isPresent()) {
            try {
                var times = Arrays.stream(label.get().split(",", -1)).map(Long::valueOf).toList();
                if (times.size() >= 2 && times.size() <= 21
                        && times.stream().allMatch(ms -> valid(ms) && ms >= times.getFirst())) return times;
            } catch (NumberFormatException ignored) {
                // Discard only this colour's damaged history.
            }
        }
        return List.of();
    }

    Result record(RelicKind kind, long ms, boolean partial) {
        String key = "relic." + kind.id;
        var times = history(key);
        long previous = times.isEmpty() ? 0 : times.getFirst();
        long best = previous;
        var recent = times.stream().skip(1);
        boolean recorded = !partial && valid(ms);
        if (recorded) {
            best = previous == 0 ? ms : Math.min(previous, ms);
            var samples = Stream.concat(Stream.of(ms), recent).limit(20).toList();
            tracker.setLabel(key, best + "," + samples.stream().map(Object::toString).collect(Collectors.joining(",")));
            recent = samples.stream();
        }
        var sorted = recent.sorted().toList();
        int n = sorted.size();
        double median = n == 0 ? 0 : (sorted.get((n - 1) / 2) + sorted.get(n / 2)) / 2.0;
        return new Result(previous, best, median, recorded);
    }
}
