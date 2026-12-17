package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayDeque;
import java.util.OptionalDouble;
import java.util.OptionalLong;

final class BuildMeter {
    private record Sample(int percent, long time) {}
    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private int current, peak, low, pending, steps;
    private long fallingSince;
    private boolean estimated, stunned;

    void accept(int percent, boolean estimate, long now) {
        // Switching between a partial view and the real total is not a slam or a burst of work.
        if (samples.isEmpty() || estimated != estimate || now - samples.getLast().time > 15_000) {
            samples.clear();
            low = peak = percent;
        }
        estimated = estimate;
        if (low < peak && now - fallingSince >= 2000) peak = low = current;
        current = percent;
        samples.addLast(new Sample(percent, now));
        while (samples.size() > 64 || samples.getFirst().time < now - 15_000) samples.removeFirst();

        pending = 0;
        if (percent >= peak) {
            peak = low = percent;
        } else if (percent < low) {
            if (low == peak) fallingSince = now;
            low = percent;
            pending = peak - percent;
        }
    }

    OptionalDouble rate() {
        if (samples.size() < 2) return OptionalDouble.empty();
        long end = samples.getLast().time;
        Sample first = null, previous = null;
        int gain = 0;
        for (var sample : samples) {
            if (sample.time < end - 10_000) continue;
            if (first == null) first = sample;
            if (previous != null) gain += Math.max(0, sample.percent - previous.percent);
            previous = sample;
        }
        long span = end - first.time;
        return span < 1500 || gain == 0 ? OptionalDouble.empty() : OptionalDouble.of(1000.0 * gain / span);
    }

    OptionalLong eta(long now) {
        double speed = rate().orElse(0);
        if (speed <= 0.05) return OptionalLong.empty();
        double remaining = (100 - current) / speed - (now - samples.getLast().time) / 1000.0;
        return OptionalLong.of(Math.max(0, (long) Math.ceil(remaining)));
    }

    boolean crossed(int step) {
        if (step < 25 || step > 100 || step % 25 != 0 || current < step) return false;
        int bit = 1 << (step / 25);
        if ((steps & bit) != 0) return false;
        steps |= bit;
        return true;
    }

    int drop() {
        int result = pending;
        pending = 0;
        return result;
    }

    boolean stunDue(int percent) {
        if (stunned || percent <= 0 || current < percent) return false;
        stunned = true;
        return true;
    }

    void reset() {
        samples.clear();
        current = peak = low = pending = steps = 0;
        stunned = false;
    }
}
