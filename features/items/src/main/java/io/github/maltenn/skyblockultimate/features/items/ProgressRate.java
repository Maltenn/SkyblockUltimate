package io.github.maltenn.skyblockultimate.features.items;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.OptionalDouble;

final class ProgressRate {
    private record Sample(long count, long millis) {}
    private final LinkedHashMap<String, ArrayDeque<Sample>> history = new LinkedHashMap<>();

    void sample(String uuid, long count, long now) {
        if (uuid.isBlank()) return;
        var samples = history.computeIfAbsent(uuid, ignored -> new ArrayDeque<>());
        if (history.size() > 32) history.pollFirstEntry();
        Sample last = samples.peekLast();
        if (last != null) {
            if (last.count == count) return;
            Sample first = samples.getFirst();
            long elapsed = last.millis - first.millis;
            if (count < last.count || now < last.millis || (elapsed > 0
                    && (count - last.count) * (double) elapsed >
                    50.0 * (last.count - first.count) * (now - last.millis))) samples.clear();
        }
        samples.addLast(new Sample(count, now));
        if (samples.size() > 64) samples.removeFirst();
    }

    OptionalDouble perHour(String uuid, long now, long windowMillis) {
        var samples = history.get(uuid);
        if (samples == null) return OptionalDouble.empty();
        Sample last = samples.getLast();
        for (Sample first : samples) {
            if (first.millis < now - windowMillis) continue;
            long elapsed = last.millis - first.millis;
            if (elapsed < 60000) break;
            return OptionalDouble.of((last.count - first.count) * 3600000.0 / elapsed);
        }
        return OptionalDouble.empty();
    }

    void clear() { history.clear(); }
}
