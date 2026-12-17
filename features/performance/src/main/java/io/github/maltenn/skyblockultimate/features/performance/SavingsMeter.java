package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class SavingsMeter {
    record Result(long on, long off, long gain) {}
    private record Sample(Instant at, long particles) {}

    private final ArrayDeque<Sample> window = new ArrayDeque<>();
    private long lastSounds;
    private long sounds;
    private int peak;
    private Trial trial;

    void sample(Instant now, Stats stats) {
        if (window.isEmpty() || stats.fishingParticlesDropped() < window.getLast().particles()
                || stats.soundsThinned() < lastSounds || now.isBefore(window.getLast().at())) {
            window.clear();
            sounds = 0;
            lastSounds = stats.soundsThinned();
            peak = 0;
            trial = null;
        }
        sounds += stats.soundsThinned() - lastSounds;
        lastSounds = stats.soundsThinned();
        peak = Math.max(peak, stats.otherHooksHidden());
        Instant cutoff = now.minusSeconds(5);
        while (!window.isEmpty() && window.getFirst().at().isBefore(cutoff)) {
            window.removeFirst();
        }
        if (!window.isEmpty() && window.getLast().at().equals(now)) {
            window.removeLast();
        }
        window.addLast(new Sample(now, stats.fishingParticlesDropped()));
    }

    long rate() {
        Sample start = window.getFirst();
        Sample end = window.getLast();
        long ms = Duration.between(start.at(), end.at()).toMillis();
        return ms <= 0 ? 0 : Math.round(1000.0 * (end.particles() - start.particles()) / ms);
    }

    long sounds() {
        return sounds;
    }

    int takePeak() {
        int value = peak;
        peak = 0;
        return value;
    }

    boolean measuring() {
        return trial != null;
    }

    boolean filtering() {
        return trial != null && trial.enabled;
    }

    Result measure(Instant now, Stats stats, boolean requested, long crowd) {
        if (!requested || !stats.available() || stats.otherHooksNear() < crowd) {
            trial = null;
            return null;
        }
        if (trial == null) {
            trial = new Trial(now);
        }
        Result result = trial.update(now, stats);
        if (result != null) {
            trial = null;
        }
        return result;
    }

    private static final class Bucket {
        private long millis;
        private double total;

        void add(int fps, long duration) {
            millis += duration;
            total += (double) fps * duration;
        }

        double average() {
            return total / millis;
        }
    }

    private static final class Trial {
        private final Bucket on = new Bucket();
        private final Bucket off = new Bucket();
        private final List<Integer> counts = new ArrayList<>();
        private Instant start;
        private Instant last;
        private boolean enabled = true;

        Trial(Instant now) {
            start = last = now;
        }

        Result update(Instant now, Stats stats) {
            // Credit only observed time after settling. A stalled client cannot fill a bucket.
            Instant settled = start.plusSeconds(3);
            Instant end = start.plusSeconds(30);
            long ms = Duration.between(last.isBefore(settled) ? settled : last, now).toMillis();
            last = now;
            if (ms > 0 && ms <= 1000 && !now.isAfter(end) && stats.fps() > 0 && stable(stats.otherHooksNear())) {
                (enabled ? on : off).add(stats.fps(), ms);
            }
            if (!now.isBefore(end)) {
                enabled = !enabled;
                start = now;
            }
            if (on.millis < 60_000 || off.millis < 60_000) {
                return null;
            }
            return new Result(Math.round(on.average()), Math.round(off.average()),
                    Math.round(100 * (on.average() / off.average() - 1)));
        }

        private boolean stable(int count) {
            int n = counts.size();
            if (n > 0) {
                double median = (counts.get((n - 1) / 2) + counts.get(n / 2)) / 2.0;
                if (Math.abs(count - median) > median * 0.30) {
                    return false;
                }
            }
            int index = Collections.binarySearch(counts, count);
            counts.add(index < 0 ? -index - 1 : index, count);
            return true;
        }
    }
}
