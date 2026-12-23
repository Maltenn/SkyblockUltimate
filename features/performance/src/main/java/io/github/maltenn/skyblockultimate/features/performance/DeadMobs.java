package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Dying;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.util.List;
import java.util.Set;

/** Skip ordinary death animations and the floating labels linked to them. */
@RegisterFeature(id = "performance.dead", enabledByDefault = false)
public final class DeadMobs implements Feature {
    private static final String PREFIX = "performance.dead.";
    public static final Setting<String> WHERE = Setting.choice(PREFIX + "where", "everywhere", "everywhere", "busy");
    public static final Setting<Boolean> TAGS = Setting.toggle(PREFIX + "tags", true);
    public static final Setting<Boolean> PLAYERS = Setting.toggle(PREFIX + "players", false);
    public static final Setting<Boolean> KEEP_BOSSES = Setting.toggle(PREFIX + "keep_bosses", true);
    public static final Setting<String> KEEP_MOBS = Setting.text(PREFIX + "keep_mobs", "");

    static final ValueKey<Long> HIDDEN = ValueKey.of("performance.dead_hidden", Long.class);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of("performance.dead_active", Boolean.class);
    static final ValueKey<Long> KEPT = ValueKey.of("performance.dead_kept", Long.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.dead_available", Boolean.class);

    private Settings settings;
    private Values values;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private Mobs mobs;
    private Subscription demand;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Long> kept;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Long> hidden;
    private Limits applied = Limits.NONE;
    private Exceptions.Rules exceptions;
    private boolean enabled;
    private boolean keepBosses;
    private Set<Integer> lastIds;
    private final IdSet ids = new IdSet();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        render = context.service(RenderLimits.class);
        mobs = context.service(Mobs.class);
        handle = context.own(render.apply(Limits.NONE));
        active = context.own(values.publish(ACTIVE));
        kept = context.own(values.publish(KEPT));
        available = context.own(values.publish(AVAILABLE));
        hidden = context.own(values.publish(HIDDEN));
        context.own(this::release);
        context.on(MobsUpdated.class, update -> {
            if (demand != null) apply(update.mobs());
        });
        for (Setting<?> setting : List.of(WHERE, TAGS, PLAYERS, KEEP_BOSSES, KEEP_MOBS)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        context.scheduler().every(20, this::checkIsland);
        configure();
    }

    private void configure() {
        exceptions = new Exceptions.Rules(settings.get(KEEP_MOBS));
        keepBosses = settings.get(KEEP_BOSSES);
        lastIds = null;
        checkIsland();
    }

    private void checkIsland() {
        enabled = IslandRules.forIsland(values.get(SkyblockValues.ISLAND).orElse(""), settings.get(WHERE)).mobs();
        if (enabled && (keepBosses || !exceptions.names().isEmpty())) {
            if (demand == null) demand = mobs.need();
        } else {
            release();
        }
        apply(demand == null ? List.of() : mobs.nearby());
        var stats = render.stats();
        if (values.get(AVAILABLE).orElse(!stats.available()) != stats.available()) available.set(stats.available());
        if (values.get(HIDDEN).orElse(-1L) != stats.dyingHidden()) hidden.set(stats.dyingHidden());
    }

    private void release() {
        if (demand != null) {
            demand.close();
            demand = null;
        }
    }

    private void apply(List<Mob> nearby) {
        Set<Integer> keep = nearby.isEmpty() ? Set.of()
                : Exceptions.keepIds(nearby, exceptions, keepBosses, ids);
        if (enabled == applied.dying().bodies() && keep.equals(lastIds)) return;
        lastIds = keep;
        Dying dying = enabled ? new Dying(true, settings.get(TAGS), settings.get(PLAYERS), keep) : Dying.NONE;
        if (!dying.equals(applied.dying())) {
            applied = enabled ? new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE, RenderLimits.Distances.NONE,
                    RenderLimits.ParticleRules.NONE, dying) : Limits.NONE;
            handle.set(applied);
        }
        active.set(enabled);
        kept.set((long) keep.size());
    }
}
