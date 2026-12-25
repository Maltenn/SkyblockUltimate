package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;

/** Notices when the Watcher sets off again after he stood still to talk. Times in server ticks. */
final class WatcherRest {
    /** He floats a little on the spot. */
    private static final double DRIFT = 0.75;
    private static final double STILL = 20;

    private Vec3 rest;
    private double since, last, left = -1;

    /** @param spoken when he said his line, negative before it */
    void see(Vec3 position, double tick, double spoken) {
        if (rest == null || position.distanceTo(rest) > DRIFT) {
            // A long gap between two looks says nothing about when he left.
            if (rest != null && left < 0 && spoken >= 0 && last >= spoken && last - since >= STILL && tick - last <= 10) {
                left = (last + tick) / 2;
            }
            rest = position;
            since = tick;
        }
        last = tick;
    }

    /** When he set off after his line, negative while unknown. */
    double left() { return left; }
}
