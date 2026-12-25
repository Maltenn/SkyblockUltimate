package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.RouteBook.Route;
import io.github.maltenn.skyblockultimate.features.world.RouteWalker.Outcome;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Local guidance over the player's own saved places. */
@RegisterFeature(id = "world.ordered_route")
public final class OrderedRoute implements Feature {
    private static final String PREFIX = "world.ordered_route.";
    public static final Setting<String> ROUTE = Setting.text(PREFIX + "route", "").main();
    public static final Setting<String> START = Setting.choice(PREFIX + "start", "nearest", "nearest", "first");
    public static final Setting<Long> RADIUS = Setting.wholeNumber(PREFIX + "radius", 3, 1, 16);
    public static final Setting<Boolean> IGNORE_HEIGHT = Setting.toggle(PREFIX + "ignore_height", false).more();
    public static final Setting<Double> HEIGHT_WEIGHT = Setting.number(PREFIX + "height_weight", 1, 0, 10);
    static final int COPY_LIMIT = 2048;
    public static final Setting<Long> CATCH_UP = Setting.wholeNumber(PREFIX + "catch_up", 3, 0, 10);
    public static final Setting<Boolean> RESYNC = Setting.toggle(PREFIX + "resync", true).more();
    public static final Setting<Boolean> LOOP = Setting.toggle(PREFIX + "loop", true);
    public static final Setting<Boolean> REVERSE = Setting.toggle(PREFIX + "reverse", false);
    public static final Setting<Long> JUMP = Setting.wholeNumber(PREFIX + "jump", 0, 0, 999);
    public static final Setting<Long> AHEAD = Setting.wholeNumber(PREFIX + "ahead", 2, 0, 5).main();
    public static final Setting<Boolean> BEHIND = Setting.toggle(PREFIX + "behind", true).more();
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", true);
    public static final Setting<Boolean> AIM_LINE = Setting.toggle(PREFIX + "aim_line", false).more();
    public static final Setting<Boolean> SNEAK_AIM = Setting.toggle(PREFIX + "sneak_aim", true).more();
    /** For setting up a route: the blocks in sight between the last stop and the next one. */
    public static final Setting<Boolean> BLOCKS = Setting.toggle(PREFIX + "blocks", false).more();
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<String> COLOR_TARGET = Setting.color(PREFIX + "color_target", "FF66FF99");
    public static final Setting<String> COLOR_AHEAD = Setting.color(PREFIX + "color_ahead", "FFFFD166");
    public static final Setting<String> COLOR_BEHIND = Setting.color(PREFIX + "color_behind", "FF7AA2F7");

    static final ValueKey<Long> ROUTES = ValueKey.of("ordered_route.routes", Long.class);
    static final ValueKey<String> NAME = ValueKey.of("ordered_route.name", String.class);
    static final ValueKey<Long> STOP = ValueKey.of("ordered_route.stop", Long.class);
    static final ValueKey<Long> STOPS = ValueKey.of("ordered_route.stops", Long.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("ordered_route.distance", Long.class);
    static final ValueKey<Long> LAP = ValueKey.of("ordered_route.lap", Long.class);
    static final ValueKey<Long> LAP_SECONDS = ValueKey.of("ordered_route.lap_seconds", Long.class);
    static final ValueKey<Long> BEST_LAP_SECONDS = ValueKey.of("ordered_route.best_lap_seconds", Long.class);
    static final ValueKey<Double> STOPS_PER_MINUTE = ValueKey.of("ordered_route.stops_per_minute", Double.class);
    static final ValueKey<Long> SKIPPED = ValueKey.of("ordered_route.skipped", Long.class);
    static final ValueKey<Boolean> FINISHED = ValueKey.of("ordered_route.finished", Boolean.class);
    static final Id REACHED = Id.of("world.ordered_route_reached");
    static final Id LAP_EVENT = Id.of("world.ordered_route_lap");
    static final Id FINISH_EVENT = Id.of("world.ordered_route_finished");

    private record Card(String name, int number, int count, float progress, long distance, int lap,
                        long seconds, long best, double pace, int skipped, boolean done) {
        Element render() {
            if (count == 0) return Ui.card(Ui.value(name, Tone.WARNING));
            Tone tone = done ? Tone.SUCCESS : Tone.ACCENT;
            List<Element> rows = new ArrayList<>();
            rows.add(Ui.meter(progress, tone));
            if (!done && distance >= 0) rows.add(Ui.row("Next stop", distance + " m"));
            if (lap > 0) {
                rows.add(Ui.row("Lap " + lap, TimeText.clock(seconds)));
                rows.add(Ui.row("Best lap", TimeText.clock(best)));
            }
            if (pace > 0) rows.add(Ui.row("Pace", String.format(Locale.ROOT, "%.1f stops/min", pace)));
            if (skipped > 0) rows.add(Ui.row("Skipped", Integer.toString(skipped)));
            return Ui.card(Ui.header(name, Ui.value(done ? "Done" : "Stop " + number + "/" + count, TimeText.plain(tone))), rows);
        }
    }

    private static final ValueKey<Card> CARD = ValueKey.of("ordered_route.card", Card.class);
    private ValuePublisher<Card> card;
    private ValuePublisher<Long> routes;
    private ValuePublisher<String> name;
    private ValuePublisher<Long> stop;
    private ValuePublisher<Long> stops;
    private ValuePublisher<Long> distance;
    private ValuePublisher<Long> lap;
    private ValuePublisher<Long> lapSeconds;
    private ValuePublisher<Long> bestLapSeconds;
    private ValuePublisher<Double> stopsPerMinute;
    private ValuePublisher<Long> skipped;
    private ValuePublisher<Boolean> finished;

    private record Visit(String island, String server, String key) {}
    private static final AcrossWarps<LinkedHashMap<Visit, RouteWalker.Snapshot>> MEMORY =
            new AcrossWarps<>(() -> new LinkedHashMap<>(16, 0.75f, true));
    private LinkedHashMap<Visit, RouteWalker.Snapshot> memory;
    private FeatureContext context;
    private Values values;
    private InstantSource clock;
    private Settings settings;
    private Waypoints waypoints;
    private WorldShapes.Handle shapes;
    private RouteSight sight;
    private VisibleBlocks visible;
    private Subscription sampling;
    private List<Route> book = List.of();
    private Route active;
    private RouteWalker walker;
    /** The kind of Mineshaft, once the sidebar says it. */
    private String island = "", server = "", wanted = "", shaft = "";
    private int samples;
    private long meters = -1;
    private double rate;
    private Card shown;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        memory = MEMORY.of(values);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        waypoints = context.service(Waypoints.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0x66FF99, Tone.SUCCESS);
        shapes.meaning(0xFFD166, Tone.WARNING);
        shapes.category(MarkerLook.ROUTE);
        sight = new RouteSight(context.own(context.service(WorldShapes.class).add(List.of())));
        visible = context.service(VisibleBlocks.class);
        card = context.own(values.publish(CARD));
        routes = context.own(values.publish(ROUTES));
        name = context.own(values.publish(NAME));
        stop = context.own(values.publish(STOP));
        stops = context.own(values.publish(STOPS));
        distance = context.own(values.publish(DISTANCE));
        lap = context.own(values.publish(LAP));
        lapSeconds = context.own(values.publish(LAP_SECONDS));
        bestLapSeconds = context.own(values.publish(BEST_LAP_SECONDS));
        stopsPerMinute = context.own(values.publish(STOPS_PER_MINUTE));
        skipped = context.own(values.publish(SKIPPED));
        finished = context.own(values.publish(FINISHED));
        context.own(context.service(Hud.class).add(HudWidget.builder("world.ordered_route")
                .name("Ordered route").show(Show.WHEN_ACTIVE).activity(STOP, LAP)
                .happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).map(Card::render).orElse(Element.EMPTY))
                .preview(CARD, new Card("gem", 7, 42, 6f / 42, 12, 2, 105, 98, 23, 1, false)).build()));
        context.own(() -> { if (sampling != null) sampling.close(); });
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> relocate()));
        context.own(values.observe(SkyblockValues.GUEST, ignored -> {
            if (!island.equals(WaypointMarkers.place(values).orElse(""))) relocate();
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> relocate()));
        context.own(values.observe(SkyblockValues.MINESHAFT_LAYOUT, ignored -> shaft()));
        context.own(waypoints.onChange(() -> {
            shaft(); // The places of a layout come with its name: know the kind before a route begins.
            rebuild(true);
        }));
        context.own(settings.onChange(ROUTE, ignored -> {
            save();
            active = null;
            rebuild(false);
        }));
        context.own(settings.onChange(START, ignored -> {
            if (active != null) {
                walker = null;
                memory.remove(visit());
                refresh();
            }
        }));
        for (var setting : List.of(RADIUS, IGNORE_HEIGHT, CATCH_UP, RESYNC, LOOP, REVERSE))
            context.own(settings.onChange(setting, ignored -> {
                if (walker != null) walker.configure(rules());
                publish(feet());
                if (setting == REVERSE || setting == LOOP) redraw();
            }));
        for (var setting : List.of(AHEAD, BEHIND, BEAM, LINE, AIM_LINE, SNEAK_AIM, BLOCKS,
                COLOR_TARGET, COLOR_AHEAD, COLOR_BEHIND))
            context.own(settings.onChange(setting, ignored -> redraw()));
        context.own(settings.onChange(HUD, ignored -> updateCard()));
        context.own(settings.onChange(JUMP, this::jump));
        relocate();
        jump(settings.get(JUMP));
        context.own(context.service(ModCommands.class).add(context.featureId(), "route", new ModCommands.Command() {
            @Override public String run(String input) { return command(input); }
            @Override public List<String> suggest(String typed) { return suggestions(); }
        }));
    }

    private List<String> suggestions() {
        List<String> lines = new ArrayList<>(List.of("next", "back", "jump ", "restart", "reverse", "loop", "auto"));
        lines.add("optimize ");
        lines.add("structure ");
        for (Route route : book) {
            lines.add("use " + route.name());
            lines.add("optimize " + route.name());
            lines.add("structure " + route.name() + " ");
        }
        return lines;
    }

    private String command(String input) {
        String[] words = input.split("\\s+", 2);
        String value = words.length == 1 ? "" : words[1].strip();
        switch (words[0].toLowerCase(Locale.ROOT)) {
            case "" -> { return status(); }
            case "next", "skip" -> { return step(steps(value)); }
            case "back" -> { return step(-steps(value)); }
            case "jump" -> {
                int number = number(value, "Say which stop, like /sbu route jump 5");
                walking();
                if (!walker.jump(number)) throw new IllegalArgumentException("This route has no stop " + number + " or later");
                return moved();
            }
            case "restart" -> {
                walking();
                walker = null;
                memory.remove(visit());
                refresh();
                return status();
            }
            case "reverse" -> {
                boolean on = !settings.get(REVERSE);
                settings.set(REVERSE, on);
                return on ? "Routes run backwards" : "Routes run forwards";
            }
            case "loop" -> {
                boolean on = !settings.get(LOOP);
                settings.set(LOOP, on);
                return on ? "Routes loop" : "Routes end at the last stop";
            }
            case "auto" -> {
                settings.set(ROUTE, "");
                return "The nearest route starts by itself";
            }
            case "use", "load" -> { return use(value); }
            case "optimize" -> { return copy(value, null); }
            case "structure" -> {
                int split = value.lastIndexOf(' ');
                String usage = "Say the route and how many stops, like /sbu route structure gem 20";
                if (split < 1) throw new IllegalArgumentException(usage);
                return copy(value.substring(0, split).strip(), number(value.substring(split + 1), usage));
            }
            default -> { return use(input); }
        }
    }

    private String use(String name) {
        if (name.isEmpty()) throw new IllegalArgumentException("Say which route, like /sbu route use " + example());
        Route route = lookup(name);
        settings.set(ROUTE, route.key().isEmpty() ? "route" : route.name());
        return status();
    }

    private Route lookup(String name) {
        var known = RouteBook.find(book, name);
        if (known.isPresent()) return known.get();
        // Hidden groups such as races can be named too, so look at everything saved here.
        var here = island.isEmpty() ? List.<Route>of() : RouteBook.from(waypoints.savedOn(island));
        return RouteBook.find(here, name).orElseThrow(() -> new IllegalArgumentException(
                "No route \"" + name + "\" here" + (book.isEmpty() ? ". Save its stops with /sbu waypoint add " + name + " 1"
                        : ". Here: " + names())));
    }

    private String copy(String name, Integer count) {
        if (name.isEmpty()) throw new IllegalArgumentException("Say which route, like /sbu route optimize " + example());
        Route route = lookup(name);
        List<Waypoint> source = route.stops().stream().map(RouteBook.Stop::waypoint).toList();
        List<Waypoint> result;
        String report;
        if (count == null) {
            double weight = settings.get(HEIGHT_WEIGHT);
            var loop = RouteTools.optimize(source, weight);
            if (!loop.shorter()) return loop.limited()
                    ? "Found no shorter loop in time. Nothing saved."
                    : "No shorter loop found. Nothing saved.";
            result = loop.points();
            double saved = loop.before() - loop.after();
            report = String.format(Locale.ROOT, "%.2f to %.2f blocks%s, %s shorter", loop.before(), loop.after(),
                    weight == 1 ? "" : " with climbing counted",
                    saved < 0.01 ? "under 0.01" : String.format(Locale.ROOT, "%.2f", saved));
        } else {
            result = RouteTools.structure(source, count);
            report = source.size() + " to " + count + " stops";
        }
        var saved = waypoints.savedOn(island);
        if (saved.size() + result.size() > COPY_LIMIT)
            throw new IllegalArgumentException("This island has " + saved.size() + " waypoints, and " + result.size()
                    + " more would pass the limit of " + COPY_LIMIT + ". Nothing saved");
        String target = RouteTools.freeName(saved, route.name(), count == null ? "short" : "check");
        var additions = new ArrayList<Waypoint>(result.size());
        for (Waypoint point : result) {
            additions.add(new Waypoint(target + " " + (additions.size() + 1),
                    point.x(), point.y(), point.z(), point.argb(), point.mark()));
        }
        if (!waypoints.append(island, additions)) throw new IllegalArgumentException("Could not save " + target);
        return "Saved " + target + ": " + report;
    }

    /** A name for an example: a route of this island where there is one. */
    private String example() {
        return book.isEmpty() ? "gem" : book.getFirst().name();
    }

    private String names() {
        return String.join(", ", book.stream().map(Route::name).toList());
    }

    private String status() {
        if (walker == null) {
            if (!shaft.isEmpty()) return (book.isEmpty() ? "No route here" : "Routes here: " + names())
                    + ". Name one " + shaft + " and it starts in every shaft of this kind";
            return book.isEmpty() ? "No route here. Save places as gem 1, gem 2 and so on with /sbu waypoint add gem 1"
                    : "Routes here: " + names();
        }
        return active.name() + (walker.finished() ? ": done"
                : ": stop " + active.stops().get(walker.target()).number() + " of " + active.stops().size());
    }

    private void walking() {
        if (walker == null) throw new IllegalArgumentException("No route is running. Start one with /sbu route use " + example());
    }

    private static int steps(String text) {
        return text.isEmpty() ? 1 : number(text, "Say how many stops, like /sbu route next 2");
    }

    private static int number(String text, String use) {
        if (!text.matches("[0-9]{1,3}") || Integer.parseInt(text) == 0) throw new IllegalArgumentException(use);
        return Integer.parseInt(text);
    }

    private String step(int steps) {
        walking();
        if (!walker.move(steps)) throw new IllegalArgumentException("The route has no more stops that way");
        return moved();
    }

    private String moved() {
        refresh();
        fire(walker.target(), 0, "jump");
        return status();
    }

    private Vec3 feet() {
        return context.service(PlayerPosition.class).feet().orElse(null);
    }

    private Visit visit() {
        return new Visit(island, server, active.key());
    }

    private void save() {
        if (walker == null || server.isEmpty()) return;
        memory.put(visit(), walker.snapshot());
        if (memory.size() > 16) memory.pollFirstEntry();
    }

    private void relocate() {
        save();
        island = WaypointMarkers.place(values).orElse("");
        server = values.get(SkyblockValues.SERVER).orElse("");
        active = null;
        shaft = "";
        rebuild(false);
        shaft();
    }

    /** The value ends with its server, so a kind here is always this shaft's. */
    private void shaft() {
        if (!island.equals(ShaftRoutes.ISLAND)) return;
        String kind = values.get(SkyblockValues.MINESHAFT_LAYOUT).orElse("");
        if (kind.isEmpty() || kind.equals(shaft)) return;
        shaft = kind;
        if (active != null && wanted.isEmpty() && !ShaftRoutes.madeFor(active, shaft, waypoints)) active = null;
        // One that is on now was the player's own choice, or was made for here.
        if (active == null) rebuild(false);
    }

    private void rebuild(boolean waypointChange) {
        var next = island.isEmpty() ? List.<Route>of() : RouteBook.from(waypoints.savedOn(island));
        wanted = settings.get(ROUTE).strip();
        // A route named for another island is no reason to complain in a shaft, or to hold back the shaft's own.
        if (!wanted.isEmpty() && island.equals(ShaftRoutes.ISLAND) && RouteBook.find(next, wanted).isEmpty()) wanted = "";
        if (wanted.isEmpty()) next = next.stream().filter(route -> !RouteBook.reserved(route.key())
                && route.stops().stream().anyMatch(stop -> stop.waypoint().shown())).toList();
        if (waypointChange && book.equals(next)) return;
        if (active != null) {
            var replacement = next.stream().filter(r -> r.key().equals(active.key())).findFirst().orElse(null);
            if (replacement == null) memory.remove(visit());
            else if (!active.equals(replacement) && walker != null) {
                var old = walker;
                walker = new RouteWalker(replacement, rules());
                walker.take(old);
            }
            active = replacement;
        }
        book = next;
        routes.set((long) book.size());
        if (active == null) {
            walker = null;
            if (!wanted.isEmpty()) active = RouteBook.find(book, wanted).orElse(null);
            else if (!shaft.isEmpty()) active = RouteBook.find(book, shaft).orElse(null);
        }
        boolean needed = !book.isEmpty() && (active != null || wanted.isEmpty());
        if (!needed && sampling != null) {
            sampling.close();
            sampling = null;
        }
        if (needed && sampling == null) sampling = context.scheduler().every(2, this::sample);
        refresh();
    }

    private RouteWalker.Rules rules() {
        return new RouteWalker.Rules(settings.get(RADIUS), settings.get(IGNORE_HEIGHT),
                settings.get(CATCH_UP).intValue(), settings.get(RESYNC), settings.get(LOOP), settings.get(REVERSE));
    }

    private void refresh() {
        Vec3 feet = feet();
        if (active != null && walker == null && feet != null) start(feet);
        publish(feet);
        redraw();
    }

    private void start(Vec3 feet) {
        walker = new RouteWalker(active, rules());
        var saved = memory.get(visit());
        if (saved != null) walker.restore(saved);
        // You always land at the same spot of a shaft, so its route begins at the first stop.
        else walker.start(feet, settings.get(START).equals("nearest") && !ShaftRoutes.madeFor(active, shaft, waypoints));
    }

    private void pick(Vec3 feet) {
        double min = Double.MAX_VALUE;
        boolean flat = settings.get(IGNORE_HEIGHT);
        for (Route route : book) {
            if (!ShaftRoutes.fits(route, shaft)) continue;
            double reach = ShaftRoutes.madeFor(route, shaft, waypoints) ? Double.MAX_VALUE : 24 * 24;
            for (var stop : route.stops()) {
                double d = RouteWalker.squared(feet, stop.waypoint(), flat);
                if (d <= reach && d <= min) {
                    min = d;
                    active = route;
                }
            }
        }
    }

    private void sample() {
        Vec3 feet = feet();
        if (feet == null) return;
        boolean scan = ++samples % 5 == 0;
        if (active == null && scan) pick(feet);
        if (active == null) return;
        boolean starting = walker == null;
        if (starting) start(feet);
        long now = clock.millis();
        int before = walker.skipped();
        Outcome outcome = walker.sample(feet, now);
        boolean sync = scan && outcome == Outcome.NONE;
        if (sync) outcome = walker.resync(feet, now);
        if (starting || outcome != Outcome.NONE) {
            publish(feet);
            redraw();
        } else if (measure(feet, now)) updateCard();
        if (settings.get(BLOCKS)) sight.look(visible);
        if (outcome == Outcome.NONE) return;
        int missed = walker.skipped() - before;
        fire(walker.behind(), missed, sync ? "resync" : missed > 0 ? "catch_up" : "walk");
        var triggers = context.service(Triggers.class);
        if (outcome == Outcome.LAP)
            triggers.fire(LAP_EVENT, Map.of("route", active.name(), "lap", walker.lap(),
                    "seconds", walker.lapMillis() / 1000, "best", walker.bestLapMillis() / 1000));
        if (outcome == Outcome.FINISHED)
            triggers.fire(FINISH_EVENT, Map.of("route", active.name(), "seconds", walker.elapsed(now) / 1000));
    }

    private void jump(long number) {
        if (number == 0) return;
        settings.set(JUMP, 0L);
        if (walker != null && walker.jump((int) number)) {
            refresh();
            fire(walker.target(), 0, "jump");
        }
    }

    private void fire(int index, int missed, String how) {
        context.service(Triggers.class).fire(REACHED, Map.of("route", active.name(),
                "stop", active.stops().get(index).number(), "stops", active.stops().size(),
                "lap", walker.lap(), "skipped", missed, "how", how));
    }

    private boolean measure(Vec3 feet, long now) {
        long next = walker == null || walker.finished() || feet == null ? -1 : Math.round(walker.distance(feet));
        double pace = walker == null ? 0 : Math.round(walker.paceOrZero(now) * 10) / 10.0;
        if (meters == next && pace == rate) return false;
        if (meters != next) {
            meters = next;
            if (meters < 0) distance.clear();
            else distance.set(meters);
        }
        if (pace != rate) {
            rate = pace;
            if (rate == 0) stopsPerMinute.clear();
            else stopsPerMinute.set(rate);
        }
        return true;
    }

    private void publish(Vec3 feet) {
        measure(feet, clock.millis());
        if (walker == null) {
            name.clear();
            stops.clear();
            lap.clear();
            skipped.clear();
            finished.clear();
        } else {
            name.set(active.name());
            stops.set((long) active.stops().size());
            lap.set((long) walker.lap());
            skipped.set((long) walker.skipped());
            finished.set(walker.finished());
        }
        if (walker == null || walker.finished()) stop.clear();
        else stop.set((long) active.stops().get(walker.target()).number());
        if (walker == null || walker.lap() == 0) {
            lapSeconds.clear();
            bestLapSeconds.clear();
        } else {
            lapSeconds.set(walker.lapMillis() / 1000);
            bestLapSeconds.set(walker.bestLapMillis() / 1000);
        }
        updateCard();
    }

    private void updateCard() {
        Card next = null;
        if (settings.get(HUD) && !island.isEmpty()) {
            if (walker != null) {
                int count = active.stops().size();
                next = new Card(active.name(), walker.finished() ? 0 : active.stops().get(walker.target()).number(),
                        count, (float) walker.passed() / count, meters, walker.lap(), walker.lapMillis() / 1000,
                        walker.bestLapMillis() / 1000, rate, walker.skipped(), walker.finished());
            } else if (active == null && !wanted.isEmpty())
                next = new Card("No route \"" + wanted + "\" here", 0, 0, 0, -1, 0, 0, 0, 0, 0, false);
        }
        if (java.util.Objects.equals(shown, next)) return;
        shown = next;
        if (next == null) card.clear();
        else card.set(next);
    }

    private int color(Setting<String> setting) {
        return ColorCode.of(settings.get(setting), setting);
    }

    private void redraw() {
        var style = new RouteShapes.Style(color(COLOR_TARGET), color(COLOR_AHEAD), color(COLOR_BEHIND),
                settings.get(AHEAD).intValue(), settings.get(BEHIND), settings.get(BEAM), settings.get(LINE),
                settings.get(AIM_LINE), settings.get(SNEAK_AIM), settings.get(REVERSE));
        List<Shape> result = new ArrayList<>();
        if (walker != null) result.addAll(RouteShapes.active(active, walker, style));
        result.addAll(RouteShapes.starts(book.stream().filter(r -> r != active).toList(), style));
        shapes.set(result);
        aim();
    }

    private void aim() {
        if (!settings.get(BLOCKS) || walker == null || walker.finished() || walker.behind() < 0
                || walker.behind() == walker.target()) {
            sight.aim(null, null);
            return;
        }
        var stops = active.stops();
        sight.aim(RouteShapes.eye(stops.get(walker.behind()).waypoint(), settings.get(SNEAK_AIM)),
                stops.get(walker.target()).waypoint().center());
    }
}
