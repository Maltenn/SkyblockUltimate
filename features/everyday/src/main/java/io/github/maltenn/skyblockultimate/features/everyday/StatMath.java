package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import java.util.Optional;

final class StatMath {
    private StatMath() {}

    static long absorption(long health, long max, Optional<PlayerVitals> vitals) {
        if (max <= 0 || health <= 0) return 0;
        long base = max;
        if (vitals.isPresent()) {
            var player = vitals.get();
            if (player.absorption() == 0 && health <= max) return 0;
            if (player.maxHealth() > 0 && player.health() < player.maxHealth()) {
                base = Math.round(Math.max(0, player.health()) / (double) player.maxHealth() * max);
            }
        }
        return Math.clamp(health - base, 0L, max);
    }

    static long airTenths(int air) {
        return (air + 1L) / 2;
    }

    static long percent(long current, long max) {
        return max > 0 ? Math.round(100.0 * current / max) : 0;
    }

    static final class Arm {
        private boolean fired;

        boolean update(boolean low, boolean reset) {
            if (reset) fired = false;
            if (!low || fired) return false;
            fired = true;
            return true;
        }
    }
}
