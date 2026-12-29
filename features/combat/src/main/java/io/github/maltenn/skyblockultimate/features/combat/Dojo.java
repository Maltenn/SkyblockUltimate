package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.dojo", islands = {"crimson_isle"})
public final class Dojo implements Feature {
    private static final String ID = "combat.dojo";
    private static final int QUEST_COLOR = 0xFF7DCFFF;
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".card", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".menu_panel", true).more();
    /** Marks the tests an open faction quest waits for. */
    public static final Setting<Boolean> QUEST_MARK = Setting.toggle(ID + ".quest_mark", true).more();
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".rank_line", true).more();
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Boolean> FORCE = DojoTest.Force.enabled;
    public static final Setting<Boolean> STAMINA = DojoTest.Stamina.enabled;
    public static final Setting<Boolean> MASTERY = DojoTest.Mastery.enabled;
    public static final Setting<Boolean> DISCIPLINE = DojoTest.Discipline.enabled;
    public static final Setting<Boolean> SWIFTNESS = DojoTest.Swiftness.enabled;
    public static final Setting<Boolean> CONTROL = DojoTest.Control.enabled;
    public static final Setting<Boolean> TENACITY = DojoTest.Tenacity.enabled;
    public static final Setting<Long> FORCE_LIFE = Setting.wholeNumber(ID + ".force_life_tenths", ForceGuide.LIFE_TENTHS, 50, 200);
    public static final Setting<Long> MASTERY_LIFE = Setting.wholeNumber(ID + ".mastery_life_tenths", 66, 30, 120);
    public static final Setting<Long> SPEED = Setting.wholeNumber(ID + ".mastery_arrow_speed", MasteryGuide.SPEED, 30, 90);
    public static final Setting<Long> RESULT = Setting.wholeNumber(ID + ".result_seconds", 8, 0, 30);

    public static final ValueKey<Element> CARD = ValueKey.of(ID + "_card", Element.class);
    public static final ValueKey<Boolean> RECENT = ValueKey.of(ID + "_recent", Boolean.class);
    private ValuePublisher<String> testOut;
    private ValuePublisher<Long> pointsOut;
    private ValuePublisher<String> rankOut;
    private ValuePublisher<Long> to_next_rankOut;
    private ValuePublisher<Long> time_secondsOut;
    private ValuePublisher<Long> quest_goalOut;
    private ValuePublisher<Long> totalOut;
    private ValuePublisher<String> beltOut;
    private ValuePublisher<Long> to_next_beltOut;
    private ValuePublisher<Long> bestOut;
    private ValuePublisher<Element> cardOut;
    private ValuePublisher<Boolean> recentOut;

    private Settings settings;
    private SkyblockState state;
    private Tracker tracker;
    private Triggers triggers;
    private Alerts alerts;
    private OneVoice voice;
    private Values values;
    private InstantSource clock;
    private DojoGuides guides;
    private MenuPanels panels;
    private Subscription panel;
    private SlotOverlays overlays;
    private Subscription marks;
    private Map<DojoTest, String> goals = Map.of();
    private DojoRun run = new DojoRun();
    private DojoBook book;
    private boolean baseline, newBest, recent, inArea;
    private String quest;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        state = context.service(SkyblockState.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        guides = new DojoGuides(context);
        panels = context.service(MenuPanels.class);
        context.own(this::closePanel);
        overlays = context.service(SlotOverlays.class);
        testOut = context.own(values.publish(ValueKey.of(ID + "_test", String.class)));
        pointsOut = context.own(values.publish(ValueKey.of(ID + "_points", Long.class)));
        rankOut = context.own(values.publish(ValueKey.of(ID + "_rank", String.class)));
        to_next_rankOut = context.own(values.publish(ValueKey.of(ID + "_to_next_rank", Long.class)));
        time_secondsOut = context.own(values.publish(ValueKey.of(ID + "_time_seconds", Long.class)));
        quest_goalOut = context.own(values.publish(ValueKey.of(ID + "_quest_goal", Long.class)));
        totalOut = context.own(values.publish(ValueKey.of(ID + "_total", Long.class)));
        beltOut = context.own(values.publish(ValueKey.of(ID + "_belt", String.class)));
        to_next_beltOut = context.own(values.publish(ValueKey.of(ID + "_to_next_belt", Long.class)));
        bestOut = context.own(values.publish(ValueKey.of(ID + "_best", Long.class)));
        cardOut = context.own(values.publish(CARD));
        recentOut = context.own(values.publish(RECENT));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("combat.area_bosses", 50).name("Dojo")
                .placement(Placement.below(Id.of("combat.crimson_quests"), 4)).show(Show.WHEN_ACTIVE)
                .happening(reader -> reader.get(CARD).isPresent() || reader.get(RECENT).isPresent())
                .content(reader -> reader.get(CARD).orElse(Element.EMPTY))
                .preview(CARD, DojoCard.preview()).build()));
        context.on(ChatReceived.class, event -> chat(event.text()));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(TabWidgetChanged.class, event -> {
            if (run.active() && event.name().equals("Faction Quests")) {
                quest = goal();
                publish();
            }
        });
        context.on(MenuChanged.class, ignored -> menu());
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> area()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> area()));
        context.own(settings.onChange(PANEL, ignored -> menu()));
        context.own(settings.onChange(QUEST_MARK, ignored -> menu()));
        context.own(settings.onChange(HUD, ignored -> publish()));
        context.own(settings.onChange(RESULT, ignored -> publish()));
        for (var test : DojoTest.values()) context.own(settings.onChange(test.enabled, ignored -> {
            if (run.active() && run.test == test) {
                guides.start(test);
                publish();
            }
        }));
        context.scheduler().every(2, this::tick);
        reset();
    }

    private long now() { return clock.instant().toEpochMilli(); }

    private void reset() {
        guides.close();
        run = new DojoRun();
        book = values.get(SkyblockValues.PROFILE_ID).isPresent()
                ? DojoBook.load(tracker.label("dojo").orElse("")) : new DojoBook();
        baseline = true;
        inArea = false;
        area();
        if (inArea && !state.sidebar().lines().isEmpty()) sidebar(state.sidebar());
        menu();
    }

    private void area() {
        boolean here = Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("crimson_isle")
                && DojoPatterns.AREA.compiled().matcher(values.get(SkyblockValues.AREA).orElse("")).matches();
        if (inArea == here) return;
        inArea = here;
        if (!here) {
            if (run.active()) {
                run.finish("abandoned", now());
                ended();
            }
            run = new DojoRun();
        }
        menu();
    }

    private void chat(String text) {
        if (!inArea || !(text.contains("Master Tao") || text.contains("Test of") || text.contains("CHALLENGE"))) return;
        long before = run.started;
        boolean active = run.active();
        run.chat(text, now());
        if (run.started != before) {
            baseline = false;
            start(true);
        } else if (active && !run.active()) ended();
    }

    private void sidebar(Sidebar sidebar) {
        area();
        if (!inArea) return;
        long before = run.started;
        boolean up = run.sidebar(sidebar.lines(), now());
        if (run.started != before) start(!baseline);
        else if (run.active()) publish();
        if (up && !baseline) rankUp();
        baseline = false;
    }

    private void start(boolean announce) {
        newBest = false;
        guides.start(run.test);
        quest = run.active() ? goal() : null;
        publish();
        if (run.active() && announce) fire("test_started", Map.of("test", run.test.name(),
                "difficulty", Objects.toString(run.difficulty, "")));
    }

    /** The rank the open faction quest asks for in the running test, or null. */
    private String goal() {
        return goals().get(run.test);
    }

    /** The rank each test still has to reach for an open faction quest. */
    private Map<DojoTest, String> goals() {
        var goals = new EnumMap<DojoTest, String>(DojoTest.class);
        for (var widget : state.tabList().widgets()) {
            if (!widget.name().equals("Faction Quests")) continue;
            for (var line : widget.lines()) {
                var match = FactionQuestPatterns.QUEST.compiled().matcher(line);
                if (!match.matches() || !match.group("status").equals("✖")) continue;
                String name = match.group("name");
                if (FactionQuest.classify(name, false) != FactionQuest.Category.Dojo) continue;
                for (var test : DojoTest.values()) {
                    for (String rank : DojoRanks.RANKS) {
                        if (name.equals(test + " Rank " + rank)) goals.putIfAbsent(test, rank);
                    }
                }
            }
        }
        return goals;
    }

    /** The test a faction quest waits for stands out, with the rank it needs in the corner. */
    private void markQuests(String title) {
        goals = settings.get(QUEST_MARK) ? goals() : Map.of();
        if (goals.isEmpty()) return;
        marks = overlays.addMenuSlots(Id.of(ID), (item, shown) -> {
            if (!shown.title().equals(title)) return Optional.empty();
            var name = DojoPatterns.TEST_ITEM.compiled().matcher(item.name());
            String rank = name.matches() ? goals.get(DojoTest.valueOf(name.group("test"))) : null;
            return rank == null ? Optional.empty()
                    : Optional.of(SlotDecoration.outline(QUEST_COLOR).withCorner(rank, QUEST_COLOR & 0xFFFFFF));
        });
    }

    private void rankUp() {
        String rank = DojoRanks.rank(run.points).name();
        int target = quest == null ? -1 : DojoRanks.RANKS.indexOf(quest);
        boolean met = target > run.previousRank && target <= DojoRanks.RANKS.indexOf(rank);
        if (settings.get(LINE)) {
            alerts.line(met ? "Quest rank reached · claim at the Town Board" : "Rank " + rank + " reached", 3);
            if (met) voice.tell(OneVoice.DOJO_QUEST);
        }
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        fire("rank_up", Map.of("test", run.test.name(), "rank", rank, "points", run.points, "quest", met));
    }

    private void tick() {
        // Island changes clear AREA but retain the last sidebar. Identical lines emit no
        // SidebarChanged, so wait for AREA to return and the scoreboard update to finish.
        if (baseline && inArea) sidebar(state.sidebar());
        if (run.active() || run.phase == DojoRun.Phase.ARENA) {
            long time = now();
            run.tick(time);
            if (run.phase == DojoRun.Phase.ABANDONED) ended();
            else if (run.active()) {
                String previous = guides.line;
                guides.tick(time);
                if (!Objects.equals(previous, guides.line)) publish();
            }
        } else if (recent && now() - run.ended >= settings.get(RESULT) * 1000) publish();
    }

    private void ended() {
        guides.close();
        if (run.phase == DojoRun.Phase.ENDED && run.points != null) {
            newBest = book.record(run.test, run.points);
            save();
        }
        publish();
        if (run.test != null && run.result != null) fire("test_ended", Map.of("test", run.test.name(),
                "result", run.result, "points", run.points == null ? 0L : run.points,
                "rank", run.points == null ? "" : DojoRanks.rank(run.points).name(), "best", newBest));
    }

    private void save() {
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) tracker.setLabel("dojo", book.save());
    }

    private void closePanel() {
        if (panel != null) panel.close();
        if (marks != null) marks.close();
        panel = marks = null;
    }

    private void menu() {
        closePanel();
        var current = state.menu();
        if (inArea && current.isPresent() && DojoPatterns.MENU.compiled().matcher(current.get().title()).matches()) {
            markQuests(current.get().title());
            long previous = book.total();
            boolean eligible = book.known && book.pending && !baseline;
            if (book.read(current.get())) {
                long total = book.total();
                String belt = DojoRanks.belt(total).name();
                book.pending = false;
                save();
                if (settings.get(PANEL)) {
                    var card = DojoMenuCard.panel(book);
                    panel = panels.add(Id.of(ID), contents -> current.equals(contents.menu()) ? card : Element.EMPTY);
                }
                if (eligible && total > previous && !belt.equals(DojoRanks.belt(previous).name()))
                    fire("belt_changed", Map.of("belt", belt, "total", total));
            }
        }
        publish();
    }

    private void fire(String suffix, Map<String, Object> fields) {
        triggers.fire(Id.of(ID + "_" + suffix), fields);
    }

    private static <T> void put(ValuePublisher<T> output, T value) {
        if (value == null || Long.valueOf(0).equals(value)) output.clear();
        else output.set(value);
    }

    private void publish() {
        boolean live = inArea && run.active();
        recent = inArea && run.phase == DojoRun.Phase.ENDED && now() - run.ended < settings.get(RESULT) * 1000;
        Long points = live ? run.points : null;
        var rank = points == null ? null : DojoRanks.rank(points);
        put(testOut, live ? run.test.name() : null);
        put(pointsOut, points);
        put(rankOut, rank == null ? null : rank.name());
        put(to_next_rankOut, rank == null ? null : rank.remaining());
        put(time_secondsOut, live ? run.seconds() : null);
        put(quest_goalOut, live && quest != null ? DojoRanks.RANKS.indexOf(quest) * 200L : null);
        put(bestOut, live ? book.best.get(run.test) : null);
        var total = inArea && book.known ? book.total() : null;
        put(totalOut, total);
        put(beltOut, total == null ? null : DojoRanks.belt(total).name());
        put(to_next_beltOut, total == null ? null : DojoRanks.belt(total).remaining());
        put(recentOut, recent ? Boolean.TRUE : null);
        put(cardOut, (live || recent) && settings.get(HUD) && state.menu().isEmpty()
                ? DojoCard.render(run, book, quest, guides.line, newBest) : null);
    }
}
