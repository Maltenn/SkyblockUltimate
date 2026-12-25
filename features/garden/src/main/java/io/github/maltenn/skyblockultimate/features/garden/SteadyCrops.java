package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.SteadyBlocks;
import io.github.maltenn.skyblockultimate.api.render.SteadyBlocks.Rule;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;

@RegisterFeature(id = "garden.steady_crops", enabledByDefault = false)
public final class SteadyCrops implements Feature {
    public static final Setting<Boolean> CENTER = Setting.toggle("garden.steady_crops.center", true);
    public static final Setting<Boolean> VARIANTS = Setting.toggle("garden.steady_crops.variants", true);
    public static final Setting<Boolean> EVERYWHERE = Setting.toggle("garden.steady_crops.everywhere", false);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of("garden.steady_crops_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("garden.steady_crops_available", Boolean.class);

    private Rule current;
    private Settings settings;
    private Values values;
    private SteadyBlocks blocks;
    private SteadyBlocks.Handle handle;
    private ValuePublisher<Boolean> active;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        blocks = context.service(SteadyBlocks.class);
        current = Rule.NONE;
        handle = null;
        context.own(this::release);
        active = context.own(values.publish(ACTIVE));
        var available = context.own(values.publish(AVAILABLE));
        Runnable health = () -> {
            boolean ok = blocks.available();
            if (values.get(AVAILABLE).orElse(!ok) != ok) available.set(ok);
        };
        health.run();
        context.scheduler().every(20, health);
        context.own(settings.onChange(CENTER, ignored -> refresh()));
        context.own(settings.onChange(VARIANTS, ignored -> refresh()));
        context.own(settings.onChange(EVERYWHERE, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        refresh();
    }

    /** Nothing asks for anything where no crop is moved. */
    private void release() {
        if (handle != null) handle.close();
        handle = null;
    }

    private void refresh() {
        Rule next = SteadyCropPlan.rule(settings.get(EVERYWHERE) ? "garden" : values.get(SkyblockValues.ISLAND).orElse(""),
                settings.get(CENTER), settings.get(VARIANTS));
        if (!next.equals(current)) {
            current = next;
            if (!next.active()) release();
            else if (handle == null) handle = blocks.show(next);
            else handle.set(next);
        }
        boolean on = next.active();
        if (values.get(ACTIVE).orElse(!on) != on) active.set(on);
    }
}
