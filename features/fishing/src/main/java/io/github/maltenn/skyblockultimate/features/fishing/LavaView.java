package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Lava;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@RegisterFeature(id = "fishing.lava_view", islands = {"crimson_isle", "crystal_hollows", "galatea", "foraging_2",
        "private_island", "dynamic"}, enabledByDefault = false)
public final class LavaView implements Feature {
    private static final String PREFIX = "fishing.lava_view.";
    public static final Setting<String> WHEN = Setting.choice(PREFIX + "when", "rod", "island", "rod");
    public static final Setting<Boolean> SEE = Setting.toggle(PREFIX + "see", true);
    public static final Setting<Long> OPACITY = Setting.wholeNumber(PREFIX + "opacity", 45, 10, 100).onlyIf(SEE);
    public static final Setting<String> TINT = Setting.choice(PREFIX + "tint", "ember", "ember", "red", "blue", "water").onlyIf(SEE);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "").onlyIf(SEE);
    public static final Setting<Boolean> FOG = Setting.toggle(PREFIX + "fog", true);

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("fishing.lava_view_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("fishing.lava_view_available", Boolean.class);
    static final ValueKey<Boolean> FOG_AVAILABLE = ValueKey.of("fishing.lava_view_fog_available", Boolean.class);

    private Settings settings;
    private Values values;
    private InstantSource clock;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Boolean> fogAvailable;
    private LavaViewPlan plan;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        render = context.service(RenderLimits.class);
        handle = context.own(render.apply(Limits.NONE));
        plan = LavaViewPlan.OFF;
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        fogAvailable = context.own(values.publish(FOG_AVAILABLE));
        for (Setting<?> setting : List.of(WHEN, SEE, OPACITY, TINT, COLOR, FOG)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.BOBBER_LIQUID, ignored -> refresh()));
        context.scheduler().every(20, () -> {
            if (plan.until() != 0 && clock.millis() >= plan.until()) refresh();
            else publishStatus();
        });
        refresh();
    }

    private void refresh() {
        Lava look = new Lava(settings.get(SEE), settings.get(OPACITY).intValue(), tint(), settings.get(FOG));
        Lava previous = plan.lava();
        plan = plan.next(clock.millis(), Islands.id(values.get(SkyblockValues.ISLAND).orElse("")), settings.get(WHEN),
                RodKind.of(values.get(SkyblockValues.HELD_ITEM), pattern -> pattern.compiled()),
                values.get(SkyblockValues.BOBBER_LIQUID).orElse(""), look.active() ? look : Lava.NONE);
        if (!previous.equals(plan.lava())) {
            handle.set(plan.lava().active() ? new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100,
                    false, false, false, RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE,
                    RenderLimits.Distances.NONE, RenderLimits.ParticleRules.NONE, RenderLimits.Dying.NONE,
                    RenderLimits.Clutter.NONE, RenderLimits.Fire.NONE, RenderLimits.StatusIcons.NONE, plan.lava())
                    : Limits.NONE);
        }
        publishStatus();
    }

    /** The own colour, or the choice while that is empty or half typed. */
    private String tint() {
        var own = ColorCode.parse(settings.get(COLOR));
        return own.isPresent() ? String.format(Locale.ROOT, "#%06x", own.getAsInt() & 0xFFFFFF) : settings.get(TINT);
    }

    private void publishStatus() {
        boolean liquid = render.lavaAvailable();
        boolean fog = render.lavaFogAvailable();
        boolean on = (liquid && plan.lava().see()) || (fog && plan.lava().clearFog());
        if (values.get(ACTIVE).orElse(!on) != on) active.set(on);
        if (values.get(AVAILABLE).orElse(!liquid) != liquid) available.set(liquid);
        if (values.get(FOG_AVAILABLE).orElse(!fog) != fog) fogAvailable.set(fog);
    }
}
