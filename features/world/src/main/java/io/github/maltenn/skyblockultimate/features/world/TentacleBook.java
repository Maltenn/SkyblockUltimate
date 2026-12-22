package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class TentacleBook {
    static final class Arm {
        BodySeen body;
        double distance;
        long seen, lastHit = -500;
        int hits;
        boolean damaged, missing;

        String label(int phase) {
            if (damaged && body.health().isPresent() && body.maxHealth().orElse(0) > 0)
                return Math.round(body.health().getAsDouble()) + "/" + Math.round(body.maxHealth().getAsDouble());
            if (hits == 0) return "";
            if (phase == 5) return hits + (hits == 1 ? " hit" : " hits");
            return hits + (phase == 4 ? "/3 hits" : "/4 hits");
        }
    }

    private record Lost(Vec3 point, long time) {}
    private final List<Lost> lost = new ArrayList<>();
    private final Set<Integer> inferred = new HashSet<>();
    // Keep first sightings across fights in this area. Avoid boxing entity IDs every scan.
    private int[] players = new int[64];
    private int playerCount;

    private boolean firstSight(int id) {
        int at = Arrays.binarySearch(players, 0, playerCount, id);
        if (at >= 0) return false;
        at = -at - 1;
        if (playerCount == players.length) players = Arrays.copyOf(players, playerCount * 2);
        System.arraycopy(players, at, players, at + 1, playerCount - at);
        players[at] = id;
        playerCount++;
        return true;
    }
    private final Map<Integer, Arm> known = new HashMap<>();
    private final List<BodySeen> slimes = new ArrayList<>(), npcs = new ArrayList<>();
    final List<Arm> ground = new ArrayList<>();
    final List<BodySeen> cysts = new ArrayList<>();

    void clear() {
        known.clear();
        ground.clear();
        inferred.clear();
        cysts.clear();
        lost.clear();
    }

    boolean hit(int id, long now) {
        Arm arm = known.get(id);
        if (arm == null || now - arm.seen >= 1000) return false;
        if (now - arm.lastHit >= 500) {
            arm.hits++;
            arm.lastHit = now;
        }
        return true;
    }

    void death(int id, long now) {
        Arm arm = known.remove(id);
        if (arm != null) {
            ground.remove(arm);
            if (!arm.missing) lost.add(new Lost(arm.body.position(), now));
        }
        if (inferred.remove(id)) cysts.removeIf(b -> b.id() == id);
    }

    private static boolean aligned(Vec3 a, Vec3 b) {
        double x = a.x() - b.x(), z = a.z() - b.z();
        return x * x + z * z <= 1;
    }

    private static boolean tagged(BodySeen b, List<Mob> mobs, List<NameTag> tags) {
        for (var mob : mobs)
            if (mob.id() == b.id() || aligned(mob.position(), b.position())) return true;
        for (var tag : tags) {
            Vec3 p = tag.position();
            if (p.y() >= b.position().y() && p.y() <= b.box().max().y() + 2 && aligned(p, b.position()))
                return true;
        }
        return false;
    }

    boolean scan(List<BodySeen> bodies, List<Mob> mobs, List<NameTag> tags, BacteFight fight,
                 Vec3 feet, double floor, long now) {
        slimes.clear();
        npcs.clear();
        ground.clear();
        cysts.clear();
        for (int i = 0; i < bodies.size(); i++) {
            BodySeen b = bodies.get(i);
            if (b.type().equals("minecraft:player")) {
                if (fight.phase == 0 || (known.isEmpty() && lost.isEmpty() && inferred.isEmpty())) firstSight(b.id());
                else npcs.add(b);
            } else if (fight.phase != 0 && feet != null && b.type().equals("minecraft:slime")
                    && b.id() != fight.id && !tagged(b, mobs, tags)) slimes.add(b);
        }
        if (fight.phase == 0) return false;
        boolean added = false;
        if (!lost.isEmpty()) lost.removeIf(l -> now - l.time > 3000);
        if (!known.isEmpty()) known.values().removeIf(a -> {
            if (now - a.seen < 1000) return false;
            if (!a.missing) lost.add(new Lost(a.body.position(), a.seen));
            return true;
        });
        if (!slimes.isEmpty()) slimes.sort(Comparator.comparingDouble(b -> b.position().y()));
        outer: for (int i = 0; i < slimes.size(); i++) {
            var b = slimes.get(i);
            double width = b.box().max().x() - b.box().min().x();
            // Subtracting the box edges can round a two-block width down by a few ulps.
            if (width < 2 - 1e-7 || width > 4.3 + 1e-7 || Math.abs(b.position().y() - floor) > 3) continue;
            for (int j = 0; j < i; j++) if (aligned(slimes.get(j).position(), b.position())) continue outer;
            Arm arm = known.get(b.id());
            if (arm == null) {
                arm = new Arm();
                known.put(b.id(), arm);
                added = true;
            } else if (arm.body.health().orElse(0) > b.health().orElse(Double.MAX_VALUE)) arm.damaged = true;
            arm.body = b;
            arm.distance = feet.distanceTo(b.position());
            arm.seen = now;
            arm.missing = false;
            ground.add(arm);
        }
        if (!ground.isEmpty()) ground.sort(Comparator.comparingDouble(a -> a.distance));
        if (!known.isEmpty()) for (Arm a : known.values()) {
            if (a.seen != now && !a.missing) {
                a.missing = true;
                lost.add(new Lost(a.body.position(), now));
            }
        }
        for (int i = 0; i < npcs.size(); i++) {
            BodySeen b = npcs.get(i);
            boolean fresh = firstSight(b.id());
            if (!b.variant().equals("npc")) continue;
            if (fresh) for (Lost l : lost) {
                if (l.point.distanceTo(b.position()) <= 6) {
                    inferred.add(b.id());
                    break;
                }
            }
            if (inferred.contains(b.id())) cysts.add(b);
        }
        return added;
    }
}
