package io.github.maltenn.skyblockultimate.features.combat;

import java.util.*;

final class BloodfiendFight {
    record Sample(long now, int bossId, OptionalLong health, OptionalLong max, int tier,
            boolean twinShown, OptionalDouble twinSeconds, boolean maniaTag, OptionalDouble maniaLeft,
            Optional<Boolean> onGreen, boolean steakGlyph) {
        OptionalLong maximum() {
            long fallback = BloodfiendRead.maxHealth(tier);
            return max.isPresent() || fallback == 0 ? max : OptionalLong.of(fallback);
        }
    }

    enum Phase { DAMAGE, MANIA, TWINCLAWS, STEAK }
    sealed interface Event {}
    record TwinclawsStarted(OptionalDouble seconds) implements Event {}
    record ManiaStarted(OptionalDouble seconds) implements Event {}
    record ManiaEnded(double lasted) implements Event {}
    record LeftRing() implements Event {}
    record SteakReady(long health, long max) implements Event {}
    record Gone() implements Event {}
    record Snapshot(Phase phase, OptionalDouble twinSeconds, OptionalDouble maniaSeconds, boolean safe,
            boolean steak, OptionalLong steakHp, List<Event> events) {}

    private Sample last;
    private long started;
    private boolean mania;
    private int misses;

    Snapshot gone() {
        last = null;
        mania = false;
        misses = 0;
        return snapshot(0, List.of(new Gone()));
    }

    Snapshot update(Sample s) {
        if (last != null && last.bossId != s.bossId) gone();
        var events = new ArrayList<Event>();
        if (s.twinShown && (last == null || !last.twinShown)) events.add(new TwinclawsStarted(s.twinSeconds));
        boolean wasMania = mania;
        if (s.maniaTag || s.maniaLeft.isPresent()) {
            misses = 0;
            if (!mania) {
                started = s.now;
                mania = true;
                events.add(new ManiaStarted(s.maniaLeft));
            }
        } else if (mania && ++misses >= 2) {
            mania = false;
            events.add(new ManiaEnded((s.now - started) / 1000.0));
        }
        if (wasMania && mania && last.onGreen.orElse(false) && !s.onGreen.orElse(true)) events.add(new LeftRing());
        if (s.steakGlyph && (last == null || !last.steakGlyph)) {
            events.add(new SteakReady(s.health.orElse(-1), s.maximum().orElse(-1)));
        }
        last = s;
        return snapshot(s.now, List.copyOf(events));
    }

    Snapshot at(long now) {
        return snapshot(now, List.of());
    }

    private Snapshot snapshot(long now, List<Event> events) {
        if (last == null) return new Snapshot(Phase.DAMAGE, OptionalDouble.empty(), OptionalDouble.empty(),
                false, false, OptionalLong.empty(), events);
        Phase phase = mania ? Phase.MANIA : last.twinShown ? Phase.TWINCLAWS
                : last.steakGlyph ? Phase.STEAK : Phase.DAMAGE;
        OptionalLong hp = OptionalLong.empty();
        if (last.steakGlyph) hp = OptionalLong.of(0);
        else if (last.health.isPresent() && last.maximum().isPresent()) {
            long threshold = BloodfiendRead.steakThreshold(last.maximum().getAsLong());
            hp = OptionalLong.of(Math.max(0, last.health.getAsLong() - threshold));
        }
        return new Snapshot(phase, last.twinShown ? left(last.twinSeconds, now) : OptionalDouble.empty(),
                left(last.maniaLeft, now), mania && last.onGreen.orElse(false), last.steakGlyph, hp, events);
    }

    private OptionalDouble left(OptionalDouble read, long now) {
        if (read.isEmpty()) return read;
        double seconds = read.getAsDouble() - (now - last.now) / 1000.0;
        return OptionalDouble.of(Math.max(0, Math.round(seconds * 10)) / 10.0);
    }
}
