package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.MobClass.Classified;
import io.github.maltenn.skyblockultimate.features.dungeons.MobClass.Kind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class RoomCount {
    private record Seen(Kind kind, String name, Vec3 position, long time) {}

    private final Map<Integer, Seen> tracked = new HashMap<>();
    private final Set<Integer> nearby = new HashSet<>();
    private final ArrayDeque<Seen> deaths = new ArrayDeque<>();
    private Vec3 player;
    private double range;
    /** How close a miniboss was when it went, and how long it has to be gone. */
    private static final double BESIDE = 16;
    private static final long GONE_MILLIS = 500, FORGOTTEN_MILLIS = 3_000;

    /** Of the run, also after a disconnect. */
    static final class Kills {
        private long stars, bosses, fels;
    }

    private Kills kills = new Kills();

    void ignore(int id) {
        if (!tracked.isEmpty()) tracked.remove(id);
    }

    void update(List<Classified> mobs, Vec3 player, double range, long now) {
        this.player = player;
        this.range = range;
        expire(now);
        nearby.clear();
        for (var entry : mobs) {
            var mob = entry.mob();
            if (entry.kind() == Kind.NONE) {
                ignore(mob.id());
                continue;
            }
            tracked.put(mob.id(), new Seen(entry.kind(), mob.name(), mob.position(), now));
            if (entry.kind() == Kind.STARRED && mob.position().distanceTo(player) <= range) nearby.add(mob.id());
        }
    }

    /**
     * Minibosses are figures like players: the game says of none of them that it died. One that stood
     * beside the player and is gone while the player is still there was killed.
     */
    List<Integer> vanished(long now) {
        List<Integer> gone = List.of();
        for (var e : tracked.entrySet()) {
            var seen = e.getValue();
            long away = now - seen.time();
            if (seen.kind() != Kind.MINIBOSS || away < GONE_MILLIS || away > FORGOTTEN_MILLIS
                    || player == null || seen.position().distanceTo(player) > BESIDE) continue;
            if (gone.isEmpty()) gone = new ArrayList<>();
            gone.add(e.getKey());
        }
        return gone;
    }

    String name(int id) {
        var seen = tracked.get(id);
        return seen == null ? "" : seen.name();
    }

    private void expire(long now) {
        tracked.entrySet().removeIf(e -> now - e.getValue().time() >= 10_000);
        nearby.retainAll(tracked.keySet());
        while (!deaths.isEmpty() && now - deaths.getFirst().time() >= 60_000) deaths.removeFirst();
    }

    int starredNear() { return nearby.size(); }

    // Require evidence of another star dying inside the current radius, even after moving.
    boolean lastStarredNear() {
        return nearby.size() == 1 && deaths.stream().anyMatch(d -> d.position().distanceTo(player) <= range);
    }

    boolean last(int id) { return nearby.contains(id) && lastStarredNear(); }

    boolean lastBeforeDeath(int id, long now) {
        expire(now);
        return last(id);
    }

    Kind onDied(int id, long now) {
        expire(now);
        var seen = tracked.remove(id);
        if (seen == null) return Kind.NONE;
        nearby.remove(id);
        switch (seen.kind()) {
            case STARRED -> {
                kills.stars++;
                deaths.addLast(new Seen(Kind.STARRED, seen.name(), seen.position(), now));
            }
            case MINIBOSS -> kills.bosses++;
            case FEL -> kills.fels++;
            default -> { }
        }
        return seen.kind();
    }

    long starredKills() { return kills.stars; }
    long minibossKills() { return kills.bosses; }
    long felKills() { return kills.fels; }

    Kills kills() { return kills; }
    void resume(Kills kept) { kills = kept; }

    void reset() {
        tracked.clear();
        nearby.clear();
        deaths.clear();
        kills = new Kills();
    }
}
