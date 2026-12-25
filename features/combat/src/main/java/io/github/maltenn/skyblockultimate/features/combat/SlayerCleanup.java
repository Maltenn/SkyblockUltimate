package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.slayer_cleanup", islands = {"hub", "spiders_den", "combat_1", "crimson_isle",
        "the_park", "foraging_1", "the_end", "combat_3", "the_rift", "rift"}, enabledByDefault = false)
public final class SlayerCleanup implements Feature {
    private static final String PREFIX = "combat.slayer_cleanup.";
    public static final Setting<String> WHEN = Setting.choice(PREFIX + "when", "fight", "fight", "quest", "island");
    public static final Setting<Long> LINGER = Setting.wholeNumber(PREFIX + "linger_seconds", 5, 0, 30);
    public static final Setting<Long> RADIUS = Setting.wholeNumber(PREFIX + "radius", 16, 4, 48);
    public static final Setting<Long> THIN = Setting.wholeNumber(PREFIX + "thin_seconds", 2, 1, 30);
    public static final Setting<String> ZOMBIE_SOUNDS = sound("zombie");
    public static final Setting<String> SPIDER_SOUNDS = sound("spider");
    public static final Setting<String> WOLF_SOUNDS = sound("wolf");
    public static final Setting<String> ENDERMAN_SOUNDS = sound("enderman");
    public static final Setting<String> BLAZE_SOUNDS = sound("blaze");
    public static final Setting<Boolean> WITHER_DEDUPE = Setting.toggle(PREFIX + "wither_dedupe", false).more();
    public static final Setting<Boolean> ENDERMAN_PARTICLES = Setting.toggle(PREFIX + "enderman_particles", true);
    public static final Setting<Boolean> BLAZE_PARTICLES = Setting.toggle(PREFIX + "blaze_particles", true);
    public static final Setting<Boolean> OTHER_BOSSES = Setting.toggle(PREFIX + "other_bosses", true);
    public static final Setting<Boolean> SVEN_PUPS = Setting.toggle(PREFIX + "sven_pups", true).more();
    public static final Setting<Boolean> FULL_NAMES = Setting.toggle(PREFIX + "full_names", false).more();
    public static final Setting<String> KEEP_NAMES = Setting.text(PREFIX + "keep_names", "");

    private static Setting<String> sound(String line) {
        return Setting.choice(PREFIX + line + "_sounds", "keep", "keep", "thin", "mute");
    }

    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("slayer.cleanup_active", Boolean.class);
    public static final ValueKey<String> LINE = ValueKey.of("slayer.cleanup_line", String.class);
    public static final ValueKey<Long> SOUNDS = ValueKey.of("slayer.cleanup_sounds", Long.class);
    public static final ValueKey<Long> TAGS = ValueKey.of("slayer.cleanup_tags", Long.class);
    public static final ValueKey<Long> PARTICLES = ValueKey.of("slayer.cleanup_particles", Long.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("slayer.cleanup_available", Boolean.class);

    private final SlayerCleanupState state = new SlayerCleanupState();
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private InstantSource clock;
    private Triggers triggers;
    private Sounds sounds;
    private RenderLimits.Handle limits;
    private NameTagText.Handle tags;
    private ValuePublisher<Boolean> active, available;
    private ValuePublisher<String> line;
    private ValuePublisher<Long> stopped, labels, particles;
    private SlayerCleanupState.Scope scope = new SlayerCleanupState.Scope(null, false);
    private SlayerCleanupTags selection;
    private Set<Integer> hidden = Set.of();
    /** The same, for our own features that would write such a tag anew. Client thread only. */
    private static Set<Integer> gone = Set.of();

    static boolean hides(int tag) {
        return gone.contains(tag);
    }

    private Set<String> filtered = Set.of();
    private Vec3 around;
    private Map<String, Integer> gaps = Map.of();
    private Subscription quiet;
    private long last, count;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        try {
            sounds = context.service(Sounds.class);
        } catch (IllegalStateException unavailable) {
            sounds = null;
        }
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        line = context.own(values.publish(LINE));
        stopped = context.own(values.publish(SOUNDS));
        labels = context.own(values.publish(TAGS));
        particles = context.own(values.publish(PARTICLES));
        context.own(mobs.need());
        limits = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        tags = context.own(context.service(NameTagText.class).add(context.featureId(), tag ->
                hidden.contains(tag.entityId()) ? Optional.of(NameTagText.Edit.hide()) : Optional.empty()));
        context.own((Subscription) () -> stop(island().isEmpty() || SlayerAreas.island(island()).isEmpty()
                ? "island" : "off"));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            state.location(island());
            update("island", true, false);
        }));
        context.own(values.observe(SlayerTracker.BOSS, ignored -> update("quest", false, false)));
        for (var setting : List.of(WHEN, LINGER, RADIUS, THIN, ZOMBIE_SOUNDS, SPIDER_SOUNDS, WOLF_SOUNDS,
                ENDERMAN_SOUNDS, BLAZE_SOUNDS, WITHER_DEDUPE, ENDERMAN_PARTICLES, BLAZE_PARTICLES,
                OTHER_BOSSES, SVEN_PUPS, FULL_NAMES, KEEP_NAMES)) {
            context.own(settings.onChange(setting, ignored -> update("quest", true, true)));
        }
        context.on(MobsUpdated.class, event -> {
            mobs.ownBoss().ifPresent(boss -> state.sight(boss, clock.millis()));
            update("fight_end", false, true);
        });
        context.scheduler().every(10, () -> update("fight_end", false, false));
        state.location(island());
        mobs.ownBoss().ifPresent(boss -> state.sight(boss, clock.millis()));
        update("quest", true, true);
    }

    private String island() {
        return values.get(SkyblockValues.ISLAND).orElse("");
    }

    private void update(String reason, boolean force, boolean readTags) {
        var quest = SlayerLevels.Tier.parse(values.get(SlayerTracker.BOSS).orElse(""));
        String when = settings.get(WHEN);
        var next = state.scope(when, quest == null ? null : quest.line(), clock.millis(),
                settings.get(LINGER), mobs.player().orElse(null), settings.get(RADIUS));
        var current = next.line();
        boolean changed = scope.line() != current;
        if (changed && scope.line() != null) stop(reason);
        if (current == null) return;
        if (changed || force) {
            String mode = switch (current) {
                case ZOMBIE -> settings.get(ZOMBIE_SOUNDS);
                case WOLF -> settings.get(WOLF_SOUNDS);
                case SPIDER -> settings.get(SPIDER_SOUNDS);
                case ENDERMAN -> settings.get(ENDERMAN_SOUNDS);
                case BLAZE -> settings.get(BLAZE_SOUNDS);
                case VAMPIRE -> "keep";
            };
            quiet(SlayerCleanupRules.sounds(current, island(), mode, settings.get(THIN), settings.get(WITHER_DEDUPE)));
            selection = new SlayerCleanupTags(settings.get(OTHER_BOSSES), settings.get(SVEN_PUPS), settings.get(FULL_NAMES),
                    SlayerCleanupTags.names(settings.get(KEEP_NAMES)));
        }
        if (force || next.near() || !next.equals(scope)) {
            filter(next.near() ? SlayerCleanupRules.particles(current, settings.get(ENDERMAN_PARTICLES),
                    settings.get(BLAZE_PARTICLES)) : Set.of());
        }
        scope = next;
        if (readTags || changed || force) hide(selection.hidden(current, mobs.nearby(), mobs.nameTags()));
        sample();
        active.set(true);
        line.set(current.type);
        available.set(sounds != null && sounds.quietAvailable());
        stopped.set(count);
        labels.set((long) hidden.size());
        particles.set((long) filtered.size());
        if (changed) triggers.fire(Id.of("slayer.cleanup_on"), Map.of("line", current.type, "when", when));
    }

    private void sample() {
        if (quiet == null) return;
        long now = sounds.quieted(gaps.keySet());
        count += Math.max(0, now - last);
        last = now;
    }

    private void quiet(Map<String, Integer> next) {
        if (sounds == null || gaps.equals(next)) return;
        sample();
        if (quiet != null) quiet.close();
        gaps = next;
        quiet = gaps.isEmpty() ? null : sounds.quiet(gaps);
        if (quiet != null) last = sounds.quieted(gaps.keySet());
    }

    private void filter(Set<String> ids) {
        var at = ids.isEmpty() ? null : state.position();
        if (filtered.equals(ids) && (at == null || around != null && around.distanceTo(at) < 1)) return;
        filtered = ids;
        around = at;
        // Only around your own boss: what burns at somebody else's stays.
        limits.set(at == null ? Limits.NONE : Limits.of(RenderLimits.Local.particles(Set.of(
                new RenderLimits.Spot(at, Math.min(32, settings.get(RADIUS) + 1), ids)))));
    }

    private void hide(Set<Integer> ids) {
        if (hidden.equals(ids)) return;
        hidden = ids;
        gone = ids;
        tags.refresh();
    }

    private void stop(String reason) {
        var previous = scope.line();
        if (previous == null) return;
        scope = new SlayerCleanupState.Scope(null, false);
        quiet(Map.of());
        filter(Set.of());
        hide(Set.of());
        active.clear();
        line.clear();
        available.clear();
        stopped.clear();
        labels.clear();
        particles.clear();
        triggers.fire(Id.of("slayer.cleanup_off"), Map.of("line", previous.type, "reason", reason));
    }
}
