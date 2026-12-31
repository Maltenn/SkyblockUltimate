package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.mining.CommissionPlaces.Spot;
import io.github.maltenn.skyblockultimate.features.mining.CommissionTargets.Target;
import io.github.maltenn.skyblockultimate.features.mining.RoutePlanner.Need;
import io.github.maltenn.skyblockultimate.features.mining.RoutePlanner.Stop;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RegisterFeature(id = "mining.commission_route", islands = {MiningTab.DWARVEN_MINES, MiningTab.CRYSTAL_HOLLOWS})
public final class CommissionRoute implements Feature {
    private static final String ID = "mining.commission_route";
    private static final String RETURN = "Hand in";
    /** What the names of the Tunnels' veins begin with. */
    private static final String VEINS = "Glacite ";
    /** Emissaries take commissions from Milestone I on (docs/game/guides/commissions.md). */
    private static final int EMISSARIES_AFTER = 5;
    /** So much further than {@link #RADIUS} a stop counts as left. Players run or teleport through one: no line back to it. */
    private static final int PASSED = 10;
    /** In the air, or while a new way is worked out, none is known for a moment: the last one to the same stop stays. */
    private static final long KEEP_MILLIS = 2_000;
    public static final ValueKey<String> ROUTE = ValueKey.of(ID, String.class);
    public static final ValueKey<String> NEXT = ValueKey.of(ID + "_next", String.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of(ID + "_next_distance", Long.class);
    public static final ValueKey<Long> STOPS = ValueKey.of(ID + "_stops", Long.class);
    public static final ValueKey<Long> UNKNOWN = ValueKey.of(ID + "_unknown", Long.class);
    public static final ValueKey<Long> PLACELESS = ValueKey.of(ID + "_placeless", Long.class);
    public static final ValueKey<Boolean> RETURNING = ValueKey.of(ID + "_hand_in", Boolean.class);
    /** Blocks to whoever takes commissions nearest to here. */
    static final ValueKey<Long> HAND_IN_DISTANCE = ValueKey.of(ID + "_hand_in_distance", Long.class);
    /** The way to the next stop is ours. False at a bundled vein without a walked way: one the player saw is better. */
    static final ValueKey<Boolean> LEADS = ValueKey.of(ID + "_leads", Boolean.class);

    public static final Setting<Boolean> MARKERS = Setting.toggle(ID + ".markers", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(ID + ".labels", true).onlyIf(MARKERS);
    public static final Setting<Long> MAX = Setting.wholeNumber(ID + ".max", 3, 1, 6).onlyIf(MARKERS);
    public static final Setting<Boolean> HAND_IN = Setting.toggle(ID + ".hand_in", true);
    public static final Setting<Boolean> PIGEON = Setting.toggle(ID + ".pigeon", false);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    public static final Setting<Long> RADIUS = Setting.wholeNumber(ID + ".arrive_radius", 12, 4, 48);
    public static final Setting<String> COLOR = Setting.color(ID + ".color", "FF7FB2FF");
    public static final Setting<String> COLOR_HAND_IN = Setting.color(ID + ".color_hand_in", "FF66FF99");
    static final Setting<String> LEARNED = Setting.text(ID + ".learned", "");

    private Settings settings;
    private Triggers triggers;
    private Values values;
    private Waypoints waypoints;
    private Tracker finished;
    private PlayerPosition player;
    private InstantSource clock;
    private WorldShapes.Handle shapes, path;
    private WalkedPaths.Trail trail;
    /** The choice between the stops, beside those between the places of one stop. */
    private static final String FIRST = "";
    private ShortestWalk walk;
    private GuideLines.Line ground;
    private WalkedPaths.Route way = WalkedPaths.Route.NONE;
    private int wayColor;
    private Vec3 wayTo;
    private long waySeen;
    private ValuePublisher<String> route, next;
    private ValuePublisher<Long> distance, stops, unknown, placeless, handInDistance;
    private ValuePublisher<Boolean> returning, leads;
    private final Map<Waypoint, Subscription> markers = new HashMap<>();
    private List<Shape.Label> labels = List.of();
    private String island;
    private CommissionPlaces places;
    private List<Waypoint> savedPoints = List.of();
    private String area = "";
    private long entered;
    private List<Target> open = List.of();
    private List<String> done = List.of();
    private List<Stop> plan = List.of();
    private List<String> missing = List.of();
    /** A Royal Pigeon in the inventory hands commissions in from anywhere. */
    private boolean carried;
    private Vec3 origin;
    private boolean arrived;
    /** {@link VeinStock#changes} at the last plan. */
    private long stock;
    /** Planned by straight distance only, because another guide led. */
    private boolean unmeasured;
    private long lastDistance = -1;

    @Override
    public void activate(FeatureContext context) {
        VeinStock.READING.join(context);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        waypoints = context.service(Waypoints.class);
        finished = context.service(Trackers.class).tracker(Commissions.TRACKER);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        path = context.own(context.service(WorldShapes.class).add(List.of()));
        path.category(MarkerLook.HELPERS);
        trail = context.service(WalkedPaths.class).trail();
        walk = new ShortestWalk(context.service(WalkedPaths.class));
        ground = context.own(context.service(GuideLines.class).join(context.featureId(),
                GuideLines.Rank.TASK, () -> {
                    // Now ways may be asked for: the shortest walk may begin elsewhere.
                    if (unmeasured && !ground.waits()) refresh();
                    else lead(feet());
                }));
        values = context.service(Values.class);
        route = context.own(values.publish(ROUTE));
        next = context.own(values.publish(NEXT));
        distance = context.own(values.publish(DISTANCE));
        stops = context.own(values.publish(STOPS));
        unknown = context.own(values.publish(UNKNOWN));
        placeless = context.own(values.publish(PLACELESS));
        returning = context.own(values.publish(RETURNING));
        leads = context.own(values.publish(LEADS));
        handInDistance = context.own(values.publish(HAND_IN_DISTANCE));
        context.own((Subscription) this::release);
        enter(values.get(SkyblockValues.ISLAND).orElse(""));
        area = values.get(SkyblockValues.AREA).orElse("");
        context.own(values.observe(SkyblockValues.ISLAND, id -> enter(id.orElse(""))));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> entered = clock.millis()));
        context.own(values.observe(SkyblockValues.AREA, value -> {
            area = value.orElse("");
            entered = clock.millis();
            refresh();
        }));
        context.own(waypoints.onChange(this::overrides));
        for (Setting<?> setting : List.of(MARKERS, LABELS, MAX, COLOR, COLOR_HAND_IN)) {
            context.own(settings.onChange(setting, ignored -> {
                draw();
                lead(feet());
            }));
        }
        context.own(values.observe(CallKey.HAND_IN, ignored -> {
            if (!done.isEmpty()) refresh();
        }));
        for (Setting<?> setting : List.of(HAND_IN, PIGEON, RADIUS)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.on(InventorySnapshot.class, snapshot -> {
            boolean now = snapshot.slots().values().stream().anyMatch(item -> item != null && item.id().equals("ROYAL_PIGEON"));
            if (now == carried) return;
            carried = now;
            if (!done.isEmpty()) refresh();
        });
        CommissionBoard.watch(context, widget -> update(widget.map(TabWidget::lines).orElse(List.of())));
        context.scheduler().every(10, this::sample);
    }

    private void release() {
        markers.values().forEach(Subscription::close);
        markers.clear();
    }

    private void enter(String id) {
        if (id.equals(island)) return;
        release();
        island = id;
        area = "";
        entered = clock.millis();
        places = new CommissionPlaces(island, settings.get(LEARNED));
        savedPoints = List.of();
        open = List.of();
        done = List.of();
        refresh();
        readOverrides(false);
    }

    private void update(List<String> lines) {
        List<String> completed = new ArrayList<>();
        var commission = new LineMatcher(MiningPatterns.COMMISSION);
        for (String line : lines) {
            var match = commission.match(line.strip());
            if (match != null && match.group("state").equals("DONE")) completed.add(match.group("name").strip());
        }
        List<Target> targets = CommissionTargets.open(lines);
        if (targets.equals(open) && completed.equals(done)) return;
        open = targets;
        done = completed;
        refresh();
    }

    private void overrides() {
        readOverrides(true);
    }

    private void readOverrides(boolean notify) {
        boolean changed = false;
        var saved = waypoints.savedOn(island);
        // Temporary waypoint changes notify the same listeners, including while drawing.
        if (saved.equals(savedPoints)) return;
        savedPoints = saved;
        for (String name : places.names()) {
            List<Spot> before = places.spots(name);
            Vec3 point = null;
            for (Waypoint w : saved) {
                if (w.name().equalsIgnoreCase(name)) point = w.center();
                if (w.name().equalsIgnoreCase("cr " + name)) {
                    point = w.center();
                    break;
                }
            }
            places.override(name, point);
            if (notify) changed |= spotChanged(name, before);
        }
        if (changed) refresh();
    }

    private boolean spotChanged(String name, List<Spot> before) {
        List<Spot> after = places.spots(name);
        if (before.stream().noneMatch(s -> s.source().own()) && after.stream().anyMatch(s -> s.source().own())) {
            triggers.fire(Id.of(ID + "_learned"), Map.of("place", name, "source", after.getFirst().source().name()));
        }
        return !after.equals(before);
    }

    private Vec3 feet() {
        return player.available() ? player.feet().orElse(null) : null;
    }

    private void sample() {
        Vec3 p = feet();
        if (p == null) {
            entered = clock.millis();
            if (origin != null) refresh();
            return;
        }
        boolean changed = false;
        if (settings.get(LEARN) && !area.isBlank()) {
            List<Spot> before = places.spots(area);
            if (places.learn(area, p, clock.millis() - entered)) {
                settings.set(LEARNED, places.save());
                changed = spotChanged(area, before);
            }
        }
        if (open.isEmpty() && done.isEmpty()) return;
        var veins = VeinStock.READING.running(values).orElse(null);
        if (veins != null) {
            if (!plan.isEmpty()) material(plan.getFirst().place()).ifPresent(m -> veins.check(m, plan.getFirst().pos()));
            changed |= veins.changes() != stock || unmeasured && !ground.waits();
        }
        // The ground itself answers a moment after the known ways.
        changed |= !ground.waits() && walk.news(p);
        if (changed || origin == null || origin.distanceTo(p) > 16) refresh();
        else {
            approach(p);
            lead(p);
        }
    }

    /** The walked way to the first stop. Nothing is drawn where none is known, as the marker shows the direction. */
    private void lead(Vec3 p) {
        boolean waits = ground.waits();
        boolean wanted = p != null && !plan.isEmpty() && settings.get(MARKERS);
        var next = wanted && !waits && !arrived ? trail.to(p, plan.getFirst().pos()) : WalkedPaths.Route.NONE;
        if (!next.isEmpty()) {
            wayTo = plan.getFirst().pos();
            waySeen = clock.millis();
        } else if (wanted && !waits && !arrived && !way.isEmpty() && plan.getFirst().pos().equals(wayTo)
                && clock.millis() - waySeen <= KEEP_MILLIS) {
            next = way;
        }
        // While another guide leads it stays settled which of the two, the gem veins or this one, is back afterwards.
        boolean ours = !plan.isEmpty() && (arrived && ground.leads() || !(next.isEmpty()
                && plan.getFirst().source() == CommissionPlaces.Source.OPEN_DATA && plan.getFirst().place().startsWith(VEINS)));
        if (!waits || plan.isEmpty()) leads.set(ours);
        // At the stop the line stays ours: a few steps out of it and back bring no other one.
        if (!wanted || !ours) ground.rest();
        else ground.lead(!next.isEmpty() || arrived && ground.leads());
        int color = next.isEmpty() ? 0 : color(plan.getFirst().place().equals(RETURN) ? COLOR_HAND_IN : COLOR);
        if (next == way && color == wayColor) return;
        way = next;
        wayColor = color;
        path.set(next.lines(color, false));
    }

    private List<Spot> handIn() {
        if (done.isEmpty() || !settings.get(HAND_IN) || settings.get(PIGEON) || origin == null
                || values.get(CallKey.HAND_IN).orElse(false)) return List.of();
        return takers();
    }

    /** Who takes commissions nearest to the player. */
    private List<Spot> takers() {
        if (MiningPatterns.CAMP.compiled().matcher(area).matches() || MiningPatterns.GLACITE.compiled().matcher(area).matches()
                || done.stream().anyMatch(name -> CommissionPlaces.gem(name).isPresent())) {
            return places.spots("Lissandra");
        }
        // Finished here before, without those still to hand in. Until then only the King is sure to take them,
        // unless the player set an emissary's place.
        // Who came to us later finished them unseen: nobody reaches HotM 3 with fewer.
        boolean emissaries = finished.total("done") - done.size() >= EMISSARIES_AFTER
                || values.get(Hotm.TIER).orElse(0L) >= 3;
        return places.names().stream().filter(n -> n.equals("King") || n.startsWith("Emissary "))
                .flatMap(n -> places.spots(n).stream().filter(s -> emissaries || n.equals("King") || s.source().own()))
                .min(Comparator.comparingDouble(s -> origin.distanceTo(s.pos())))
                .stream().toList();
    }

    private void refresh() {
        plan();
        lead(origin);
        // Last, because the call feature answers to it and may ask for a new plan.
        var near = origin == null || open.isEmpty() && done.isEmpty() ? List.<Spot>of() : takers();
        near.stream().mapToDouble(s -> origin.distanceTo(s.pos())).min()
                .ifPresentOrElse(d -> handInDistance.set(Math.round(d)), handInDistance::clear);
    }

    private static Optional<String> material(String place) {
        return place.startsWith(VEINS) ? Optional.of(place.substring(VEINS.length())) : Optional.empty();
    }

    /** Where to go for this place now: in the Tunnels only veins with something left. */
    private List<Spot> spots(String name) {
        List<Spot> all = places.spots(name);
        var veins = VeinStock.READING.running(values).orElse(null);
        String material = material(name).orElse(null);
        if (veins == null || material == null || all.isEmpty()) return all;
        // A place the player set stands for the vein they like, not for the only one.
        if (all.stream().allMatch(s -> veins.out(material, s.pos()))) all = places.withBundled(name);
        Vec3 goal = plan.stream().filter(s -> s.place().equals(name)).map(Stop::pos).findFirst().orElse(null);
        List<Spot> worth = veins.worth(material, all, Spot::pos, goal);
        Vec3 here = veins.here(material).orElse(null);
        if (here == null || worth.stream().anyMatch(s -> s.pos().distanceTo(here) <= settings.get(RADIUS))) {
            // While another guide leads nobody asks for ways.
            boolean waits = ground.waits();
            unmeasured |= waits;
            return origin == null || waits ? worth : walk.of(name, worth, Spot::pos, origin, goal);
        }
        // Busy at a vein no list knows.
        return List.of(new Spot(here, CommissionPlaces.Source.LEARNED));
    }

    private void plan() {
        origin = feet();
        unmeasured = false;
        stock = VeinStock.READING.running(values).map(VeinStock::changes).orElse(0L);
        List<Need> needs = new ArrayList<>();
        Map<String, List<String>> gaps = new LinkedHashMap<>();
        long unplaced = 0;
        walk.begin();
        for (Target target : open) {
            var names = CommissionPlaces.placesFor(target, island);
            if (names.isEmpty()) unplaced++;
            for (String name : names) {
                var spots = spots(name);
                if (spots.isEmpty()) {
                    gaps.computeIfAbsent(name, ignored -> new ArrayList<>()).add(target.commission());
                } else {
                    needs.add(new Need(name, spots, target.commission() + " " + target.progress()));
                }
            }
        }
        var destinations = carried ? List.<Spot>of() : handIn();
        if (!destinations.isEmpty()) {
            for (String name : done) needs.add(new Need(RETURN, destinations, name + " DONE"));
        }
        String previous = plan.isEmpty() ? "" : plan.getFirst().place();
        Vec3 before = plan.isEmpty() ? null : plan.getFirst().pos();
        plan = origin == null ? List.of() : RoutePlanner.plan(origin, needs, 6, nearest(needs));
        walk.end();
        missing = gaps.entrySet().stream().map(e -> "? " + e.getKey() + ": " + String.join(", ", e.getValue())).toList();
        draw();
        String first = plan.isEmpty() ? "" : plan.getFirst().place();
        if (!first.equals(previous) || !plan.isEmpty() && !plan.getFirst().pos().equals(before)) arrived = false;
        if (first.isEmpty()) {
            next.clear();
            distance.clear();
        } else {
            next.set(first);
        }
        lastDistance = -1;
        if (open.isEmpty() && destinations.isEmpty()) {
            route.clear();
            stops.clear();
            unknown.clear();
            placeless.clear();
            returning.clear();
            return;
        }
        stops.set((long) plan.size());
        unknown.set((long) missing.size());
        placeless.set(unplaced);
        returning.set(plan.stream().anyMatch(s -> s.place().equals(RETURN)));
        if (plan.isEmpty()) route.set(String.join("\n", missing));
        else {
            if (!first.equals(previous)) {
                triggers.fire(Id.of(ID + "_changed"), Map.of("next", first, "stops", (long) plan.size()));
            }
            approach(origin);
        }
    }

    /** The stop that is the shortest walk, or null for the nearest one in a straight line. */
    private Spot nearest(List<Need> needs) {
        if (ground.waits()) {
            unmeasured |= needs.size() > 1;
            return null;
        }
        var all = needs.stream().flatMap(n -> n.spots().stream()).distinct().toList();
        var one = walk.of(FIRST, all, Spot::pos, origin, plan.isEmpty() ? null : plan.getFirst().pos());
        return one.size() == 1 ? one.getFirst() : null;
    }

    private void approach(Vec3 p) {
        if (plan.isEmpty()) return;
        Stop first = plan.getFirst();
        double blocks = first.pos().distanceTo(p);
        if (lastDistance != Math.round(blocks)) {
            lastDistance = Math.round(blocks);
            distance.set(lastDistance);
            List<String> lines = new ArrayList<>();
            for (Stop s : plan) {
                long leg = s.order() == 1 ? lastDistance : Math.round(s.distance());
                lines.add(s.order() + " " + s.place() + " " + leg + "m: " + String.join(", ", s.commissions()));
            }
            lines.addAll(missing);
            route.set(String.join("\n", lines));
        }
        boolean inside = blocks <= settings.get(RADIUS) + (arrived ? PASSED : 0);
        if (inside && !arrived) {
            triggers.fire(Id.of(ID + "_arrived"), Map.of("place", first.place(),
                    "commission", String.join(", ", first.commissions())));
        }
        arrived = inside;
    }

    private void draw() {
        List<Waypoint> wanted = new ArrayList<>();
        List<Shape.Label> text = new ArrayList<>();
        for (Stop s : plan) {
            if (!settings.get(MARKERS) || s.order() > settings.get(MAX)) break;
            Vec3 p = s.pos();
            int color = color(s.place().equals(RETURN) ? COLOR_HAND_IN : COLOR);
            String name = s.order() + " " + s.place();
            wanted.add(new Waypoint(name.substring(0, Math.min(32, name.length())),
                    (int) Math.floor(p.x()), (int) Math.floor(p.y()), (int) Math.floor(p.z()), color));
            // Which ones are done says nothing at whoever takes them (Marc, 2026-12-30): all of them go at once.
            if (settings.get(LABELS) && !s.place().equals(RETURN)) {
                String prefix = s.place() + " ";
                String summary = s.commissions().stream().map(c -> c.startsWith(prefix) ? c.substring(prefix.length()) : c)
                        .collect(Collectors.joining(", "));
                text.add(new Shape.Label(p.add(0, 2, 0), summary,
                        color, true, true));
            }
        }
        markers.entrySet().removeIf(entry -> {
            if (wanted.contains(entry.getKey())) return false;
            entry.getValue().close();
            return true;
        });
        for (Waypoint w : wanted) markers.computeIfAbsent(w, key -> waypoints.temporary(island, key));
        if (!labels.equals(text)) {
            labels = List.copyOf(text);
            shapes.set(labels);
        }
    }

    private int color(Setting<String> setting) {
        return ColorCode.of(settings.get(setting), setting);
    }
}
