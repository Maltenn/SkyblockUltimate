package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.CameraZoom;
import io.github.maltenn.skyblockultimate.api.render.ZoomEnded;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;

/** Camera preferences and island memory. The platform owns all input. */
@RegisterFeature(id = "everyday.zoom", enabledByDefault = true)
public final class Zoom implements Feature {
    private static final String PREFIX = "everyday.zoom.";
    public static final Setting<String> MODE = Setting.choice(PREFIX + "mode", "smart", "hold", "toggle", "smart");
    public static final Setting<Double> LEVEL = Setting.number(PREFIX + "level", 4, 2, 16).main();
    public static final Setting<Boolean> SCROLL = Setting.toggle(PREFIX + "scroll", true);
    public static final Setting<Double> STEP = Setting.number(PREFIX + "step", 1.25, 1.05, 2);
    public static final Setting<Long> TRANSITION = Setting.wholeNumber(PREFIX + "transition_ms", 180, 0, 1000);
    public static final Setting<String> MOUSE = Setting.choice(PREFIX + "mouse", "scaled", "scaled", "cinematic", "vanilla");
    public static final Setting<Boolean> HIDE_HAND = Setting.toggle(PREFIX + "hide_hand", false);
    public static final Setting<String> REMEMBER = Setting.choice(PREFIX + "remember", "island", "island", "session", "off");

    public static final ValueKey<Boolean> ZOOMED = ValueKey.of("everyday.zoomed", Boolean.class);
    public static final ValueKey<Double> ZOOM_LEVEL = ValueKey.of("everyday.zoom_level", Double.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("everyday.zoom_available", Boolean.class);

    private Settings settings;
    private Values values;
    private Tracker tracker;
    private CameraZoom zoom;
    private CameraZoom.Handle handle;
    private CameraZoom.Config applied;
    private Map<String, Double> levels;
    private String island;
    private ValuePublisher<Boolean> zoomed;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Double> level;
    private boolean published;
    private boolean lastZoomed;
    private boolean lastAvailable;
    private long lastTenths;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        zoom = context.service(CameraZoom.class);
        levels = load();
        island = islandId();
        applied = config();
        context.on(ZoomEnded.class, event -> remember(event.magnification()));
        handle = context.own(zoom.apply(applied));
        zoomed = context.own(values.publish(ZOOMED));
        available = context.own(values.publish(AVAILABLE));
        level = context.own(values.publish(ZOOM_LEVEL));
        for (var setting : List.of(MODE, LEVEL, SCROLL, STEP, TRANSITION, MOUSE, HIDE_HAND, REMEMBER)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isPresent()) reload();
        }));
        context.own(values.observe(SkyblockValues.ALPHA, ignored -> reload()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            // A location packet can arrive before the camera sees the world change.
            if (!zoom.zoomed()) island = islandId();
            refresh();
        }));
        context.scheduler().every(1, this::publish);
        publish();
    }

    private String islandId() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private Map<String, Double> load() {
        return ZoomLevels.parse(tracker.label("levels").orElse(""));
    }

    private void reload() {
        levels = load();
        refresh();
    }

    private void remember(double value) {
        switch (settings.get(REMEMBER)) {
            case "session" -> zoom.rememberSession(value);
            case "island" -> {
                if (!island.isEmpty() && levels.getOrDefault(island, 0.0) != value) {
                    ZoomLevels.put(levels, island, value);
                    tracker.setLabel("levels", ZoomLevels.format(levels));
                }
            }
        }
        island = islandId();
        refresh();
    }

    private CameraZoom.Config config() {
        double base = settings.get(LEVEL);
        double start = switch (settings.get(REMEMBER)) {
            case "session" -> zoom.sessionLevel() == 0 ? base : zoom.sessionLevel();
            case "island" -> ZoomLevels.level(levels, island, base);
            default -> base;
        };
        return new CameraZoom.Config(settings.get(MODE), start, settings.get(STEP),
                settings.get(TRANSITION).intValue(), settings.get(MOUSE), settings.get(SCROLL), settings.get(HIDE_HAND));
    }

    private void refresh() {
        var next = config();
        if (!next.equals(applied)) {
            handle.set(next);
            applied = next;
        }
    }

    private void publish() {
        boolean active = zoom.zoomed();
        boolean ready = zoom.available();
        long tenths = active ? Math.round(zoom.target() * 10) : 0;
        if (!published || active != lastZoomed) zoomed.set(active);
        if (!published || ready != lastAvailable) available.set(ready);
        if (tenths != lastTenths) {
            if (active) level.set(tenths / 10.0);
            else level.clear();
        }
        lastTenths = tenths;
        lastZoomed = active;
        lastAvailable = ready;
        published = true;
    }
}
