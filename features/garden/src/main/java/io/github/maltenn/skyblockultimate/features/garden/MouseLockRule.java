package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.CameraInput.Lock;

/** Manual requests take precedence over plot detection. */
record MouseLockRule(Lock lock, String reason) {
    static MouseLockRule decide(boolean manual, boolean auto, boolean tool, boolean plot,
                                boolean garden, String axes, boolean menu) {
        return decide(manual, auto, tool, plot, garden, axes, menu, 0);
    }

    /** @param kept percent of the mouse movement that stays */
    static MouseLockRule decide(boolean manual, boolean auto, boolean tool, boolean plot,
                                boolean garden, String axes, boolean menu, long kept) {
        if (!garden) return new MouseLockRule(Lock.NONE, "island");
        if (!manual && !(auto && tool && plot)) return new MouseLockRule(Lock.NONE, "tool");
        return new MouseLockRule(new Lock(!axes.equals("pitch"), !axes.equals("yaw"), menu, kept / 100.0),
                manual ? "manual" : "auto");
    }
}
