package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class TermBook {
    record Result(long previous, long best, double median) {
        boolean improved() { return previous > 0 && best < previous; }
    }

    // Label fields: real best, tick best (blank if unavailable), newest real times first.
    record History(long best, Double ticks, List<Long> recent) {
        double median() {
            var sorted = recent.stream().sorted().toList();
            int n = sorted.size();
            return n == 0 ? 0 : (sorted.get((n - 1) / 2) + sorted.get(n / 2)) / 2.0;
        }
    }

    private final Tracker tracker;

    TermBook(Tracker tracker) { this.tracker = tracker; }

    private static boolean valid(long ms) { return ms >= 300 && ms <= 120_000; }

    History history(TermKind kind) {
        String[] fields = tracker.label("type." + kind.id()).orElse("").split(",", -1);
        if (fields.length >= 3 && fields.length <= 22) {
            try {
                long best = Long.parseLong(fields[0]);
                Double ticks = fields[1].isEmpty() ? null : Double.valueOf(fields[1]);
                var recent = Arrays.stream(fields, 2, fields.length).map(Long::valueOf).toList();
                if (valid(best) && (ticks == null || Double.isFinite(ticks) && ticks >= 0)
                        && recent.stream().allMatch(t -> valid(t) && t >= best)) {
                    return new History(best, ticks, recent);
                }
            } catch (NumberFormatException ignored) {
                // A bad label affects only this type.
            }
        }
        return new History(0, null, List.of());
    }

    Result terminal(TermKind kind, long ms, Double ticks) {
        var old = history(kind);
        if (!valid(ms)) return new Result(old.best, old.best, old.median());
        long best = old.best == 0 ? ms : Math.min(ms, old.best);
        Double fastest = old.ticks;
        if (ticks != null && (fastest == null || ticks < fastest)) fastest = ticks;
        var recent = Stream.concat(Stream.of(ms), old.recent.stream()).limit(20).toList();
        tracker.setLabel("type." + kind.id(), best + "," + (fastest == null ? "" : fastest) + ","
                + recent.stream().map(Object::toString).collect(Collectors.joining(",")));
        return new Result(old.best, best, new History(best, fastest, recent).median());
    }

    long best(String floor, int number) {
        try {
            return Math.max(0, Long.parseLong(tracker.label("section." + floor + "." + number).orElse("0")));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    Result section(String floor, int number, long ms) {
        long previous = best(floor, number);
        if (!floor.isEmpty() && number > 0 && ms > 0 && (previous == 0 || ms < previous)) {
            tracker.setLabel("section." + floor + "." + number, Long.toString(ms));
            return new Result(previous, ms, 0);
        }
        return new Result(previous, previous, 0);
    }
}
