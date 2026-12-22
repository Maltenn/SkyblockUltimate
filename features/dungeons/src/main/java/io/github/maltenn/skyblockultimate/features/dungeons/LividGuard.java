package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;

/** Counts down in server ticks until Livid can be hurt. */
final class LividGuard {
    /** After the welcome line. Source: Odin LividSolver.kt (invulnEndTick). */
    static final int WELCOME_TICKS = 340;
    /** After the line about the Orb, four seconds later. Source: SkyHanni MobFinder.kt (13 seconds). */
    static final int ORB_TICKS = 260;

    private final TickClock clock = new TickClock();
    private long anchor;
    private int total;

    void accept(ConnectionSample sample, long now) { clock.accept(sample, now); }
    void accept(ServerHeartbeat beat, long now) { clock.accept(beat, now); }

    void start(int ticks, long now) {
        if (total != 0) return;
        anchor = now;
        total = ticks;
        clock.since(anchor, now);
    }

    /** Whole seconds left, rounded up. Zero without a countdown. */
    long seconds(long now) {
        if (total == 0) return 0;
        double left = total - clock.since(anchor, now).ticks();
        return left <= 0 ? 0 : (long) Math.ceil(left / 20);
    }

    void reset() {
        total = 0;
        clock.clear();
    }
}
