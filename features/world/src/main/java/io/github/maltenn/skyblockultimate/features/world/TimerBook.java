package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.RareBook.*;
import java.util.*;

final class TimerBook {
    enum Finish { KILLED, COCOONED }
    record Ended(RareKind kind, Owner owner, long fightMillis, long aliveMillis, boolean full,
                 boolean oneHit, Finish outcome, long hatchMillis) {}
    private record Catch(RareKind kind, Owner owner, Vec3 position, long at) {}

    private final Map<Integer, FightTimer> fights = new LinkedHashMap<>();
    // RareBook may reopen a dead id on a trailing tag update. Ids are server-local.
    private final Set<Integer> seen = new HashSet<>();
    private final List<Catch> hatches = new ArrayList<>();
    private final List<FightTimer> starts = new ArrayList<>();
    private boolean others;

    void others(boolean enabled) { others = enabled; }
    boolean busy() { return !fights.isEmpty() || !hatches.isEmpty(); }
    boolean tracks(int id) { return fights.containsKey(id); }
    private boolean shown(FightTimer f) { return others || f.owner != Owner.OTHER; }
    long count() {
        long count = 0;
        for (FightTimer fight : fights.values()) if (shown(fight)) count++;
        return count;
    }

    Optional<FightTimer> focus(Vec3 player) {
        FightTimer best = null;
        for (FightTimer fight : fights.values()) {
            if (!shown(fight)) continue;
            if (best == null || preferred(fight, best, player)) best = fight;
        }
        return Optional.ofNullable(best);
    }

    private static boolean preferred(FightTimer fight, FightTimer best, Vec3 player) {
        if (fight.started() != best.started()) return fight.started();
        if (fight.owner != best.owner) return fight.owner.compareTo(best.owner) < 0;
        return Double.compare(fight.position.distanceTo(player), best.position.distanceTo(player)) < 0;
    }

    List<FightTimer> starts() { return starts; }

    List<Ended> apply(List<Transition> changes, List<Mob> visible, long now) {
        starts.clear();
        var results = new ArrayList<Ended>();
        settle(now, results);
        // Close old ids before resolving any replacement tags in this same scan.
        for (var change : changes) {
            if (change.change() != Change.ENDED) continue;
            var e = change.encounter();
            var f = fights.get(e.id());
            if (f == null) continue;
            if (e.outcome() == Outcome.RESET) {
                fights.remove(f.id);
                seen.remove(f.id);
            } else if (e.outcome() == Outcome.KILLED) results.addAll(finish(f, Finish.KILLED, now));
            else if (f.caught >= 0) results.addAll(finish(f, Finish.COCOONED, f.caught));
            else if (f.started()) f.suspended = now;
            else fights.remove(f.id);
        }
        for (var change : changes) {
            var e = change.encounter();
            var f = fights.get(e.id());
            if (change.change() == Change.SEEN) {
                if (f != null) f.suspended = -1;
                else if (seen.add(e.id())) open(e, visible, now);
            } else if (change.change() == Change.OWNER && f != null) {
                // Returning and hatched mobs have no new dig. Keep the inherited claim.
                if (e.owner() == Owner.OWN || (f.owner == Owner.MAYBE && f.hatchMillis < 0
                        && e.firstSeen() == f.firstSeen)) f.owner = e.owner();
            }
        }
        for (Mob mob : visible) {
            var f = fights.get(mob.id());
            if (f == null) continue;
            f.position = mob.position();
            f.tagOnly = mob.box().isEmpty();
            if (mob.health().orElse(-1) == 0) {
                results.addAll(finish(f, Finish.KILLED, now));
                continue;
            }
            boolean waiting = !f.started();
            f.observe(mob.health(), mob.maxHealth(), now);
            if (waiting && f.started() && shown(f)) starts.add(f);
        }
        return results;
    }

    private void open(Encounter e, List<Mob> visible, long now) {
        for (var it = hatches.iterator(); it.hasNext();) {
            var hatch = it.next();
            if (hatch.kind == e.kind() && hatch.position.distanceTo(e.lastPosition()) <= 10) {
                var f = new FightTimer(e, now - hatch.at);
                f.owner = hatch.owner;
                fights.put(e.id(), f);
                it.remove();
                return;
            }
        }
        if (e.health().isPresent() && visible.stream().anyMatch(m -> m.id() == e.id() && m.box().isEmpty())) {
            FightTimer candidate = null;
            for (var f : fights.values()) {
                if (f.suspended < 0 || !f.tagOnly || f.kind != e.kind() || f.health < e.health().getAsLong()
                        || f.position.distanceTo(e.lastPosition()) > 8) continue;
                if (candidate != null) {
                    candidate = null;
                    break;
                }
                candidate = f;
            }
            if (candidate != null) {
                fights.remove(candidate.id);
                candidate.id = e.id();
                candidate.suspended = -1;
                fights.put(e.id(), candidate);
                return;
            }
        }
        fights.put(e.id(), new FightTimer(e, -1));
    }

    void caught(RareKind kind, Vec3 player, long now) {
        expire(now);
        fights.values().stream().filter(f -> f.kind == kind && f.owner != Owner.OTHER && f.caught < 0)
                .min(Comparator.comparingDouble(f -> f.position.distanceTo(player))).ifPresent(f -> {
                    f.caught = now;
                    hatches.add(new Catch(kind, f.owner, f.position, now));
                });
    }

    List<Ended> died(int id, long now) {
        expire(now);
        var f = fights.get(id);
        return f == null ? List.of() : finish(f, Finish.KILLED, now);
    }

    private List<Ended> finish(FightTimer f, Finish outcome, long at) {
        fights.remove(f.id);
        if (!shown(f)) return List.of();
        return List.of(result(f, outcome, at));
    }

    private static Ended result(FightTimer f, Finish outcome, long at) {
        return new Ended(f.kind, f.owner, f.millis(at), f.alive(at), f.full(),
                f.oneHit(), outcome, f.hatchMillis);
    }

    private void expire(long now) {
        hatches.removeIf(h -> now - h.at > 20_000);
        fights.values().removeIf(f -> f.alive(now) > 1_800_000 || (f.suspended >= 0
                && f.caught < 0 && now - f.suspended >= (f.kind == RareKind.KING ? 120_000 : 15_000)));
    }

    List<Ended> tick(long now) {
        var results = new ArrayList<Ended>();
        settle(now, results);
        return results;
    }

    private void settle(long now, List<Ended> results) {
        expire(now);
        // A catch can arrive after RareBook has already emitted GONE. Give death the same
        // five-second grace as a visible catch, then settle it without a second transition.
        for (var it = fights.values().iterator(); it.hasNext();) {
            var f = it.next();
            if (f.suspended < 0 || f.caught < 0 || now - f.caught < 5000) continue;
            it.remove();
            results.add(result(f, Finish.COCOONED, f.caught));
        }
    }

    void removeExtras(java.util.function.IntPredicate removed) {
        fights.values().removeIf(f -> f.kind == RareKind.OTHER_RARE && removed.test(f.id));
        hatches.removeIf(h -> h.kind == RareKind.OTHER_RARE);
    }

    void reset() {
        fights.clear();
        seen.clear();
        hatches.clear();
        starts.clear();
    }
}
