package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.StatusIcons;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Set;

/** Filter vanilla effect icons without changing the effects themselves. */
@RegisterFeature(id = "performance.status_icons", enabledByDefault = false)
public final class StatusIconFilter implements Feature {
    private static final String PREFIX = "performance.status_icons.";
    public static final Setting<Long> LASTING = Setting.wholeNumber(PREFIX + "lasting", 30, 0, 3600);
    public static final Setting<Boolean> KEEP_HARMFUL = Setting.toggle(PREFIX + "keep_harmful", true);
    public static final Setting<String> HIDE = Setting.text(PREFIX + "hide", "mining_fatigue");
    public static final Setting<String> KEEP = Setting.text(PREFIX + "keep", "");
    public static final Setting<Boolean> INVENTORY = Setting.toggle(PREFIX + "inventory", true);

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("performance.status_icons_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.status_icons_available", Boolean.class);
    static final ValueKey<Long> SHOWN = ValueKey.of("performance.status_icons_shown", Long.class);
    static final ValueKey<Long> HIDDEN = ValueKey.of("performance.status_icons_hidden", Long.class);

    private Settings settings;
    private Values values;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Long> shown;
    private ValuePublisher<Long> hidden;
    private StatusIcons applied;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        render = context.service(RenderLimits.class);
        handle = context.own(render.apply(Limits.NONE));
        applied = StatusIcons.NONE;
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        shown = context.own(values.publish(SHOWN));
        hidden = context.own(values.publish(HIDDEN));
        for (Setting<?> setting : List.of(LASTING, KEEP_HARMFUL, HIDE, KEEP, INVENTORY)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.scheduler().every(20, this::publishStatus);
        refresh();
    }

    private void refresh() {
        var next = new StatusIcons(settings.get(LASTING).intValue(), settings.get(KEEP_HARMFUL),
                StatusIconList.parse(settings.get(HIDE)), StatusIconList.parse(settings.get(KEEP)), settings.get(INVENTORY));
        if (!next.equals(applied)) {
            handle.set(next.active() ? new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE, RenderLimits.Distances.NONE,
                    RenderLimits.ParticleRules.NONE, RenderLimits.Dying.NONE, RenderLimits.Clutter.NONE,
                    RenderLimits.Fire.NONE, next) : Limits.NONE);
            applied = next;
        }
        if (values.get(ACTIVE).orElse(!next.active()) != next.active()) active.set(next.active());
        publishStatus();
    }

    private void publishStatus() {
        boolean hooked = render.statusIconsAvailable();
        long visible = render.statusIconsShown();
        long suppressed = render.statusIconsHidden();
        if (values.get(AVAILABLE).orElse(!hooked) != hooked) available.set(hooked);
        if (values.get(SHOWN).orElse(-1L) != visible) shown.set(visible);
        if (values.get(HIDDEN).orElse(-1L) != suppressed) hidden.set(suppressed);
    }
}
