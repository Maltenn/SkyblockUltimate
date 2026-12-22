package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Set;

/** Skip frozen mob leftovers and brief bare stands without changing the world. */
@RegisterFeature(id = "performance.stale", enabledByDefault = false)
public final class StaleEntities implements Feature {
    private static final String PREFIX = "performance.stale.";
    public static final Setting<Boolean> TAGS = Setting.toggle(PREFIX + "tags", true);
    public static final Setting<Boolean> MODELS = Setting.toggle(PREFIX + "models", true);
    public static final Setting<Boolean> FLASH_STANDS = Setting.toggle(PREFIX + "flash_stands", true);
    public static final Setting<Long> GRACE = Setting.wholeNumber(PREFIX + "grace", 2, 1, 10);

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("performance.stale_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.stale_available", Boolean.class);
    static final ValueKey<Long> HIDDEN = ValueKey.of("performance.stale_hidden", Long.class);
    static final ValueKey<Long> NOW = ValueKey.of("performance.stale_now", Long.class);

    private Settings settings;
    private Values values;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Long> hidden;
    private ValuePublisher<Long> now;
    private RenderLimits.Stale applied;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        render = context.service(RenderLimits.class);
        handle = context.own(render.apply(Limits.NONE));
        applied = RenderLimits.Stale.NONE;
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        hidden = context.own(values.publish(HIDDEN));
        now = context.own(values.publish(NOW));
        for (Setting<?> setting : List.of(TAGS, MODELS, FLASH_STANDS, GRACE)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.scheduler().every(20, this::publishStatus);
        refresh();
    }

    private RenderLimits.Stale selection() {
        var rule = new RenderLimits.Stale(settings.get(TAGS), settings.get(MODELS), settings.get(FLASH_STANDS),
                settings.get(GRACE).intValue() * 20);
        return rule.active() ? rule : RenderLimits.Stale.NONE;
    }

    private void refresh() {
        var next = selection();
        if (!next.equals(applied)) {
            handle.set(next.active() ? new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE, RenderLimits.Distances.NONE,
                    RenderLimits.ParticleRules.NONE, RenderLimits.Dying.NONE, RenderLimits.Clutter.NONE,
                    RenderLimits.Fire.NONE, RenderLimits.StatusIcons.NONE, RenderLimits.Lava.NONE,
                    RenderLimits.TreeDebris.NONE, RenderLimits.Props.NONE, RenderLimits.EndScene.NONE,
                    RenderLimits.Armor.NONE, RenderLimits.NightVision.NONE, next) : Limits.NONE);
            applied = next;
        }
        if (values.get(ACTIVE).orElse(!next.active()) != next.active()) active.set(next.active());
        publishStatus();
    }

    private void publishStatus() {
        boolean hooked = render.staleAvailable();
        if (values.get(AVAILABLE).orElse(!hooked) != hooked) available.set(hooked);
        long total = render.staleHidden();
        if (values.get(HIDDEN).orElse(-1L) != total) hidden.set(total);
        int count = applied.active() ? render.staleNow() : 0;
        if (values.get(NOW).orElse(0L) == count) return;
        if (count == 0) now.clear();
        else now.set((long) count);
    }
}
