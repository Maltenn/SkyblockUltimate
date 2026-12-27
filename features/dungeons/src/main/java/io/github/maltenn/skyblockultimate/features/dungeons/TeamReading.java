package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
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

/**
 * Who is in the party, what they play and who is alive, from the tab list, the sidebar and chat. Runs for whoever needs
 * it, so roles, boss phases, the Next card and the names on the map do not depend on the switch of {@link Teammates}.
 */
final class TeamReading implements Feature {
    static final SharedReading<TeamReading> READING = new SharedReading<>(TeamReading::new);

    /** The team was read again, with what happened since the last time. The number tells two readings apart. */
    record News(long number, TeamBook book, boolean started, List<Change> changes) {}
    static final ValueKey<News> NEWS = ValueKey.of("dungeons.team_news", News.class);

    private LeapRoster roster = new LeapRoster();
    private TeamBook book = new TeamBook();
    private RunClock run = new RunClock();
    private TabList lastTab;
    private Sidebar lastSide;
    private boolean here;
    private long number;
    private SkyblockState game;
    private InstantSource clock;
    private Scheduler scheduler;
    private Subscription timer;
    private Settings settings;
    private Triggers triggers;
    private Values values;
    private ValuePublisher<Long> size, alive, dead, low, lowestPercent, deaths, mageReduction;
    private ValuePublisher<String> lowest, missing, myClass;
    private ValuePublisher<MapMarks.Roster> mapRoster;
    private ValuePublisher<News> news;

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        mapRoster = context.own(values.publish(MapMarks.ROSTER));
        size = context.own(values.publish(Teammates.SIZE));
        alive = context.own(values.publish(Teammates.ALIVE));
        dead = context.own(values.publish(Teammates.DEAD));
        low = context.own(values.publish(Teammates.LOW));
        lowest = context.own(values.publish(Teammates.LOWEST));
        lowestPercent = context.own(values.publish(Teammates.LOWEST_PERCENT));
        deaths = context.own(values.publish(Teammates.TEAM_DEATHS));
        missing = context.own(values.publish(Teammates.MISSING_CLASSES));
        mageReduction = context.own(values.publish(Teammates.MAGE_REDUCTION));
        myClass = context.own(values.publish(Teammates.MY_CLASS));
        news = context.own(values.publish(NEWS));

        context.on(SidebarChanged.class, change -> sidebar(change.sidebar()));
        context.on(TabWidgetChanged.class, change -> poll());
        // Before the run starts the sidebar stands still, and a class picked then changes no named widget.
        context.scheduler().every(10, this::poll);
        context.own(values.observe(SkyblockValues.HEALTH, ignored -> healthChanged()));
        context.own(values.observe(SkyblockValues.MAX_HEALTH, ignored -> healthChanged()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), DungeonCallouts.DEATH, match -> {
            if (!here) return;
            String name = match.group("text").strip().split(" ", 2)[0];
            update(book.died(name, clock.millis()));
        }));
        context.own(chat.on(context.featureId(), TeamPatterns.REVIVED, match -> {
            if (here) update(book.revived(match.group("player"), Optional.ofNullable(match.group("by")), clock.millis()));
        }));
        for (var setting : List.of(Teammates.LOW_PERCENT, Teammates.LOW_COOLDOWN)) {
            context.own(settings.onChange(setting, ignored -> {
                if (here) update(configure());
            }));
        }
        // A feature that runs on every island can be the one that keeps this going.
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> move()));
        move();
    }

    private void move() {
        boolean next = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals("dungeon");
        if (next == here) return;
        here = next;
        roster = new LeapRoster();
        book = new TeamBook();
        run = new RunClock();
        lastTab = null;
        lastSide = null;
        if (here) {
            configure();
            sidebar(game.sidebar());
        } else update(List.of());
    }

    private List<Change> configure() {
        return book.configure(settings.get(Teammates.LOW_PERCENT).intValue(), settings.get(Teammates.LOW_COOLDOWN), clock.millis());
    }

    private void poll() {
        if (here && lastTab != game.tabList()) update(tab());
    }

    private OptionalLong reading(ValueKey<Long> key) {
        return values.get(key).map(OptionalLong::of).orElseGet(OptionalLong::empty);
    }

    private void healthChanged() {
        if (!here) return;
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
        if (!here || lastSide == sidebar) return;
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
        // Of two that are as low the first on the card counts.
        var mates = TeamBook.sorted(tabOrder, TeamBook.Sort.valueOf(settings.get(Teammates.SORT).toUpperCase(Locale.ROOT)));
        DungeonClass mine = null;
        if (mates.isEmpty()) {
            for (var value : List.of(size, alive, dead, low, lowest, lowestPercent, deaths, missing, myClass, mageReduction)) {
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
        }
        news.set(new News(++number, book, run.started(), List.copyOf(changes)));
        changes.forEach(this::fire);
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

    /** For the player's rules. What is said on screen is up to {@link Teammates}. */
    private void fire(Change change) {
        var m = change.mate();
        switch (change) {
            case TeamBook.Low ignored -> triggers.fire(Id.of("dungeon.teammate_low"), Map.of("player", m.name(),
                    "class", m.classId(), "health", m.health().orElseThrow(), "percent", (long) m.percent().orElseThrow()));
            case TeamBook.Died ignored -> triggers.fire(Id.of("dungeon.teammate_died"), Map.of("player", m.name(),
                    "class", m.classId(), "deaths", (long) m.deaths(), "seconds", run.started() ? run.seconds() : -1L, "self", m.self()));
            case TeamBook.Revived revive -> triggers.fire(Id.of("dungeon.teammate_revived"),
                    Map.of("player", m.name(), "class", m.classId(), "by", revive.by().orElse(""),
                            "dead_seconds", revive.deadSeconds(), "self", m.self()));
            case TeamBook.Recovered ignored -> { }
        }
    }
}
