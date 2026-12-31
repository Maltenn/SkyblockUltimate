package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileSwitch;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "dungeons.blood", islands = {"dungeon"})
public final class BloodCamp implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.blood.hud", true);
    public static final Setting<Boolean> MARKS = Setting.toggle("dungeons.blood.marks", true);
    public static final Setting<Boolean> ANNOUNCE = Setting.toggle("dungeons.blood.announce", true);
    public static final Setting<Boolean> ALERT_KILL = Setting.toggle("dungeons.blood.alert_kill", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("dungeons.blood.sound", false);
    public static final Setting<Long> LEAD_MS = Setting.wholeNumber("dungeons.blood.lead_ms", 250, 0, 2000);
    public static final Setting<Long> RADIUS = Setting.wholeNumber("dungeons.blood.radius", 20, 8, 40);
    public static final Setting<String> COLOR_STOP = Setting.color("dungeons.blood.color_stop", "FF7AA2F7").onlyIf(MARKS);
    public static final Setting<Boolean> LEARN = Setting.toggle("dungeons.blood.learn", true).more();
    public static final Setting<String> RESET_FLOOR = Setting.text("dungeons.blood.reset_floor", "");

    public static final ValueKey<String> PHASE = ValueKey.of("dungeon.blood_phase", String.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("dungeon.blood_seconds", Double.class);
    public static final ValueKey<Long> SUMMONS = ValueKey.of("dungeon.blood_summons", Long.class);
    public static final ValueKey<Double> MOVE_DELAY = ValueKey.of("dungeon.blood_move_delay", Double.class);
    public static final ValueKey<Double> LAG = ValueKey.of("dungeon.blood_lag", Double.class);
    public static final ValueKey<Double> KILL_IN = ValueKey.of("dungeon.blood_kill_in", Double.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.blood_left", Long.class);
    public static final ValueKey<Double> DONE_IN = ValueKey.of("dungeon.blood_done_in", Double.class);
    static final ValueKey<Card> CARD = ValueKey.of("dungeon.blood_card", Card.class);

    private ValuePublisher<String> phase;
    private ValuePublisher<Double> seconds;
    private ValuePublisher<Long> summons;
    private ValuePublisher<Double> moveDelay;
    private ValuePublisher<Double> lag;
    private ValuePublisher<Double> killIn;
    private ValuePublisher<Long> left;
    private ValuePublisher<Double> doneIn;
    private ValuePublisher<Card> card;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Scheduler scheduler;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private SkyblockState game;
    private Mobs mobs;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private Subscription demand, pending;
    /** Blocks from the middle of the room, a little more than to its corner. */
    private static final double CLOSE = 28;

    /** What a disconnect must not forget. */
    private static final class Camp {
        private final BloodPhase room = new BloodPhase();
        private final WatcherRest watcher = new WatcherRest();
        /** Where the Watcher sets off, in server ticks after the greeting. Negative while unknown. */
        private double target = -1;
        /** When he said his line, on the same clock. */
        private double spoken = -1;
        private boolean called;
        private double calledAt;
        private int cell = -1;
    }

    private static final KeptRun<Camp> RUN = new KeptRun<>();
    private final RunClock run = new RunClock();
    private final TickClock ticks = new TickClock();
    private final BloodBook book = new BloodBook();
    private final Set<String> players = new HashSet<>();
    private Camp camp = new Camp();
    private BloodPhase room = camp.room;
    private BloodMotion motion = new BloodMotion();
    private Vec3 anchor, watcherAt;
    private String floor = "";
    private long previousSeconds;
    private double tick;
    private long tickAt;
    private boolean exact;
    private long count;
    private double typical = -1;

    @Override
    public void activate(FeatureContext context) {
        DungeonClock.READING.join(context);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        settings = context.service(Settings.class);
        game = context.service(SkyblockState.class);
        RUN.open(context);
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(this::release);
        values = context.service(Values.class);
        phase = context.own(values.publish(PHASE));
        seconds = context.own(values.publish(SECONDS));
        summons = context.own(values.publish(SUMMONS));
        moveDelay = context.own(values.publish(MOVE_DELAY));
        lag = context.own(values.publish(LAG));
        killIn = context.own(values.publish(KILL_IN));
        left = context.own(values.publish(LEFT));
        doneIn = context.own(values.publish(DONE_IN));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.blood").takesTurns("dungeons.score", 40).name("Blood room")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 180)).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent() && visible(clock.millis()))
                .content(v -> DungeonCard.alone(v, reader -> reader.get(CARD).map(Card::render).orElse(Element.EMPTY)))
                .preview(CARD, new Card("spawning", 14, 4, 16, 17.2, true, .4, 2.1, false, false, List.of(.6, 1.4), 3, 52)).build()));

        var id = context.featureId();
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(id, SplitCues.OPEN, m -> open(m.group("greeting") != null)));
        context.own(chat.on(id, BloodPatterns.SUMMON, m -> {
            room.summon(clock.millis());
            refresh();
        }));
        context.own(chat.on(id, BloodPatterns.MOVE, m -> move()));
        context.own(chat.on(id, DungeonCallouts.BLOOD_SPAWNED, m -> {
            room.spawned(clock.millis());
            if (room.active()) motion.stopAccepting();
            refresh();
        }));
        context.own(chat.on(id, DungeonCallouts.BLOOD_DONE, m -> finish(true)));
        context.own(chat.on(id, BloodPatterns.FAILED, m -> finish(false)));
        context.on(ConnectionSample.class, s -> {
            ticks.accept(s, clock.millis());
            refresh();
        });
        context.on(ServerHeartbeat.class, beat -> ticks.accept(beat, clock.millis()));
        context.on(MobsUpdated.class, e -> scan());
        ProfileSwitch.on(context, this::reset);
        // The times learned on this floor belong to a profile, whose id can come after the door opened.
        context.own(values.observe(SkyblockValues.PROFILE_ID, i -> identified(i.isPresent())));
        context.on(SidebarChanged.class, e -> sidebar());
        context.on(TabWidgetChanged.class, e -> roster());
        floor = values.get(DungeonRun.FLOOR).orElse("");
        previousSeconds = values.get(DungeonRun.SECONDS).orElse(0L);
        context.own(values.observe(DungeonRun.FLOOR, f -> floor(f.orElse(""))));
        context.own(values.observe(DungeonRooms.INFO, i -> i.ifPresent(this::locate)));
        context.own(values.observe(DungeonRun.SECONDS, s -> s.ifPresent(this::elapsed)));
        sidebar();
        for (Setting<?> setting : List.of(HUD, MARKS, COLOR_STOP, RADIUS, LEAD_MS)) {
            context.own(settings.onChange(setting, ignored -> {
                if (room.active()) countMobs();
                refresh();
            }));
        }
        context.own(settings.onChange(RESET_FLOOR, this::erase));
        erase(settings.get(RESET_FLOOR));
    }

    private void sidebar() {
        var lines = DungeonText.lines(game.sidebar());
        DungeonText.floor(lines).ifPresent(this::floor);
        DungeonText.seconds(lines).ifPresent(this::elapsed);
        run.update(lines);
        var kept = RUN.sync(values, run, clock.millis(), camp);
        if (kept != camp) resume(kept);
        if (room.active()) TeamSidebar.read(lines).forEach(row -> players.add(row.name()));
        refresh();
    }

    /** Back in the run after a disconnect. */
    private void resume(Camp kept) {
        camp = kept;
        room = kept.room;
        tick = tickAt = 0;
        if (room.active()) watch();
    }

    private void locate(RoomInfo info) {
        if (info.type().equals("blood") && info.cells().size() == 1) camp.cell = info.cells().iterator().next();
    }

    private void roster() {
        if (!room.active()) return;
        for (String line : DungeonText.lines(game.tabList())) {
            var player = LeapPatterns.TEAMMATE.compiled().matcher(line);
            if (player.matches()) players.add(player.group("name"));
        }
    }

    private void floor(String next) {
        if (next.equals(floor)) return;
        reset();
        floor = next;
        previousSeconds = 0;
    }

    private void elapsed(long value) {
        if (value < previousSeconds) reset();
        previousSeconds = value;
    }

    private void release() {
        if (demand != null) demand.close();
        demand = null;
        cancel();
    }

    private void cancel() {
        if (pending != null) pending.close();
        pending = null;
    }

    private void reset() {
        release();
        camp = new Camp();
        room = camp.room;
        motion = new BloodMotion();
        anchor = watcherAt = null;
        tick = tickAt = 0;
        count = 0;
        players.clear();
        draw(List.of());
        phase.clear();
        seconds.clear();
        summons.clear();
        moveDelay.clear();
        lag.clear();
        killIn.clear();
        left.clear();
        doneIn.clear();
        card.clear();
    }

    private void erase(String input) {
        if (input.isEmpty()) return;
        String target = input.strip().toUpperCase(Locale.ROOT);
        if (target.matches("E|[FM][1-7]")) {
            tracker.removeLabel(target + ".history");
            book.reset(target);
            if (target.equals(floor)) {
                if (camp.target >= 0) camp.target = BloodTimes.WATCHER;
                typical = -1;
                refresh();
            }
        }
        settings.set(RESET_FLOOR, "");
    }

    private void open(boolean greeting) {
        long now = clock.millis();
        long before = room.start();
        if (greeting) room.greeting(now);
        else room.open(now);
        if (!room.active()) return;
        if (demand == null) watch();
        else if (room.start() != before) {
            // The greeting is the new zero.
            motion = new BloodMotion();
            tick = tickAt = 0;
        }
        time(now);
        if (greeting && camp.target < 0 && room.start() == now) {
            camp.target = book.usualMove(floor).orElse(BloodTimes.WATCHER * 50) / 50;
        }
        refresh();
    }

    private void identified(boolean known) {
        if (!known || !room.active()) return;
        history();
        if (camp.target >= 0 && camp.spoken < 0) camp.target = book.usualMove(floor).orElse(BloodTimes.WATCHER * 50) / 50;
        refresh();
    }

    private void history() {
        book.read(floor, tracker.label(floor + ".history").orElse(""));
        typical = book.typicalClear(floor).orElse(-1) / 1000;
    }

    private void watch() {
        demand = mobs.need();
        anchor = mobs.player().orElse(null);
        history();
        roster();
        TeamSidebar.read(DungeonText.lines(game.sidebar())).forEach(row -> players.add(row.name()));
        pending = scheduler.every(2, this::refresh);
    }

    /** Server ticks since the greeting, never backwards. */
    private void time(long now) {
        var reading = ticks.since(room.start(), now);
        exact = reading.source() != TickClock.Source.CLIENT;
        // Without the server's clock ours goes on from where it was, not from the greeting.
        tick = exact || tickAt == 0 ? Math.max(tick, reading.ticks()) : tick + Math.max(0, now - tickAt) / 50.0;
        tickAt = now;
    }

    private void move() {
        long now = clock.millis();
        if (!room.move(now, ticks.ticksBetween(room.start(), now))) return;
        time(now);
        camp.spoken = tick;
        var estimate = book.prediction(floor, room.delay() * 1000);
        if (estimate.isPresent()) camp.target = tick + estimate.getAsDouble() / 50;
        double predicted = camp.target < 0 ? 0 : Math.max(0, camp.target - tick) / 20;
        if (predicted > 0 && settings.get(ANNOUNCE) && near()) {
            alerts.urgent("Blood moves in " + (learned() ? "" : "about ") + shortTime(predicted), 2);
        }
        refresh();
        triggers.fire(Id.of("dungeon.blood_move"), Map.of("delay", room.delay(), "lag", room.lag(),
                "predicted", predicted, "source", source(),
                "timing", room.server() ? "server" : "client"));
    }

    private boolean learned() {
        return book.measured(floor);
    }

    private String source() {
        return camp.target < 0 ? "none" : learned() ? "learned" : "default";
    }

    private void finish(boolean success) {
        if (!room.active()) return;
        long now = clock.millis();
        if (success) room.done(now);
        else room.failed(now);
        release();
        refresh();
        if (!success) return;
        double moved = camp.watcher.left();
        boolean measured = room.delay() >= 0 && moved >= camp.spoken && camp.spoken >= 0;
        if (settings.get(LEARN) && !floor.isEmpty()) {
            book.add(floor, new BloodBook.Room(room.delay() < 0 ? -1 : Math.round(room.delay() * 1000),
                    measured ? Math.round((moved - camp.spoken) * 50) : -1, motion.distance(true), motion.distance(false),
                    room.spawnMillis(), room.elapsed(now), summoned(), motion.ticks(true), motion.ticks(false)));
            tracker.setLabel(floor + ".history", book.label(floor));
        }
        Map<String, Object> fields = new HashMap<>();
        fields.put("floor", floor);
        fields.put("seconds", room.elapsed(now) / 1000.0);
        fields.put("spawn_seconds", Math.max(0, room.spawnMillis()) / 1000.0);
        fields.put("summons", summoned());
        if (camp.target >= 0 && measured) fields.put("predicted_error", Math.round((moved - camp.target) * 50));
        triggers.fire(Id.of("dungeon.blood_cleared"), Map.copyOf(fields));
    }

    /** He says a line for most of them, and we see most of the heads fly. */
    private long summoned() {
        return Math.max(room.summons(), motion.launches());
    }

    private boolean inside(Vec3 place) {
        if (camp.cell >= 0) return RoomGrid.cell(place) == camp.cell;
        Vec3 centre = watcherAt != null ? watcherAt : anchor;
        return centre != null && place.distanceTo(centre) <= settings.get(RADIUS);
    }

    /** Whether the player is at the room: from elsewhere its mobs are not in sight and nothing is to be done there. */
    private boolean near() {
        var me = mobs.player().orElse(null);
        if (me == null) return true;
        if (camp.cell >= 0) return me.distanceTo(RoomGrid.centre(camp.cell, (int) me.y())) <= CLOSE;
        Vec3 centre = watcherAt != null ? watcherAt : anchor;
        return centre == null || me.distanceTo(centre) <= CLOSE + 8;
    }

    private void countMobs() {
        count = 0;
        watcherAt = null;
        double radius = settings.get(RADIUS);
        for (var mob : mobs.nearby()) {
            if (BloodPatterns.WATCHER.compiled().matcher(mob.name()).matches()) {
                if (!mob.name().equals("Watchful Eye")) watcherAt = mob.position();
            } else if ((camp.cell >= 0 ? inside(mob.position())
                    : anchor != null && mob.position().distanceTo(anchor) <= radius)
                    && mob.health().orElse(1) > 0 && !players.contains(mob.name())) count++;
        }
    }

    private void scan() {
        if (!room.active()) return;
        long now = clock.millis();
        if (anchor == null) anchor = mobs.player().orElse(null);
        time(now);
        countMobs();
        if (watcherAt != null) camp.watcher.see(watcherAt, tick, camp.spoken);
        motion.update(mobs.heads(), this::inside, new BloodMotion.Read(now, tick, exact, camp.spoken >= 0,
                book.flight(floor, true), book.flight(floor, false)));
        // He is at work again, so the moment to kill the first ones is over.
        if (camp.spoken >= 0 && (motion.resumed() || camp.watcher.left() >= 0)) camp.called = true;
        refresh();
    }

    private boolean visible(long now) {
        return room.active() || room.state() == BloodPhase.State.DONE && now - room.end() < 5000;
    }

    private void refresh() {
        if (room.state() == BloodPhase.State.IDLE) return;
        long now = clock.millis();
        if (room.active()) time(now);
        String status = room.state().name().toLowerCase(Locale.ROOT);
        double elapsed = room.elapsed(now) / 1000.0;
        double remaining = camp.target < 0 ? -1 : Math.max(0, (camp.target - tick) / 20);
        phase.set(status);
        seconds.set(elapsed);
        summons.set(summoned());
        boolean near = near();
        if (!room.active()) left.set(0L);
        else if (near) left.set(count);
        else left.clear();
        if (room.delay() >= 0) {
            moveDelay.set(room.delay());
            lag.set(room.lag());
        }
        if (room.active() && remaining > 0) killIn.set(remaining);
        else killIn.clear();
        if (room.active() && typical >= 0) doneIn.set(Math.max(0, typical - elapsed));
        else doneIn.clear();
        var flying = room.active() ? motion.flying(tick) : List.<BloodMotion.Track>of();
        // His line can come later than the time says, and before it the first mobs must live.
        boolean silent = camp.spoken < 0 && tick < BloodTimes.LATEST;
        boolean over = camp.called && tick > camp.calledAt + 60;
        if (visible(now) && near && settings.get(HUD)) {
            card.set(new Card(status, (long) elapsed, summoned(), BloodTimes.mobs(floor), room.delay(), room.server(),
                    room.lag(), over ? -2 : remaining, silent && remaining == 0, !learned() || camp.spoken < 0,
                    flying.stream().limit(3).map(t -> Math.round(t.left(tick) / 2) / 10.0).toList(), count, typical));
        } else card.clear();
        marks(flying);
        if (room.raising() && remaining >= 0 && !camp.called && !silent
                && Math.round(remaining * 1000) <= settings.get(LEAD_MS)) {
            camp.called = true;
            camp.calledAt = tick;
            if (settings.get(ALERT_KILL) && near()) {
                alerts.title("Kill blood", 1);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            }
            triggers.fire(Id.of("dungeon.blood_kill_now"), Map.of("wave", 1L, "source", source()));
        }
    }

    private void marks(List<BloodMotion.Track> flying) {
        if (!settings.get(MARKS)) {
            draw(List.of());
            return;
        }
        var next = new ArrayList<Shape>();
        int place = 0;
        for (var track : flying) {
            place++;
            Vec3 stop = track.stop();
            double left = track.left(tick) / 20;
            String label = (flying.size() > 1 ? place + " · " : "")
                    + (left <= 0 ? "Now" : shortTime(left) + " ±" + shortTime(track.margin() / 20));
            next.add(new Shape.Outline(Box.around(stop, 1, 2), ColorCode.of(settings.get(COLOR_STOP), COLOR_STOP), false, false));
            next.add(new Shape.Line(track.current, stop, 0x997AA2F7, false));
            next.add(new Shape.Label(stop.add(0, 2.3, 0), label, 0xFFE0AF68, false, false));
        }
        draw(next);
    }

    private void draw(List<Shape> next) {
        if (drawn.equals(next)) return;
        drawn = next;
        shapes.set(next);
    }

    private static String shortTime(double seconds) {
        return Math.round(seconds * 10) / 10.0 + "s";
    }

    /**
     * @param total mobs in this room, 0 if unknown
     * @param remaining seconds until the first ones may be killed, -1 before the greeting, -2 when that is over
     * @param silent the time is up but the Watcher has not said his line
     * @param next seconds until the next mobs stand up
     */
    record Card(String status, long elapsed, long summons, long total, double delay, boolean server, double lag,
                double remaining, boolean silent, boolean estimated, List<Double> next, long left, double typical) {
        private static String duration(long value) {
            return SkyblockCalendar.countdown(value);
        }

        /** The one thing to do now, empty when there is none. */
        String call() {
            if (status.equals("spawned")) return left > 0 ? "Kill the rest · " + left + " left" : "";
            if (status.equals("done") || remaining == -2) return "";
            if (remaining < 0) return "Wait for the Watcher";
            if (silent) return "Wait for his line";
            if (remaining == 0) return "Kill now";
            return "Kill in " + (estimated ? "~" + (long) Math.ceil(remaining) + "s" : shortTime(remaining));
        }

        Element render() {
            return render(true);
        }

        /** @param details also what changes nothing you do now */
        Element render(boolean details) {
            var rows = new ArrayList<Element>();
            // What to do comes first: a closed card shows two lines.
            if (!call().isEmpty() && (details || !call().startsWith("Wait"))) {
                Tone tone = status.equals("spawned") || remaining < 0 || silent ? Tone.NEUTRAL
                        : remaining == 0 ? Tone.SUCCESS : remaining < 1 ? Tone.WARNING : Tone.NEUTRAL;
                rows.add(Ui.value(call(), tone));
            }
            if (!next.isEmpty()) {
                rows.add(Ui.row("Next", next.stream().map(s -> s <= 0 ? "now" : shortTime(s))
                        .collect(Collectors.joining(" · "))));
            }
            boolean coming = status.equals("open") || status.equals("spawning");
            String out = summons + (total >= summons && total > 0 ? "/~" + total : "");
            if (details && coming) rows.add(Ui.row("Mobs out", out, Tone.NEUTRAL));
            if (details && delay >= 0 && remaining != -2 && !status.equals("done")) {
                String move = (server ? "" : "~") + shortTime(delay);
                if (lag > .2) move += " · lag " + shortTime(lag);
                rows.add(Ui.row("His line after", move, Tone.NEUTRAL));
            }
            if (details && status.equals("spawned")) {
                if (typical >= 0) rows.add(Ui.row("Usually done at", "~" + duration(Math.round(typical)), Tone.NEUTRAL));
            }
            String title = Character.toUpperCase(status.charAt(0)) + status.substring(1);
            return Ui.card(Ui.header("Blood", Ui.value(!details && coming ? out + " out" : title + " " + duration(elapsed))), rows);
        }
    }
}
