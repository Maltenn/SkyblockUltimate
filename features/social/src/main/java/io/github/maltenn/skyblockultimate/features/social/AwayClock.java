package io.github.maltenn.skyblockultimate.features.social;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Objects;

/** Minutes since the player last moved, looked around or used an item. */
final class AwayClock {
    private static final int MINUTES = 5;
    private Vec3 feet;
    private Look look;
    private long since;

    AwayClock(long now) {
        since = now;
    }

    void used(long now) {
        since = now;
    }

    void read(Vec3 nextFeet, Look nextLook, long now) {
        if (nextFeet == null || !nextFeet.equals(feet) || !Objects.equals(nextLook, look)) since = now;
        feet = nextFeet;
        look = nextLook;
    }

    /** Whole minutes away, or 0 before the fifth. */
    int minutes(long now) {
        long minutes = (now - since) / 60;
        return minutes < MINUTES ? 0 : (int) Math.min(minutes, 6000);
    }
}
