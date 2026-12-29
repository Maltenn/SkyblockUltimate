package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MilestoneCard.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

// The Catacombs' live mode equals our island id.
@RegisterFeature(id = "dungeons.class_milestone", islands = {"dungeon"})
public final class ClassMilestone implements Feature {
    private static final String ID = "dungeons.class_milestone";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> BOSS_WARN = Setting.toggle(ID + ".boss_warn", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false).onlyIf(BOSS_WARN);
    public static final Setting<Boolean> SUMMARY_LINE = Setting.toggle(ID + ".summary_line", false);
    public static final Setting<String> SHOW_AFTER = Setting.choice(ID + ".show_after", "three", "three", "nine", "never");
    static final ValueKey<Long> STEP = ValueKey.of("dungeon.milestone", Long.class);
    static final ValueKey<MilestoneCard> CARD = ValueKey.of("dungeon.milestone_card", MilestoneCard.class);
    static final ValueKey<MilestoneCard> DETAIL = ValueKey.of("dungeon.milestone_detail", MilestoneCard.class);

    private static final KeptRun<MilestoneBook> RUN = new KeptRun<>();
    private final RunClock run = new RunClock();
    private MilestoneBook book = new MilestoneBook();
    private FeatureContext context;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private SkyblockState state;
    private TabList previousTab;
    private Subscription poll;
    private String floor;
    private boolean sampled;
    private long deadline, threeUntil, nineUntil;
    private ValuePublisher<Long> step, next, amount, teamDamage, teamHealing, damage, healing, share;
    private ValuePublisher<Boolean> chest, xp;
    private ValuePublisher<String> player;
    private ValuePublisher<MilestoneCard> card, detail;
    private final Map<ValuePublisher<?>, Object> outputs = new IdentityHashMap<>();

    private <T> ValuePublisher<T> publish(ValueKey<T> key) {
        var output = context.own(values.publish(key));
        return output;
    }

    private ValuePublisher<Long> numberOutput(String key) {
        return publish(ValueKey.of("dungeon." + key, Long.class));
    }

    @Override
    public void activate(FeatureContext ctx) {
        context = ctx;
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        clock = ctx.service(InstantSource.class);
        state = ctx.service(SkyblockState.class);
        RUN.open(ctx);
        outputs.clear();
        step = publish(STEP);
        next = numberOutput("milestone_next");
        amount = numberOutput("milestone_amount");
        teamDamage = numberOutput("team_damage");
        teamHealing = numberOutput("team_healing");
        damage = numberOutput("my_damage");
        healing = numberOutput("my_healing");
        share = numberOutput("my_share");
        chest = publish(ValueKey.of("dungeon.milestone_chest", Boolean.class));
        xp = publish(ValueKey.of("dungeon.milestone_full_xp", Boolean.class));
        player = publish(ValueKey.of("dungeon.milestone_class", String.class));
        card = publish(CARD);
        detail = publish(DETAIL);
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Class milestone")
                .placement(Placement.below(Id.of("dungeons.score"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent()
                        || v.get(HudWidget.EXPANDED).orElse(false) && v.get(DETAIL).isPresent())
                .content(MilestoneCard::content).preview(CARD, preview()).build()));
        var chat = ctx.service(ChatPatterns.class);
        var id = ctx.featureId();
        ctx.own(chat.on(id, MilestonePatterns.LINE, this::reached));
        ctx.own(chat.on(id, SplitCues.ENTRY, m -> enterBoss()));
        ctx.own(chat.on(id, SplitCues.END, m -> {
            if (floor != null && deadline == 0 && !book.summarized) deadline = clock.millis() + 10_000;
        }));
        ctx.own(chat.on(id, MilestonePatterns.OWN_DAMAGE, m -> {
            if (floor == null) return;
            book.damage = GuardianPatterns.health(m.group("amount"));
            summary();
        }));
        ctx.own(chat.on(id, MilestonePatterns.OWN_HEALING, m -> {
            if (floor == null) return;
            book.healing = GuardianPatterns.health(m.group("amount"));
            summary();
        }));
        ctx.own(chat.on(id, MilestonePatterns.NONE, m -> {
            if (floor == null) return;
            book.noMilestone = true;
            book.step = 0;
            book.counted = false;
            summary();
        }));
        ctx.on(SidebarChanged.class, e -> sidebar(e.sidebar()));
        ctx.own(values.observe(SkyblockValues.SERVER, v -> reset()));
        ctx.on(ConnectionSample.class, sample -> {
            if (sample.fresh() && sampled) {
                reset();
                sidebar(state.sidebar());
            }
            sampled = true;
        });
        for (var setting : List.of(HUD, SHOW_AFTER)) ctx.own(settings.onChange(setting, v -> refresh()));
        ctx.own((Subscription) this::reset);
        sampled = false;
        previousTab = null;
        sidebar(state.sidebar());
    }

    private void reset() {
        if (floor != null) previousTab = state.tabList();
        if (poll != null) poll.close();
        poll = null;
        floor = null;
        deadline = threeUntil = nineUntil = 0;
        book = new MilestoneBook();
        outputs.keySet().forEach(ValuePublisher::clear);
        outputs.clear();
    }

    private void sidebar(Sidebar sidebar) {
        String found = values.get(SkyblockValues.ISLAND).map(Islands::id).filter("dungeon"::equals)
                .flatMap(i -> DungeonText.floor(DungeonText.lines(sidebar))).filter(f -> !"E".equals(f)).orElse(null);
        boolean known = run.floor() != null;
        boolean next = run.update(DungeonText.lines(sidebar)) && known;
        boolean changed = next || !Objects.equals(found, floor);
        if (changed) {
            reset();
            floor = found;
            if (floor != null) poll = context.scheduler().every(10, this::read);
        }
        if (floor == null) return;
        // After a rejoin the milestone line does not come again.
        var before = book;
        book = RUN.sync(values, run, clock.millis(), book);
        if (changed || book != before) refresh();
    }

    private void read() {
        if (!book.summarized) {
            // The session can retain the last floor's tab until a new snapshot arrives.
            var tab = state.tabList();
            if (tab != previousTab) {
                previousTab = tab;
                var lines = DungeonText.lines(tab);
                // Only "?" is documented. Keep the tab reading separate from the chat step.
                book.tabValue = DungeonText.find(lines, MilestonePatterns.TAB)
                        .map(m -> m.group("value")).orElse(null);
                DungeonText.find(lines, MilestonePatterns.DAMAGE)
                        .ifPresent(m -> book.teamDamage = GuardianPatterns.health(m.group("amount")));
                DungeonText.find(lines, MilestonePatterns.HEALING)
                        .ifPresent(m -> book.teamHealing = GuardianPatterns.health(m.group("amount")));
            }
            if (deadline != 0 && clock.millis() >= deadline) {
                summary();
                return;
            }
        }
        refresh();
    }

    private String classId() {
        return book.playerClass() == null ? null : book.playerClass().id;
    }

    private Long target(int current) {
        var result = MilestoneTargets.next(floor, book.playerClass(), current);
        return result.isPresent() ? result.getAsLong() : null;
    }

    private static long seconds(String time) {
        if (time == null) return -1;
        long total = 0;
        long n = 0;
        for (char c : time.toCharArray()) {
            if (Character.isDigit(c)) n = n * 10 + c - '0';
            else if (c != ' ') {
                total += n * (c == 'h' ? 3600 : c == 'm' ? 60 : 1);
                n = 0;
            }
        }
        return total;
    }

    private void reached(TextMatch match) {
        if (floor == null || book.summarized) return;
        int before = book.step;
        String time = match.group("time");
        book.record(DungeonClass.of(match.group("class")).orElseThrow(), match.group("step"),
                match.group("verb"), GuardianPatterns.health(match.group("amount")), time, seconds(time));
        if (before < 3 && book.step == 3) threeUntil = clock.millis() + 5000;
        if (before < 9 && book.step == 9) nineUntil = clock.millis() + 5000;
        refresh();
        context.service(Triggers.class).fire(Id.of("dungeon.milestone_reached"), Map.of(
                "step", (long) book.step, "class", classId(), "amount", book.amount,
                "seconds", book.seconds, "counted", book.counted));
    }

    private void enterBoss() {
        if (floor == null || book.boss || book.summarized || deadline != 0) return;
        book.boss = true;
        refresh();
        if (book.step >= 3) return;
        boolean shortChest = book.step < 2;
        int need = shortChest ? 2 : 3;
        Long goal = target(need - 1);
        context.service(Triggers.class).fire(Id.of("dungeon.milestone_short"), Map.of(
                "step", (long) book.step, "need", (long) need, "target", known(goal), "class", known(classId())));
        if (!settings.get(BOSS_WARN)) return;
        var alerts = context.service(Alerts.class);
        String text = "Milestone " + glyph(book.step, book.counted)
                + (shortChest ? ": no chest yet" : ": ❸ for full XP");
        if (goal != null) text += (shortChest ? " · ❷ at " : " · ")
                + goal(goal, MilestoneTargets.estimated(floor, book.playerClass()));
        alerts.line(text, shortChest ? 6 : 5);
        if (shortChest && settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private static Object known(Object value) {
        return value == null ? -1L : value;
    }

    private void summary() {
        boolean first = !book.summarized;
        book.summarized = true;
        refresh();
        if (!first) return;
        context.service(Triggers.class).fire(Id.of("dungeon.milestone_summary"), Map.of(
                "step", (long) book.step, "reached", !book.noMilestone && book.step > 0, "class", known(classId()),
                "damage", known(book.damage), "healing", known(book.healing), "share", known(book.share())));
        if (!settings.get(SUMMARY_LINE)) return;
        var parts = new StringJoiner(" · ").add("Milestone " + glyph(book.step, book.counted));
        if (classId() != null) parts.add(book.playerClass().display);
        if (book.useHealing()) parts.add(number(book.healing) + " healing");
        else if (book.damage != null) parts.add(number(book.damage) + " damage");
        if (book.share() != null) parts.add(book.share() + "% of team");
        context.service(Alerts.class).chat(parts.toString());
    }

    private void refresh() {
        if (floor == null) return;
        book.fallback = values.get(Teammates.MY_CLASS).flatMap(DungeonClass::of).orElse(null);
        Long goal = target(book.step);
        set(step, (long) book.step);
        set(player, classId());
        set(next, goal);
        set(chest, book.step >= 2);
        set(xp, book.step >= 3);
        set(amount, book.amount);
        set(teamDamage, book.teamDamage);
        set(teamHealing, book.teamHealing);
        set(damage, book.damage);
        set(healing, book.healing);
        set(share, book.share());
        String mode = settings.get(SHOW_AFTER);
        int limit = mode.equals("nine") ? 9 : 3;
        long until = limit == 9 ? nineUntil : threeUntil;
        boolean success = book.step == limit && !mode.equals("never") && clock.millis() < until;
        var snapshot = settings.get(HUD) && (book.boss || book.amount != null)
                ? new MilestoneCard(book.step, book.counted, book.playerClass(), goal,
                        MilestoneTargets.estimated(floor, book.playerClass()), book.boss, success,
                        book.amount, book.time, book.share()) : null;
        set(detail, snapshot);
        set(card, success || book.step < limit && !book.summarized ? snapshot : null);
        if (book.summarized && clock.millis() >= Math.max(threeUntil, nineUntil) && poll != null) {
            poll.close();
            poll = null;
        }
    }

    private <T> void set(ValuePublisher<T> out, T value) {
        if (Objects.equals(outputs.get(out), value)) return;
        if (value == null) {
            outputs.remove(out);
            out.clear();
        } else {
            outputs.put(out, value);
            out.set(value);
        }
    }
}
