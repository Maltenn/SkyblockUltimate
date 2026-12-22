package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;

/** Match a personal spawn to a new body, retaining one missed scan for tag flicker. */
final class OwnGoblin {
    private final TextMemo<String> kinds = new TextMemo<>(name -> {
        var match = GoblinPatterns.GOLDEN_GOBLIN.compiled().matcher(name);
        return match.matches() ? match.group("kind") : null;
    });
    private int[] previous = new int[0];
    private int size;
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
        kinds.begin(GoblinPatterns.GOLDEN_GOBLIN.compiled());
        // Only a search needs membership checks. Idle scans just copy primitive ids.
        if (searching) Arrays.sort(previous, 0, size);
        for (Mob mob : mobs) {
            if (picked != null && picked.id() != mob.id()) continue;
            if (!kind.equals(kinds.get(mob.name()))) continue;
            if (picked != null) {
                picked = mob;
                misses = 0;
                break;
            } else if (now - spawn < 10_000 && Arrays.binarySearch(previous, 0, size, mob.id()) < 0 && secondsLeft(now) > 0) {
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

    void remember(List<Mob> mobs) {
        if (previous.length < mobs.size()) previous = new int[mobs.size()];
        size = 0;
        for (Mob mob : mobs) previous[size++] = mob.id();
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
