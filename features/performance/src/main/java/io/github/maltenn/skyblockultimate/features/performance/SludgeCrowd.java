package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.time.InstantSource;
import java.util.List;
import java.util.Set;

@RegisterFeature(id = "performance.sludge", islands = {"crystal_hollows"}, enabledByDefault = false)
public final class SludgeCrowd implements Feature {
    private static final String PREFIX = "performance.sludge.";
    public static final Setting<Long> CROWD = Setting.wholeNumber(PREFIX + "crowd", 25, 10, 100);
    public static final Setting<Long> KEEP_RADIUS = Setting.wholeNumber(PREFIX + "keep_radius", 12, 8, 32);
    public static final Setting<Long> KEEP_NEAREST = Setting.wholeNumber(PREFIX + "keep_nearest", 6, 3, 20);
    public static final Setting<Long> LINGER = Setting.wholeNumber(PREFIX + "linger", 5, 1, 30);
    public static final Setting<Boolean> COMMISSION_PAUSE = Setting.toggle(PREFIX + "commission_pause", true);

    static final ValueKey<String> COMMISSIONS = ValueKey.of("mining.commissions", String.class);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of("performance.sludge_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.sludge_available", Boolean.class);
    static final ValueKey<Long> NEAR = ValueKey.of("performance.sludge_near", Long.class);
    static final ValueKey<Long> HIDDEN = ValueKey.of("performance.sludge_hidden", Long.class);

    private static final SludgePlan.Result EMPTY = new SludgePlan.Result(Set.of(), 0, 0, false);
    private SludgePlan plan;
    private SludgePlan.Rules rules;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private Values values;
    private Settings settings;
    private Mobs mobs;
    private PlayerPosition player;
    private InstantSource clock;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Long> near;
    private ValuePublisher<Long> hidden;
    private SludgePlan.Result last;
    private boolean hooked;
    private boolean paused;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        render = context.service(RenderLimits.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        handle = context.own(render.apply(Limits.NONE));
        active = context.own(values.publish(ACTIVE));
        near = context.own(values.publish(NEAR));
        hidden = context.own(values.publish(HIDDEN));
        available = context.own(values.publish(AVAILABLE));
        last = null;
        hooked = render.propsAvailable();
        available.set(hooked);
        configure();
        reset();
        context.own(mobs.need());
        context.on(MobsUpdated.class, update -> read(update.mobs()));
        context.on(ServerChanged.class, ignored -> reset());
        context.own(values.observe(COMMISSIONS, ignored -> configure()));
        for (Setting<?> setting : List.of(CROWD, KEEP_RADIUS, KEEP_NEAREST, LINGER, COMMISSION_PAUSE)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
    }

    private void configure() {
        var next = new SludgePlan.Rules(settings.get(CROWD), settings.get(KEEP_RADIUS),
                settings.get(KEEP_NEAREST), settings.get(LINGER));
        boolean pause = settings.get(COMMISSION_PAUSE) && values.get(COMMISSIONS).orElse("").lines()
                .anyMatch(line -> line.startsWith("Sludge Slayer: ") && !line.endsWith("DONE"));
        if (!next.equals(rules) || paused != pause) {
            rules = next;
            paused = pause;
            reset();
        }
    }

    private void read(List<Mob> nearby) {
        try {
            boolean health = render.propsAvailable();
            if (hooked != health) {
                available.set(health);
                hooked = health;
            }
            if (!health || paused || !"crystal_hollows".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))) {
                reset();
                return;
            }
            var feet = player.feet();
            if (feet.isEmpty()) {
                reset();
                return;
            }
            if (plan == null) plan = new SludgePlan();
            apply(plan.read(nearby, mobs.nameTags(), feet.get(), player.look(), clock.millis(), rules));
        } catch (RuntimeException failure) {
            reset();
            throw failure;
        }
    }

    private void reset() {
        plan = null;
        apply(EMPTY);
    }

    private void apply(SludgePlan.Result result) {
        if (!result.ids().equals(last == null ? Set.of() : last.ids())) handle.set(limits(result.ids()));
        if (last == null || last.active() != result.active()) active.set(result.active());
        if (last == null || last.near() != result.near()) near.set((long) result.near());
        if (last == null || last.hidden() != result.hidden()) {
            if (result.hidden() == 0) hidden.clear();
            else hidden.set((long) result.hidden());
        }
        last = result;
    }

    static Limits limits(Set<Integer> ids) {
        if (ids.isEmpty()) return Limits.NONE;
        var props = new RenderLimits.Props(ids, Set.of(), Set.of(), Set.of());
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE, RenderLimits.Distances.NONE,
                RenderLimits.ParticleRules.NONE, RenderLimits.Dying.NONE, RenderLimits.Clutter.NONE,
                RenderLimits.Fire.NONE, RenderLimits.StatusIcons.NONE, RenderLimits.Lava.NONE,
                RenderLimits.TreeDebris.NONE, props, RenderLimits.EndScene.NONE);
    }
}
