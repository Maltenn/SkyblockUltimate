package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.KuudraCues.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** One start line owns one run. The caller discards it on invalidation or a new start. */
final class KuudraRun {
    final long start;
    int tier, index;
    List<SplitCues.Step> steps = List.of();
    long[] marks;
    private TickClock.Reading[] readings;
    private final TickClock.Reading initial;
    private long delivery = -1;
    private TickClock.Reading deliveryTicks;

    KuudraRun(long now, TickClock.Reading initial) {
        start = now;
        this.initial = initial;
    }

    boolean valid(long now, int sidebar, boolean phaseCue) {
        if (now - start >= 1_800_000) return false;
        if (tier != 0) return sidebar == 0 || tier == sidebar;
        if (now - start >= 10_000) return false;
        if (sidebar == 0) return !phaseCue;
        tier = sidebar;
        steps = route(tier);
        marks = new long[steps.size()];
        readings = new TickClock.Reading[marks.length + 1];
        readings[0] = initial;
        return true;
    }

    void delivered(long now, TickClock.Reading reading) {
        if (index == 0 && delivery < 0) {
            delivery = now;
            deliveryTicks = reading;
        }
    }

    void advance(long now, TextPattern cue, TickClock.Reading reading) {
        if (index == 0 && delivery >= 0 && (now - delivery >= 3000 || cue == READY)) {
            mark(delivery, 0, deliveryTicks);
        }
        if (cue == null) return;
        for (int i = index; i < steps.size(); i++) {
            if (steps.get(i).cue() == cue) {
                mark(now, i, reading);
                return;
            }
            if (cue == SUPPLIES || cue == STUN) return;
        }
    }

    private void mark(long now, int i, TickClock.Reading reading) {
        marks[i] = elapsed(now);
        readings[i + 1] = reading;
        index = i + 1;
    }

    double tickSeconds(int i) {
        var from = readings[i];
        var to = readings[i + 1];
        if (from == null || to == null || from.source() == TickClock.Source.CLIENT
                || to.source() == TickClock.Source.CLIENT) return -1;
        return Math.max(0, to.ticks() - from.ticks()) * .05;
    }

    long last() {
        return index == 0 ? 0 : marks[index - 1];
    }

    long elapsed(long now) {
        return Math.max(last(), now - start);
    }

    long pace(long now, long[] bests) {
        long total = last();
        for (int i = index; i < bests.length; i++) {
            if (bests[i] <= 0) return 0;
            total += i == index ? Math.max(elapsed(now) - last(), bests[i]) : bests[i];
        }
        return total;
    }
}
