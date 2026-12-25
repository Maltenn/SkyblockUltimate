package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Milliseconds in route order. Zero means missing. History holds cumulative marks, newest first. */
final class SplitRecords {
    private final String floor;
    final long[] segments;
    final long[] cumulative;

    SplitRecords(Tracker tracker, String floor, int size) {
        this.floor = floor;
        segments = read(tracker, "segments", size);
        cumulative = read(tracker, "cumulative", size);
    }

    private long[] read(Tracker tracker, String key, int size) {
        try {
            long[] data = Arrays.stream(tracker.label(floor + "." + key).orElse("").split(","))
                    .mapToLong(Long::parseLong).toArray();
            if (data.length == size) {
                return data;
            }
        } catch (NumberFormatException ignored) {
            // Empty or damaged label. Other floors and the other set of bests are independent.
        }
        return new long[size];
    }

    long sum() {
        return Arrays.stream(segments).anyMatch(n -> n == 0) ? 0 : Arrays.stream(segments).sum();
    }

    static long segment(long[] marks, int i) {
        if (i == 0) {
            return marks[0];
        }
        return marks[i - 1] == 0 ? 0 : Math.max(0, marks[i] - marks[i - 1]);
    }

    private static String encode(long[] data) {
        return Arrays.stream(data).mapToObj(Long::toString).collect(Collectors.joining(","));
    }

    private static long best(long previous, long now) {
        return now > 0 && (previous == 0 || now < previous) ? now : previous;
    }

    /** The tracker is handed in: a kept run holds its records, and must hold no service. */
    void save(Tracker tracker, long[] marks) {
        long[] times = segments.clone();
        long[] totals = cumulative.clone();
        for (int i = 0; i < marks.length; i++) {
            times[i] = best(times[i], segment(marks, i));
            totals[i] = best(totals[i], marks[i]);
        }
        tracker.setLabel(floor + ".segments", encode(times));
        // The last cumulative mark is the full-run PB.
        tracker.setLabel(floor + ".cumulative", encode(totals));
        String key = floor + ".history";
        Stream<String> past = tracker.label(key).stream().flatMap(String::lines);
        tracker.setLabel(key, Stream.concat(Stream.of(encode(marks)), past).limit(10)
                .collect(Collectors.joining("\n")));
    }
}
