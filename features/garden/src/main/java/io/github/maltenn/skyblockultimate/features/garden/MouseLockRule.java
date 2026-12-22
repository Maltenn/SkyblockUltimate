package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.CameraInput.Lock;

/** Manual requests take precedence over plot detection. */
record MouseLockRule(Lock lock, String reason) {
    static MouseLockRule decide(boolean manual, boolean auto, boolean tool, boolean plot,
                                boolean garden, String axes, boolean menu) {
        if (!garden) return new MouseLockRule(Lock.NONE, "island");
        if (!manual && !(auto && tool && plot)) return new MouseLockRule(Lock.NONE, "tool");
        return new MouseLockRule(new Lock(!axes.equals("pitch"), !axes.equals("yaw"), menu),
                manual ? "manual" : "auto");
    }
}
