package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayDeque;
import java.util.Deque;

/** Count only complete intervals between gains. A gain after a break starts another baseline. */
final class BitsRate {
    private record Gain(long time, long amount) {}
    private final Deque<Gain> gains = new ArrayDeque<>();

    void add(long now, long amount) {
        if (!gains.isEmpty() && now < gains.getLast().time()) gains.clear();
        gains.addLast(new Gain(now, amount));
    }

    double perHour(long now) {
        while (!gains.isEmpty() && now - gains.getFirst().time() > 3 * 3_600_000L) gains.removeFirst();
        long earned = 0;
        long elapsed = 0;
        Gain previous = null;
        for (Gain gain : gains) {
            if (previous != null) {
                long gap = gain.time() - previous.time();
                if (gap <= 40 * 60_000L) {
                    elapsed += gap;
                    earned += gain.amount();
                }
            }
            previous = gain;
        }
        return elapsed > 0 ? earned * 3_600_000.0 / elapsed : 0;
    }
}
