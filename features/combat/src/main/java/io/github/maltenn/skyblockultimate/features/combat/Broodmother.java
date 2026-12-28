package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.BroodStage.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.combat.BroodCycle.Source;
import io.github.maltenn.skyblockultimate.features.combat.BroodCycle.Window;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;

@RegisterFeature(id = "combat.broodmother", islands = {"combat_1"})
public final class Broodmother implements Feature {
    public static final Setting<Boolean> ARRIVAL = Setting.toggle("combat.broodmother.arrival", false);
    public static final Setting<Boolean> SLAIN_LINE = Setting.toggle("combat.broodmother.slain_line", false);
    public static final Setting<Boolean> NEST_QUIET = Setting.toggle("combat.broodmother.nest_quiet", true);
    public static final Setting<Boolean> LEARN = Setting.toggle("combat.broodmother.learn", true);
    public static final Setting<Boolean> MOB = Setting.toggle("combat.broodmother.mob", true);
    public static final Setting<Long> FORGET_MINUTES = Setting.wholeNumber("combat.broodmother.forget_minutes", 15, 1, 60);

    public static final ValueKey<String> STAGE = ValueKey.of("broodmother.stage", String.class);
    public static final ValueKey<Boolean> EXACT = ValueKey.of("broodmother.exact", Boolean.class);
    public static final ValueKey<String> SOURCE = ValueKey.of("broodmother.source", String.class);
    public static final ValueKey<Long> EARLIEST = ValueKey.of("broodmother.earliest_seconds", Long.class);
    public static final ValueKey<Long> LATEST = ValueKey.of("broodmother.latest_seconds", Long.class);
    public static final ValueKey<Boolean> PRECISE = ValueKey.of("broodmother.precise", Boolean.class);
    public static final ValueKey<Long> STAGE_SECONDS = ValueKey.of("broodmother.stage_seconds", Long.class);
    public static final ValueKey<Long> HP = ValueKey.of("broodmother.hp", Long.class);
    public static final ValueKey<Long> MAX_HP = ValueKey.of("broodmother.max_hp", Long.class);
    public static final ValueKey<Boolean> AT_NEST = ValueKey.of("broodmother.at_nest", Boolean.class);
    public static final ValueKey<Long> CYCLE_SECONDS = ValueKey.of("broodmother.cycle_seconds", Long.class);
    public static final ValueKey<Long> LEARNED_STAGES = ValueKey.of("broodmother.learned_stages", Long.class);
    public static final ValueKey<Long> SPAWNS_TOTAL = ValueKey.of("broodmother.spawns_total", Long.class);
    public static final ValueKey<Long> KILLS_TOTAL = ValueKey.of("broodmother.kills_total", Long.class);
    public static final ValueKey<Long> KILLS_NEAR_TOTAL = ValueKey.of("broodmother.kills_near_total", Long.class);
    public static final ValueKey<Long> FASTEST_SECONDS = ValueKey.of("broodmother.fastest_seconds", Long.class);
    public static final ValueKey<Long> LAST_KILL_AGO_SECONDS = ValueKey.of("broodmother.last_kill_ago_seconds", Long.class);

    private final List<Consumer<Instant>> publishers = new ArrayList<>();
    private static final Told TOLD = new Told(Duration.ofMinutes(5));
    private Told.News news;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource time;
    private final AreaTab areaTab = new AreaTab();
    private Tracker tracker;
    private BroodBook book;
    private BroodTimes times;
    private BroodCycle cycle;
    private Window window;
    private Mobs mobs;
    private Subscription demand;
    private Mob boss;
    private Mob lastBody;
    private Integer deadId;
    private Instant death;
    private Instant nest;
    private long tabSecond;
    private boolean arrived;
    private boolean profiled;
    private FeatureContext context;
    private boolean counted;
    private String server;

    @Override
    public void activate(FeatureContext context) {
        news = TOLD.open(context);
        this.context = context;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("broodmother"));
        book = new BroodBook(new BroodBook.Store() {
            public void add(String key) { tracker.add(key, 1); }
            public long total(String key) { return (long) tracker.total(key); }
            public Optional<String> label(String key) { return tracker.label(key); }
            public void setLabel(String key, String value) { tracker.setLabel(key, value); }
        });
        try {
            mobs = context.service(Mobs.class);
        } catch (IllegalStateException unavailable) {
            // Widget and sidebar still work without a mob reader.
            mobs = null;
        }
        context.own(() -> { if (demand != null) demand.close(); });
        publishers.clear();
        publish(context, STAGE, now -> reading() == null ? null : reading().stage().id());
        publish(context, EXACT, now -> reading() == null ? null : reading().exact());
        publish(context, SOURCE, now -> reading() == null ? null : id(reading().source()));
        publish(context, EARLIEST, now -> window == null ? null : window.earliest());
        publish(context, LATEST, now -> window == null ? null : window.latest());
        publish(context, PRECISE, now -> window != null && window.precise());
        publish(context, STAGE_SECONDS, now -> reading() != null && reading().exact() ? reading().age(now) : null);
        publish(context, HP, now -> boss == null ? null : boss.health().stream().boxed().findFirst().orElse(null));
        publish(context, MAX_HP, now -> boss == null ? null : boss.maxHealth().stream().boxed().findFirst().orElse(null));
        publish(context, AT_NEST, this::atNest);
        publish(context, CYCLE_SECONDS, now -> times.cycle().orElse(null));
        publish(context, LEARNED_STAGES, now -> times.learnedStages());
        publish(context, SPAWNS_TOTAL, now -> book.spawns());
        publish(context, KILLS_TOTAL, now -> book.killsSeen());
        publish(context, KILLS_NEAR_TOTAL, now -> book.killsNear());
        publish(context, FASTEST_SECONDS, now -> book.fastest().orElse(null));
        publish(context, LAST_KILL_AGO_SECONDS, now -> book.lastKill()
                .map(last -> Math.max(0, now.getEpochSecond() - last)).orElse(null));

        load(false);
        profiled = values.get(SkyblockValues.PROFILE_ID).isPresent();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored -> identified())));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> travel()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> travel()));
        context.own(settings.onChange(LEARN, enabled -> {
            times.learn(enabled);
            refresh(time.instant());
        }));
        context.own(settings.onChange(FORGET_MINUTES, minutes -> cycle.forgetMinutes(minutes)));
        context.own(settings.onChange(MOB, ignored -> {
            demand();
            poll();
        }));
        context.own(settings.onChange(AreaBosses.REMIND, ignored -> refresh(time.instant())));
        // Publish before AreaBosses handles the same widget, even on a first Imminent.
        context.on(TabWidgetChanged.class, EventPriority.EARLY, event -> event.widget().ifPresent(this::areaTab));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        // A boss may appear and die between two one-second HP polls.
        context.on(MobsUpdated.class, event -> {
            if (demand == null) return;
            lastBody = null;
            for (Mob mob : event.mobs()) {
                if (mob.name().equals(BossClock.BROOD)) {
                    lastBody = mob;
                    break;
                }
            }
        });
        context.on(MobDied.class, this::died);
        context.scheduler().every(20, this::poll);
        var state = context.service(SkyblockState.class);
        state.tabList().widgets().forEach(this::areaTab);
        sidebar(state.sidebar());
    }

    private <T> void publish(FeatureContext context, ValueKey<T> key, Function<Instant, T> read) {
        var publisher = context.own(values.publish(key));
        publishers.add(now -> {
            T value = here() ? read.apply(now) : null;
            if (value == null) publisher.clear();
            else publisher.set(value);
        });
    }

    private boolean here() { return values.get(SkyblockValues.ISLAND).orElse("").equals("combat_1"); }
    private BroodCycle.Reading reading() { return cycle.reading(); }
    private static String id(Source source) { return source.name().toLowerCase(Locale.ROOT); }
    private boolean atNest(Instant now) { return nest != null && !now.isAfter(nest.plusSeconds(10)); }

    /** Sidebar and tab list often come before the profile line and do not repeat themselves. */
    private void identified() {
        load(!profiled && !server.isBlank());
        if (!profiled) {
            var state = context.service(SkyblockState.class);
            state.tabList().widgets().forEach(this::areaTab);
            sidebar(state.sidebar());
        }
        profiled = true;
    }

    private void load(boolean sameVisit) {
        times = BroodTimes.decode(tracker.label("times").orElse(""));
        times.learn(settings.get(LEARN));
        cycle = new BroodCycle(times);
        cycle.forgetMinutes(settings.get(FORGET_MINUTES));
        tracker.label("lobbies").ifPresent(text -> cycle.restore(text, time.instant()));
        travel(sameVisit);
    }

    private void travel() {
        travel(false);
    }

    private void travel(boolean sameVisit) {
        areaTab.forget();
        Instant now = time.instant();
        server = here() ? values.get(SkyblockValues.SERVER).orElse("") : "";
        cycle.server(server, now);
        arrived &= sameVisit;
        counted = false;
        tabSecond = Long.MIN_VALUE;
        deadId = null;
        death = nest = null;
        lastBody = boss = null;
        demand();
        refresh(now);
    }

    private void demand() {
        if (here() && mobs != null && settings.get(MOB)) {
            if (demand == null) demand = mobs.need();
        } else if (demand != null) {
            demand.close();
            demand = null;
            lastBody = boss = null;
        }
    }

    private void areaTab(TabWidget widget) {
        if (here()) areaTab.read(widget, this::tab);
    }

    private void tab(TabWidget widget) {
        if (!here() || !widget.name().equals(BossClock.BROOD)) return;
        var match = AreaBosses.BROOD_TAB.compiled().matcher(widget.header());
        var lines = widget.lines().iterator();
        while (!match.matches()) {
            if (!lines.hasNext()) return;
            match.reset(lines.next());
        }
        Instant now = time.instant();
        tabSecond = now.getEpochSecond();
        observe(BroodStage.of(match.group("stage")).orElseThrow(), Source.TAB, now);
    }

    private void sidebar(Sidebar sidebar) {
        if (!here()) return;
        for (String line : sidebar.lines()) {
            var match = BroodPatterns.SIDEBAR.compiled().matcher(line);
            if (!match.matches()) continue;
            nest = time.instant();
            if (tabSecond == nest.getEpochSecond()) refresh(nest);
            else observe(BroodStage.of(match.group("stage")).orElseThrow(), Source.SIDEBAR, nest);
            return;
        }
    }

    private void poll() {
        if (!here()) return;
        Instant now = time.instant();
        boss = null;
        if (death != null && !now.isBefore(death.plusSeconds(30))) {
            kill(death, true, reading());
            death = null;
            cycle.endFight();
            tracker.setLabel("lobbies", cycle.save(now));
        }
        if (demand != null && death == null && mobs.player().isPresent()) {
            for (Mob mob : mobs.nearby()) {
                if (mob.name().equals(BossClock.BROOD) && !Objects.equals(deadId, mob.id())
                        && near(mob) && mob.health().orElse(1) > 0) {
                    boss = mob;
                    observe(ALIVE, Source.MOB, now);
                    return;
                }
            }
        }
        refresh(now);
    }

    private boolean near(Mob mob) {
        return mobs.player().filter(player -> mob.position().distanceTo(player) <= 48).isPresent();
    }

    private void died(MobDied event) {
        if (!here() || demand == null || counted || !event.name().equals(BossClock.BROOD)) return;
        // MobDied carries an id but no coordinates. Match to the visible body before it disappears.
        Mob body = lastBody != null && lastBody.id() == event.id() ? lastBody : boss;
        if (body == null || body.id() != event.id() || !near(body)) return;
        if (reading() == null || reading().stage() != ALIVE) observe(ALIVE, Source.MOB, time.instant());
        deadId = event.id();
        death = time.instant();
        boss = null;
        refresh(death);
    }

    private void observe(BroodStage stage, Source source, Instant now) {
        var previous = reading();
        var change = cycle.stage(stage, source, now);
        if (change != null) {
            if (stage == ALIVE) {
                counted = false;
                book.spawn(now);
            } else {
                if (boss != null) deadId = boss.id();
                boss = null;
                if (change.from() == ALIVE && stage == SLAIN && !counted) {
                    kill(death == null ? now : death, death != null, previous);
                    death = null;
                    if (settings.get(SLAIN_LINE) && !(settings.get(NEST_QUIET) && atNest(now))) {
                        alerts.chat("Broodmother slain · alive " + duration(previous.age(now))
                                + " · next in " + range(cycle.window(now).orElseThrow()));
                    }
                }
            }
            tracker.setLabel("times", times.encode());
        }
        if (change != null || previous != null && previous.source() == Source.RESTORED) {
            tracker.setLabel("lobbies", cycle.save(now));
        }
        refresh(now);
        if (change != null) {
            triggers.fire(Id.of("broodmother.stage"), Map.of("stage", stage.id(), "previous",
                    previous == null ? "" : previous.stage().id(), "exact", change.exact(), "source", id(source)));
        }
    }

    private void kill(Instant when, boolean near, BroodCycle.Reading previous) {
        counted = true;
        long age = previous != null && previous.stage() == ALIVE ? previous.age(when) : 0;
        book.kill(near, previous != null && previous.stage() == ALIVE && previous.exact() ? age : -1, when);
        triggers.fire(Id.of("broodmother.slain"), Map.of("near", near, "seconds_alive", age));
    }

    private void refresh(Instant now) {
        window = cycle.window(now).orElse(null);
        publishers.forEach(p -> p.accept(now));
        if (!here() || reading() == null) return;
        if (!arrived) arrival();
        if (window == null || cycle.warned()) return;
        if (reading().stage() != IMMINENT && window.latest() > settings.get(AreaBosses.REMIND)) return;
        cycle.warn();
        tracker.setLabel("lobbies", cycle.save(now));
        // The saved lobby is only read once the profile is known, a moment after the tab list.
        if (news.again(server + " soon")) return;
        triggers.fire(Id.of("broodmother.soon"), Map.of("earliest", window.earliest(),
                "latest", window.latest(), "precise", window.precise()));
        if (!settings.get(AreaBosses.BROODMOTHER)) return;
        if (settings.get(AreaBosses.TITLE)) alerts.title("Broodmother soon", 2);
        else alerts.line("Broodmother soon", 4);
        if (settings.get(AreaBosses.SOUND)) alerts.sound(Alerts.Sound.WARNING);
        if (settings.get(AreaBosses.CHAT)) {
            String text = anonymous() && !window.precise() ? "within " + duration(window.latest())
                    : "in " + (window.precise() ? duration((window.latest() + window.earliest()) / 2) : range(window));
            alerts.chat("Broodmother spawns " + text, (window.precise() ? "Measured from " + times.count()
                    + " stage changes" : "Estimate") + " · " + reading().stage().label()
                    + (reading().exact() ? " started " : " first seen ") + duration(reading().age(now)) + " ago");
        }
    }

    private boolean anonymous() { return values.get(SkyblockValues.PROFILE_ID).isEmpty(); }

    private void arrival() {
        // The saved visits come with the profile: wait, or the line would not know them.
        if (anonymous()) return;
        arrived = true;
        if (news.again(server + " " + reading().stage())) return;
        boolean restored = reading().source() == Source.RESTORED;
        triggers.fire(Id.of("broodmother.arrived"), Map.of("stage", reading().stage().id(), "restored", restored,
                "earliest", window == null ? 0L : window.earliest(), "latest", window == null ? 0L : window.latest()));
        if (!settings.get(ARRIVAL)) return;
        String detail = window != null ? " · " + range(window) : health(values.get(HP), values.get(MAX_HP));
        alerts.chat("Broodmother · " + reading().stage().label() + detail + (restored ? " · from your last visit" : ""),
                "Server " + (server.isBlank() ? "unknown" : server) + (window != null && window.precise()
                        ? " · measured" : " · estimate"));
    }

    static String health(Optional<Long> hp, Optional<Long> max) {
        return hp.isPresent() && max.isPresent() ? " · " + ShortNumber.of(hp.get())
                + "/" + ShortNumber.of(max.get()) : "";
    }

    static String range(Window bounds) {
        if (bounds.earliest() == bounds.latest() || bounds.precise() && bounds.latest() - bounds.earliest() <= 2) {
            return duration(bounds.latest());
        }
        return duration(bounds.earliest()) + "–" + duration(bounds.latest());
    }

    private static String duration(long seconds) {
        return SkyblockCalendar.countdown(seconds);
    }
}
