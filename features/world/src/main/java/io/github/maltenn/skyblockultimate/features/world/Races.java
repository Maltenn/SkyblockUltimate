package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.RiftRacePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Display-only race timing and guidance over the player's saved waypoint groups. */
@RegisterFeature(id = "world.races", islands = {"dungeon_hub", "deep_caverns", "mining_2", "rift", "the_rift"})
public final class Races implements Feature {
    private static final String PREFIX = "world.races.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> GUIDE = Setting.toggle(PREFIX + "guide", true);
    public static final Setting<Long> AHEAD = Setting.wholeNumber(PREFIX + "ahead", 3, 0, 10).main();
    public static final Setting<Long> RADIUS = Setting.wholeNumber(PREFIX + "radius", 3, 1, 8);
    public static final Setting<Long> FINISH_RADIUS = Setting.wholeNumber(PREFIX + "finish_radius", 6, 2, 16);
    public static final Setting<Long> SPACING = Setting.wholeNumber(PREFIX + "spacing", 6, 2, 16);
    public static final Setting<Boolean> LEARN = Setting.toggle(PREFIX + "learn", true).more();
    public static final Setting<String> RECORD = Setting.choice(PREFIX + "record", "off", "off", "next_run").more();
    public static final Setting<Boolean> RESULT_LINE = Setting.toggle(PREFIX + "result_line", true);
    public static final Setting<String> DESCENT = Setting.choice(PREFIX + "descent", "auto", "auto", "always", "off").more();
    public static final Setting<String> COLOR_TARGET = Setting.color(PREFIX + "color_target", "FF66FF99");
    public static final Setting<String> COLOR_AHEAD = Setting.color(PREFIX + "color_ahead", "FFFFD166");

    public static final Setting<Boolean> HIDE_PLAYERS = Setting.toggle(PREFIX + "hide_players", true);

    /** Without a new stop or layer for this long, the player has other plans down here. */
    private static final long IDLE_MILLIS = 300_000;
    /** More than anyone falls or runs between two samples: a lift or a warp. */
    private static final int LIFTED = 20;

    static final ValueKey<String> NAME = ValueKey.of("world.race_name", String.class);
    static final ValueKey<Long> MILLIS = ValueKey.of("world.race_millis", Long.class);
    static final ValueKey<Long> STOP = ValueKey.of("world.race_stop", Long.class);
    static final ValueKey<Long> STOPS = ValueKey.of("world.race_stops", Long.class);
    static final ValueKey<Long> DELTA = ValueKey.of("world.race_delta_millis", Long.class);
    static final ValueKey<Long> BEST = ValueKey.of("world.race_best_millis", Long.class);
    static final ValueKey<Long> LAYER = ValueKey.of("world.descent_layer", Long.class);
    static final ValueKey<String> AREA = ValueKey.of("world.descent_area", String.class);
    static final Id STARTED = Id.of("world.race_started");
    static final Id FINISHED = Id.of("world.race_finished");
    static final Id ENDED = Id.of("world.race_ended");
    static final Id LEARNED = Id.of("world.race_learned");
    static final Id DONE = Id.of("world.descent_done");

    private FeatureContext context;
    private Values values;
    private Settings settings;
    private Waypoints waypoints;
    private WorldShapes.Handle shapes;
    private InstantSource clock;
    private Triggers triggers;
    private RaceHistory history;
    private ValuePublisher<String> name, area;
    private ValuePublisher<Long> millis, stop, stops, delta, best, layer;
    private ValuePublisher<RaceCard> card;
    /** Attempts and routes written since the game started. */
    private static final class Session {
        private final Map<String, Integer> runs = new HashMap<>(), learned = new HashMap<>();
    }
    private static final AcrossWarps<Session> SESSIONS = new AcrossWarps<>(Session::new);
    private Map<String, Integer> runs, learned;

    private Subscription sampling, recording, waiting, expiry;
    private String profile, race, group, historyKey;
    private boolean gunther;
    private RoomPlayers others;
    private RaceBook book;
    private RaceRecorder recorder;
    private DescentLayers layers;
    private List<DescentWay> ways = List.of();
    private DescentWay way;
    /** Began below the top or took a lift: the time says nothing. */
    private boolean joined;
    private boolean lifted;
    /** Past the end of a built-in route with the timer still running: a race with the way back. */
    private boolean returning;
    /** The player's own route of a race we have one way out for leads back to the start: another category, another best. */
    private boolean roundTrip;
    private Vec3 sampled;
    private RouteBook.Route route;
    private RouteWalker walker;
    private Vec3 lastFeet;
    private long timer, barAt, layerAt, missingAt;
    private int samples;
    private boolean saving;
    private String source;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        runs = SESSIONS.of(values).runs;
        learned = SESSIONS.of(values).learned;
        settings = context.service(Settings.class);
        waypoints = context.service(Waypoints.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0x66FF99, Tone.SUCCESS);
        shapes.meaning(0xFFD166, Tone.WARNING);
        shapes.category(MarkerLook.RACE);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        history = new RaceHistory(context.service(Trackers.class).tracker(Id.of("world_races")));
        name = context.own(values.publish(NAME));
        millis = context.own(values.publish(MILLIS));
        stop = context.own(values.publish(STOP));
        stops = context.own(values.publish(STOPS));
        delta = context.own(values.publish(DELTA));
        best = context.own(values.publish(BEST));
        layer = context.own(values.publish(LAYER));
        area = context.own(values.publish(AREA));
        card = context.own(values.publish(RaceCard.KEY));
        context.own(context.service(Hud.class).add(RaceCard.widget()));
        others = new RoomPlayers(context, HIDE_PLAYERS);
        context.own(this::reset);
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER))
            context.own(values.observe(key, ignored -> reset()));
        profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> profile(id.orElse(""))));
        context.own(values.observe(SkyblockValues.RACE, value -> {
            if (!hub() || book == null) return;
            if (value.isEmpty()) waitForEnd();
            else if (!value.get().equals(race)) reset();
        }));
        context.own(values.observe(SkyblockValues.RACE_MILLIS, value -> value.ifPresent(this::bar)));
        context.own(values.observe(SkyblockValues.AREA, ignored -> {
            if (gunther && !westVillage()) reset();
            else updateLayer();
        }));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), RiftRacePatterns.START, ignored -> {
            if (!westVillage()) return;
            start("Gunther", 0, null);
            triggers.fire(STARTED, Map.of("race", race, "route", route != null, "partial", false));
        }));
        context.own(chat.on(context.featureId(), RiftRacePatterns.FINISH, this::riftFinish));
        context.own(chat.on(context.featureId(), RiftRacePatterns.CANCEL, ignored -> {
            if (gunther && active()) {
                timer = elapsed();
                finish(false);
            }
        }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), RacePatterns.LOCKED,
                ignored -> lift()));
        // Opening sends an empty snapshot first. Only inspect populated contents.
        context.on(MenuChanged.class, event -> event.menu().ifPresent(menu -> {
            // MenuItem names are already colour-stripped. SkyHanni DeepCavernsGuide.kt reads a missing last layer as
            // locked. One layer by name must be there: since 0.28 the Lift Operator has a chapter menu too.
            if (caverns() && menu.type().equals("lift") && menu.item(DescentLayers.NAMES.getLast()).isEmpty()
                    && DescentLayers.NAMES.stream().anyMatch(layer -> menu.item(layer).isPresent())) lift();
        }));
        context.own(waypoints.onChange(() -> {
            if (active() && !saving) reload();
        }));
        context.own(settings.onChange(DESCENT, mode -> {
            if (layers != null && mode.equals("off")) reset();
            else updateLayer();
        }));
        for (var key : List.of(GUIDE, AHEAD, COLOR_TARGET, COLOR_AHEAD, RADIUS))
            context.own(settings.onChange(key, ignored -> {
                if (walker != null) walker.configure(rules());
                draw();
            }));
        for (var key : List.of(HUD, LEARN, RECORD))
            context.own(settings.onChange(key, ignored -> publish()));
        // Wait for fresh timer evidence. The previous island's bar can survive a lobby transfer.
        updateLayer();
    }

    /** After a warp the id comes later than the area, so a run may be on already: it goes on, with this profile's best. */
    private void profile(String id) {
        boolean arrived = profile.isEmpty();
        profile = id;
        if (!arrived) reset();
        else if (active()) {
            var best = history.read(bestKey(), route);
            if (best.equals(book.previous())) return;
            book.routeChanged(best);
            publish();
        }
    }

    private boolean westVillage() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("the_rift")
                && values.get(SkyblockValues.AREA).filter(area ->
                        RiftRacePatterns.AREA.compiled().matcher(area).matches()).isPresent();
    }

    private void riftFinish(TextMatch match) {
        if (!gunther || !active()) return;
        // Both finishes carry server time. A PERSONAL BEST improves the local record
        // by the same minimum-time rule, never by overwriting a faster saved run.
        long exact = match.number("minutes") * 60000 + match.number("seconds") * 1000
                + Long.parseLong((match.group("fraction") + "00").substring(0, 3));
        if (exact == 0) return;
        timer = exact;
        lastFeet = feet();
        finish(true);
    }

    private boolean hub() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("dungeon_hub");
    }

    private boolean caverns() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("deep_caverns");
    }

    private boolean active() {
        return book != null && expiry == null && (gunther || (layers == null ? hub() : caverns()));
    }

    private Vec3 feet() { return context.service(PlayerPosition.class).feet().orElse(null); }

    private void bar(long time) {
        if (!hub()) return;
        String next = values.get(SkyblockValues.RACE).orElse(null);
        if (next == null) return;
        if (!active() || !next.equals(race) || time < timer) {
            start(next, time, null);
            triggers.fire(STARTED, Map.of("race", race, "route", route != null, "partial", book.partial()));
        } else {
            if (waiting != null) waiting.close();
            waiting = null;
            timer = time;
            barAt = clock.millis();
            lastFeet = feet();
            if (!returning && builtIn() && walker.finished() && !near(lastFeet, route.stops().getLast())) turnBack();
        }
        publish();
    }

    private boolean near(Vec3 feet, RouteBook.Stop stop) {
        long radius = settings.get(FINISH_RADIUS);
        return feet != null && RouteWalker.squared(feet, stop.waypoint(), false) <= radius * radius;
    }

    /** No text names the category. There is no data for the way back, and its time is no match for the way out alone. */
    private void turnBack() {
        returning = true;
        book.routeChanged(history.read(bestKey(), null));
        draw();
    }

    private String bestKey() { return returning || roundTrip ? historyKey + " return" : historyKey; }

    private void waitForEnd() {
        if (!active() || waiting != null) return;
        missingAt = clock.millis();
        waiting = context.scheduler().every(20, this::checkEnd);
        checkEnd();
    }

    private void checkEnd() {
        if (!active()) return;
        if (clock.millis() - missingAt < 10000 && hasCancelItem()) return;
        finish(returning ? near(lastFeet, route.stops().getFirst()) : book.finished(timer, lastFeet, route, walker != null && walker.finished(), settings.get(FINISH_RADIUS)));
    }

    private boolean hasCancelItem() {
        InventoryQuery inventory;
        try {
            inventory = context.service(InventoryQuery.class);
        } catch (IllegalStateException unavailable) {
            return false;
        }
        return inventory.contains(item -> item.id().equals("CANCEL_RACE_ITEM"));
    }

    private void lift() {
        if (!caverns() || book != null || !settings.get(DESCENT).equals("auto")) return;
        int at = DescentLayers.NAMES.indexOf(values.get(SkyblockValues.AREA).orElse(""));
        Vec3 feet = feet();
        // A lift may stand in a small area inside its layer.
        if (at < 0 && feet != null && !DescentWay.BUNDLED.isEmpty()) {
            var join = DescentWay.join(DescentWay.BUNDLED, feet, 0);
            at = join.way().layer(join.stop()) - 1;
        }
        if (at >= 0 && at < DescentLayers.NAMES.size() - 1) descend(at);
    }

    private void descend(int layer) {
        var descent = new DescentLayers();
        descent.update(DescentLayers.NAMES.get(layer));
        start("Deep Caverns", 0, descent);
    }

    private boolean atTop() {
        return values.get(SkyblockValues.AREA).orElse("").equals(DescentLayers.NAMES.getFirst());
    }

    private void updateLayer() {
        if (!caverns()) return;
        if (book == null && settings.get(DESCENT).equals("always") && atTop()) descend(0);
        if (!active() || layers == null || !layers.update(values.get(SkyblockValues.AREA).orElse(""))) return;
        layerAt = clock.millis();
        // One step back over the border is not giving up, a lift or a warp to the top is.
        if (layers.index() == 0 && (lifted || walker == null)) reset();
        else if (layers.bottom() && walker == null) arrive();
        else {
            if (walker != null && way.layer(walker.target()) != 0
                    && way.layer(walker.target()) != layers.number()) aim();
            publish();
        }
    }

    private void arrive() {
        timer = elapsed();
        lastFeet = feet();
        finish(true);
    }

    static String group(String name) {
        String result = "Race " + name;
        while (result.length() > 28) {
            int cut = result.lastIndexOf(' ');
            result = result.substring(0, cut > 4 ? cut : 28);
        }
        return result;
    }

    private void start(String next, long time, DescentLayers descent) {
        reset();
        race = next;
        gunther = westVillage();
        // Times from the map before patch 0.28 were saved under the plain name.
        historyKey = gunther ? "the_rift." + race : descent != null ? "deep_caverns." + race : race;
        runs.merge(historyKey, 1, Integer::sum);
        group = descent != null ? DescentWay.NAME : group(next);
        layers = descent;
        joined = descent != null && descent.index() > 0;
        timer = time;
        layerAt = barAt = clock.millis();
        lastFeet = feet();
        book = RaceBook.start(time, lastFeet, RaceBook.Best.NONE);
        recorder = new RaceRecorder();
        recorder.sample(lastFeet, timer, settings.get(SPACING));
        recording = context.scheduler().every(5, this::record);
        moveOld();
        reload();
    }

    private long elapsed() { return timer + Math.max(0, clock.millis() - barAt); }

    private void record() {
        if (!active() || waiting != null) return;
        if (layers != null && clock.millis() - layerAt >= IDLE_MILLIS) {
            reset();
            return;
        }
        if (!book.partial() && (settings.get(LEARN) || force()))
            recorder.sample(feet(), elapsed(), settings.get(SPACING));
        if (gunther && walker == null) follow(feet());
        if (layers != null || gunther) publish();
    }

    private boolean force() { return !joined && settings.get(RECORD).equals("next_run"); }

    /** The live name, under which /sbu waypoint adds, lists and removes points. */
    private String island() { return values.get(SkyblockValues.ISLAND).orElseGet(this::oldIsland); }

    private String oldIsland() { return gunther ? "the_rift" : layers == null ? "dungeon_hub" : "deep_caverns"; }

    /** Saves and shares from before 2026-12-24 have these groups under our own island id. */
    private void moveOld() {
        String from = oldIsland(), to = island();
        if (from.equals(to)) return;
        String key = group.toLowerCase(Locale.ROOT);
        var old = waypoints.savedOn(from).stream()
                .filter(w -> RouteBook.parse(w.name()).filter(p -> p.key().equals(key)).isPresent()).toList();
        if (old.isEmpty()) return;
        saving = true;
        try {
            // A group under the live name is newer. A name taken there keeps the old group where it is.
            if (find() == null && !waypoints.append(to, old)) return;
            old.forEach(w -> waypoints.remove(from, w.name()));
        } finally {
            saving = false;
        }
    }

    private RouteBook.Route find() {
        return RouteBook.find(RouteBook.from(waypoints.savedOn(island())), group).orElse(null);
    }

    private RouteWalker.Rules rules() {
        // The mushroom's course ends in a spiral: two stops further is overhead. A larger skip waits for the slow check.
        int catchUp = layers == null && builtIn() ? 1 : 3;
        return new RouteWalker.Rules(settings.get(RADIUS), false, catchUp, true, false, false);
    }

    private void reload() {
        if (layers == null) {
            var own = find();
            use(own != null || gunther ? own : RaceWays.of(race), 0);
            return;
        }
        var next = DescentWay.of(find());
        if (source != null && next.equals(ways)) return;
        ways = next;
        aim();
    }

    /** Down here the way starts where the player is. */
    private void aim() {
        Vec3 feet = feet();
        if (ways.isEmpty()) {
            use(null, 0);
            return;
        }
        var join = feet == null ? new DescentWay.Join(ways.getFirst(), 0) : DescentWay.join(ways, feet, layers.number());
        way = join.way();
        use(way.route(), join.stop());
        if (walker.target() == join.stop()) return;
        walker.aim(join.stop());
        draw();
        publish();
    }

    private void use(RouteBook.Route next, int from) {
        if (source != null && Objects.equals(next, route)) return;
        if (sampling != null) sampling.close();
        route = next;
        returning = false;
        // A best that was saved with this very route stays where it is.
        roundTrip = layers == null && route != null && !builtIn() && RaceWays.of(race) != null
                && near(route.stops().getFirst().waypoint().center(), route.stops().getLast())
                && history.read(historyKey, route).version() != route.version();
        book.routeChanged(history.read(bestKey(), route));
        source = route != null && Objects.equals(learned.get(historyKey), route.version()) ? "learned"
                : builtIn() ? "built in" : "imported";
        walker = route == null ? null : new RouteWalker(route, rules());
        if (from > 0) walker.aim(from);
        sampling = walker == null ? null : context.scheduler().every(2, this::sample);
        draw();
        publish();
    }

    private boolean builtIn() {
        return way != null ? DescentWay.BUNDLED.contains(way) : route != null && RaceWays.BUNDLED.containsValue(route);
    }

    private void sample() {
        if (!active() || waiting != null || walker.finished()) return;
        Vec3 feet = feet();
        if (feet == null) return;
        long now = clock.millis();
        if (layers != null) {
            if (sampled != null && sampled.distanceTo(feet) > LIFTED) lifted = joined = true;
            sampled = feet;
        }
        // However much was skipped, being at the end of a built-in race is its end: the way back must not lead there again.
        if (layers == null && builtIn()
                && RouteWalker.squared(feet, route.stops().getLast().waypoint(), false) <= settings.get(RADIUS) * settings.get(RADIUS))
            walker.aim(route.stops().size() - 1);
        var outcome = walker.sample(feet, now);
        if (outcome == RouteWalker.Outcome.NONE && ++samples % 5 == 0 && (layers != null || !walker.atLast(feet))) {
            outcome = walker.resync(feet, now);
            // Fell past the next stop: go on from here instead of climbing back to it.
            if (outcome == RouteWalker.Outcome.NONE && layers != null
                    && route.stops().get(walker.target()).waypoint().y() + 1 - feet.y() > 4) aim();
        }
        if (outcome == RouteWalker.Outcome.NONE) return;
        if (!joined) book.split(walker.behind(), elapsed());
        if (layers != null) {
            layerAt = now;
            if (walker.finished()) {
                arrive();
                return;
            }
        }
        draw();
        publish();
    }

    private int color(Setting<String> setting) {
        return ColorCode.of(settings.get(setting), setting);
    }

    private void follow(Vec3 center) {
        if (center == null) others.leave();
        else others.follow(Box.around(center.add(0, -3, 0), 8, 6));
    }

    private void draw() {
        if (gunther && active()) {
            follow(walker == null || walker.finished() ? feet() : route.stops().get(walker.target()).waypoint().center());
        }
        // The timer says when a race is over, not the last stop.
        if (!active() || walker == null || walker.finished() || !settings.get(GUIDE)) {
            shapes.set(List.of());
            return;
        }
        int target = color(COLOR_TARGET);
        shapes.set(RouteShapes.active(route, walker, new RouteShapes.Style(target, color(COLOR_AHEAD), target,
                settings.get(AHEAD).intValue(), false, true, true, false, false, false)));
    }

    private void finish(boolean complete) {
        recorder.sample(lastFeet, timer, settings.get(SPACING));
        var points = recorder.points();
        // A built-in way is better than one run with detours or skips: only an asked-for recording replaces it.
        var result = !complete ? book.cancel(timer)
                : joined ? new RaceBook.Result(true, timer, false, 0, false)
                : book.finish(timer, route, points, settings.get(FINISH_RADIUS), settings.get(LEARN) && !builtIn(), force());
        if (!result.finished()) {
            triggers.fire(ENDED, Map.of("race", race, "millis", timer));
            reset();
            return;
        }
        stopTasks();
        others.leave();
        expiry = context.scheduler().after(100, this::reset);
        shapes.set(List.of());
        if (result.learn()) save(points);
        var updated = book.resultBest(result, route, points);
        if (result.best() || result.learn()) history.save(bestKey(), updated);
        book.saved(updated);
        publish();
        String line;
        if (layers != null) {
            triggers.fire(DONE, Map.of("seconds", timer / 1000, "best", result.best()));
            line = "Deep Caverns · bottom reached";
        } else {
            triggers.fire(FINISHED, Map.of("race", race, "millis", timer, "best", result.best(), "delta", result.delta()));
            line = race + (returning || roundTrip ? " and back · " : " · ") + RaceCard.exact(timer) + " · " + (result.best() ? "new best"
                    : "+" + result.delta() / 1000 + "." + RaceCard.fraction(result.delta()));
        }
        if (settings.get(RESULT_LINE)) context.service(Alerts.class).line(line, 3);
    }

    private void save(List<RaceRecorder.Point> points) {
        saving = true;
        try {
            String key = group.toLowerCase(Locale.ROOT);
            for (var old : List.copyOf(waypoints.savedOn(island())))
                if (RouteBook.parse(old.name()).filter(p -> p.key().equals(key)).isPresent())
                    waypoints.remove(island(), old.name());
            int number = 0;
            int color = color(COLOR_TARGET);
            for (var point : points) {
                var block = point.block();
                waypoints.put(island(), new Waypoint(group + " " + ++number, block.x(), block.y(), block.z(), color));
            }
            route = find();
            learned.put(historyKey, route.version());
            source = "learned";
            walker = null;
        } finally {
            saving = false;
        }
        triggers.fire(LEARNED, Map.of("race", race, "stops", points.size(), "how", force() ? "record" : "run"));
        if (force()) settings.set(RECORD, "off");
    }

    private void publish() {
        if (book == null) return;
        long time = expiry == null && (gunther || layers != null) ? elapsed() : timer;
        name.set(race);
        millis.set(time);
        int count = route == null || returning ? 0 : route.stops().size();
        int target = walker == null || walker.finished() ? count : walker.target() + 1;
        if (count == 0) {
            stop.clear();
            stops.clear();
        } else {
            stop.set((long) target);
            stops.set((long) count);
        }
        long pb = book.previous().millis();
        if (pb > 0) best.set(pb);
        else best.clear();
        if (book.delta() == null) delta.clear();
        else delta.set(book.delta());
        if (layers != null) {
            layer.set((long) layers.number());
            area.set(layers.area());
        }
        if (!settings.get(HUD)) card.clear();
        else card.set(new RaceCard(race, time, target, count, pb, book.delta(),
                layers == null ? 0 : layers.number(), layers == null ? "" : layers.area(),
                layers == null ? "" : layers.next(), expiry == null && !book.partial()
                        && (force() || route == null && settings.get(LEARN)),
                runs.get(historyKey), book.previous().splits().size(), source));
    }

    private void stopTasks() {
        if (recording != null) recording.close();
        if (sampling != null) sampling.close();
        if (waiting != null) waiting.close();
        recording = sampling = waiting = null;
    }

    private void reset() {
        stopTasks();
        if (expiry != null) expiry.close();
        expiry = null;
        others.leave();
        gunther = false;
        book = null;
        recorder = null;
        walker = null;
        layers = null;
        ways = List.of();
        way = null;
        joined = lifted = returning = roundTrip = false;
        sampled = null;
        route = null;
        source = null;
        shapes.set(List.of());
        name.clear();
        millis.clear();
        stop.clear();
        stops.clear();
        best.clear();
        delta.clear();
        layer.clear();
        area.clear();
        card.clear();
    }
}
