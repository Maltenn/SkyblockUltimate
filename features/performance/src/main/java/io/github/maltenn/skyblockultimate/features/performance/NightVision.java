package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Set;

/** Adjust only the brightness supplied by an existing Night Vision effect. */
@RegisterFeature(id = "performance.night_vision", enabledByDefault = false)
public final class NightVision implements Feature {
    private static final String PREFIX = "performance.night_vision.";
    public static final Setting<Long> STRENGTH = Setting.wholeNumber(PREFIX + "strength", 60, 0, 100);
    public static final Setting<Long> DARK_STRENGTH = Setting.wholeNumber(PREFIX + "dark_strength", 100, 0, 100);
    public static final Setting<String> DARK_ISLANDS = Setting.text(PREFIX + "dark_islands",
            "crystal_hollows, glacite_mineshafts, deep_caverns, dungeon");
    public static final Setting<String> FADE = Setting.choice(PREFIX + "fade", "smooth", "smooth", "hold", "vanilla");
    public static final Setting<Long> FADE_SECONDS = Setting.wholeNumber(PREFIX + "fade_seconds", 3, 0, 10);

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("performance.night_vision_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.night_vision_available", Boolean.class);
    static final ValueKey<Long> SHOWN = ValueKey.of("performance.night_vision_strength", Long.class);

    private Settings settings;
    private Values values;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Long> shown;
    private RenderLimits.NightVision applied;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        render = context.service(RenderLimits.class);
        handle = context.own(render.apply(Limits.NONE));
        applied = RenderLimits.NightVision.NONE;
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        shown = context.own(values.publish(SHOWN));
        for (Setting<?> setting : List.of(STRENGTH, DARK_STRENGTH, DARK_ISLANDS, FADE, FADE_SECONDS)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.scheduler().every(20, this::publishStatus);
        refresh();
    }

    private RenderLimits.NightVision selection() {
        String id = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        int strength = settings.get(STRENGTH).intValue();
        for (String entry : settings.get(DARK_ISLANDS).split(",")) {
            if (!entry.isBlank() && Islands.id(entry).equals(id)) {
                strength = settings.get(DARK_STRENGTH).intValue();
                break;
            }
        }
        String fade = settings.get(FADE);
        if (strength == 100 && fade.equals("vanilla")) return RenderLimits.NightVision.NONE;
        return new RenderLimits.NightVision(strength, fade, settings.get(FADE_SECONDS).intValue());
    }

    private void refresh() {
        var next = selection();
        if (!next.equals(applied)) {
            handle.set(next.active() ? new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE, RenderLimits.Distances.NONE,
                    RenderLimits.ParticleRules.NONE, RenderLimits.Dying.NONE, RenderLimits.Clutter.NONE,
                    RenderLimits.Fire.NONE, RenderLimits.StatusIcons.NONE, RenderLimits.Lava.NONE,
                    RenderLimits.TreeDebris.NONE, RenderLimits.Props.NONE, RenderLimits.EndScene.NONE,
                    RenderLimits.Armor.NONE, next) : Limits.NONE);
            applied = next;
        }
        if (values.get(ACTIVE).orElse(!next.active()) != next.active()) active.set(next.active());
        publishStatus();
    }

    private void publishStatus() {
        boolean hooked = render.nightVisionAvailable();
        if (values.get(AVAILABLE).orElse(!hooked) != hooked) available.set(hooked);
        int percent = applied.active() ? render.nightVisionShown() : -1;
        if (values.get(SHOWN).orElse(-1L) == percent) return;
        if (percent < 0) shown.clear();
        else shown.set((long) percent);
    }
}
