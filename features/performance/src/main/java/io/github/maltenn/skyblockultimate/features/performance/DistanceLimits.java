package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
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

/** Independent drawing ranges. Mob exceptions are refreshed only while needed. */
@RegisterFeature(id = "performance.distance", enabledByDefault = false)
public final class DistanceLimits implements Feature {
    private static final String PREFIX = "performance.distance.";
    public static final Setting<String> WHERE = Setting.choice(PREFIX + "where", "busy", "busy", "everywhere");
    public static final Setting<Long> PLAYERS = Setting.wholeNumber(PREFIX + "players", 32, 0, 256).main();
    public static final Setting<Long> MOBS = Setting.wholeNumber(PREFIX + "mobs", 40, 0, 128).main();
    public static final Setting<Long> STANDS = Setting.wholeNumber(PREFIX + "stands", 32, 0, 256);
    public static final Setting<Long> FRAMES = Setting.wholeNumber(PREFIX + "frames", 24, 0, 256);
    public static final Setting<Long> ITEMS = Setting.wholeNumber(PREFIX + "items", 16, 0, 256);
    public static final Setting<Long> NAME_TAGS = Setting.wholeNumber(PREFIX + "name_tags", 0, 0, 256).main();
    public static final Setting<String> KEEP_PLAYERS = Setting.text(PREFIX + "keep_players", "");
    public static final Setting<String> KEEP_MOBS = Setting.text(PREFIX + "keep_mobs", "");
    public static final Setting<String> KEEP_NAMES = Setting.text(PREFIX + "keep_names", "");

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("performance.distance_active", Boolean.class);
    static final ValueKey<Long> KEPT = ValueKey.of("performance.distance_kept", Long.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.distance_available", Boolean.class);

    private Settings settings;
    private Values values;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private Mobs mobs;
    private Subscription demand;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Long> kept;
    private ValuePublisher<Boolean> available;
    private Limits applied = Limits.NONE;
    private DistancePlan.Options options;
    private IslandRules.Rule rule;
    private Exceptions.Rules exceptions;
    private Set<String> players;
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
        context.own(this::release);
        context.on(MobsUpdated.class, update -> {
            if (demand != null) apply(update.mobs());
        });
        for (Setting<?> setting : List.of(WHERE, PLAYERS, MOBS, STANDS, FRAMES, ITEMS, NAME_TAGS,
                KEEP_PLAYERS, KEEP_MOBS, KEEP_NAMES)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        context.scheduler().every(20, this::checkIsland);
        configure();
    }

    private void configure() {
        options = new DistancePlan.Options(settings.get(PLAYERS).intValue(), settings.get(MOBS).intValue(),
                settings.get(STANDS).intValue(), settings.get(FRAMES).intValue(), settings.get(ITEMS).intValue(),
                settings.get(NAME_TAGS).intValue(), settings.get(KEEP_NAMES));
        players = Exceptions.keepPlayers(settings.get(KEEP_PLAYERS));
        exceptions = new Exceptions.Rules(settings.get(KEEP_MOBS));
        lastIds = null;
        checkIsland();
    }

    private void checkIsland() {
        var next = IslandRules.forIsland(values.get(SkyblockValues.ISLAND).orElse(""), settings.get(WHERE));
        if (!next.equals(rule)) lastIds = null;
        rule = next;
        if (rule.mobs() && (options.mobs() > 0 || !exceptions.names().isEmpty())) {
            if (demand == null) demand = mobs.need();
        } else {
            release();
        }
        apply(demand == null ? List.of() : mobs.nearby());
        available.set(render.stats().available());
    }

    private void release() {
        if (demand != null) {
            demand.close();
            demand = null;
        }
    }

    private void apply(List<Mob> nearby) {
        Set<Integer> keep = nearby.isEmpty() ? Set.of() : Exceptions.keepIds(nearby, exceptions, true, ids);
        // Settings and island rule changes invalidate this even when the same bodies remain.
        if (keep.equals(lastIds)) return;
        lastIds = keep;
        Limits next = DistancePlan.build(options, rule, keep, players);
        if (!next.equals(applied)) {
            handle.set(next);
            applied = next;
        }
        active.set(!next.none());
        kept.set((long) next.distances().keepIds().size());
    }
}
