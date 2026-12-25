package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.BlockBursts;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Distances;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.OtherHooks;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ParticleRules;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.features.performance.ParticleProfiles.Profile;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@RegisterFeature(id = "performance.particles", enabledByDefault = false)
public final class ParticleFilter implements Feature {
    private static final String PREFIX = "performance.particles.";
    public static final Setting<String> PRESET = Setting.choice(PREFIX + "preset", "balanced", "balanced", "strong", "custom");
    public static final Setting<Long> EXPLOSIONS = share(ParticleCategory.EXPLOSIONS);
    public static final Setting<Long> SMOKE_FIRE = share(ParticleCategory.SMOKE_FIRE);
    public static final Setting<Long> HITS = share(ParticleCategory.HITS);
    public static final Setting<Long> SPELLS = share(ParticleCategory.SPELLS);
    public static final Setting<Long> DUST = share(ParticleCategory.DUST);
    public static final Setting<Long> PUFFS = share(ParticleCategory.PUFFS);
    public static final Setting<Long> HEARTS_NOTES = share(ParticleCategory.HEARTS_NOTES);
    public static final Setting<Long> AMBIENT = share(ParticleCategory.AMBIENT);
    public static final Setting<Long> BLOCKS = share(ParticleCategory.BLOCKS);
    public static final Setting<Long> KEEP_NEAR = Setting.wholeNumber(PREFIX + "keep_near", 4, 0, 16);
    public static final Setting<Long> FAR_DISTANCE = Setting.wholeNumber(PREFIX + "far_distance", 0, 0, 128);
    public static final Setting<String> FAR_WHERE = Setting.choice(PREFIX + "far_where", "busy", "busy", "everywhere").more();
    public static final Setting<String> BLOCK_BURSTS = Setting.choice(PREFIX + "block_bursts",
            "profile", "profile", "keep", "others", "all");
    public static final Setting<Boolean> CRACKS = Setting.toggle(PREFIX + "cracks", false);
    public static final Setting<String> NEVER_HIDE = Setting.text(PREFIX + "never_hide", "");
    public static final Setting<Boolean> PROTECT_WATCHED = Setting.toggle(PREFIX + "protect_watched", true).more();
    public static final Setting<Boolean> STORM = Setting.toggle(PREFIX + "storm", true);
    public static final Setting<Long> STORM_RATE = Setting.wholeNumber(PREFIX + "storm_rate", 1500, 200, 20000).onlyIf(STORM);
    public static final Setting<Long> STORM_LINGER = Setting.wholeNumber(PREFIX + "storm_linger", 10, 0, 60).onlyIf(STORM);

    private static Setting<Long> share(ParticleCategory category) {
        return Setting.wholeNumber(PREFIX + category.suffix, 100, 0, 100).onlyIf(PRESET, "custom");
    }

    private static final Map<ParticleCategory, Setting<Long>> SHARES = Map.of(
            ParticleCategory.EXPLOSIONS, EXPLOSIONS,
            ParticleCategory.SMOKE_FIRE, SMOKE_FIRE,
            ParticleCategory.HITS, HITS,
            ParticleCategory.SPELLS, SPELLS,
            ParticleCategory.DUST, DUST,
            ParticleCategory.PUFFS, PUFFS,
            ParticleCategory.HEARTS_NOTES, HEARTS_NOTES,
            ParticleCategory.AMBIENT, AMBIENT,
            ParticleCategory.BLOCKS, BLOCKS);

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("performance.particles_active", Boolean.class);
    static final ValueKey<String> PROFILE = ValueKey.of("performance.particles_profile", String.class);
    static final ValueKey<Boolean> IN_STORM = ValueKey.of("performance.particles_storm", Boolean.class);
    static final ValueKey<Long> SEEN_PER_SECOND = ValueKey.of("performance.particles_seen_per_second", Long.class);
    static final ValueKey<Long> DROPPED_PER_SECOND = ValueKey.of("performance.particles_dropped_per_second", Long.class);
    static final ValueKey<Long> SHARE_DROPPED = ValueKey.of("performance.particles_share_dropped", Long.class);
    static final ValueKey<Long> BLOCK_EFFECTS_PER_SECOND = ValueKey.of("performance.particles_block_effects_per_second", Long.class);
    static final ValueKey<Long> PROTECTED = ValueKey.of("performance.particles_protected", Long.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.particles_available", Boolean.class);
    static final ValueKey<Boolean> BLOCK_HOOK = ValueKey.of("performance.particles_block_hook", Boolean.class);

    // The cached card also needs to refresh when a block setting changes but the hook stays missing.
    private static final ValueKey<Boolean> NEEDS_BLOCK = ValueKey.of("performance.particles_needs_block", Boolean.class);

    private final StormGate gate = new StormGate();
    private RenderLimits render;
    private Particles particles;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private InstantSource clock;
    private RenderLimits.Handle handle;
    private ParticleRules applied = ParticleRules.NONE;
    private Profile current;
    private Set<String> watched = Set.of();
    private boolean boosted;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<String> profile;
    private ValuePublisher<Boolean> storm;
    private ValuePublisher<Long> seenPerSecond;
    private ValuePublisher<Long> droppedPerSecond;
    private ValuePublisher<Long> shareDropped;
    private ValuePublisher<Long> blockEffectsPerSecond;
    private ValuePublisher<Long> protectedCount;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Boolean> blockHook;
    private ValuePublisher<Boolean> needsBlock;

    @Override
    public void activate(FeatureContext context) {
        render = context.service(RenderLimits.class);
        particles = context.service(Particles.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        handle = context.own(render.apply(Limits.NONE));
        active = context.own(values.publish(ACTIVE));
        profile = context.own(values.publish(PROFILE));
        storm = context.own(values.publish(IN_STORM));
        seenPerSecond = context.own(values.publish(SEEN_PER_SECOND));
        droppedPerSecond = context.own(values.publish(DROPPED_PER_SECOND));
        shareDropped = context.own(values.publish(SHARE_DROPPED));
        blockEffectsPerSecond = context.own(values.publish(BLOCK_EFFECTS_PER_SECOND));
        protectedCount = context.own(values.publish(PROTECTED));
        available = context.own(values.publish(AVAILABLE));
        blockHook = context.own(values.publish(BLOCK_HOOK));
        needsBlock = context.own(values.publish(NEEDS_BLOCK));
        context.own(context.service(Hud.class).add(widget()));
        var inputs = new ArrayList<Setting<?>>(SHARES.values());
        inputs.addAll(List.of(PRESET, KEEP_NEAR, FAR_DISTANCE, FAR_WHERE, BLOCK_BURSTS, CRACKS,
                NEVER_HIDE, PROTECT_WATCHED, STORM, STORM_RATE, STORM_LINGER));
        for (Setting<?> input : inputs) {
            context.own(settings.onChange(input, ignored -> check(true)));
        }
        check(true);
        context.scheduler().every(10, this::check);
    }

    private void check() {
        check(false);
    }

    private void check(boolean changed) {
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        Profile next = Profile.of(island);
        Set<String> watching = settings.get(PROTECT_WATCHED) ? particles.watched() : Set.of();
        Stats stats = render.stats();
        var sample = gate.update(clock.millis(), stats, settings.get(STORM), settings.get(STORM_RATE),
                settings.get(STORM_LINGER));
        if (changed || current != next || !watching.equals(watched) || boosted != sample.storm()) {
            current = next;
            watched = watching;
            boosted = sample.storm();
            rebuild();
            profile.set(current.name().toLowerCase(Locale.ROOT));
        }
        storm.set(boosted);
        seenPerSecond.set(sample.rate());
        droppedPerSecond.set(sample.dropped());
        blockEffectsPerSecond.set(sample.blocks());
        if (sample.share() == null) shareDropped.clear();
        else shareDropped.set(sample.share());
        available.set(stats.available());
        blockHook.set(stats.blockHook());
        if (sample.started()) {
            triggers.fire(Id.of("performance.particles_storm"), Map.of("rate", sample.rate(), "island", island));
        } else if (sample.ended()) {
            triggers.fire(Id.of("performance.particles_calm"), Map.of("seconds", sample.seconds(), "peak_rate", sample.peak()));
        }
    }

    private void rebuild() {
        var custom = new EnumMap<ParticleCategory, Integer>(ParticleCategory.class);
        SHARES.forEach((category, input) -> custom.put(category, settings.get(input).intValue()));
        var options = new ParticlePlan.Options(settings.get(PRESET), custom, settings.get(KEEP_NEAR).intValue(),
                settings.get(FAR_DISTANCE).intValue(), settings.get(FAR_WHERE), settings.get(BLOCK_BURSTS),
                settings.get(CRACKS), settings.get(NEVER_HIDE), settings.get(PROTECT_WATCHED));
        var rules = ParticlePlan.rules(options, current, watched, boosted);
        if (!rules.equals(applied)) {
            handle.set(new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, rules));
            applied = rules;
        }
        needsBlock.set(rules.hideCracks() || rules.blockBursts() != BlockBursts.KEEP);
        active.set(rules.active());
        protectedCount.set((long) rules.neverHide().size());
    }

    static HudWidget widget() {
        return HudWidget.builder("performance.particles").name("Fewer particles").settings("performance.particles")
                .placement(Placement.screen(Anchor.TOP_RIGHT, -4, 150)).hiddenByDefault().show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(ACTIVE).orElse(false)).activity(DROPPED_PER_SECOND)
                .preview(ACTIVE, true).preview(PROFILE, "busy").preview(IN_STORM, false)
                .preview(DROPPED_PER_SECOND, 820L).preview(SHARE_DROPPED, 64L)
                .preview(BLOCK_EFFECTS_PER_SECOND, 40L).preview(PROTECTED, 6L)
                .preview(AVAILABLE, true).preview(BLOCK_HOOK, true).content(ParticleFilter::content).build();
    }

    static Element content(ValueReader v) {
        List<Element> rows = new ArrayList<>();
        String share = v.get(SHARE_DROPPED).map(n -> " · " + n + "% of all").orElse("");
        rows.add(Ui.row("Hidden", v.get(DROPPED_PER_SECOND).orElse(0L) + " a second" + share));
        v.get(BLOCK_EFFECTS_PER_SECOND).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Block effects hidden", n + " a second")));
        v.get(PROTECTED).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Kept", n + " kinds for helpers")));
        if (!v.get(AVAILABLE).orElse(false)) rows.add(Ui.row("Not working", "See /sbu status", Tone.WARNING));
        if (!v.get(BLOCK_HOOK).orElse(false) && v.get(NEEDS_BLOCK).orElse(false)) {
            rows.add(Ui.row("Block pieces not hidden", "See /sbu status", Tone.WARNING));
        }
        boolean storm = v.get(IN_STORM).orElse(false);
        Tone tone = storm ? Tone.WARNING : Tone.INFO;
        String place = switch (v.get(PROFILE).orElse("other")) {
            case "busy" -> "Crowded island";
            case "combat" -> "Combat island";
            case "garden" -> "Garden";
            default -> "Other island";
        };
        return Ui.card(Ui.header("Particles", Ui.chip(place + (storm ? " · many particles" : ""), tone)), rows);
    }
}
