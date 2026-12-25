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
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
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
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "dungeons.blood", islands = {"dungeon"})
public final class BloodCamp implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.blood.hud", true);
    public static final Setting<Boolean> MARKS = Setting.toggle("dungeons.blood.marks", true);
    public static final Setting<Boolean> ANNOUNCE = Setting.toggle("dungeons.blood.announce", true);
    public static final Setting<Boolean> ALERT_KILL = Setting.toggle("dungeons.blood.alert_kill", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("dungeons.blood.sound", false);
    public static final Setting<Long> LEAD_MS = Setting.wholeNumber("dungeons.blood.lead_ms", 250, 0, 2000);
    public static final Setting<Long> RADIUS = Setting.wholeNumber("dungeons.blood.radius", 20, 8, 40);
    public static final Setting<String> COLOR_STOP = Setting.text("dungeons.blood.color_stop", "");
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

    private final TickClock ticks = new TickClock();
    private final BloodBook book = new BloodBook();
    private final Set<String> players = new HashSet<>();
    private BloodPhase room = new BloodPhase();
    private BloodMotion motion = new BloodMotion();
    private Vec3 anchor;
    private String floor = "";
    private long previousSeconds;
    private Long landing;
    /** The landing is a starting value, not learned on this floor. */
    private boolean estimated;
    private boolean called;
    private long count;
    private double first, later, typical;
    private long usualCount;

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
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(this::release);
        Values values = context.service(Values.class);
        phase = context.own(values.publish(PHASE));
        seconds = context.own(values.publish(SECONDS));
        summons = context.own(values.publish(SUMMONS));
        moveDelay = context.own(values.publish(MOVE_DELAY));
        lag = context.own(values.publish(LAG));
        killIn = context.own(values.publish(KILL_IN));
        left = context.own(values.publish(LEFT));
        doneIn = context.own(values.publish(DONE_IN));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.blood").takesTurns("dungeons.score", 40).name("Blood")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 180)).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent() && visible(clock.millis()))
                .content(v -> DungeonCard.alone(v, reader -> reader.get(CARD).map(Card::render).orElse(Element.EMPTY)))
                .preview(CARD, new Card("spawning", 22, 7, 12, 21.4, true, .4, 2.1, false, 3, 52)).build()));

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
        context.on(ProfileChanged.class, e -> reset());
        context.on(SidebarChanged.class, e -> sidebar());
        context.on(TabWidgetChanged.class, e -> roster());
        floor = values.get(DungeonRun.FLOOR).orElse("");
        previousSeconds = values.get(DungeonRun.SECONDS).orElse(0L);
        context.own(values.observe(DungeonRun.FLOOR, f -> floor(f.orElse(""))));
        context.own(values.observe(DungeonRun.SECONDS, s -> s.ifPresent(this::elapsed)));
        sidebar();
        for (Setting<?> setting : List.of(HUD, MARKS, COLOR_STOP, RADIUS, LEAD_MS)) {
            context.own(settings.onChange(setting, ignored -> {
                if (setting == RADIUS) motion.restrict(settings.get(RADIUS));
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
        if (room.active()) TeamSidebar.read(lines).forEach(row -> players.add(row.name()));
        refresh();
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
        room = new BloodPhase();
        motion = new BloodMotion();
        anchor = null;
        landing = null;
        estimated = called = false;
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
                if (!estimated) {
                    cancel();
                    landing = null;
                }
                estimates();
                refresh();
            }
        }
        settings.set(RESET_FLOOR, "");
    }

    private void estimates() {
        first = book.distance(floor, 1).orElse(0);
        later = book.distance(floor, 2).orElse(0);
        typical = book.typicalClear(floor).orElse(-1) / 1000;
        usualCount = Math.round(book.typicalSummons(floor).orElse(0));
    }

    private void open(boolean greeting) {
        long now = clock.millis();
        if (greeting) room.greeting(now);
        else room.open(now);
        if (!room.active()) return;
        ticks.since(room.start(), now);
        if (demand == null) {
            demand = mobs.need();
            anchor = mobs.player().orElse(null);
            book.read(floor, tracker.label(floor + ".history").orElse(""));
            estimates();
            roster();
            TeamSidebar.read(DungeonText.lines(game.sidebar())).forEach(row -> players.add(row.name()));
        }
        // Until a room was measured here, the known time from the greeting is better than nothing.
        if (greeting && !estimated && room.start() == now && !book.measured(floor)) {
            estimated = true;
            cancel();
            pending = scheduler.every(2, this::refresh);
        }
        refresh();
    }

    private void move() {
        long now = clock.millis();
        if (!room.move(now, ticks.ticksBetween(room.start(), now))) return;
        var estimate = book.prediction(floor, room.delay() * 1000);
        double predicted = estimate.isPresent() ? estimate.getAsDouble() / 1000
                : estimated ? Math.max(0, landing - now) / 1000.0 : 0;
        if (estimate.isPresent()) {
            estimated = false;
            cancel();
            landing = now + Math.round(estimate.getAsDouble());
            if (settings.get(ANNOUNCE)) alerts.line("Blood moves in " + shortTime(predicted), 2);
            pending = scheduler.every(2, this::refresh);
        }
        refresh();
        triggers.fire(Id.of("dungeon.blood_move"), Map.of("delay", room.delay(), "lag", room.lag(),
                "predicted", predicted, "source", source(),
                "timing", room.server() ? "server" : "client"));
    }

    private String source() {
        return landing == null ? "none" : estimated ? "default" : "learned";
    }

    /** Where the Watcher's time runs slower than ours, the estimate moves along until it is over. */
    private void estimate(long now) {
        if (!estimated || called) return;
        double passed = ticks.ticksBetween(room.start(), now).orElse((now - room.start()) / 50.0);
        landing = now + Math.round(Math.max(0, BloodTimes.WATCHER - passed) * 50);
    }

    private void finish(boolean success) {
        if (!room.active()) return;
        long now = clock.millis();
        if (success) room.done(now);
        else room.failed(now);
        release();
        refresh();
        if (!success) return;
        Long observed = motion.firstArrival();
        boolean measured = room.delay() >= 0 && observed != null && observed >= room.moved();
        if (settings.get(LEARN) && !floor.isEmpty()) {
            book.add(floor, new BloodBook.Room(measured ? Math.round(room.delay() * 1000) : -1,
                    measured ? observed - room.moved() : -1, measured ? motion.firstDistance() : 0,
                    measured ? motion.laterDistance() : 0, room.spawnMillis(), room.elapsed(now), room.summons()));
            tracker.setLabel(floor + ".history", book.label(floor));
        }
        Map<String, Object> fields = new HashMap<>();
        fields.put("floor", floor);
        fields.put("seconds", room.elapsed(now) / 1000.0);
        fields.put("spawn_seconds", Math.max(0, room.spawnMillis()) / 1000.0);
        fields.put("summons", room.summons());
        if (landing != null && measured) fields.put("predicted_error", observed - landing);
        triggers.fire(Id.of("dungeon.blood_cleared"), Map.copyOf(fields));
    }

    private Optional<Vec3> countMobs() {
        Vec3 watcher = null;
        count = 0;
        double radius = settings.get(RADIUS);
        for (var mob : mobs.nearby()) {
            if (BloodPatterns.WATCHER.compiled().matcher(mob.name()).matches()) {
                watcher = mob.position();
            } else if (anchor != null && mob.position().distanceTo(anchor) <= radius
                    && mob.health().orElse(1) > 0 && !players.contains(mob.name())) count++;
        }
        return Optional.ofNullable(watcher);
    }

    private void scan() {
        if (!room.active()) return;
        if (anchor == null) anchor = mobs.player().orElse(null);
        motion.update(mobs.heads(), countMobs(), anchor, settings.get(RADIUS), clock.millis());
        refresh();
    }

    private boolean visible(long now) {
        return room.active() || room.state() == BloodPhase.State.DONE && now - room.end() < 5000;
    }

    private void refresh() {
        if (room.state() == BloodPhase.State.IDLE) return;
        long now = clock.millis();
        if (room.active()) estimate(now);
        String status = room.state().name().toLowerCase(Locale.ROOT);
        double elapsed = room.elapsed(now) / 1000.0;
        double remaining = landing == null ? -1 : Math.max(0, (landing - now) / 1000.0);
        phase.set(status);
        seconds.set(elapsed);
        summons.set(room.summons());
        left.set(room.active() ? count : 0L);
        if (room.delay() >= 0) {
            moveDelay.set(room.delay());
            lag.set(room.lag());
        }
        if (room.active() && remaining > 0) killIn.set(remaining);
        else killIn.clear();
        if (room.active() && typical >= 0) doneIn.set(Math.max(0, typical - elapsed));
        else doneIn.clear();
        if (visible(now) && settings.get(HUD)) {
            card.set(new Card(status, (long) elapsed, room.summons(), usualCount, room.delay(), room.server(),
                    room.lag(), remaining, estimated, count, typical));
        } else card.clear();
        marks(remaining);
        if (room.active() && landing != null) {
            if (!called && now >= landing - settings.get(LEAD_MS)) {
                called = true;
                if (settings.get(ALERT_KILL)) {
                    alerts.title("Kill blood", 1);
                    if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
                }
                triggers.fire(Id.of("dungeon.blood_kill_now"), Map.of("wave", 1L, "source", source()));
            }
            if (now >= landing) cancel();
        }
    }

    private void marks(double remaining) {
        if (!room.active() || !settings.get(MARKS)) {
            draw(List.of());
            return;
        }
        var next = new ArrayList<Shape>();
        for (var track : motion.tracks()) {
            if (!track.moving()) continue;
            double learned = track.wave == 1 ? first : later;
            boolean early = room.delay() < 0 || track.launched < room.moved();
            Vec3 stop = track.predictedStop(learned > 0 ? learned : BloodTimes.distance(early));
            String label;
            if (track.wave == 1 && !estimated && remaining >= 0) label = remaining == 0 ? "Now" : shortTime(remaining);
            else {
                double left = BloodTimes.ticks(early) / 20.0 - (clock.millis() - track.launched) / 1000.0;
                label = left <= 0 ? "Now" : "~" + shortTime(left);
            }
            next.add(new Shape.Outline(Box.around(stop, 1, 2), color(settings.get(COLOR_STOP)), false, false));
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

    private static int color(String text) {
        if (text.length() != 6 && text.length() != 8) return 0xFF7AA2F7;
        int value = text.length() == 6 ? 255 : 0;
        for (int i = 0; i < text.length(); i++) {
            int digit = Character.digit(text.charAt(i), 16);
            if (digit < 0) return 0xFF7AA2F7;
            value = (value << 4) | digit;
        }
        return value;
    }

    private static String shortTime(double seconds) {
        return Math.round(seconds * 10) / 10.0 + "s";
    }

    record Card(String status, long elapsed, long summons, long usual, double delay, boolean server,
                double lag, double remaining, boolean estimated, long left, double typical) {
        private static String duration(long value) {
            return value / 60 + (value % 60 < 10 ? ":0" : ":") + value % 60;
        }

        String chip() {
            if (remaining < 0) return "Learning";
            if (remaining == 0) return "Now";
            return estimated ? "Kill in about " + (long) Math.ceil(remaining) + "s" : "Kill in " + shortTime(remaining);
        }

        Element render() {
            var rows = new ArrayList<Element>();
            rows.add(Ui.row("Mobs summoned", summons + (usual > 0 ? "/~" + usual : ""), Tone.NEUTRAL));
            if (delay >= 0) {
                String move = (server ? "" : "~") + shortTime(delay);
                if (lag > .2) move += " · lag " + shortTime(lag);
                rows.add(Ui.row("Watcher moves in", move, Tone.NEUTRAL));
            }
            if (!status.equals("done")) {
                Tone tone = remaining < 0 ? Tone.NEUTRAL : remaining == 0 ? Tone.SUCCESS
                        : remaining < 1 ? Tone.WARNING : Tone.ACCENT;
                rows.add(Ui.chip(chip(), tone));
            }
            if (status.equals("spawned")) {
                rows.add(Ui.row("Mobs left", Long.toString(left), Tone.NEUTRAL));
                if (typical >= 0) rows.add(Ui.row("Usually done at", "~" + duration(Math.round(typical)), Tone.NEUTRAL));
            }
            String title = Character.toUpperCase(status.charAt(0)) + status.substring(1);
            return Ui.card(Ui.header("Blood", Ui.value(title + " " + duration(elapsed), Tone.ACCENT)), rows);
        }
    }
}
