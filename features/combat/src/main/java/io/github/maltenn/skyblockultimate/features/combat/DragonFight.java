package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

final class DragonFight {
    record Entry(String id, String name, long count, long coins, String source, boolean unpriced) {}

    final DragonKind kind;
    final long eyes;
    final boolean late;
    final Instant start;
    final OptionalDouble price;
    final List<Entry> entries = new ArrayList<>();
    Instant down;
    double damage;
    double top;
    long place;
    long kills;
    boolean zealot;
    boolean interrupted;
    boolean booked;
    int announced;

    DragonFight(DragonKind kind, long eyes, boolean late, Instant start, OptionalDouble price) {
        this.kind = kind;
        this.eyes = late ? 0 : eyes;
        this.late = late;
        this.start = start;
        this.price = price;
    }

    boolean participant() { return eyes > 0 || damage > 0 || place > 0; }
    boolean summary(Instant now) { return down != null && place == 0 && now.isBefore(down.plusSeconds(10)); }
    long cost() { return Math.round(eyes * price.orElse(0)); }
    long loot() { return entries.stream().mapToLong(Entry::coins).sum(); }
    long profit() { return loot() - cost(); }
    long minimum() { return eyes * 100 + (damage >= 1 ? 70 : 10); }
    DragonWeight weight() { return DragonWeight.of(place, eyes, damage, top); }
    boolean unpriced() { return eyes > 0 && price.isEmpty() || entries.stream().anyMatch(Entry::unpriced); }

    List<String> reasons() {
        var reasons = new ArrayList<String>();
        if (interrupted) reasons.add("interrupted");
        if (down == null) reasons.add("kill not seen");
        if (place == 0) reasons.add("your damage not seen");
        else if (weight().minimum()) reasons.add("first place not seen");
        if (zealot) reasons.add("Zealot killed, so pearls no longer count");
        return reasons;
    }

    void add(String id, String name, long count, OptionalDouble unit, String source) {
        entries.add(new Entry(id, name, count, Math.round(count * unit.orElse(0)), source, unit.isEmpty()));
    }
}
