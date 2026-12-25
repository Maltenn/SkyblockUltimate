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

/** One local filter for crowded fishing spots, shared with the performance and bite limits. */
@RegisterFeature(id = "fishing.clutter", enabledByDefault = false)
public final class FishingClutter implements Feature {
    private static final String PREFIX = "fishing.clutter.";
    public static final Setting<String> WHEN = Setting.choice(PREFIX + "when", "fishing", "fishing", "always");
    public static final Setting<Long> LINGER_SECONDS = Setting.wholeNumber(PREFIX + "linger_seconds", 20, 0, 120);
    public static final Setting<Boolean> OTHER_BOBBERS = Setting.toggle(PREFIX + "other_bobbers", true);
    public static final Setting<Boolean> CHUM = Setting.toggle(PREFIX + "chum", true);
    public static final Setting<Boolean> OWN_CHUM = Setting.toggle(PREFIX + "own_chum", false);
    public static final Setting<Boolean> TADGANG_TAGS = Setting.toggle(PREFIX + "tadgang_tags", true);
    public static final Setting<Boolean> PARTICLES = Setting.toggle(PREFIX + "particles", true);
    public static final Setting<Long> PARTICLE_RADIUS = Setting.wholeNumber(PREFIX + "particle_radius", 6, 1, 32).onlyIf(PARTICLES);
    public static final Setting<String> PARTICLE_IDS = Setting.text(PREFIX + "particle_ids",
            "minecraft:fishing,minecraft:splash,minecraft:bubble,minecraft:bubble_pop").onlyIf(PARTICLES);
    public static final Setting<Boolean> SOUNDS = Setting.toggle(PREFIX + "sounds", true);
    public static final Setting<Long> SOUND_GAP_MS = Setting.wholeNumber(PREFIX + "sound_gap_ms", 750, 0, 5000).onlyIf(SOUNDS);
    public static final Setting<String> SOUND_IDS = Setting.text(PREFIX + "sound_ids",
            "minecraft:entity.fishing_bobber.splash,minecraft:entity.fishing_bobber.throw,"
                    + "minecraft:entity.fishing_bobber.retrieve,minecraft:entity.generic.splash").onlyIf(SOUNDS);
    public static final Setting<Boolean> PLAYERS = Setting.toggle(PREFIX + "players", false).main();
    public static final Setting<Long> PLAYER_RADIUS = Setting.wholeNumber(PREFIX + "player_radius", 5, 1, 10).onlyIf(PLAYERS);
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("fishing.clutter_active", Boolean.class);

    private Settings settings;
    private Values values;
    private InstantSource clock;
    private RenderLimits limits;
    private RenderLimits.Limits configured;
    private RenderLimits.Handle handle;
    private ValuePublisher<Boolean> active;
    private TadgangTags tadgangs;
    private boolean fishing;
    private Instant ended;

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
        context.own(this::stop);
        fishing = false;
        ended = null;
        for (Setting<?> setting : List.of(WHEN, LINGER_SECONDS, OTHER_BOBBERS, CHUM, OWN_CHUM, PARTICLES, PARTICLE_RADIUS,
                PARTICLE_IDS, SOUNDS, SOUND_GAP_MS, SOUND_IDS, TADGANG_TAGS)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        context.own(values.observe(FishingTracker.ACTIVE, ignored -> activity()));
        context.own(values.observe(SkyblockValues.BOBBER_TENTHS, ignored -> activity()));
        configure();
        new NearBobber(context);
        context.scheduler().every(1, () -> {
            if (ended != null && handle != null && !settings.get(WHEN).equals("always")) {
                update();
            }
        });
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> update()));
    }

    private void configure() {
        configured = ClutterLimits.from(settings.get(OTHER_BOBBERS), settings.get(CHUM), settings.get(OWN_CHUM), settings.get(PARTICLES),
                settings.get(PARTICLE_RADIUS).intValue(), settings.get(PARTICLE_IDS), settings.get(SOUNDS),
                settings.get(SOUND_GAP_MS).intValue(), settings.get(SOUND_IDS));
        if (handle != null) {
            handle.set(configured);
        }
        activity();
    }

    private void activity() {
        boolean next = values.get(FishingTracker.ACTIVE).orElse(false)
                || values.get(SkyblockValues.BOBBER_TENTHS).isPresent();
        if (fishing != next) {
            fishing = next;
            ended = fishing ? null : clock.instant();
        }
        update();
    }

    private void update() {
        boolean enabled = settings.get(WHEN).equals("always") || fishing
                || (ended != null && clock.instant().isBefore(ended.plusSeconds(settings.get(LINGER_SECONDS))));
        // Tadgangs are creatures of Galatea (Feesh HideTadgangNametags.kt).
        tadgangs.hide(enabled && settings.get(TADGANG_TAGS)
                && Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("galatea"));
        if (!enabled || configured.none()) {
            stop();
        } else if (handle == null) {
            handle = limits.apply(configured);
            active.set(true);
        }
    }

    private void stop() {
        if (handle != null) {
            handle.close();
            handle = null;
            active.set(false);
        }
    }
}
