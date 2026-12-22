package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.DamageSplash;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Encounter;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Owner;
import java.util.*;

/** Client observations only. Times in milliseconds. */
final class DamageShareBook {
    // SBO and Skysoft use 900 ms and five blocks. Allow one additional capture interval.
    private static final int WINDOW = 900 + 200;
    private static final class Hit {
        final int id;
        final Vec3 position;
        final long at;
        Integer target;

        Hit(int id, Vec3 position, long at) {
            this.id = id;
            this.position = position;
            this.at = at;
        }
    }

    record Estimate(long damage, double percent, Long progress, boolean secured, boolean contested) {}
    private static final class Fight {
        Encounter last;
        long damage;
        boolean contested, secured;

        Fight(Encounter e) { last = e; }

        Estimate estimate(double threshold) {
            long max = last.maxHealth().orElse(0);
            double percent = max > 0 ? damage * 100.0 / max : -1;
            Long progress = max > 0 ? Long.valueOf(secured || percent >= threshold ? 100
                    : Math.min(99, (long) (percent * 100 / threshold))) : null;
            return new Estimate(damage, percent, progress, secured || percent >= threshold, contested);
        }
    }

    private final Map<Integer, Fight> fights = new LinkedHashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    private final Set<Integer> seen = new HashSet<>();
    private final Set<Integer> replaced = new HashSet<>();

    boolean replaced(int id) {
        return !replaced.isEmpty() && replaced.contains(id);
    }

    boolean idle() {
        return hits.isEmpty() && fights.isEmpty();
    }

    void clear() {
        replaced.clear();
        fights.clear();
        hits.clear();
        seen.clear();
    }

    void remove(int id) {
        replaced.remove(id);
        fights.remove(id);
        hits.removeIf(h -> Objects.equals(h.target, id) || h.id == id);
    }

    Estimate estimate(Encounter e, double threshold) {
        if (!eligible(e)) return null;
        Fight fight = fights.get(e.id());
        return fight == null || fight.damage == 0 ? null : fight.estimate(threshold);
    }

    private static boolean eligible(Encounter e) {
        return e != null && e.owner() != Owner.OWN && e.kind() != RareKind.OTHER_RARE;
    }

    void attacked(int id, Vec3 position, long now, Collection<Encounter> open, List<Mob> mobs, List<NameTag> tags) {
        Hit hit = new Hit(id, position, now);
        if (!resolve(hit, open, mobs)) return;
        expire(now);
        if (hits.isEmpty()) {
            if (fights.isEmpty()) seen.clear();
            for (NameTag tag : tags) seen.add(tag.id());
        }
        hits.add(hit);
    }

    // False means definitely ineligible. A null target may still resolve on the next read.
    private boolean resolve(Hit hit, Collection<Encounter> open, List<Mob> mobs) {
        Encounter near = null;
        int count = 0;
        for (Encounter e : open) {
            if (replaced(e.id())) continue;
            if (e.id() == hit.id) {
                hit.target = e.id();
                return eligible(e);
            }
            Vec3 p = e.lastPosition();
            if (Math.hypot(p.x() - hit.position.x(), p.z() - hit.position.z()) <= 1.5) {
                near = e;
                count++;
            }
        }
        for (Mob mob : mobs) if (mob.id() == hit.id) return false;
        if (count != 1) return true;
        hit.target = near.id();
        return eligible(near);
    }

    private void expire(long now) {
        hits.removeIf(h -> now - h.at > (h.target == null ? 1000 : WINDOW));
    }

    // RareBook keeps missing bodies open for five seconds. Only transfer from a missing
    // body to a newly seen one, never between two bodies in the same capture.
    private void update(Encounter e, Collection<Encounter> open, long now) {
        replaced.remove(e.id());
        if (!eligible(e)) {
            remove(e.id());
            return;
        }
        Fight fight = fights.get(e.id());
        if (fight == null && e.firstSeen() == now) {
            double best = 8;
            for (Fight candidate : fights.values()) {
                Encounter old = candidate.last;
                if (old.kind() != e.kind() || now - old.lastSeen() > 3000) continue;
                double distance = old.lastPosition().distanceTo(e.lastPosition());
                if (distance > best || open.stream().anyMatch(o -> o.id() == old.id() && o.lastSeen() == now)) continue;
                best = distance;
                fight = candidate;
            }
            if (fight != null) {
                int old = fight.last.id();
                replaced.add(old);
                fights.remove(old);
                for (Hit h : hits) if (Objects.equals(h.target, old)) h.target = e.id();
                fights.put(e.id(), fight);
            }
        }
        if (fight != null) {
            fight.last = e;
            fight.damage = Math.min(fight.damage, e.maxHealth().orElse(Long.MAX_VALUE));
        }
    }

    /** Returns only crossings caused by newly matched damage. */
    List<Encounter> read(Collection<Encounter> open, List<Mob> mobs, List<NameTag> tags, long now, double threshold) {
        if (idle()) return List.of();
        for (Encounter e : open) if (e.lastSeen() == now) update(e, open, now);
        expire(now);
        if (hits.isEmpty()) return List.of();
        hits.removeIf(h -> h.target == null && !resolve(h, open, mobs));
        if (hits.isEmpty()) return List.of();
        if (open.isEmpty()) {
            // Unresolved first click. A stand already visible before the body cannot be new later.
            for (NameTag tag : tags) seen.add(tag.id());
            return List.of();
        }

        Map<Encounter, List<Long>> amounts = new LinkedHashMap<>();
        for (NameTag tag : tags) {
            if (!seen.add(tag.id())) continue;
            Encounter nearest = null;
            double best = 5;
            for (Hit hit : hits) {
                if (hit.target == null || hit.at > now) continue;
                for (Encounter e : open) {
                    if (hit.target != e.id() || !eligible(e) || e.health().isEmpty()) continue;
                    double distance = Math.min(tag.position().distanceTo(e.lastPosition()),
                            tag.position().distanceTo(hit.position));
                    if (distance <= best) {
                        best = distance;
                        nearest = e;
                    }
                }
            }
            if (nearest == null) continue;
            var splash = DamageSplash.parse(tag.text()).orElse(null);
            if (splash != null && splash.amount() > 0)
                amounts.computeIfAbsent(nearest, ignored -> new ArrayList<>()).add(splash.amount());
        }
        List<Encounter> crossed = new ArrayList<>();
        amounts.forEach((e, candidates) -> {
            Fight fight = fights.computeIfAbsent(e.id(), ignored -> new Fight(e));
            boolean before = fight.estimate(threshold).secured();
            candidates.sort(null);
            int used = 0;
            long cap = e.maxHealth().orElse(Long.MAX_VALUE);
            for (var it = hits.iterator(); it.hasNext() && used < candidates.size();) {
                Hit hit = it.next();
                if (!Objects.equals(hit.target, e.id()) || hit.at > now) continue;
                fight.damage += Math.min(cap - fight.damage, candidates.get(used++));
                it.remove();
            }
            fight.contested |= used < candidates.size();
            if (fight.estimate(threshold).secured()) {
                if (!before) crossed.add(e);
                fight.secured = true;
            }
        });
        return crossed;
    }
}
