package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import java.util.ArrayList;
import java.util.List;

final class TarantulaFight {
    static final double MOVE = .75;
    static final long MAX_MS = 60_000;
    static final long GONE_MS = 3_000;

    sealed interface Event {}
    record Invulnerable(long start) implements Event {}
    record Vulnerable(double lasted, String reason) implements Event {}
    record Conjoined() implements Event {}
    record Gone() implements Event {}

    private final long tier;
    private Mob current, blocked;
    private long start;
    private long missingSince = -1;
    private boolean dead, conjoined;

    TarantulaFight(long tier) {
        this.tier = tier;
    }

    String phase() {
        if (tier != 5 || current == null) return null;
        return conjoined ? "conjoined" : "broodfather";
    }

    Mob visible() {
        return missingSince < 0 ? current : null;
    }

    boolean invulnerable() {
        return blocked != null;
    }

    double seconds(long now) {
        return Math.round((now - start) / 100.0) / 10.0;
    }

    List<Event> hatchlings(long now) {
        if (visible() == null || invulnerable()) return List.of();
        start = now;
        blocked = current;
        return List.of(new Invulnerable(start));
    }

    List<Event> died(int id, long now) {
        if (current == null || current.id() != id || dead) return List.of();
        if (tier != 5 || conjoined) return gone(now);
        // A tier V death can be the handoff. Stop marking immediately, keep the fight until expiry.
        dead = true;
        if (missingSince < 0) missingSince = now;
        return invulnerable() ? List.of(end(now, "gone")) : List.of();
    }

    List<Event> read(Mob boss, long now) {
        var events = new ArrayList<Event>(2);
        boolean second = boss != null && boss.name().equalsIgnoreCase("Conjoined Brood");
        if (missingSince >= 0 && now - missingSince >= GONE_MS) events.addAll(gone(now));
        if (dead && !second && boss != null) {
            if (boss.id() == current.id()) boss = null;
            else events.addAll(gone(now));
        }
        if (boss == null) {
            if (current != null && missingSince < 0) missingSince = now;
        } else {
            current = boss;
            missingSince = -1;
            dead = false;
            if (second && !conjoined) {
                conjoined = true;
                if (invulnerable()) events.add(end(now, "conjoined"));
                if (tier == 5) events.add(new Conjoined());
            }
        }
        if (invulnerable()) {
            var from = blocked.position();
            var to = current.position();
            if (Math.hypot(to.x() - from.x(), to.z() - from.z()) > MOVE) {
                events.add(end(now, "moved"));
            } else if (current.health().orElse(Long.MAX_VALUE) < blocked.health().orElse(0)) {
                events.add(end(now, "damaged"));
            } else if (now - start >= MAX_MS) {
                events.add(end(now, "timeout"));
            }
        }
        return events;
    }

    List<Event> gone(long now) {
        if (current == null) return List.of();
        current = null;
        dead = conjoined = false;
        missingSince = -1;
        return invulnerable() ? List.of(end(now, "gone"), new Gone()) : List.of(new Gone());
    }

    private Vulnerable end(long now, String reason) {
        blocked = null;
        return new Vulnerable(seconds(now), reason);
    }
}
