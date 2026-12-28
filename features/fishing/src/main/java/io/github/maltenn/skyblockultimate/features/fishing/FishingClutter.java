package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;

/**
 * One local filter for crowded fishing spots, shared with the bite and performance limits. It took over "Hide bobbers in
 * crowds" (performance.fishing, 2026-12-28): the crowd is one more moment to start at.
 */
@RegisterFeature(id = "fishing.clutter", enabledByDefault = false)
public final class FishingClutter implements Feature {
    private static final String PREFIX = "fishing.clutter.";
    public static final Setting<String> WHEN = Setting.choice(PREFIX + "when", "fishing", "fishing", "crowd", "always");
    public static final Setting<Long> CROWD = Setting.wholeNumber(PREFIX + "crowd", 4, 1, 40);
    public static final Setting<Long> CROWD_FISHING = Setting.wholeNumber(PREFIX + "crowd_fishing", 0, 0, 40)
            .onlyIfNot(WHEN, "always");
    public static final Setting<Long> LINGER_SECONDS = Setting.wholeNumber(PREFIX + "linger_seconds", 20, 0, 120)
            .onlyIfNot(WHEN, "always");
    public static final Setting<Boolean> OTHER_BOBBERS = Setting.toggle(PREFIX + "other_bobbers", true);
    public static final Setting<String> KEEP_PLAYERS = Setting.text(PREFIX + "keep_players", "").onlyIf(OTHER_BOBBERS);
    public static final Setting<Boolean> CHUM = Setting.toggle(PREFIX + "chum", true);
    public static final Setting<Boolean> OWN_CHUM = Setting.toggle(PREFIX + "own_chum", false);
    public static final Setting<Boolean> TADGANG_TAGS = Setting.toggle(PREFIX + "tadgang_tags", true);
    public static final Setting<Boolean> PARTICLES = Setting.toggle(PREFIX + "particles", true);
    public static final Setting<Long> PARTICLE_RADIUS = Setting.wholeNumber(PREFIX + "particle_radius", 6, 1, 32).onlyIf(PARTICLES);
    public static final Setting<Long> HOOK_PARTICLE_RADIUS = Setting.wholeNumber(PREFIX + "hook_particle_radius", 2, 0, 6)
            .onlyIf(OTHER_BOBBERS);
    public static final Setting<String> PARTICLE_IDS = Setting.text(PREFIX + "particle_ids",
            "minecraft:fishing,minecraft:splash,minecraft:bubble,minecraft:bubble_pop");
    public static final Setting<Boolean> SOUNDS = Setting.toggle(PREFIX + "sounds", true);
    public static final Setting<Long> SOUND_GAP_MS = Setting.wholeNumber(PREFIX + "sound_gap_ms", 750, 0, 5000).onlyIf(SOUNDS);
    public static final Setting<String> SOUND_IDS = Setting.text(PREFIX + "sound_ids",
            "minecraft:entity.fishing_bobber.splash,minecraft:entity.fishing_bobber.throw,"
                    + "minecraft:entity.fishing_bobber.retrieve,minecraft:entity.generic.splash").onlyIf(SOUNDS);
    public static final Setting<Boolean> PLAYERS = Setting.toggle(PREFIX + "players", false).main();
    public static final Setting<Long> PLAYER_RADIUS = Setting.wholeNumber(PREFIX + "player_radius", 5, 1, 10).onlyIf(PLAYERS);
    public static final Setting<Boolean> MEASURE = Setting.toggle(PREFIX + "measure", false);
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("fishing.clutter_active", Boolean.class);

    private Settings settings;
    private Values values;
    private InstantSource clock;
    private RenderLimits limits;
    private RenderLimits.Limits configured, applied;
    private RenderLimits.Handle handle;
    private ValuePublisher<Boolean> active;
    private TadgangTags tadgangs;
    private ClutterGate gate;
    private ClutterCard card;

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        limits = context.service(RenderLimits.class);
        active = context.own(values.publish(ACTIVE));
        active.set(false);
        tadgangs = new TadgangTags(context);
        gate = new ClutterGate();
        card = new ClutterCard(context);
        applied = RenderLimits.Limits.NONE;
        handle = context.own(limits.apply(applied));
        for (Setting<?> setting : List.of(WHEN, CROWD, CROWD_FISHING, LINGER_SECONDS, OTHER_BOBBERS, KEEP_PLAYERS, CHUM, OWN_CHUM,
                PARTICLES, PARTICLE_RADIUS, HOOK_PARTICLE_RADIUS, PARTICLE_IDS, SOUNDS, SOUND_GAP_MS, SOUND_IDS, TADGANG_TAGS, MEASURE)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        context.own(values.observe(FishingTracker.ACTIVE, ignored -> update()));
        context.own(values.observe(SkyblockValues.BOBBER_TENTHS, ignored -> update()));
        configure();
        new NearBobber(context);
        context.scheduler().every(1, () -> {
            if (gate.waiting()) update();
        });
        context.scheduler().every(10, () -> {
            card.sample(clock.instant(), limits.stats());
            update();
        });
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> update()));
    }

    private void configure() {
        configured = ClutterLimits.from(settings);
        update();
    }

    /** Whether the bobbers of others have to be counted before anything is hidden. */
    private boolean counts() {
        return settings.get(MEASURE) || !settings.get(WHEN).equals("always")
                && (settings.get(WHEN).equals("crowd") || settings.get(CROWD_FISHING) > 0);
    }

    private void update() {
        Instant now = clock.instant();
        int near = limits.stats().otherHooksNear();
        boolean fishing = values.get(FishingTracker.ACTIVE).orElse(false) || values.get(SkyblockValues.BOBBER_TENTHS).isPresent();
        boolean before = gate.active();
        String why = gate.update(now, near, fishing, settings.get(WHEN), settings.get(CROWD), settings.get(CROWD_FISHING),
                settings.get(LINGER_SECONDS));
        boolean on = gate.active();
        // Tadgangs are creatures of Galatea (Feesh HideTadgangNametags.kt).
        tadgangs.hide(on && settings.get(TADGANG_TAGS)
                && Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("galatea"));
        boolean hiding = card.trial().orElse(on) && ClutterLimits.hides(configured);
        var next = hiding ? configured : counts() ? ClutterLimits.WATCH : RenderLimits.Limits.NONE;
        if (!next.equals(applied)) {
            applied = next;
            handle.set(next);
        }
        active.set(hiding);
        card.show(hiding, why);
        if (on && !before) card.started(now, why, near);
        else if (before && !on) card.ended(now);
    }
}
