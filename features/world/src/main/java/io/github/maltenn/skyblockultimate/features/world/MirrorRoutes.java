package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.DancePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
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
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "world.mirror_routes", islands = {RiftTime.ISLAND})
public final class MirrorRoutes implements Feature {
    private static final String PREFIX = "world.mirror_routes.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Long> AHEAD = Setting.wholeNumber(PREFIX + "ahead", 3, 0, 10).main();
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", true);
    public static final Setting<Long> RADIUS = Setting.wholeNumber(PREFIX + "radius", 2, 1, 4);
    public static final Setting<Boolean> LEARN = Setting.toggle(PREFIX + "learn", true).more();
    public static final Setting<Boolean> BUNDLED = Setting.toggle(PREFIX + "bundled", true).more();
    public static final Setting<Boolean> OWN = Setting.toggle(PREFIX + "own", true).more();
    public static final Setting<Boolean> SHORTCUTS = Setting.toggle(PREFIX + "shortcuts", true).more();
    public static final Setting<String> RECORD = Setting.choice(PREFIX + "record", "off", "off",
            "lava_maze", "upside_down", "tubulator").more();
    public static final Setting<Boolean> HIDE_PLAYERS = Setting.toggle(PREFIX + "hide_players", true);
    static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");
    public static final Setting<String> COLOR_TARGET = Setting.color(PREFIX + "color_target", "FF5B8CFF");
    public static final Setting<String> COLOR_AHEAD = Setting.color(PREFIX + "color_ahead", "FF9AB8FF");

    static final ValueKey<String> ROOM = ValueKey.of("world.mirror_room", String.class);
    static final ValueKey<String> SOURCE = ValueKey.of("world.mirror_source", String.class);
    static final ValueKey<Long> STOP = ValueKey.of("world.mirror_stop", Long.class);
    static final ValueKey<Long> STOPS = ValueKey.of("world.mirror_stops", Long.class);
    static final ValueKey<Long> FALLS = ValueKey.of("world.mirror_falls", Long.class);
    static final ValueKey<Long> SECONDS = ValueKey.of("world.mirror_seconds", Long.class);
    static final ValueKey<Long> BEST_SECONDS = ValueKey.of("world.mirror_best_seconds", Long.class);
    static final ValueKey<Long> DONE_TOTAL = ValueKey.of("world.mirror_done_total", Long.class);
    static final ValueKey<Card> CARD = ValueKey.of("world.mirror_card", Card.class);
    static final Id START = Id.of("world.mirror_start");
    static final Id FALL = Id.of("world.mirror_fall");
    static final Id DONE = Id.of("world.mirror_done");
    static final Id LEARNED_EVENT = Id.of("world.mirror_learned");

    private static final double LEARN_REACH = 20, LEARN_STEP = 12;

    record Card(String room, long stop, long total, long falls, long seconds, long best, String status) {
        Element render() {
            var rows = new ArrayList<Element>();
            rows.add(Ui.row("Falls", Long.toString(falls)));
            rows.add(Ui.row("Run time", seconds + "s"));
            rows.add(Ui.row("Best time", best == 0 ? "none yet" : best + "s"));
            rows.add(Ui.meter(total == 0 ? 0 : (float) stop / total));
            if (!status.isEmpty()) rows.add(Ui.chip(status, Tone.ACCENT));
            if (stop == 0 && status.equals("Recording")) rows.add(Ui.hint("Start the run and your way is saved"));
            return Ui.card(Ui.header(room, Ui.value("Step " + stop + (total == 0 ? "" : "/" + total), Tone.NEUTRAL)), rows);
        }
    }

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Tracker tracker;
    private Triggers triggers;
    private Subscription sampling;
    private WorldShapes.Handle shapes;
    private ValuePublisher<String> room, source;
    private ValuePublisher<Long> stop, stops, falls, seconds, best, total;
    private ValuePublisher<Card> card;
    private final LandingDetector detector = new LandingDetector();
    private final EnumMap<MirrorRoom, MirrorWay> ways = new EnumMap<>(MirrorRoom.class);
    private MirrorBook learned;
    private MirrorShapes.Style style;
    private MirrorRun run;
    private MirrorWay way;
    private RouteWalker walker;
    private MirrorRoom recording, pending, completed;
    private Vec3 previous;
    private MirrorPoint reachedFrom;
    private int waitSamples;
    private long doneUntil;
    private boolean saving, fullRun;
    private RoomPlayers others;
    private Box place;

    @Override public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_mirror"));
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.ROUTE);
        room = context.own(values.publish(ROOM));
        source = context.own(values.publish(SOURCE));
        stop = context.own(values.publish(STOP));
        stops = context.own(values.publish(STOPS));
        falls = context.own(values.publish(FALLS));
        seconds = context.own(values.publish(SECONDS));
        best = context.own(values.publish(BEST_SECONDS));
        total = context.own(values.publish(DONE_TOTAL));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("world.mirror_routes").name("Mirrorverse parkours")
                .placement(Placement.screen(Anchor.TOP_CENTER, 0, 80)).show(Show.WHEN_ACTIVE)
                .activity(STOP, FALLS).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).map(Card::render).orElse(Element.EMPTY))
                .preview(CARD, new Card("Lava Maze", 4, 12, 1, 23, 45, "Learning")).build()));
        others = new RoomPlayers(context, HIDE_PLAYERS);
        context.own(this::leave);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), MirrorPatterns.LAVA, ignored -> fail(MirrorRoom.LAVA_MAZE)));
        context.own(chat.on(context.featureId(), MirrorPatterns.UPSIDE, ignored -> fail(MirrorRoom.UPSIDE_DOWN)));
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.AREA, SkyblockValues.SERVER,
                SkyblockValues.PROFILE_ID)) context.own(values.observe(key, ignored -> location()));
        for (var setting : List.of(HUD, AHEAD, LINE, RADIUS, COLOR_TARGET, COLOR_AHEAD, LEARN, SHORTCUTS))
            context.own(settings.onChange(setting, ignored -> configure()));
        for (var setting : List.of(LEARNED, BUNDLED, OWN))
            context.own(settings.onChange(setting, ignored -> {
                if (!saving) reload();
            }));
        context.own(settings.onChange(RECORD, ignored -> changeRecording()));
        configure();
        reload();
        location();
    }

    private void location() {
        leave();
        if (values.get(SkyblockValues.ISLAND).filter(RiftTime.ISLAND::equals).isEmpty()
                || values.get(SkyblockValues.AREA).filter(area -> context.service(SkyblockState.class)
                .compiled(DancePatterns.AREA).matcher(area).matches()).isEmpty()) return;
        recording = MirrorRoom.of(settings.get(RECORD)).orElse(null);
        sampling = context.scheduler().every(2, () -> {
            sample();
            hidePlayers();
        });
    }

    private void leave() {
        if (sampling != null) sampling.close();
        sampling = null;
        previous = null;
        completed = recording = null;
        clear();
    }

    /** Only while a run is on: around the whole route, or around you while the route is unknown. */
    private void hidePlayers() {
        if (run == null || previous == null) {
            others.leave();
            place = null;
            return;
        }
        if (way != null) {
            if (place == null) place = MirrorShapes.bounds(way.route());
        } else if (place == null || !place.grow(-LEARN_STEP).contains(previous)) {
            place = Box.around(previous, 0, 0).grow(LEARN_REACH);
        }
        others.enter(place);
    }

    private void clear() {
        others.leave();
        place = null;
        run = null;
        pending = null;
        way = null;
        walker = null;
        reachedFrom = null;
        doneUntil = 0;
        detector.reset();
        shapes.set(List.of());
        for (var value : List.of(room, source, stop, stops, falls, seconds, best, total, card)) value.clear();
    }

    private void reload() {
        learned = MirrorBook.parse(settings.get(LEARNED));
        findWays();
        if (recording == null) {
            completed = null;
            clear();
        }
    }

    private void findWays() {
        var bundled = settings.get(BUNDLED) ? MirrorCatalog.BUNDLED.book() : new MirrorBook();
        ways.clear();
        for (var key : MirrorRoom.values()) {
            boolean own = learned.size(key) > 0 && (settings.get(OWN) || bundled.size(key) == 0);
            var book = own ? learned : bundled;
            var layout = own ? MirrorCatalog.Layout.PLAIN : MirrorCatalog.BUNDLED.layout(key);
            book.route(key, style.target()).ifPresent(path -> ways.put(key, new MirrorWay(path, layout, own, book.key(key))));
        }
    }

    private void changeRecording() {
        if (sampling == null) return;
        var next = MirrorRoom.of(settings.get(RECORD)).orElse(null);
        if (next == null && recording != null && pending == null && run != null && run.size() >= 2) {
            save(true);
            completed = recording;
        }
        recording = next;
        clear();
    }

    private int color(Setting<String> key) {
        return ColorCode.of(settings.get(key), key);
    }

    /** The maze turns every one or two blocks with its lanes two apart, so there a step counts from half as far. */
    private double radius(MirrorRoom key) {
        return key == MirrorRoom.LAVA_MAZE ? settings.get(RADIUS) / 2.0 : settings.get(RADIUS);
    }

    private RouteWalker.Rules rules() {
        return new RouteWalker.Rules(radius(run.room()), false, 3, true, false, false);
    }

    private void configure() {
        style = new MirrorShapes.Style(color(COLOR_TARGET), color(COLOR_AHEAD),
                settings.get(AHEAD).intValue(), settings.get(LINE), settings.get(SHORTCUTS));
        if (walker != null) walker.configure(rules());
        draw();
        publish();
    }

    private void sample() {
        var feet = context.service(PlayerPosition.class).feet().orElse(null);
        if (feet == null) return;
        boolean jumped = previous != null && feet.distanceTo(previous) > 4;
        MirrorPoint block;
        try {
            block = MirrorPoint.under(feet);
        } catch (IllegalArgumentException outsideMap) {
            detector.reset();
            return;
        }
        previous = feet;
        long now = clock.millis();
        if (pending != null) {
            if (!jumped && --waitSamples > 0) return;
            run.restart(block, now);
            pending = null;
            fullRun = true;
            started();
            return;
        }
        if (doneUntil != 0) {
            // Reaching the final radius may precede actually landing on the last platform.
            // Wait for stable feet and an exit before considering a shorter replacement.
            if (fullRun && way.own() && settings.get(LEARN)) {
                if (run.clean(now, feet)) {
                    save(false);
                    fullRun = false;
                } else if (way.squared(feet, way.route().stops().getLast()) <= 4) {
                    detector.sample(feet, now).ifPresent(run::landing);
                }
            }
            if (now < doneUntil) return;
            clear();
        }
        if (run == null) {
            if (recording != null) {
                var first = detector.sample(feet, now);
                if (first.isPresent()) begin(recording, first.get(), now);
                else if (settings.get(HUD)) show(new Card(recording.label(), 0, 0, 0, 0, 0, "Recording"));
                return;
            }
            var nearby = find(feet);
            if (nearby == null) return;
            begin(nearby, block, now);
        }

        run.update(now);
        // Check the exit before a stable sample at the destination becomes another stop.
        if (recording == null && way == null && run.clean(now, feet)) {
            save(false);
            completed = run.room();
            clear();
            return;
        }
        if (recording != null || settings.get(LEARN)) detector.sample(feet, now).ifPresent(run::landing);
        if (walker != null && !block.equals(reachedFrom)) guide(feet, block, now, jumped);
        publish();
    }

    private MirrorRoom find(Vec3 feet) {
        MirrorRoom match = null;
        double closest = Double.POSITIVE_INFINITY;
        for (var entry : ways.entrySet()) {
            var key = entry.getKey();
            var stops = entry.getValue().route().stops();
            double start = entry.getValue().squared(feet, stops.getFirst());
            double distance = entry.getValue().nearest(feet);
            if (completed == key) {
                // Lingering at the finish cannot earn more completions.
                if (distance <= 36 && (start > 9 || start > distance)) continue;
                completed = null;
            }
            if (start <= 9 && start <= distance) return key;
            // Partway only from a platform itself: the next room starts three blocks from the maze's end.
            double reach = radius(key);
            if (distance <= reach * reach && distance < closest
                    && entry.getValue().squared(feet, stops.getLast()) > distance) {
                closest = distance;
                match = key;
            }
        }
        return match;
    }

    private void begin(MirrorRoom key, MirrorPoint block, long now) {
        run = new MirrorRun();
        run.start(key, block, now);
        way = recording == null ? ways.get(key) : null;
        fullRun = way == null || way.squared(previous, way.route().stops().getFirst()) <= 9;
        if (way != null) {
            keepOldBest();
            walker = new RouteWalker(way.route(), rules());
            walker.start(way.local(previous), !fullRun);
        }
        started();
    }

    private void started() {
        draw();
        publish();
        triggers.fire(START, Map.of("room", run.room().id(), "source", sourceName()));
    }

    private void fail(MirrorRoom key) {
        if (sampling == null || recording != null && recording != key) return;
        long now = clock.millis();
        long at = 0;
        if (run == null || run.room() != key || doneUntil != 0) {
            clear();
            run = new MirrorRun();
            run.awaitStart(key, now);
            way = recording == null ? ways.get(key) : null;
            keepOldBest();
        } else at = index();
        pending = key;
        waitSamples = 5;
        countFall(now, at);
    }

    private void countFall(long now, long at) {
        run.fall(now);
        detector.reset();
        reachedFrom = null;
        if (way != null) walker = new RouteWalker(way.route(), rules());
        tracker.add("falls." + run.room().id(), 1);
        draw();
        publish();
        triggers.fire(FALL, Map.of("room", run.room().id(), "stop", at, "falls", run.falls()));
    }

    private void guide(Vec3 feet, MirrorPoint block, long now, boolean jumped) {
        int before = walker.target();
        if (run.room() == MirrorRoom.TUBULATOR && jumped && before > 1
                && way.squared(feet, way.route().stops().getFirst()) <= 9) {
            silentReturn(feet, now, before);
            return;
        }
        var at = way.local(feet);
        var outcome = walker.sample(at, now);
        if (outcome == RouteWalker.Outcome.NONE) outcome = walker.resync(at, now);
        if (outcome == RouteWalker.Outcome.NONE) {
            if (way.nearest(feet) > 100) clear();
            return;
        }
        if (outcome == RouteWalker.Outcome.RESYNCED && walker.behind() == 0 && before > 1
                && run.room() == MirrorRoom.TUBULATOR) {
            silentReturn(feet, now, before);
            return;
        }
        // Adjacent floor blocks can share a radius. Standing still must not walk the route.
        reachedFrom = block;
        if (walker.finished()) {
            doneUntil = now + 5000;
            completed = run.room();
            String id = completed.id();
            tracker.add("done." + id, 1);
            long millis = Math.max(1, run.update(now));
            if (fullRun && (bestMillis() == 0 || millis < bestMillis())) tracker.replace(bestKey(), millis);
            publish();
            triggers.fire(DONE, Map.of("room", id, "seconds", run.seconds(), "falls", run.falls(),
                    "best", bestMillis() / 1000));
        }
        draw();
    }

    private void silentReturn(Vec3 feet, long now, int before) {
        countFall(now, before + 1L);
        run.restart(MirrorPoint.under(feet), now);
        fullRun = true;
        started();
    }

    private void save(boolean manual) {
        var key = run.room();
        keepOldBest();
        if (manual) learned.record(key, run.points());
        else {
            if (!settings.get(LEARN) || !fullRun || run.size() < MirrorRun.MIN
                    || way != null && run.size() >= way.route().stops().size()) return;
            var points = run.points();
            if (way != null && (!points.getFirst().center().equals(way.route().stops().getFirst().waypoint().center())
                    || !points.getLast().center().equals(way.route().stops().getLast().waypoint().center()))) return;
            learned.put(key, points);
        }
        String text = learned.encode();
        saving = true;
        try {
            if (!text.equals(settings.get(LEARNED))) settings.set(LEARNED, text);
            // Recording a way is asking to use it.
            if (manual && !settings.get(OWN)) settings.set(OWN, true);
        } finally {
            saving = false;
        }
        findWays();
        triggers.fire(LEARNED_EVENT, Map.of("room", key.id(), "stops", (long) run.size(),
                "how", manual ? "record" : "run"));
    }

    private String sourceName() {
        if (recording != null) return "recording";
        if (way == null) return "none";
        return way.own() ? "learned" : "bundled";
    }

    /** A time belongs to the way it was run on: another way starts without one. */
    private String bestKey() { return "best_ms." + run.room().id() + "." + way.key(); }

    private long bestMillis() { return way == null ? 0 : (long) tracker.total(bestKey()); }

    /** Bests from before ways had their own were all run on the player's own way. */
    private void keepOldBest() {
        String old = "best_ms." + run.room().id();
        double millis = tracker.total(old);
        if (millis <= 0 || learned.size(run.room()) == 0) return;
        String key = old + "." + learned.key(run.room());
        if (tracker.total(key) == 0) tracker.replace(key, millis);
        tracker.replace(old, 0);
    }

    private long index() {
        if (walker == null) return run.size();
        return walker.finished() ? way.route().stops().size() : walker.target() + 1;
    }

    private void draw() {
        if (walker == null) return;
        shapes.set(pending == null ? MirrorShapes.active(way, walker, style) : MirrorShapes.start(way, style));
    }

    private void show(Card view) {
        if (values.get(CARD).filter(view::equals).isEmpty()) card.set(view);
    }

    private void publish() {
        if (!settings.get(HUD)) card.clear();
        if (run == null) return;
        long count = way == null ? 0 : way.route().stops().size();
        long record = bestMillis() / 1000;
        room.set(run.room().id());
        source.set(sourceName());
        stop.set(index());
        stops.set(count);
        falls.set(run.falls());
        seconds.set(run.seconds());
        best.set(record);
        long done = 0;
        for (var key : MirrorRoom.values()) done += (long) tracker.total("done." + key.id());
        total.set(done);
        String status = doneUntil != 0 ? "Done" : recording != null ? "Recording"
                : settings.get(LEARN) && way == null ? "Learning" : "";
        if (settings.get(HUD)) show(new Card(run.room().label(), index(), count, run.falls(),
                run.seconds(), record, status));
    }
}
