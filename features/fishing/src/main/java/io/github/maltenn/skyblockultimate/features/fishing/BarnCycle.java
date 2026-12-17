package io.github.maltenn.skyblockultimate.features.fishing;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;

/** A brief empty read can be a body swap. Confirm the gap before recording its start. */
final class BarnCycle {
    record Result(long seconds, long cleared, long lost, long peak, long peakTotal, Instant end) {}

    private Instant start;
    private Instant empty;
    private Instant oldest;
    private Instant initial;
    private boolean first = true;
    private long own;
    private long total;
    private long peak;
    private long peakTotal;
    private long killed;
    private long lost;
    private long cycles;
    private long duration;
    private Result last;
    private OptionalLong since = OptionalLong.empty();
    private OptionalLong despawn = OptionalLong.empty();

    void update(List<RareCreature> alive, List<RareCreatures.Ended> ended, Instant now) {
        if (empty != null && !now.isBefore(empty.plusSeconds(3))) {
            long seconds = elapsed(start, empty);
            last = new Result(seconds, killed, lost, peak, peakTotal, empty);
            duration += seconds;
            cycles++;
            start = empty = null;
            killed = lost = peak = peakTotal = 0;
        }

        own = 0;
        total = alive.size();
        oldest = null;
        long remaining = Long.MAX_VALUE;
        for (RareCreature creature : alive) {
            if (!creature.own()) continue;
            own++;
            remaining = Math.min(remaining, creature.seconds());
            if (oldest == null || creature.firstSeen().isBefore(oldest)) oldest = creature.firstSeen();
            if (first && (initial == null || creature.firstSeen().isAfter(initial))) initial = creature.firstSeen();
        }
        first = false;
        despawn = own == 0 ? OptionalLong.empty() : OptionalLong.of(remaining);
        if (own > 0) {
            if (start == null) start = oldest;
            empty = null;
            peak = Math.max(peak, own);
            peakTotal = Math.max(peakTotal, total);
        } else if (start != null && empty == null) {
            empty = now;
        }
        since = start == null ? OptionalLong.empty() : OptionalLong.of(elapsed(start, now));
        if (start == null) return;
        for (var end : ended) {
            if (!end.own()) continue;
            if (end.reason().equals("killed")) killed++;
            if (end.reason().equals("despawned")) lost++;
        }
    }

    private static long elapsed(Instant from, Instant now) {
        return Math.max(0, Duration.between(from, now).getSeconds());
    }

    long own() { return own; }
    long others() { return total - own; }
    long total() { return total; }
    long peakTotal() { return peakTotal; }
    OptionalLong since() { return since; }
    OptionalLong despawnIn() { return despawn; }
    Instant oldest() { return oldest; }
    boolean lowerBound() { return oldest != null && initial != null && !oldest.isAfter(initial); }
    OptionalLong oldestOwnSeconds(Instant now) {
        return oldest == null ? OptionalLong.empty() : OptionalLong.of(elapsed(oldest, now));
    }
    Result last() { return last; }
    long cycles() { return cycles; }
    long average() { return cycles == 0 ? 0 : Math.round((double) duration / cycles); }

    void clear() {
        start = empty = oldest = initial = null;
        first = true;
        own = total = peak = peakTotal = killed = lost = cycles = duration = 0;
        last = null;
        since = despawn = OptionalLong.empty();
    }
}
