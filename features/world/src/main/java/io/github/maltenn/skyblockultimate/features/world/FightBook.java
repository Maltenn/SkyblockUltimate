package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class FightBook {
    enum Phase { FIGHT, HITS, QUESTION, DEAD }
    enum Event { PHASE_STARTED, PHASE_ENDED, LOW, NO_SHURIKEN, ENDED }
    record Change(Event event, Fight fight) {}
    record Seen(int id, Vec3 position, MythTag.Parsed tag, CreatureCatalog.Species species) {}
    record Options(long range, boolean phases, long lowPercent, long lowHealth,
                   Set<String> shurikenKinds, long shurikenRange) {}

    static final class Fight {
        final int id;
        final CreatureCatalog.Species species;
        final RareKind rare;
        final long firstSeen;
        long lastSeen;
        Vec3 position;
        boolean visible;
        Phase phase = Phase.FIGHT;
        long health = -1, max = -1, lastHealth = -1;
        long hits, initialHits, number, started, vulnerableUntil;
        boolean shuriken, missing, low;
        private boolean warnedLow, warnedMissing;

        Fight(Seen seen, long now) {
            id = seen.id;
            species = seen.species;
            rare = species.rare() ? species.kind() : null;
            firstSeen = now;
        }

        String kind() { return rare == null ? species.key() : rare.value; }
        String name() { return species.name(); }
        double percent() { return max > 0 && health >= 0 ? health * 100.0 / max : -1; }

        private void observe(Seen seen, long now) {
            visible = true;
            position = seen.position;
            lastSeen = now;
            shuriken |= seen.tag.shuriken();
        }
    }

    private final Map<Integer, Fight> fights = new LinkedHashMap<>();
    private Options options;

    FightBook(Options options) { this.options = options; }
    void configure(Options next) {
        options = next;
        if (!next.phases) {
            for (Fight f : fights.values()) {
                if (f.phase == Phase.HITS) f.phase = Phase.FIGHT;
                f.vulnerableUntil = 0;
            }
        }
    }
    void reset() { fights.clear(); }
    Collection<Fight> fights() { return fights.values(); }
    Fight get(int id) { return fights.get(id); }

    List<Change> update(List<Seen> read, Vec3 player, long now) {
        var changes = new ArrayList<Change>();
        fights.values().removeIf(f -> {
            f.visible = false;
            if (now - f.lastSeen < 5000) return false;
            if (f.phase != Phase.DEAD) changes.add(new Change(Event.ENDED, f));
            return true;
        });
        // A separate counter and the ordinary tag can coexist. Resolve both before transitioning.
        Map<Fight, MythTag.Parsed> counters = new LinkedHashMap<>();
        for (Seen seen : read) {
            if (seen.tag.hits() >= 0) continue;
            Fight f = fights.get(seen.id);
            if (f == null || !f.species.equals(seen.species)) {
                if (f != null && f.phase != Phase.DEAD) changes.add(new Change(Event.ENDED, f));
                f = new Fight(seen, now);
                fights.put(f.id, f);
            }
            f.observe(seen, now);
            if (seen.tag.health() == 0 && f.phase != Phase.DEAD) {
                f.health = 0;
                f.phase = Phase.DEAD;
                f.low = f.missing = false;
                changes.add(new Change(Event.ENDED, f));
            }
        }
        if (options.phases) {
            for (Seen seen : read) {
                if (seen.tag.hits() < 0) continue;
                Fight king = kingFor(seen, now);
                if (king == null || king.phase == Phase.DEAD) continue;
                if (!king.visible || king.id == seen.id) king.observe(seen, now);
                king.shuriken |= seen.tag.shuriken();
                counters.put(king, seen.tag);
            }
        }
        for (Seen seen : read) {
            if (seen.tag.hits() >= 0) continue;
            Fight f = fights.get(seen.id);
            if (f.phase == Phase.DEAD) continue;
            if (counters.containsKey(f)) {
                if (f.phase != Phase.HITS && seen.tag.health() >= 0) readHealth(f, seen.tag);
                continue;
            }
            if (seen.tag.health() < 0) {
                if (f.rare == RareKind.SPHINX) {
                    f.phase = Phase.QUESTION;
                    readHealth(f, seen.tag);
                }
                continue;
            }
            if (f.phase == Phase.HITS) {
                f.vulnerableUntil = now + 3000;
                changes.add(new Change(Event.PHASE_ENDED, f));
            }
            f.phase = Phase.FIGHT;
            boolean crossed = f.health > seen.tag.health() && !below(f);
            readHealth(f, seen.tag);
            if (crossed && below(f) && !f.warnedLow) {
                f.warnedLow = true;
                changes.add(new Change(Event.LOW, f));
            }
        }
        counters.forEach((f, tag) -> {
            f.hits = tag.hits();
            if (f.phase != Phase.HITS) {
                f.phase = Phase.HITS;
                f.lastHealth = f.health;
                f.started = now;
                f.initialHits = f.hits;
                f.number++;
                f.vulnerableUntil = 0;
                changes.add(new Change(Event.PHASE_STARTED, f));
            }
        });
        for (Fight f : fights.values()) {
            f.low = f.phase == Phase.FIGHT && below(f);
            f.missing = f.visible && f.phase == Phase.FIGHT && f.rare != null && !f.shuriken
                    && f.health > 0 && options.shurikenKinds.contains(f.kind())
                    && now - f.firstSeen >= 2000 && f.position.distanceTo(player) <= options.shurikenRange;
            if (f.missing && !f.warnedMissing) {
                f.warnedMissing = true;
                changes.add(new Change(Event.NO_SHURIKEN, f));
            }
        }
        return changes;
    }

    private static void readHealth(Fight f, MythTag.Parsed tag) {
        f.health = tag.health();
        f.max = tag.max();
    }

    private boolean below(Fight f) {
        return f.health > 0 && (f.health <= options.lowHealth
                || options.lowPercent > 0 && f.max > 0 && f.percent() <= options.lowPercent);
    }

    private Fight kingFor(Seen seen, long now) {
        boolean named = seen.species != null && seen.species.kind() == RareKind.KING;
        if (seen.tag.name() != null && !named) return null;
        Fight same = fights.get(seen.id);
        if (same != null) return same.rare == RareKind.KING ? same : null;
        Fight nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Fight f : fights.values()) {
            if (f.rare != RareKind.KING || f.phase == Phase.DEAD) continue;
            Vec3 p = f.position, q = seen.position;
            if (Math.abs(p.y() - q.y()) > 3 || Math.hypot(p.x() - q.x(), p.z() - q.z()) > 1.5) continue;
            double distance = p.distanceTo(q);
            if (distance < best) {
                best = distance;
                nearest = f;
            }
        }
        if (nearest != null || !named) return nearest;
        Fight king = new Fight(seen, now);
        fights.put(king.id, king);
        return king;
    }

    boolean inRange(Fight f, Vec3 player) {
        return f.visible && f.phase != Phase.DEAD && f.position.distanceTo(player) <= options.range;
    }

    Fight focus(Vec3 player) {
        Fight best = null;
        for (Fight f : fights.values()) {
            if (!inRange(f, player)) continue;
            if (best == null || best.rare == null && f.rare != null
                    || (best.rare == null) == (f.rare == null)
                    && f.position.distanceTo(player) < best.position.distanceTo(player)) best = f;
        }
        return best;
    }
}
