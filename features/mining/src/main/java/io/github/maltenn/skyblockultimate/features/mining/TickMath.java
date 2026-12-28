package io.github.maltenn.skyblockultimate.features.mining;

import java.util.Optional;

/** Integer thresholds for the bounded strengths in BlockTable. Zero ticks means unknown. */
final class TickMath {
    record Goal(int ticks, long speedNeeded, long missing) {}

    private TickMath() {}

    static int ticks(long strength, long speed, int instantMultiplier) {
        if (speed <= 0) return 0;
        if (speed >= instantSpeed(strength, instantMultiplier)) return 1;
        return (int) Math.max(4, (60 * strength + speed) / (2 * speed));
    }

    /** Rock breaks at once at 30 times its strength; ores, gems and metals need more than 60 times: 1,801 for an ore. */
    static long instantSpeed(long strength, int instantMultiplier) {
        return strength * instantMultiplier + (instantMultiplier == 60 ? 1 : 0);
    }

    static long speedFor(long strength, int ticks) {
        if (ticks < 4) throw new IllegalArgumentException("Use the instant multiplier below four ticks");
        // The half-tick tie still rounds up, so the inequality is strict.
        return 60 * strength / (2L * ticks + 1) + 1;
    }

    static Optional<Goal> next(long strength, long speed, int instantMultiplier) {
        int current = ticks(strength, speed, instantMultiplier);
        if (current <= 1) return Optional.empty();
        int goal = current == 4 ? 1 : current - 1;
        long needed = goal == 1 ? instantSpeed(strength, instantMultiplier) : speedFor(strength, goal);
        return Optional.of(new Goal(goal, needed, needed - speed));
    }
}
