package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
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
import io.github.maltenn.skyblockultimate.features.everyday.profile.SkillXp;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.Consumer;

/**
 * Skill XP per hour, the next level and a goal the player set (roadmap A4), from the XP gains the action bar shows and
 * the levels in Your Skills. Tracks every skill per profile; the widget shows the skill trained last. Publishes
 * {@code skill.last}, {@code skill.xp_per_hour}, {@code skill.session_xp}, {@code skill.level}, for the next level
 * {@code skill.next_level_seconds}, {@code skill.xp_left} and {@code skill.actions_left}, and, with a goal,
 * {@code skill.goal_level}, {@code skill.goal_xp_left}, {@code skill.goal_seconds} and {@code skill.goal_actions_left}.
 * {@code skill.mining.level} and {@code skill.hunting.level} are there as soon as they are known, whatever was trained last:
 * the reforge helper and the attribute list ask for them.
 * Fires {@code skill.xp_gained} with {@code skill} and {@code gained}, and {@code skill.goal_reached} with {@code skill} and {@code level}.
 *
 * <p>The rate belongs to one skill and counts only the time spent on it: a pause, or an hour of another skill, does
 * not lower it.
 */
@RegisterFeature(id = "everyday.skill_tracker")
public final class SkillTracker implements Feature {
    public static final Id TRACKER = Id.of("skills");
    public static final Setting<Boolean> GOAL_NOTICE = Setting.toggle("everyday.skill_tracker.goal_notice", true);
    public static final Setting<Boolean> PAST_MAX = Setting.toggle("everyday.skill_tracker.past_max", false);
    public static final ValueKey<String> LAST = ValueKey.of("skill.last", String.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("skill.xp_per_hour", Long.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("skill.session_xp", Long.class);
    public static final ValueKey<Long> LEVEL = ValueKey.of("skill.level", Long.class);
    public static final ValueKey<Long> NEXT_LEVEL = ValueKey.of("skill.next_level_seconds", Long.class);
    public static final ValueKey<Long> GOAL = ValueKey.of("skill.goal_level", Long.class);
    public static final ValueKey<Long> GOAL_XP = ValueKey.of("skill.goal_xp_left", Long.class);
    public static final ValueKey<Long> GOAL_SECONDS = ValueKey.of("skill.goal_seconds", Long.class);
    public static final ValueKey<Long> GOAL_ACTIONS = ValueKey.of("skill.goal_actions_left", Long.class);
    public static final ValueKey<Long> MINING_LEVEL = ValueKey.of("skill.mining.level", Long.class);
    public static final ValueKey<Long> HUNTING_LEVEL = ValueKey.of("skill.hunting.level", Long.class);
    public static final ValueKey<Long> XP_LEFT = ValueKey.of("skill.xp_left", Long.class);
    public static final ValueKey<Long> ACTIONS_LEFT = ValueKey.of("skill.actions_left", Long.class);
    static final Id XP_GAINED = Id.of("skill.xp_gained");
    static final Id GOAL_REACHED = Id.of("skill.goal_reached");
    private static final long RATE_AFTER_MS = 20_000;
    private static final int GAINS = 10;

    /** What the last minutes of training looked like. A warp in between is no pause. */
    private static final class Pace {
        long lastGain;
        final ArrayDeque<Double> gains = new ArrayDeque<>();

        double usual() {
            return gains.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        }
    }

    private static final Kept<Map<String, Pace>> PACES = new Kept<>(HashMap::new);

    private Values values;
    private Settings settings;
    private Tracker tracker;
    private SkillBook book;
    private String skill;
    private double shownLeft;
    private ValuePublisher<Long> perHour;
    private ValuePublisher<Long> session;
    private ValuePublisher<Long> level;
    private ValuePublisher<Long> nextLevel;
    private ValuePublisher<Long> xpLeft;
    private ValuePublisher<Long> actionsLeft;
    private ValuePublisher<Long> goal;
    private ValuePublisher<Long> goalXp;
    private ValuePublisher<Long> goalSeconds;
    private ValuePublisher<Long> goalActions;
    private ValuePublisher<Long> miningLevel, huntingLevel;

    @Override
    public void activate(FeatureContext context) {
        Trackers trackers = context.service(Trackers.class);
        tracker = trackers.tracker(TRACKER);
        book = new SkillBook(trackers.tracker(Id.of("skill_levels")));
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        InstantSource clock = context.service(InstantSource.class);
        Triggers triggers = context.service(Triggers.class);
        Alerts alerts = context.service(Alerts.class);
        MenuPanels panels = context.service(MenuPanels.class);
        ValuePublisher<String> last = context.own(values.publish(LAST));
        perHour = context.own(values.publish(PER_HOUR));
        session = context.own(values.publish(SESSION));
        level = context.own(values.publish(LEVEL));
        nextLevel = context.own(values.publish(NEXT_LEVEL));
        xpLeft = context.own(values.publish(XP_LEFT));
        actionsLeft = context.own(values.publish(ACTIONS_LEFT));
        goal = context.own(values.publish(GOAL));
        goalXp = context.own(values.publish(GOAL_XP));
        goalSeconds = context.own(values.publish(GOAL_SECONDS));
        goalActions = context.own(values.publish(GOAL_ACTIONS));
        miningLevel = context.own(values.publish(MINING_LEVEL));
        huntingLevel = context.own(values.publish(HUNTING_LEVEL));
        skill = null;
        shownLeft = 0;
        PACES.open(context);

        Consumer<String> check = name -> {
            var target = book.goal(name);
            if (target.isEmpty() || book.xp(name) <= 0 || book.left(name, target.getAsInt()) > 0) {
                return;
            }
            // Taking the goal away is what makes this happen once.
            int reached = target.getAsInt();
            book.removeGoal(name);
            triggers.fire(GOAL_REACHED, Map.of("skill", name, "level", reached));
            if (settings.get(GOAL_NOTICE)) {
                alerts.notice(ICONS.get(name), book.locked(name) && book.level(name) < reached
                        ? "XP for " + name + " " + reached + " done · Raise the level cap"
                        : name + " " + reached + " · Goal reached", 5);
            }
        };
        context.own(tracker.onReset(this::publish));
        // The time of a pause belongs to no skill.
        context.own(trackers.onPause(() -> PACES.of(values).values().forEach(pace -> pace.lastGain = 0)));
        context.on(SkillXpGained.class, e -> {
            if (!e.skill().equals(skill)) {
                skill = e.skill();
                last.set(skill);
            }
            shownLeft = e.remaining().orElse(0);
            count(e, clock.millis());
            if (SkillBook.covers(skill)) {
                book.gained(e);
                check.accept(skill);
            }
            publish();
            triggers.fire(XP_GAINED, Map.of("skill", e.skill(), "gained", e.gained()));
        });
        context.on(MenuChanged.class, e -> {
            Menu menu = e.menu().orElse(null);
            if (menu == null || !menu.type().equals("your_skills")) {
                return;
            }
            for (var item : menu.items()) {
                SkillXp.menu(item).ifPresent(reading -> {
                    book.read(reading);
                    check.accept(reading.skill());
                });
            }
            publish();
        });
        context.on(TabWidgetChanged.class, e -> {
            if (e.widget().isEmpty() || !e.widget().get().name().equals("Skills")) {
                return;
            }
            for (String line : e.widget().get().lines()) {
                SkillXp.tab(line).ifPresent(book::read);
            }
            publish();
        });
        context.scheduler().every(100, this::publish);
        context.own(settings.onChange(PAST_MAX, ignored -> publish()));

        var goals = new SkillGoals(book, () -> {
            publish();
            panels.refresh();
        });
        context.own(panels.add(context.featureId(), goals, goals));
        context.own(context.service(ModCommands.class).add(context.featureId(), "skill", goals));

        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.skill_tracker")
                .name("hud.everyday.skill_tracker")
                .placement(Placement.below(Id.of("everyday.event_timers"), 4))
                .content(SkillTracker::content)
                .activity(SESSION) // XP gained; the rate and the countdown tick on their own
                .rows(1) // the goal or the rate; everything else waits for the details key
                .preview(LAST, "Farming")
                .preview(PER_HOUR, 1_250_000L)
                .preview(SESSION, 2_100_000L)
                .preview(NEXT_LEVEL, 1_080L)
                .preview(XP_LEFT, 375_000L)
                .preview(ACTIONS_LEFT, 6_250L)
                .build()));
        publish(); // what an earlier session or island already read
    }

    private void count(SkillXpGained event, long now) {
        Pace pace = PACES.of(values).computeIfAbsent(skill, k -> new Pace());
        long gap = now - pace.lastGain;
        // After a reset the time before the first gain belongs to the old session.
        if (pace.lastGain > 0 && gap > 0 && gap <= Trackers.IDLE_AFTER.toMillis() && tracker.session(skill) > 0) {
            tracker.count(active(skill), gap);
        }
        pace.lastGain = tracker.count(skill, event.gained()) ? now : 0;
        pace.gains.addLast(event.gained());
        if (pace.gains.size() > GAINS) pace.gains.removeFirst();
    }

    private static String active(String skill) {
        return "active_ms." + skill;
    }

    private void publish() {
        int mining = book.level("Mining"), hunting = book.level("Hunting");
        put(miningLevel, mining < 0 ? null : (long) mining);
        put(huntingLevel, hunting < 0 ? null : (long) hunting);
        if (skill == null) {
            return;
        }
        double trained = tracker.session(active(skill));
        double rate = trained < RATE_AFTER_MS ? 0 : tracker.session(skill) * 3_600_000 / trained;
        perHour.set(Math.round(rate));
        session.set(Math.round(tracker.session(skill)));
        boolean known = SkillBook.covers(skill) && book.xp(skill) > 0;
        put(level, known ? (long) book.level(skill) : null);
        double toNext = known ? toNextLevel() : shownLeft;
        double usual = PACES.of(values).getOrDefault(skill, new Pace()).usual();
        put(nextLevel, seconds(toNext, rate));
        put(xpLeft, whole(toNext));
        put(actionsLeft, usual > 0 ? whole(toNext / usual) : null);
        OptionalInt target = known ? book.goal(skill) : OptionalInt.empty();
        double left = target.isPresent() ? book.left(skill, target.getAsInt()) : 0;
        put(goal, left > 0 ? (long) target.getAsInt() : null);
        put(goalXp, whole(left));
        put(goalSeconds, seconds(left, rate));
        put(goalActions, usual > 0 ? whole(left / usual) : null);
    }

    /** Rounded up. A sum of totals can be off by a tiny part of one XP. */
    private static Long whole(double left) {
        return left > 0 ? (long) Math.ceil(left - 1e-6) : null;
    }

    private static void put(ValuePublisher<Long> publisher, Long value) {
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private double toNextLevel() {
        if (book.locked(skill) || book.max(skill) && !settings.get(PAST_MAX)) {
            return 0;
        }
        int now = book.reached(skill);
        return now >= SkillLevels.LIMIT ? 0 : book.left(skill, now + 1);
    }

    private static Long seconds(double left, double rate) {
        return left > 0 && rate > 0 ? Math.round(left / rate * 3_600) : null;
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
        String skill = reader.get(LAST).get();
        String icon = ICONS.getOrDefault(skill, "minecraft:experience_bottle");
        long rate = reader.get(PER_HOUR).orElse(0L);
        String gained = "+" + Format.shortNumber(reader.get(SESSION).orElse(0L));
        Long goal = reader.get(GOAL).orElse(null);
        if (rate == 0 && goal == null) { // too early for a rate: show what is known
            return Ui.card(Element.EMPTY, List.of(Ui.row(skill + " XP", gained, Tone.SUCCESS)));
        }
        // No title: the skill names the first row (density first). The rest waits for the details key.
        var rows = new ArrayList<Element>();
        Span perHour = new Span(Format.shortNumber(rate), ThemeTokens.TEXT, true);
        if (goal != null) {
            String left = Format.shortNumber(reader.get(GOAL_XP).orElse(0L));
            rows.add(Ui.itemRow(icon, skill + " to " + goal, new Span(reader.get(GOAL_SECONDS).map(SkillTracker::time)
                    .orElse(left + " XP"), ThemeTokens.TEXT, true)));
            if (rate > 0) rows.add(Ui.row("XP/h", perHour));
            rows.add(Ui.row("XP left", left));
            reader.get(GOAL_ACTIONS).ifPresent(n -> rows.add(Ui.row("Actions left", Format.shortNumber(n))));
        } else {
            rows.add(Ui.itemRow(icon, skill + " XP/h", perHour));
        }
        reader.get(NEXT_LEVEL).ifPresent(s -> rows.add(Ui.row("Next level in", time(s))));
        if (goal == null) { // with a goal these two count to the goal
            reader.get(XP_LEFT).ifPresent(n -> rows.add(Ui.row("XP left", Format.shortNumber(n))));
            reader.get(ACTIONS_LEFT).ifPresent(n -> rows.add(Ui.row("Actions left", Format.shortNumber(n))));
        }
        rows.add(Ui.row("Session XP", gained, Tone.SUCCESS));
        return Ui.card(Element.EMPTY, rows);
    }

    private static String time(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }
}
