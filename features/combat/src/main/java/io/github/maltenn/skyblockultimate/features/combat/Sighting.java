package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/** One server's spawn claims and sightings. A sound alone never creates a claim. */
final class Sighting {
    static final long CLAIM_MILLIS = 10_000, SOUND_MILLIS = 3_000, GONE_MILLIS = 15_000,
            FORGET_MILLIS = 300_000, SHARE_MILLIS = 60_000;
    static final int SOUND_BLOCKS = 24, CLAIM_BLOCKS = 12, SIGHT_BLOCKS = 40;

    enum Owner { YOURS, NEARBY }
    enum Edge { SPAWNED, SPAWNED_UNSEEN, KILLED, GONE }
    record Tracked(int id, Owner owner, Vec3 position, OptionalLong health, long firstSeen, long lastSeen) {}
    record Change(Edge edge, Tracked tracked, long seconds) {
        boolean approximate() {
            return edge == Edge.SPAWNED_UNSEEN;
        }
    }
    record Target(Tracked tracked, boolean approximate) {}
    private record Claim(Vec3 anchor, long opened) {}

    private final List<Claim> claims = new ArrayList<>();
    private final Map<Integer, Tracked> live = new HashMap<>();
    private Tracked unseen;
    private Vec3 player;

    void reset() {
        claims.clear();
        live.clear();
        unseen = null;
        player = null;
    }

    boolean claiming() {
        return !claims.isEmpty();
    }

    boolean empty() {
        return live.isEmpty() && claims.isEmpty() && unseen == null;
    }

    Tracked tracked(int id) {
        return live.get(id);
    }

    void spawnLine(Vec3 feet, long nowMillis) {
        claims.add(new Claim(feet, nowMillis));
    }

    void sound(Vec3 position, Vec3 feet, long nowMillis) {
        if (claims.isEmpty() || feet == null || feet.distanceTo(position) > SOUND_BLOCKS) return;
        long opened = claims.getLast().opened;
        if (nowMillis >= opened && nowMillis - opened <= SOUND_MILLIS) {
            claims.set(claims.size() - 1, new Claim(position, opened));
        }
    }

    private Owner assign(Vec3 point) {
        int best = -1;
        double limit = CLAIM_BLOCKS;
        for (int i = 0; i < claims.size(); i++) {
            Vec3 anchor = claims.get(i).anchor;
            if (anchor == null) continue;
            double distance = point.distanceTo(anchor);
            if (distance <= limit) {
                limit = distance;
                best = i;
            }
        }
        if (best < 0) return Owner.NEARBY;
        claims.remove(best);
        return Owner.YOURS;
    }

    private void expire(long nowMillis, List<Change> changes) {
        while (!claims.isEmpty() && nowMillis - claims.getFirst().opened >= CLAIM_MILLIS) {
            Claim claim = claims.removeFirst();
            // No entity id. Never enter this placeholder in the live map or draw it.
            unseen = new Tracked(-1, Owner.YOURS, claim.anchor, OptionalLong.empty(),
                    claim.opened, claim.opened + CLAIM_MILLIS);
            changes.add(new Change(Edge.SPAWNED_UNSEEN, unseen, 0));
        }
        if (unseen != null && nowMillis - unseen.lastSeen >= SHARE_MILLIS) unseen = null;
    }

    // The first entity read can be the first available player position after landing.
    void position(Vec3 feet) {
        player = feet;
        if (feet != null) {
            for (int i = 0; i < claims.size(); i++) {
                Claim claim = claims.get(i);
                if (claim.anchor == null) claims.set(i, new Claim(feet, claim.opened));
            }
        }
    }

    List<Change> seen(List<Mob> vanquishers, long nowMillis) {
        var changes = new ArrayList<Change>();
        expire(nowMillis, changes);
        for (Mob mob : vanquishers) {
            Tracked old = live.get(mob.id());
            Owner owner = old == null ? assign(mob.position()) : old.owner;
            var current = new Tracked(mob.id(), owner, mob.position(), mob.health(),
                    old == null ? nowMillis : old.firstSeen, nowMillis);
            live.put(mob.id(), current);
            if (old == null) changes.add(new Change(Edge.SPAWNED, current, 0));
        }
        return changes;
    }

    Optional<Change> died(int id, long nowMillis) {
        return Optional.ofNullable(live.remove(id))
                .map(mob -> new Change(Edge.KILLED, mob, (nowMillis - mob.firstSeen) / 1000));
    }

    List<Change> absent(Vec3 feet, long nowMillis) {
        position(feet);
        var changes = new ArrayList<Change>();
        expire(nowMillis, changes);
        var it = live.values().iterator();
        while (it.hasNext()) {
            Tracked mob = it.next();
            long gap = nowMillis - mob.lastSeen;
            if (gap >= FORGET_MILLIS) {
                it.remove();
            } else if (gap >= GONE_MILLIS && feet != null && feet.distanceTo(mob.position) <= SIGHT_BLOCKS) {
                changes.add(new Change(Edge.GONE, mob, (mob.lastSeen - mob.firstSeen) / 1000));
                it.remove();
            }
        }
        return changes;
    }

    Optional<Target> shareTarget(long nowMillis, boolean allowOthers) {
        Tracked own = null, nearest = null;
        for (Tracked mob : live.values()) {
            long age = nowMillis - mob.lastSeen;
            if (age >= FORGET_MILLIS) continue;
            if (mob.owner == Owner.YOURS) {
                if (own == null || mob.firstSeen > own.firstSeen) own = mob;
            } else if (allowOthers && age < SHARE_MILLIS && (nearest == null || (player != null
                    && player.distanceTo(mob.position) < player.distanceTo(nearest.position)))) {
                nearest = mob;
            }
        }
        if (own != null) return Optional.of(new Target(own, false));
        if (unseen != null && unseen.position != null && nowMillis - unseen.lastSeen < SHARE_MILLIS) {
            return Optional.of(new Target(unseen, true));
        }
        return Optional.ofNullable(nearest).map(mob -> new Target(mob, false));
    }
}
