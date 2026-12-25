package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntPredicate;

/** Client-thread encounter history. All timestamps are milliseconds. */
final class RareBook {
    enum Owner { OWN, MAYBE, OTHER }
    enum Outcome { KILLED, GONE, LEFT, RESET }
    enum Change { SEEN, OWNER, ENDED }
    record Encounter(int id, RareKind kind, Owner owner, long firstSeen, long lastSeen,
                     Vec3 lastPosition, OptionalLong health, OptionalLong maxHealth, Outcome outcome) {
        Encounter with(Owner next, Outcome end) {
            return new Encounter(id, kind, next, firstSeen, lastSeen, lastPosition, health, maxHealth, end);
        }
    }
    record Transition(Change change, Encounter encounter) {}
    record Result(Encounter encounter, long ended) {}

    private static final class Dig {
        final RareKind kind;
        final Vec3 where;
        final long at;
        long until;
        /** What the mob is when it is this dig's: a cocoon knows no more than was known of the mob that went in. */
        Owner claim = Owner.OWN;
        // Freeze distances on arrival. A charging mob must not improve its claim.
        final Map<Integer, Double> distances = new LinkedHashMap<>();

        Dig(RareKind kind, Vec3 where, long now) {
            this.kind = kind;
            this.where = where;
            at = now;
            until = now + (kind == RareKind.SPHINX ? 90_000 : 8000);
        }

        Dig hatch(long end, Owner before) {
            until = end;
            claim = before;
            return this;
        }

        boolean collect(Mob mob, RareKind type, long now) {
            if (type != kind || where == null || now < at || now > until) return false;
            double distance = where.distanceTo(mob.position());
            if (distance > 15) return false;
            if (distances.isEmpty()) until = Math.min(until, now + 1000);
            distances.put(mob.id(), distance);
            return true;
        }
    }

    /** The cocoon line comes this soon after the mob is gone. */
    private static final long COCOON_LINE = 3000;
    /** A cocoon holds a mob for about 6.4 seconds; combat.cocoons never expects more than 15. */
    private static final long HATCH = 16_000;

    private final Function<Mob, RareKind> classify;
    private final List<Dig> digs = new ArrayList<>();
    // An id returning after leaving view still predates any new dig on this server.
    private final Set<Integer> observed = new HashSet<>();
    private final Map<Integer, Encounter> open = new LinkedHashMap<>();
    private final List<Result> recent = new ArrayList<>();
    private boolean first = true;
    private long seenOthers;

    /** Session totals, which can outlive the book. */
    static final class Counts {
        private long ownSpawns, kills;
    }

    private Counts counts = new Counts();

    RareBook(Function<Mob, RareKind> classify) {
        this.classify = classify;
    }

    void count(Counts next) { counts = next; }

    long ownSpawns() { return counts.ownSpawns; }
    long kills() { return counts.kills; }
    long seenOthers() { return seenOthers; }
    boolean busy() { return !open.isEmpty() || !digs.isEmpty(); }
    RareKind pending() { return digs.isEmpty() ? null : digs.getLast().kind; }
    Owner pendingOwner() { return digs.isEmpty() ? null : digs.getLast().claim; }
    Encounter get(int id) { return open.get(id); }
    Collection<Encounter> encounters() { return open.values(); }
    boolean remembers(int id) {
        if (open.containsKey(id)) return true;
        for (Result result : recent) if (result.encounter.id == id) return true;
        return false;
    }
    List<Result> recent() { return recent; }

    void dug(RareKind kind, Vec3 where, long now) {
        counts.ownSpawns++;
        digs.add(new Dig(kind, where, now));
    }

    /**
     * Your own mob went into a cocoon and comes out as a new one at the same place, which no dig announces. The line
     * may come before or after the mob is gone. Someone else's mob stays theirs, whoever cocooned it, and one that may
     * be yours still only may be.
     */
    boolean cocooned(RareKind kind, long now) {
        Encounter mine = caught(kind, Owner.OWN, now);
        if (mine == null) mine = caught(kind, Owner.MAYBE, now);
        if (mine == null) return false;
        digs.add(new Dig(kind, mine.lastPosition, now).hatch(now + HATCH, mine.owner));
        return true;
    }

    private Encounter caught(RareKind kind, Owner owner, long now) {
        Encounter found = null;
        for (Result result : recent) {
            if (now - result.ended <= COCOON_LINE && hatches(result.encounter, kind, owner)) found = result.encounter;
        }
        if (found == null) for (Encounter e : open.values()) if (hatches(e, kind, owner)) found = e;
        return found;
    }

    private static boolean hatches(Encounter e, RareKind kind, Owner owner) {
        return e.kind == kind && e.owner == owner && e.outcome != Outcome.LEFT;
    }

    List<Transition> seen(List<Mob> rare, Vec3 player, long now) {
        var changes = new ArrayList<Transition>();
        for (Mob mob : rare) {
            int id = mob.id();
            Encounter old = open.get(id);
            RareKind kind = classify.apply(mob);
            Owner owner = old == null ? Owner.OTHER : old.owner;
            boolean fresh = old == null && observed.add(id) && !first;
            if (fresh && mob.spawnedBy().isEmpty() && !mob.ownedByPlayer()) {
                for (Dig dig : digs) {
                    if (dig.collect(mob, kind, now)) owner = Owner.MAYBE;
                }
            }
            if (mob.ownedByPlayer()) {
                owner = Owner.OWN;
                // Explicit evidence consumes one matching dig, even before the comparison ends.
                if (old == null || old.owner != Owner.OWN) {
                    for (var it = digs.iterator(); it.hasNext();) {
                        Dig dig = it.next();
                        if (dig.distances.containsKey(id) || (fresh && dig.collect(mob, kind, now))) {
                            dig.distances.remove(id);
                            it.remove();
                            decide(dig, true, changes);
                            break;
                        }
                    }
                }
            } else if (mob.spawnedBy().isPresent() && owner != Owner.OWN) {
                owner = Owner.OTHER;
            }
            var current = new Encounter(id, kind, owner, old == null ? now : old.firstSeen, now,
                    mob.position(), mob.health(), mob.maxHealth(), null);
            open.put(id, current);
            if (old == null) {
                changes.add(new Transition(Change.SEEN, current));
                if (owner != Owner.MAYBE) decided(current, changes);
            } else if (owner != old.owner) {
                if (old.owner == Owner.OTHER) seenOthers--;
                decided(current, changes);
            }
        }
        first = false;
        advance(player, now, changes);
        return changes;
    }

    private void decided(Encounter e, List<Transition> changes) {
        if (e.owner == Owner.OTHER) seenOthers++;
        changes.add(new Transition(Change.OWNER, e));
    }

    private void decide(Dig dig, boolean claimed, List<Transition> changes) {
        dig.distances.keySet().removeIf(id -> !open.containsKey(id) || get(id).owner != Owner.MAYBE);
        double best = Double.POSITIVE_INFINITY, second = Double.POSITIVE_INFINITY;
        for (double distance : dig.distances.values()) {
            if (distance < best) {
                second = best;
                best = distance;
            } else second = Math.min(second, distance);
        }
        for (var entry : dig.distances.entrySet()) {
            int id = entry.getKey();
            Owner owner = Owner.OTHER;
            if (!claimed) {
                if (second - best < 3) owner = Owner.MAYBE;
                else if (entry.getValue() == best) owner = dig.claim;
            }
            if (owner == Owner.OTHER && digs.stream().anyMatch(d -> d.distances.containsKey(id))) continue;
            Encounter e = get(id).with(owner, null);
            open.put(id, e);
            decided(e, changes);
        }
    }

    List<Transition> tick(Vec3 player, long now) {
        var changes = new ArrayList<Transition>();
        advance(player, now, changes);
        return changes;
    }

    private void advance(Vec3 player, long now, List<Transition> changes) {
        recent.removeIf(result -> now - result.ended >= 10_000);
        for (var it = digs.iterator(); it.hasNext();) {
            Dig dig = it.next();
            if (now >= dig.until) {
                it.remove();
                decide(dig, false, changes);
            }
        }
        for (var it = open.values().iterator(); it.hasNext();) {
            Encounter e = it.next();
            if (now - e.lastSeen >= 5000) {
                it.remove();
                changes.add(end(e, e.lastPosition.distanceTo(player) <= 24 ? Outcome.GONE : Outcome.LEFT, now));
            }
        }
    }

    List<Transition> died(int id, long now) {
        Encounter e = open.remove(id);
        if (e == null) return List.of();
        if (e.owner != Owner.OTHER) counts.kills++;
        return List.of(end(e, Outcome.KILLED, now));
    }

    private Transition end(Encounter e, Outcome outcome, long now) {
        Encounter ended = e.with(e.owner, outcome);
        if (outcome != Outcome.RESET) recent.add(new Result(ended, now));
        return new Transition(Change.ENDED, ended);
    }

    List<Transition> removeExtras(IntPredicate removed, long now) {
        var changes = new ArrayList<Transition>();
        for (var it = open.values().iterator(); it.hasNext();) {
            Encounter e = it.next();
            if (e.kind == RareKind.OTHER_RARE && removed.test(e.id)) {
                it.remove();
                changes.add(end(e, Outcome.RESET, now));
            }
        }
        recent.removeIf(r -> r.encounter.kind == RareKind.OTHER_RARE && removed.test(r.encounter.id));
        return changes;
    }

    List<Transition> reset(long now) {
        var changes = new ArrayList<Transition>();
        for (Encounter e : open.values()) changes.add(end(e, Outcome.RESET, now));
        open.clear();
        observed.clear();
        digs.clear();
        recent.clear();
        first = true;
        return changes;
    }
}
