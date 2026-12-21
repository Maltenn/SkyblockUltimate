package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Fire;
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

/** Adjust the first-person flames and expose the burning warning independently. */
@RegisterFeature(id = "performance.fire", enabledByDefault = false)
public final class FireOverlay implements Feature {
    private static final String PREFIX = "performance.fire.";
    public static final Setting<Boolean> HIDE = Setting.toggle(PREFIX + "hide", false);
    public static final Setting<Long> LOWER = Setting.wholeNumber(PREFIX + "lower", 60, 0, 100);
    public static final Setting<Long> OPACITY = Setting.wholeNumber(PREFIX + "opacity", 50, 0, 100);
    public static final Setting<String> WHERE = Setting.choice(PREFIX + "where", "everywhere", "everywhere", "fiery");

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("performance.fire_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.fire_available", Boolean.class);
    static final ValueKey<Boolean> BURNING = ValueKey.of("performance.fire_burning", Boolean.class);

    private Settings settings;
    private Values values;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Boolean> burning;
    private Fire applied;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        render = context.service(RenderLimits.class);
        handle = context.own(render.apply(Limits.NONE));
        applied = Fire.NONE;
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        burning = context.own(values.publish(BURNING));
        for (Setting<?> setting : List.of(HIDE, LOWER, OPACITY, WHERE)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.scheduler().every(20, this::publishStatus);
        refresh();
    }

    private Fire selection() {
        if (settings.get(WHERE).equals("fiery")) {
            String id = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
            if (!id.equals("crimson_isle") && !id.equals("kuudras_hollow")) return Fire.NONE;
        }
        return new Fire(settings.get(HIDE), settings.get(LOWER).intValue(), settings.get(OPACITY).intValue());
    }

    private void refresh() {
        Fire next = selection();
        if (!next.equals(applied)) {
            handle.set(next.active() ? new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE, RenderLimits.Distances.NONE,
                    RenderLimits.ParticleRules.NONE, RenderLimits.Dying.NONE, RenderLimits.Clutter.NONE, next) : Limits.NONE);
            applied = next;
        }
        if (values.get(ACTIVE).orElse(!next.active()) != next.active()) active.set(next.active());
        publishStatus();
    }

    private void publishStatus() {
        boolean hooked = render.fireAvailable();
        boolean onFire = render.burning();
        if (values.get(AVAILABLE).orElse(!hooked) != hooked) available.set(hooked);
        if (values.get(BURNING).orElse(!onFire) != onFire) burning.set(onFire);
    }
}
