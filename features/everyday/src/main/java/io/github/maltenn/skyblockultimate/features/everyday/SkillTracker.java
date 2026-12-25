package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Skill XP per hour and time to the next level (roadmap A4), from the XP gains the action bar
 * shows. Tracks every skill per profile; the widget shows the skill trained last. Publishes
 * {@code skill.last}, {@code skill.xp_per_hour}, {@code skill.session_xp} and
 * {@code skill.next_level_seconds}, {@code skill.xp_left} and {@code skill.actions_left} at the size of the
 * last gain (these three only when the action bar shows XP as a fraction), and fires the
 * trigger {@code skill.xp_gained} with {@code skill} and {@code gained}.
 */
@RegisterFeature(id = "everyday.skill_tracker")
public final class SkillTracker implements Feature {
    public static final Id TRACKER = Id.of("skills");
    public static final ValueKey<String> LAST = ValueKey.of("skill.last", String.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("skill.xp_per_hour", Long.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("skill.session_xp", Long.class);
    public static final ValueKey<Long> NEXT_LEVEL = ValueKey.of("skill.next_level_seconds", Long.class);
    public static final ValueKey<Long> XP_LEFT = ValueKey.of("skill.xp_left", Long.class);
    public static final ValueKey<Long> ACTIONS_LEFT = ValueKey.of("skill.actions_left", Long.class);
    static final Id XP_GAINED = Id.of("skill.xp_gained");

    @Override
    public void activate(FeatureContext context) {
        Tracker tracker = context.service(Trackers.class).tracker(TRACKER);
        Values values = context.service(Values.class);
        Triggers triggers = context.service(Triggers.class);
        ValuePublisher<String> last = context.own(values.publish(LAST));
        ValuePublisher<Long> perHour = context.own(values.publish(PER_HOUR));
        ValuePublisher<Long> session = context.own(values.publish(SESSION));
        ValuePublisher<Long> nextLevel = context.own(values.publish(NEXT_LEVEL));
        ValuePublisher<Long> xpLeft = context.own(values.publish(XP_LEFT));
        ValuePublisher<Long> actionsLeft = context.own(values.publish(ACTIONS_LEFT));
        String[] skill = {null};
        double[] remaining = {0};

        Runnable publish = () -> {
            if (skill[0] == null) {
                return;
            }
            double rate = tracker.perHour(skill[0]);
            perHour.set(Math.round(rate));
            session.set(Math.round(tracker.session(skill[0])));
            if (remaining[0] > 0 && rate > 0) { // a maxed skill shows "/0": there is no next level
                nextLevel.set(Math.round(remaining[0] / rate * 3_600));
            } else {
                nextLevel.clear();
            }
        };
        context.own(tracker.onReset(publish));
        context.on(SkillXpGained.class, e -> {
            if (!e.skill().equals(skill[0])) {
                skill[0] = e.skill();
                last.set(e.skill());
            }
            remaining[0] = e.remaining().orElse(0);
            if (remaining[0] > 0 && e.gained() > 0) {
                xpLeft.set((long) Math.ceil(remaining[0]));
                actionsLeft.set((long) Math.ceil(remaining[0] / e.gained()));
            } else {
                xpLeft.clear();
                actionsLeft.clear();
            }
            tracker.add(e.skill(), e.gained());
            publish.run();
            triggers.fire(XP_GAINED, Map.of("skill", e.skill(), "gained", e.gained()));
        });
        context.scheduler().every(100, publish);

        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.skill_tracker")
                .name("hud.everyday.skill_tracker")
                .placement(Placement.below(Id.of("everyday.event_timers"), 4))
                .content(SkillTracker::content)
                .activity(SESSION) // XP gained; the rate and the countdown tick on their own
                .rows(1) // the rate; the next level and the session gain wait for the details key
                .preview(LAST, "Farming")
                .preview(PER_HOUR, 1_250_000L)
                .preview(SESSION, 2_100_000L)
                .preview(NEXT_LEVEL, 1_080L)
                .preview(XP_LEFT, 375_000L)
                .preview(ACTIONS_LEFT, 6_250L)
                .build()));
    }

    /** The item of each skill in Hypixel's Your Skills menu (recording live/2026-12-14-menus). */
    static final Map<String, String> ICONS = Map.ofEntries(
            Map.entry("Combat", "minecraft:stone_sword"), Map.entry("Farming", "minecraft:golden_hoe"),
            Map.entry("Fishing", "minecraft:fishing_rod"), Map.entry("Mining", "minecraft:stone_pickaxe"),
            Map.entry("Foraging", "minecraft:jungle_sapling"), Map.entry("Enchanting", "minecraft:enchanting_table"),
            Map.entry("Alchemy", "minecraft:brewing_stand"), Map.entry("Carpentry", "minecraft:crafting_table"),
            Map.entry("Taming", "minecraft:polar_bear_spawn_egg"), Map.entry("Hunting", "minecraft:lead"),
            Map.entry("Runecrafting", "minecraft:magma_cream"), Map.entry("Social", "minecraft:emerald"));

    static Element content(ValueReader reader) {
        if (reader.get(LAST).isEmpty()) {
            return Element.EMPTY;
        }
        long rate = reader.get(PER_HOUR).orElse(0L);
        String gained = "+" + Format.shortNumber(reader.get(SESSION).orElse(0L));
        if (rate == 0) { // too early for a rate: show what is known
            return Ui.card(Element.EMPTY, List.of(Ui.row(reader.get(LAST).get() + " XP", gained, Tone.SUCCESS)));
        }
        // No title: the skill names the rate row (density first). The session gain waits for the details key.
        Element next = reader.get(NEXT_LEVEL)
                .map(s -> Ui.row("Next level in", SkyblockCalendar.countdown(Duration.ofSeconds(s))))
                .orElse(Element.EMPTY);
        return Ui.card(Element.EMPTY, List.of(
                Ui.itemRow(ICONS.getOrDefault(reader.get(LAST).get(), "minecraft:experience_bottle"),
                        reader.get(LAST).get() + " XP/h", new Span(Format.shortNumber(rate), ThemeTokens.TEXT, true)),
                next,
                reader.get(XP_LEFT).map(left -> Ui.row("XP left", Format.shortNumber(left))).orElse(Element.EMPTY),
                reader.get(ACTIONS_LEFT).map(left -> Ui.row("Actions left", Format.shortNumber(left)))
                        .orElse(Element.EMPTY),
                Ui.row("Session XP", gained, Tone.SUCCESS)));
    }
}
