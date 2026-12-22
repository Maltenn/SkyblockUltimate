package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;

/**
 * What a feature knows about the run in progress. A disconnect restarts every feature, so the state
 * waits here until the sidebar shows the same run again: same server, same floor and a fitting run clock.
 */
final class KeptRun<T> {
    /** How far the server's run clock may drift from ours while disconnected. */
    static final long DRIFT_MILLIS = 30_000;

    private static final class Slot<T> {
        private String server;
        private String floor;
        private long start;
        private T state;
    }

    private final AcrossWarps<Slot<T>> slots = new AcrossWarps<>(Slot::new);

    /** Call on activation: turning the feature off forgets the run. */
    void open(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        var enabled = Setting.toggle(context.featureId() + ".enabled", true);
        context.own(() -> {
            if (!settings.get(enabled)) slots.forget(values);
        });
    }

    /** Call after every sidebar. Returns the state to go on with: the kept one after a rejoin, else {@code current}. */
    T sync(Values values, RunClock run, long now, T current) {
        String server = values.get(SkyblockValues.SERVER).orElse("");
        if (server.isEmpty() || !run.started()) return current;
        Slot<T> slot = slots.of(values);
        long start = now - run.seconds() * 1000;
        boolean same = slot.state != null && server.equals(slot.server) && run.floor().equals(slot.floor)
                && Math.abs(start - slot.start) <= DRIFT_MILLIS;
        if (!same) slot.state = current;
        slot.server = server;
        slot.floor = run.floor();
        slot.start = start;
        return slot.state;
    }
}
