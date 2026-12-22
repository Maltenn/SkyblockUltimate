package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Clutter;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Set;

/** Hide selected effects without changing the entities or their sounds. */
@RegisterFeature(id = "performance.clutter", enabledByDefault = false)
public final class WorldClutter implements Feature {
    private static final String PREFIX = "performance.clutter.";
    public static final Setting<Boolean> FALLING_BLOCKS = Setting.toggle(PREFIX + "falling_blocks", false);
    public static final Setting<Boolean> LIGHTNING = Setting.toggle(PREFIX + "lightning", true);
    public static final Setting<Boolean> SKY_FLASH = Setting.toggle(PREFIX + "sky_flash", true);
    public static final Setting<Boolean> XP_ORBS = Setting.toggle(PREFIX + "xp_orbs", true);
    public static final Setting<String> WHERE = Setting.choice(PREFIX + "where", "everywhere", "everywhere", "busy");
    public static final Setting<Boolean> DUNGEONS = Setting.toggle(PREFIX + "dungeons", false);

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("performance.clutter_active", Boolean.class);
    static final ValueKey<Long> HIDDEN = ValueKey.of("performance.clutter_hidden", Long.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.clutter_available", Boolean.class);
    static final ValueKey<Boolean> FLASH_AVAILABLE = ValueKey.of("performance.clutter_flash_available", Boolean.class);

    private Settings settings;
    private Values values;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Long> hidden;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Boolean> flashAvailable;
    private Clutter applied = Clutter.NONE;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        render = context.service(RenderLimits.class);
        handle = context.own(render.apply(Limits.NONE));
        active = context.own(values.publish(ACTIVE));
        hidden = context.own(values.publish(HIDDEN));
        available = context.own(values.publish(AVAILABLE));
        flashAvailable = context.own(values.publish(FLASH_AVAILABLE));
        for (Setting<?> setting : List.of(FALLING_BLOCKS, LIGHTNING, SKY_FLASH, XP_ORBS, WHERE, DUNGEONS)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.scheduler().every(20, this::publishStatus);
        refresh();
    }

    private Clutter selection() {
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        if (IslandRules.forIsland(island, settings.get(WHERE)).equals(IslandRules.OFF)) return Clutter.NONE;
        boolean hideTells = settings.get(DUNGEONS) || !IslandRules.protectBossEffects(island);
        return new Clutter(hideTells && settings.get(FALLING_BLOCKS), hideTells && settings.get(LIGHTNING),
                settings.get(SKY_FLASH), settings.get(XP_ORBS));
    }

    private void refresh() {
        Clutter next = selection();
        if (!next.equals(applied)) {
            handle.set(next.active() ? new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE, RenderLimits.Distances.NONE,
                    RenderLimits.ParticleRules.NONE, RenderLimits.Dying.NONE, next) : Limits.NONE);
            applied = next;
        }
        active.set(next.active());
        publishStatus();
    }

    private void publishStatus() {
        var stats = render.stats();
        boolean flash = render.flashAvailable();
        if (values.get(HIDDEN).orElse(-1L) != stats.clutterHidden()) hidden.set(stats.clutterHidden());
        if (values.get(AVAILABLE).orElse(!stats.available()) != stats.available()) available.set(stats.available());
        if (values.get(FLASH_AVAILABLE).orElse(!flash) != flash) flashAvailable.set(flash);
    }
}
