package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Set;

/** Choose separate cloud and air fog rules only when the island or settings change. */
@RegisterFeature(id = "performance.sky", enabledByDefault = false)
public final class SkyView implements Feature {
    private static final String PREFIX = "performance.sky.";
    public static final Setting<String> CLOUD_ISLANDS = Setting.text(PREFIX + "cloud_islands",
            "dwarven_mines, crystal_hollows, glacite_mineshafts, dungeon, dungeon_hub, kuudras_hollow");
    public static final Setting<String> NIGHT_ISLANDS = Setting.text(PREFIX + "night_islands", "crimson_isle");
    public static final Setting<Long> NIGHT_BRIGHTNESS = Setting.wholeNumber(PREFIX + "night_brightness", 25, 0, 100);

    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "");
    public static final Setting<String> COLOR_ISLANDS = Setting.text(PREFIX + "color_islands", "all");

    static final ValueKey<Boolean> HIDDEN = ValueKey.of("performance.sky_clouds_hidden", Boolean.class);
    static final ValueKey<Boolean> DARKENED = ValueKey.of("performance.sky_darkened", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.sky_available", Boolean.class);

    // Islands.id passes unknown modes through. Restrict even "all" to data/datasets/islands/v1.
    private static final Set<String> KNOWN = Set.of(
            "private_island", "hub", "garden", "farming_islands", "the_park", "galatea", "torrhus_canyon",
            "gold_mine", "deep_caverns", "dwarven_mines", "crystal_hollows", "glacite_mineshafts",
            "spiders_den", "the_end", "crimson_isle", "kuudras_hollow", "backwater_bayou", "dungeon_hub",
            "dungeon", "jerrys_workshop", "the_rift", "dark_auction", "safari", "lotus_atoll");

    private Settings settings;
    private Values values;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private ValuePublisher<Boolean> hidden;
    private ValuePublisher<Boolean> darkened;
    private ValuePublisher<Boolean> available;
    private RenderLimits.Sky applied;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        render = context.service(RenderLimits.class);
        handle = context.own(render.apply(Limits.NONE));
        applied = RenderLimits.Sky.NONE;
        hidden = context.own(values.publish(HIDDEN));
        darkened = context.own(values.publish(DARKENED));
        available = context.own(values.publish(AVAILABLE));
        for (Setting<?> setting : List.of(CLOUD_ISLANDS, NIGHT_ISLANDS, NIGHT_BRIGHTNESS, COLOR, COLOR_ISLANDS)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.scheduler().every(20, this::publishStatus);
        refresh();
        publishStatus();
    }

    private void publishStatus() {
        boolean healthy = render.cloudsAvailable() && render.skyFogAvailable();
        if (values.get(AVAILABLE).orElse(!healthy) != healthy) available.set(healthy);
    }

    private boolean listed(Setting<String> list, String island) {
        for (String entry : settings.get(list).split(",")) {
            String id = Islands.id(entry);
            if (id.equals("all") || id.equals(island)) return true;
        }
        return false;
    }

    private RenderLimits.Sky selection() {
        String id = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        if (!KNOWN.contains(id)) return RenderLimits.Sky.NONE;
        return new RenderLimits.Sky(listed(CLOUD_ISLANDS, id),
                listed(NIGHT_ISLANDS, id) ? settings.get(NIGHT_BRIGHTNESS).intValue() : 100,
                listed(COLOR_ISLANDS, id) ? color(settings.get(COLOR)) : -1);
    }

    /** RRGGBB with or without #, or -1. */
    static int color(String text) {
        var color = ColorCode.parse(text);
        return color.isPresent() ? color.getAsInt() & 0xFFFFFF : -1;
    }

    private void refresh() {
        var next = selection();
        if (!next.equals(applied)) {
            handle.set(next.active() ? new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE, RenderLimits.Distances.NONE,
                    RenderLimits.ParticleRules.NONE, RenderLimits.Dying.NONE, RenderLimits.Clutter.NONE,
                    RenderLimits.Fire.NONE, RenderLimits.StatusIcons.NONE, RenderLimits.Lava.NONE,
                    RenderLimits.TreeDebris.NONE, RenderLimits.Props.NONE, RenderLimits.EndScene.NONE,
                    RenderLimits.Armor.NONE, RenderLimits.NightVision.NONE, RenderLimits.Stale.NONE, next) : Limits.NONE);
            applied = next;
        }
        boolean hide = next.hideClouds();
        boolean dark = next.nightVisionPercent() < 100;
        if (values.get(HIDDEN).orElse(!hide) != hide) hidden.set(hide);
        if (values.get(DARKENED).orElse(!dark) != dark) darkened.set(dark);
    }
}
