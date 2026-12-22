package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Map;

@RegisterFeature(id = "world.rift_ubik")
public final class RiftUbik implements Feature {
    public static final Setting<Boolean> ROW = Setting.toggle("world.rift_ubik.row", true);
    public static final Setting<Boolean> READY_LINE = Setting.toggle("world.rift_ubik.ready_line", true);
    public static final ValueKey<Boolean> READY = ValueKey.of("world.ubik_ready", Boolean.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("world.ubik_left_seconds", Long.class);
    public static final ValueKey<Boolean> EXACT = ValueKey.of("world.ubik_exact", Boolean.class);
    private static final Id STARTED = Id.of("world.ubik_started");
    private static final Id FINISHED = Id.of("world.ubik_ready");

    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private Scheduler scheduler;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Boolean> ready;
    private ValuePublisher<Long> left;
    private ValuePublisher<Boolean> exact;
    private Subscription timer;
    private long readyAt;
    private long lastSeconds;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_ubik"));
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        ready = context.own(values.publish(READY));
        left = context.own(values.publish(LEFT));
        exact = context.own(values.publish(EXACT));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.on(MenuChanged.class, event -> {
            if (event.opened() && readyAt <= clock.millis() && "the_rift".equals(island())
                    && UbikPatterns.MENU.compiled().matcher(event.menu().orElseThrow().title()).matches()) {
                start(7200, false);
            }
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), UbikPatterns.WAIT,
                match -> start(UbikPatterns.seconds(match), true)));
        load();
    }

    private String island() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
    }

    private void load() {
        stop();
        readyAt = 0;
        ready.clear();
        left.clear();
        exact.clear();
        // On a warp the tracker can still point at the previous profile until identification.
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        try {
            readyAt = Long.parseLong(tracker.label("ready_at").orElse("0"));
        } catch (NumberFormatException ignored) {
            return;
        }
        if (readyAt <= 0) return;
        resume(Boolean.parseBoolean(tracker.label("exact").orElse("false")));
    }

    private void start(long seconds, boolean confirmed) {
        stop();
        readyAt = clock.millis() + seconds * 1000;
        tracker.setLabel("ready_at", Long.toString(readyAt));
        tracker.setLabel("exact", Boolean.toString(confirmed));
        tracker.setLabel("announced", "false");
        triggers.fire(STARTED, Map.of("seconds", seconds, "exact", confirmed));
        resume(confirmed);
    }

    private void resume(boolean confirmed) {
        exact.set(confirmed);
        lastSeconds = -1;
        update();
        if (lastSeconds > 0) timer = scheduler.every(20, this::update);
    }

    private void stop() {
        if (timer != null) {
            timer.close();
            timer = null;
        }
    }

    private void update() {
        long now = clock.millis();
        long seconds = Math.max(0, Math.ceilDiv(readyAt - now, 1000L));
        if (seconds > 60 && lastSeconds >= seconds && lastSeconds - seconds < 60) return;
        lastSeconds = seconds;
        left.set(seconds);
        ready.set(seconds == 0);
        if (seconds > 0) return;
        stop();
        if (Boolean.parseBoolean(tracker.label("announced").orElse("false"))) return;
        tracker.setLabel("announced", "true");
        if (now - readyAt > 120_000) return;
        triggers.fire(FINISHED, Map.of());
        String here = island();
        if (settings.get(READY_LINE) && !here.equals("dungeon") && !here.equals("kuudras_hollow")) {
            alerts.line("Ubik's Cube ready", 3);
        }
    }

    static String remaining(long seconds) {
        if (seconds < 60) return seconds + "s";
        long minutes = seconds / 60;
        return minutes < 60 ? minutes + "m" : minutes / 60 + "h " + minutes % 60 + "m";
    }
}
