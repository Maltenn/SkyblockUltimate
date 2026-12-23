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
    public static final Setting<String> COLOR_TARGET = Setting.text(PREFIX + "color_target", "FF66FF99");
    public static final Setting<String> COLOR_AHEAD = Setting.text(PREFIX + "color_ahead", "FFFFD166");

    public static final Setting<Boolean> HIDE_PLAYERS = Setting.toggle(PREFIX + "hide_players", true);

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
    private String race, group, historyKey;
    private boolean gunther;
    private RoomPlayers others;
    private RaceBook book;
    private RaceRecorder recorder;
    private DescentLayers layers;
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
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER, SkyblockValues.PROFILE_ID))
            context.own(values.observe(key, ignored -> reset()));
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
            start("Gunther", 0, false);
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
            // MenuItem names are already colour-stripped. SkyHanni DeepCavernsGuide.kt.
            if (caverns() && menu.type().equals("lift") && !menu.items().isEmpty()
                    && menu.item(DescentLayers.NAMES.getLast()).isEmpty()) lift();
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
            start(next, time, false);
            triggers.fire(STARTED, Map.of("race", race, "route", route != null, "partial", book.partial()));
        } else {
            if (waiting != null) waiting.close();
            waiting = null;
            timer = time;
            barAt = clock.millis();
            lastFeet = feet();
        }
        publish();
    }

    private void waitForEnd() {
        if (!active() || waiting != null) return;
        missingAt = clock.millis();
        waiting = context.scheduler().every(20, this::checkEnd);
        checkEnd();
    }

    private void checkEnd() {
        if (!active()) return;
        if (clock.millis() - missingAt < 10000 && hasCancelItem()) return;
        finish(book.finished(timer, lastFeet, route, walker != null && walker.finished(), settings.get(FINISH_RADIUS)));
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
        if (caverns() && book == null && settings.get(DESCENT).equals("auto") && atTop()) start("Deep Caverns", 0, true);
    }

    private boolean atTop() {
        return values.get(SkyblockValues.AREA).orElse("").equals(DescentLayers.NAMES.getFirst());
    }

    private void updateLayer() {
        if (!caverns()) return;
        if (book == null && settings.get(DESCENT).equals("always") && atTop()) start("Deep Caverns", 0, true);
        if (!active() || layers == null || !layers.update(values.get(SkyblockValues.AREA).orElse(""))) return;
        layerAt = clock.millis();
        if (layers.index() == 0) reset();
        else if (layers.bottom()) {
            timer = elapsed();
            lastFeet = feet();
            finish(true);
        } else publish();
    }

    static String group(String name) {
        String result = "Race " + name;
        while (result.length() > 28) {
            int cut = result.lastIndexOf(' ');
            result = result.substring(0, cut > 4 ? cut : 28);
        }
        return result;
    }

    private void start(String next, long time, boolean descent) {
        reset();
        race = next;
        gunther = westVillage();
        historyKey = gunther ? "the_rift." + race : race;
        runs.merge(historyKey, 1, Integer::sum);
        group = descent ? "Deep Caverns Descent" : group(next);
        if (descent) layers = new DescentLayers();
        timer = time;
        layerAt = barAt = clock.millis();
        lastFeet = feet();
        book = RaceBook.start(time, lastFeet, RaceBook.Best.NONE);
        recorder = new RaceRecorder();
        recorder.sample(lastFeet, timer, settings.get(SPACING));
        recording = context.scheduler().every(5, this::record);
        reload();
    }

    private long elapsed() { return timer + Math.max(0, clock.millis() - barAt); }

    private void record() {
        if (!active() || waiting != null) return;
        if (layers != null && clock.millis() - layerAt >= 1800000) {
            reset();
            return;
        }
        if (!book.partial() && (settings.get(LEARN) || force()))
            recorder.sample(feet(), elapsed(), settings.get(SPACING));
        if (gunther && walker == null) follow(feet());
        if (layers != null || gunther) publish();
    }

    private boolean force() { return layers == null && settings.get(RECORD).equals("next_run"); }

    private String island() { return gunther ? "the_rift" : layers == null ? "dungeon_hub" : "deep_caverns"; }

    private RouteBook.Route find() {
        return RouteBook.find(RouteBook.from(waypoints.savedOn(island())), group).orElse(null);
    }

    private RouteWalker.Rules rules() {
        return new RouteWalker.Rules(settings.get(RADIUS), false, 3, true, false, false);
    }

    private void reload() {
        var next = find();
        if (source != null && Objects.equals(next, route)) return;
        if (sampling != null) sampling.close();
        route = next;
        book.routeChanged(history.read(historyKey, route));
        source = route != null && Objects.equals(learned.get(historyKey), route.hashCode()) ? "learned" : "imported";
        walker = route == null ? null : new RouteWalker(route, rules());
        sampling = walker == null ? null : context.scheduler().every(2, this::sample);
        draw();
        publish();
    }

    private void sample() {
        if (!active() || waiting != null || walker.finished()) return;
        Vec3 feet = feet();
        if (feet == null) return;
        long now = clock.millis();
        var outcome = walker.sample(feet, now);
        if (outcome == RouteWalker.Outcome.NONE && ++samples % 5 == 0) outcome = walker.resync(feet, now);
        if (outcome == RouteWalker.Outcome.NONE) return;
        book.split(walker.behind(), elapsed());
        draw();
        publish();
    }

    private int color(Setting<String> setting) {
        String hex = settings.get(setting).strip();
        if (hex.startsWith("#")) hex = hex.substring(1);
        if (!hex.matches("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) hex = setting.defaultValue();
        return Integer.parseUnsignedInt(hex.length() == 6 ? "FF" + hex : hex, 16);
    }

    private void follow(Vec3 center) {
        if (center == null) others.leave();
        else others.follow(Box.around(center.add(0, -3, 0), 8, 6));
    }

    private void draw() {
        if (gunther && active()) {
            follow(walker == null || walker.finished() ? feet() : route.stops().get(walker.target()).waypoint().center());
        }
        if (!active() || walker == null || !settings.get(GUIDE)) {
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
        var result = complete ? book.finish(timer, route, points, settings.get(FINISH_RADIUS),
                settings.get(LEARN), force()) : book.cancel(timer);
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
        if (result.best() || result.learn()) history.save(historyKey, updated);
        book.saved(updated);
        publish();
        String line;
        if (layers != null) {
            triggers.fire(DONE, Map.of("seconds", timer / 1000, "best", result.best()));
            line = "Deep Caverns · bottom reached";
        } else {
            triggers.fire(FINISHED, Map.of("race", race, "millis", timer, "best", result.best(), "delta", result.delta()));
            line = race + " · " + RaceCard.exact(timer) + " · " + (result.best() ? "new best"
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
            learned.put(historyKey, route.hashCode());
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
        int count = route == null ? 0 : route.stops().size();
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
            layer.set((long) layers.index() + 1);
            area.set(layers.area());
        }
        if (!settings.get(HUD)) card.clear();
        else card.set(new RaceCard(race, time, target, count, pb, book.delta(),
                layers == null ? 0 : layers.index() + 1, layers == null ? "" : layers.area(),
                layers == null ? "" : layers.next(), expiry == null && !book.partial()
                        && (force() || count == 0 && settings.get(LEARN)),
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
