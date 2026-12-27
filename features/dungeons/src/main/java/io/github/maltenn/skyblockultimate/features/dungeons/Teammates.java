package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.dungeons.TeamBook.Change;
import io.github.maltenn.skyblockultimate.features.dungeons.TeamBook.Mate;
import io.github.maltenn.skyblockultimate.features.dungeons.TeamBook.State;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Collectors;

@RegisterFeature(id = "dungeons.teammates", islands = {"dungeon"})
public final class Teammates implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.teammates.hud", true);
    public static final Setting<Boolean> CHIPS = Setting.toggle("dungeons.teammates.chips", true).more().onlyIf(HUD);
    public static final Setting<Boolean> LEVELS = Setting.toggle("dungeons.teammates.levels", true).more().onlyIf(HUD);
    public static final Setting<Boolean> METERS = Setting.toggle("dungeons.teammates.meters", false).onlyIf(HUD);
    public static final Setting<Boolean> SHOW_SELF = Setting.toggle("dungeons.teammates.show_self", true).more().onlyIf(HUD);
    public static final Setting<Boolean> DEATH_TIMER = Setting.toggle("dungeons.teammates.death_timer", true).onlyIf(HUD);
    public static final Setting<Boolean> DEATHS = Setting.toggle("dungeons.teammates.deaths", true).more();
    public static final Setting<Boolean> CLASS_HINT = Setting.toggle("dungeons.teammates.class_hint", true).more();
    public static final Setting<Boolean> OUTLINE = Setting.toggle("dungeons.teammates.outline", true);
    public static final Setting<Boolean> DISTANCE = Setting.toggle("dungeons.teammates.distance", true);
    public static final Setting<String> SORT = Setting.choice("dungeons.teammates.sort", "class", "class", "health", "tab").more();
    public static final Setting<String> LOW_ALERT = Setting.choice("dungeons.teammates.low_alert", "healer", "healer", "always", "off");
    public static final Setting<Long> LOW_PERCENT = Setting.wholeNumber("dungeons.teammates.low_percent", 35, 5, 90);
    public static final Setting<Long> LOW_COOLDOWN = Setting.wholeNumber("dungeons.teammates.low_cooldown", 8, 2, 60).more();
    public static final Setting<Boolean> LOW_SOUND = Setting.toggle("dungeons.teammates.low_sound", false).more()
            .onlyIfNot(LOW_ALERT, "off");
    public static final Setting<Boolean> DEATH_ALERT = Setting.toggle("dungeons.teammates.death_alert", false).more();

    static final ValueKey<Long> SIZE = ValueKey.of("dungeon.team_size", Long.class);
    static final ValueKey<Long> ALIVE = ValueKey.of("dungeon.team_alive", Long.class);
    static final ValueKey<Long> DEAD = ValueKey.of("dungeon.team_dead", Long.class);
    static final ValueKey<Long> LOW = ValueKey.of("dungeon.team_low", Long.class);
    static final ValueKey<String> LOWEST = ValueKey.of("dungeon.team_lowest", String.class);
    static final ValueKey<Long> LOWEST_PERCENT = ValueKey.of("dungeon.team_lowest_percent", Long.class);
    static final ValueKey<Long> TEAM_DEATHS = ValueKey.of("dungeon.team_deaths", Long.class);
    static final ValueKey<String> MISSING_CLASSES = ValueKey.of("dungeon.team_missing_classes", String.class);
    /** Percent off ability cooldowns as Mage. Read by the ability cooldowns of the everyday module. */
    static final ValueKey<Long> MAGE_REDUCTION = ValueKey.of("dungeon.team_mage_reduction", Long.class);
    static final ValueKey<String> MY_CLASS = ValueKey.of("dungeon.team_my_class", String.class);

    private final LeapRoster roster = new LeapRoster();
    private final TeamBook book = new TeamBook();
    private TeamSight sight;
    private RunClock run;
    private TabList lastTab;
    private Sidebar lastSide;
    private SkyblockState game;
    private InstantSource clock;
    private Scheduler scheduler;
    private Subscription timer;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Values values;
    private ValuePublisher<Long> size, alive, dead, low, lowestPercent, deaths, mageReduction;
    private ValuePublisher<String> lowest, missing, myClass;
    private ValuePublisher<MapMarks.Roster> mapRoster;
    private ValuePublisher<TeamCard> card;

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        mapRoster = context.own(values.publish(MapMarks.ROSTER));
        size = context.own(values.publish(SIZE));
        alive = context.own(values.publish(ALIVE));
        dead = context.own(values.publish(DEAD));
        low = context.own(values.publish(LOW));
        lowest = context.own(values.publish(LOWEST));
        lowestPercent = context.own(values.publish(LOWEST_PERCENT));
        deaths = context.own(values.publish(TEAM_DEATHS));
        missing = context.own(values.publish(MISSING_CLASSES));
        mageReduction = context.own(values.publish(MAGE_REDUCTION));
        myClass = context.own(values.publish(MY_CLASS));
        card = context.own(values.publish(TeamCard.KEY));
        context.own(context.service(Hud.class).add(TeamCard.widget()));

        roster.reset();
        book.reset();
        sight = new TeamSight(context);
        run = new RunClock();
        timer = null;
        lastTab = null;
        lastSide = null;
        configure();
        sidebar(game.sidebar());
        context.on(SidebarChanged.class, change -> sidebar(change.sidebar()));
        context.on(TabWidgetChanged.class, change -> {
            if (lastTab != game.tabList()) update(tab());
        });
        // Before the run starts the sidebar stands still, and a class picked then changes no named widget.
        context.scheduler().every(10, () -> {
            if (lastTab != game.tabList()) update(tab());
        });
        context.own(values.observe(SkyblockValues.HEALTH, ignored -> healthChanged()));
        context.own(values.observe(SkyblockValues.MAX_HEALTH, ignored -> healthChanged()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), DungeonCallouts.DEATH, match -> {
            String name = match.group("text").strip().split(" ", 2)[0];
            update(book.died(name, clock.millis()));
        }));
        context.own(chat.on(context.featureId(), TeamPatterns.REVIVED, match ->
                update(book.revived(match.group("player"), Optional.ofNullable(match.group("by")), clock.millis()))));
        for (var setting : List.of(HUD, CHIPS, LEVELS, METERS, SHOW_SELF, DEATH_TIMER, DEATHS, CLASS_HINT,
                OUTLINE, DISTANCE, SORT, LOW_PERCENT, LOW_COOLDOWN)) {
            context.own(settings.onChange(setting, ignored -> update(configure())));
        }
    }

    private List<Change> configure() {
        return book.configure(settings.get(LOW_PERCENT).intValue(), settings.get(LOW_COOLDOWN), clock.millis());
    }

    private OptionalLong reading(ValueKey<Long> key) {
        return values.get(key).map(OptionalLong::of).orElseGet(OptionalLong::empty);
    }

    private void healthChanged() {
        book.self(reading(SkyblockValues.HEALTH), reading(SkyblockValues.MAX_HEALTH));
        update(List.of());
    }

    private List<Change> tab() {
        if (lastTab == game.tabList()) return List.of();
        lastTab = game.tabList();
        var lines = DungeonText.lines(lastTab);
        roster.tab(lines);
        book.self(reading(SkyblockValues.HEALTH), reading(SkyblockValues.MAX_HEALTH));
        return book.tab(roster.members(), PartyRoster.size(lines), lines, clock.millis());
    }

    private void sidebar(Sidebar sidebar) {
        if (lastSide == sidebar) return;
        lastSide = sidebar;
        var lines = DungeonText.lines(sidebar);
        boolean hadFloor = run.floor() != null;
        if (run.update(lines) && hadFloor) {
            roster.reset();
            book.reset();
            lastTab = game.tabList();
        }
        // A players-only tab snapshot may have arrived without a named widget change.
        var changes = new ArrayList<>(tab());
        changes.addAll(book.sidebar(TeamSidebar.read(lines), clock.millis()));
        update(changes);
    }

    /**
     * A quarter, and one percent more for every two levels, which counts twice as the only Mage. Source: Odin
     * DungeonUtils.kt. SkyHanni ItemAbility.kt has more below level 50 for a lone Mage; the smaller one never says
     * ready too early.
     */
    static OptionalLong mageReduction(List<Mate> mates) {
        long mages = mates.stream().filter(m -> m.cls().filter(c -> c == DungeonClass.MAGE).isPresent()).count();
        for (var mate : mates) {
            if (!mate.self() || mate.level().isEmpty() || mate.cls().filter(c -> c == DungeonClass.MAGE).isEmpty()) continue;
            boolean alone = mages == 1 && mates.stream().allMatch(m -> m.cls().isPresent());
            return OptionalLong.of(25 + mate.level().getAsInt() / 2 * (alone ? 2L : 1L));
        }
        return OptionalLong.empty();
    }

    private void update(List<Change> changes) {
        var tabOrder = book.mates(TeamBook.Sort.TAB);
        mapRoster.set(new MapMarks.Roster(tabOrder));
        var mates = TeamBook.sorted(tabOrder, TeamBook.Sort.valueOf(settings.get(SORT).toUpperCase(Locale.ROOT)));
        sight.look(mates);
        DungeonClass mine = null;
        if (mates.isEmpty()) {
            for (var value : List.of(size, alive, dead, low, lowest, lowestPercent, deaths, missing, myClass, mageReduction, card)) {
                value.clear();
            }
        } else {
            size.set((long) mates.size());
            long living = 0, ghosts = 0, hurt = 0;
            Mate weakest = null;
            for (var mate : mates) {
                if (mate.living()) living++;
                if (mate.state() == State.DEAD) ghosts++;
                if (mate.state() == State.LOW) hurt++;
                if (mate.self()) mine = mate.cls().orElse(null);
                else if (mate.living() && mate.percent().isPresent()
                        && (weakest == null || mate.percent().getAsInt() < weakest.percent().getAsInt())) {
                    weakest = mate;
                }
            }
            alive.set(living);
            dead.set(ghosts);
            low.set(hurt);
            deaths.set(book.deaths());
            if (weakest == null) {
                lowest.clear();
                lowestPercent.clear();
            } else {
                lowest.set(weakest.name());
                lowestPercent.set((long) weakest.percent().getAsInt());
            }
            if (mine == null) myClass.clear();
            else myClass.set(mine.id);
            var reduction = mageReduction(mates);
            if (reduction.isPresent()) mageReduction.set(reduction.getAsLong());
            else mageReduction.clear();
            var absent = book.missingClasses();
            if (absent.isEmpty()) missing.clear();
            else missing.set(absent.stream().map(c -> c.id).collect(Collectors.joining(",")));
            if (settings.get(HUD)) card.set(TeamCard.snapshot(mates, book, run.started(), settings, clock.millis()));
            else card.clear();
        }
        for (var change : changes) fire(change, mine == DungeonClass.HEALER);
        boolean pending = book.pending();
        if (pending && timer == null) {
            timer = scheduler.every(20, () -> {
                book.tick(clock.millis());
                update(List.of());
            });
        } else if (!pending && timer != null) {
            timer.close();
            timer = null;
        }
    }

    private void fire(Change change, boolean healer) {
        var m = change.mate();
        switch (change) {
            case TeamBook.Low ignored -> {
                int percent = m.percent().orElseThrow();
                triggers.fire(Id.of("dungeon.teammate_low"), Map.of("player", m.name(), "class", m.classId(),
                        "health", m.health().orElseThrow(), "percent", (long) percent));
                String mode = settings.get(LOW_ALERT);
                if (!m.self() && (mode.equals("always") || mode.equals("healer") && healer)) {
                    alerts.urgent(m.name() + " low · " + percent + "%", 2);
                    if (settings.get(LOW_SOUND)) alerts.sound(Alerts.Sound.PING);
                }
            }
            case TeamBook.Died ignored -> {
                triggers.fire(Id.of("dungeon.teammate_died"), Map.of("player", m.name(), "class", m.classId(),
                        "deaths", (long) m.deaths(), "seconds", run.started() ? run.seconds() : -1L, "self", m.self()));
                if (settings.get(DEATH_ALERT)) {
                    alerts.urgent(m.name() + " died" + m.cls().map(c -> " · " + c.display).orElse(""), 2);
                }
            }
            case TeamBook.Revived revive -> triggers.fire(Id.of("dungeon.teammate_revived"),
                    Map.of("player", m.name(), "class", m.classId(), "by", revive.by().orElse(""),
                            "dead_seconds", revive.deadSeconds(), "self", m.self()));
            case TeamBook.Recovered ignored -> { }
        }
    }
}
