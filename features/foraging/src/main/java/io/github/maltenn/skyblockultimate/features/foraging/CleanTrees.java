package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.TreeDebris;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Set;

/** Hide floating tree effects without changing the world. */
@RegisterFeature(id = "foraging.clean_trees", islands = {"the_park", "foraging_1", "galatea", "torrhus_canyon", "foraging_2", "foraging_3"})
public final class CleanTrees implements Feature {
    private static final String PREFIX = "foraging.clean_trees";
    public static final Setting<Boolean> DEBRIS = Setting.toggle(PREFIX + ".debris", true);
    public static final Setting<Boolean> RUNES = Setting.toggle(PREFIX + ".runes", false);

    public static final Setting<Boolean> GHOST_LOGS = Setting.toggle(PREFIX + ".ghost_logs", true);
    public static final Setting<Boolean> AXE_TRAIL = Setting.toggle(PREFIX + ".axe_trail", true);

    static final ValueKey<Long> TRAIL_HIDDEN = ValueKey.of(PREFIX + "_trail_hidden", Long.class);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of(PREFIX + "_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of(PREFIX + "_available", Boolean.class);
    static final ValueKey<Long> HIDDEN = ValueKey.of(PREFIX + "_hidden", Long.class);

    private Settings settings;
    private Values values;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Long> hidden;
    private ValuePublisher<Long> trailHidden;
    private long lastTrailHidden;
    private TreeDebris applied;
    private long lastHidden;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        render = context.service(RenderLimits.class);
        handle = context.own(render.apply(Limits.NONE));
        applied = TreeDebris.NONE;
        lastHidden = -1;
        lastTrailHidden = -1;
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        hidden = context.own(values.publish(HIDDEN));
        trailHidden = context.own(values.publish(TRAIL_HIDDEN));
        context.own(settings.onChange(GHOST_LOGS, ignored -> refresh()));
        context.own(settings.onChange(AXE_TRAIL, ignored -> refresh()));
        context.own(settings.onChange(DEBRIS, ignored -> refresh()));
        context.own(settings.onChange(RUNES, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.scheduler().every(20, this::publishStatus);
        refresh();
    }

    private void refresh() {
        TreeDebris next = CleanTreesPlan.plan(values.get(SkyblockValues.ISLAND).orElse(""),
                settings.get(DEBRIS), settings.get(RUNES), settings.get(GHOST_LOGS), settings.get(AXE_TRAIL));
        if (!next.equals(applied)) {
            handle.set(next.active() ? new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE, RenderLimits.Distances.NONE,
                    RenderLimits.ParticleRules.NONE, RenderLimits.Dying.NONE, RenderLimits.Clutter.NONE,
                    RenderLimits.Fire.NONE, RenderLimits.StatusIcons.NONE, RenderLimits.Lava.NONE, next) : Limits.NONE);
            applied = next;
        }
        if (values.get(ACTIVE).orElse(!next.active()) != next.active()) active.set(next.active());
        publishStatus();
    }

    private void publishStatus() {
        boolean hooked = render.treeDebrisAvailable();
        if (values.get(AVAILABLE).orElse(!hooked) != hooked) available.set(hooked);
        long count = render.treeDebrisHidden();
        if (count != lastHidden) {
            hidden.set(count);
            lastHidden = count;
        }
        long packets = render.axeTrailHidden();
        if (packets != lastTrailHidden) {
            trailHidden.set(packets);
            lastTrailHidden = packets;
        }
    }
}
