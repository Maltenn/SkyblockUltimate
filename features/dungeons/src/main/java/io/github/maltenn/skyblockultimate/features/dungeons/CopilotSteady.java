package io.github.maltenn.skyblockultimate.features.dungeons;

import java.time.InstantSource;

final class CopilotSteady {
    private final InstantSource clock;
    private CopilotRules.Rule shown, pending;
    private long since, proposed;

    CopilotSteady(InstantSource clock) {
        this.clock = clock;
    }

    boolean pending() { return pending != null; }

    CopilotRules.Rule update(CopilotRules.Rule next, boolean currentStillTrue) {
        long now = clock.millis();
        if (next == null) return shown = pending = null;
        if (next == shown) {
            pending = null;
            return shown;
        }
        if (pending != next) {
            pending = next;
            proposed = now;
        }
        if (!currentStillTrue) shown = null;
        if (now - proposed >= 400 && (shown == null || next.priority() < shown.priority() || now - since >= 2000)) {
            shown = next;
            since = now;
            pending = null;
        }
        return shown;
    }
}
