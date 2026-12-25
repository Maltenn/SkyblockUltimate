package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.MarkerLooks;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "world.waypoint_style", enabledByDefault = true)
public final class WaypointStyle implements Feature {
    static final String PREFIX = "world.waypoint_style.";
    static final Setting<Boolean> ENABLED = Setting.toggle(PREFIX + "enabled", true);
    public static final Setting<Long> OPACITY = Setting.wholeNumber(PREFIX + "opacity", 100, 0, 100).main();
    public static final Setting<Long> FADE_NEAR = Setting.wholeNumber(PREFIX + "fade_near", 0, 0, 32);
    public static final Setting<Long> FADE_FAR = Setting.wholeNumber(PREFIX + "fade_far", 0, 0, 1024);
    public static final Setting<Long> MAX_DISTANCE = Setting.wholeNumber(PREFIX + "max_distance", 0, 0, 1024);
    public static final Setting<String> BEAM = Setting.choice(PREFIX + "beam", "keep", "keep", "off");
    public static final Setting<Long> BEAM_HEIGHT = Setting.wholeNumber(PREFIX + "beam_height", 0, 0, 320).onlyIf(BEAM, "keep");
    public static final Setting<Long> BEAM_HIDE_NEAR = Setting.wholeNumber(PREFIX + "beam_hide_near", 0, 0, 32).onlyIf(BEAM, "keep");
    public static final Setting<String> BOX = Setting.choice(PREFIX + "box", "keep", "keep", "outline", "filled", "off");
    public static final Setting<String> LABELS = Setting.choice(PREFIX + "labels", "keep", "keep", "off");
    public static final Setting<String> DISTANCE_TEXT = Setting.choice(PREFIX + "distance_text", "keep", "keep", "on", "off")
            .onlyIf(LABELS, "keep");
    public static final Setting<Double> LABEL_SIZE = Setting.number(PREFIX + "label_size", 1, 0.5, 2).main().onlyIf(LABELS, "keep");
    public static final Setting<Long> LABEL_FAR = Setting.wholeNumber(PREFIX + "label_far", 64, 8, 256).onlyIf(LABELS, "keep");
    public static final Setting<Long> LABEL_HIDE_NEAR = Setting.wholeNumber(PREFIX + "label_hide_near", 0, 0, 16).onlyIf(LABELS, "keep");
    public static final Setting<String> THROUGH_WALLS = Setting.choice(PREFIX + "through_walls", "keep", "keep", "always", "never");
    public static final Setting<Long> LABEL_OPACITY = Setting.wholeNumber(PREFIX + "label_opacity", 100, 0, 100).onlyIf(LABELS, "keep");
    public static final Setting<String> LABEL_SHADOW = Setting.choice(PREFIX + "label_shadow", "off", "off", "on").more()
            .onlyIf(LABELS, "keep");
    public static final Setting<Double> LINE_WIDTH = Setting.number(PREFIX + "line_width", MarkerLook.LINE_WIDTH, 0.5, 8);

    public static final Setting<String> PERSONAL = Setting.text(PREFIX + "personal", "");
    public static final Setting<String> ROUTE = Setting.text(PREFIX + "route", "");
    public static final Setting<String> RACE = Setting.text(PREFIX + "race", "");
    public static final Setting<String> DIANA = Setting.text(PREFIX + "diana", "");
    public static final Setting<String> SHARED = Setting.text(PREFIX + "shared", "");
    public static final Setting<String> HELPERS = Setting.text(PREFIX + "helpers", "");

    static final List<Setting<?>> GLOBAL = List.of(OPACITY, FADE_NEAR, FADE_FAR, MAX_DISTANCE, BEAM,
            BEAM_HEIGHT, BEAM_HIDE_NEAR, BOX, LABELS, DISTANCE_TEXT, LABEL_SIZE,
            LABEL_FAR, LABEL_HIDE_NEAR, THROUGH_WALLS, LABEL_OPACITY, LABEL_SHADOW, LINE_WIDTH);
    static final Map<String, Setting<String>> OVERRIDES = Map.of(
            MarkerLook.PERSONAL, PERSONAL,
            MarkerLook.ROUTE, ROUTE,
            MarkerLook.RACE, RACE,
            MarkerLook.DIANA, DIANA,
            MarkerLook.SHARED, SHARED,
            MarkerLook.HELPERS, HELPERS);

    private Settings settings;
    private MarkerLooks.Handle handle;
    private Map<String, MarkerLook> applied;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        applied = looks();
        handle = context.own(context.service(MarkerLooks.class).apply(applied));
        for (var setting : GLOBAL) context.own(settings.onChange(setting, ignored -> refresh()));
        for (var setting : OVERRIDES.values()) context.own(settings.onChange(setting, ignored -> refresh()));
    }

    private void refresh() {
        var next = looks();
        if (!next.equals(applied)) {
            handle.set(next);
            applied = next;
        }
    }

    static MarkerLook global(Settings settings) {
        return new MarkerLook(
                settings.get(OPACITY).intValue(),
                settings.get(FADE_NEAR).intValue(),
                settings.get(FADE_FAR).intValue(),
                settings.get(MAX_DISTANCE).intValue(),
                settings.get(BEAM).equals("keep"),
                settings.get(BEAM_HEIGHT).intValue(),
                settings.get(BEAM_HIDE_NEAR).intValue(),
                settings.get(BOX),
                settings.get(LABELS).equals("keep"),
                settings.get(DISTANCE_TEXT),
                settings.get(LABEL_SIZE),
                settings.get(LABEL_FAR).intValue(),
                settings.get(LABEL_HIDE_NEAR).intValue(),
                settings.get(THROUGH_WALLS),
                settings.get(LABEL_OPACITY).intValue(),
                settings.get(LABEL_SHADOW).equals("on"),
                settings.get(LINE_WIDTH));
    }

    private Map<String, MarkerLook> looks() {
        MarkerLook base = global(settings);
        Map<String, MarkerLook> next = new HashMap<>();
        OVERRIDES.forEach((category, setting) -> {
            MarkerLook look = LookText.apply(base, settings.get(setting));
            if (!look.equals(MarkerLook.KEEP)) next.put(category, look);
        });
        return Map.copyOf(next);
    }
}
