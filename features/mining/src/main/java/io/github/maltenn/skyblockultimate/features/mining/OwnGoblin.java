package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

/** Match a personal spawn to a new body, retaining one missed scan for tag flicker. */
final class OwnGoblin {
    private final Set<Integer> previous = new HashSet<>();
    private String kind;
    private long spawn;
    private long lifetime = 30;
    private int misses;
    private Mob picked;
    private Mob fallback;

    void clear() {
        picked = fallback = null;
        kind = null;
        misses = 0;
    }

    void spawned(String name, long time) {
        kind = name;
        spawn = time;
        picked = fallback = null;
        misses = 0;
    }

    boolean watching() { return kind != null; }
    String kind() { return kind; }
    Mob picked() { return picked; }
    void lifetime(long seconds) { lifetime = seconds; }
    long secondsLeft(long now) { return Math.max(0, lifetime - (now - spawn) / 1000); }

    OptionalInt read(List<Mob> mobs, Vec3 player, long now) {
        if (!watching()) {
            remember(mobs);
            return OptionalInt.empty();
        }
        boolean searching = picked == null;
        // A delayed scheduler tick cannot make a new arrival after the window eligible.
        if (searching && now - spawn > 10_000) {
            remember(mobs);
            return timeout(player, now);
        }
        if (picked != null) misses++;
        fallback = null;
        for (Mob mob : mobs) {
            var match = GoblinPatterns.GOLDEN_GOBLIN.compiled().matcher(mob.name());
            if (!match.matches() || !match.group("kind").equals(kind)) continue;
            if (picked != null) {
                if (picked.id() == mob.id()) {
                    picked = mob;
                    misses = 0;
                    break;
                }
            } else if (now - spawn < 10_000 && !previous.contains(mob.id()) && secondsLeft(now) > 0) {
                picked = mob;
                break;
            } else if (fallback == null) {
                fallback = mob;
            }
        }
        remember(mobs);
        if (searching && picked != null) return OptionalInt.of(picked.id());
        return timeout(player, now);
    }

    private void remember(List<Mob> mobs) {
        previous.clear();
        for (Mob mob : mobs) previous.add(mob.id());
    }

    OptionalInt timeout(Vec3 player, long now) {
        if (watching() && picked == null && now - spawn >= 10_000) {
            if (fallback != null && player != null && player.distanceTo(fallback.position()) <= 12
                    && secondsLeft(now) > 0) {
                picked = fallback;
                return OptionalInt.of(picked.id());
            }
            kind = null;
            fallback = null;
        }
        return OptionalInt.empty();
    }

    String gone(Vec3 player, long now) {
        if (picked == null) return "";
        if (secondsLeft(now) == 0) return "despawned";
        if (misses < 2) return "";
        return player != null && player.distanceTo(picked.position()) <= 6 ? "killed" : "lost";
    }
}
