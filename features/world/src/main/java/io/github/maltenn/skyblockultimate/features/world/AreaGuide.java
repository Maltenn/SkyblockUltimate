package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AreaChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Kind;
import io.github.maltenn.skyblockultimate.features.world.AreaReach.Reach;
import io.github.maltenn.skyblockultimate.features.world.AreaSearch.Goal;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "world.areas")
public final class AreaGuide implements Feature, ModCommands.Command {
    public static final Setting<Boolean> LEARN = Setting.toggle("world.areas.learn", true);
    public static final Setting<Boolean> ENTER = Setting.toggle("world.areas.enter_line", false);
    public static final Setting<Boolean> SIGNS = Setting.toggle("world.areas.signs", false);
    public static final Setting<Boolean> SIGNS_SMALL = Setting.toggle("world.areas.signs_small", false);
    static final Setting<String> LEARNED = Setting.text("world.areas.learned", "");
    private static final Setting<Boolean> LINE = Setting.toggle("world.guide_line.enabled", true);
    static final ValueKey<Long> KNOWN = ValueKey.of("world.areas_known", Long.class);
    static final ValueKey<String> TARGET = ValueKey.of("world.area_target", String.class);
    static final ValueKey<String> NEAREST = ValueKey.of("world.area_nearest", String.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("world.area_nearest_distance", Long.class);
    static final Id NEW_POINT = Id.of("world.area_learned");
    static final Id GUIDE = Id.of("world.area_guide");

    /** Another feature asks for the line to a place of this island. */
    static final Id LEAD = Id.of("world.area_lead");

    /**
     * @param led the island whose part of the way on foot was shown, or null for a wish that waits for a warp
     */
    private record Wish(Goal goal, long expires, String led) {
        boolean walks() { return led != null; }
    }
    /** For a warp the player still has to type, and for each island on the way on foot. */
    private static final long WARPING = 120_000, WALKING = 600_000;
    /** The next step on foot, and the warp to take first when the player is not on the way. */
    private record Leg(IslandWays.Way way, String warp, boolean last) {}
    private static final class Memory {
        Wish wish;
        final Set<String> been = new HashSet<>();
    }
    private static final AcrossWarps<Memory> MEMORY = new AcrossWarps<>(Memory::new);
    /** @param there whether the player came close: the line can end sixteen blocks early, which proves nothing */
    private record Check(Goal goal, Point point, long due, boolean there) {
        static final double CLOSE = 3;

        Check seen(Vec3 feet) {
            return there || feet == null || point.distance(feet) > CLOSE ? this : new Check(goal, point, due, true);
        }
    }
    /** How much closer a warp has to be that the player may not have. */
    private static final double UNSURE = 50;
    /** Entrances compared by the way to them, and the names in a list. */
    private static final int DOORS = 5, SHOWN = 5, NPCS = 3;
    private final List<Check> checks = new ArrayList<>();
    private final AreaSampler sampler = new AreaSampler();
    private Memory memory;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private Tracker warps;
    private Waypoints waypoints;
    private InstantSource clock;
    private PlayerPosition player;
    private WalkedPaths paths;
    private GuideLines lines;
    private Alerts alerts;
    private AreaAtlas atlas;
    private ValuePublisher<Long> known, distance;
    private ValuePublisher<String> target, nearest;
    private Subscription marker;
    private Subscription sampling, screen;
    private AreaList list;
    private AreaSigns signs;
    private FeatureContext context;
    private String island, mode, saved, closest;
    private Goal goal;
    private AreaReach reach;
    /** While several things of one name are visited in turn. */
    private AreaRound round;
    private Subscription steps;
    private Point destination;
    private long metres = -1, nextSave;
    private boolean dirty, forgotten;
    /** While our own line replaces the last one. */
    private boolean replacing;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        memory = MEMORY.of(values);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        warps = context.service(Trackers.class).tracker(WarpSuggest.PROFILE);
        player = context.service(PlayerPosition.class);
        waypoints = context.service(Waypoints.class);
        paths = context.service(WalkedPaths.class);
        lines = context.service(GuideLines.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        known = context.own(values.publish(KNOWN));
        target = context.own(values.publish(TARGET));
        nearest = context.own(values.publish(NEAREST));
        distance = context.own(values.publish(DISTANCE));
        saved = settings.get(LEARNED);
        atlas = AreaAtlas.decode(saved);
        nextSave = clock.millis() + 30000;
        signs = new AreaSigns(context, memory.been, () -> new AreaSigns.Situation(island, current(), goal, search()));
        relocate();
        context.own(settings.onChange(LEARNED, text -> {
            if (text.equals(saved)) return;
            saved = text;
            atlas = AreaAtlas.decode(text);
            checks.clear();
            dirty = false;
            signs.changed();
            known.set((long) atlas.names(island).size());
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> relocate()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> relocate()));
        context.own(values.observe(SkyblockValues.ALPHA, ignored -> {
            sampler.reset(clock.millis());
            signs.changed();
        }));
        context.on(AreaChanged.class, this::entered);
        context.own(triggers.listen(GuideLine.CLEARED, data -> {
            if (goal != null && goal.named() && "arrived".equals(data.get("reason")) && !goal.is(current()))
                checks.add(new Check(goal, destination, clock.millis() + 3000, false).seen(player.feet().orElse(null)));
            // The player ended the line or asked for another one: the rest of the way is off too.
            boolean ended = "command".equals(data.get("reason")) || "replaced".equals(data.get("reason")) && !replacing;
            if (ended && goal != null && memory.wish != null && memory.wish.walks()) memory.wish = null;
            release();
        }));
        // The line is still there now: leading on replaces it, so no other guide draws in between.
        context.own(triggers.listen(GuideLine.REACHED, ignored -> {
            if (round != null) player.feet().ifPresent(feet -> advance(feet, null));
        }));
        context.own(triggers.listen(WarpSuggest.REFUSED, data -> refused((String) data.get("island"))));
        context.own(context.service(ModCommands.class).add(context.featureId(), "area", this));
        context.on(FeatureKeyPressed.class, key -> {
            if (key.feature().equals(context.featureId())) open();
        });
        context.own(triggers.listen(LEAD, data -> leadTo(new Goal(island, Kind.valueOf((String) data.get("kind")),
                (String) data.get("name"), (boolean) data.get("own")), (String) data.get("source"))));
        context.own(() -> {
            closeList();
            release();
            save();
        });
    }

    private void relocate() {
        if (sampling != null) sampling.close();
        sampling = context.scheduler().every(20, this::sample);
        mode = values.get(SkyblockValues.ISLAND).orElse("");
        String before = island;
        island = Islands.id(mode);
        sampler.reset(clock.millis());
        forgotten = false;
        checks.clear();
        signs.moved();
        known.set((long) atlas.names(island).size());
        publish(null, -1);
        // Opened before the island was known, right after a warp.
        if (list != null && !island.equals(before)) player.feet().ifPresent(feet -> list.moved(new AreaReach(paths), island, current(), feet));
    }

    private void endRound() {
        if (steps != null) steps.close();
        steps = null;
        round = null;
    }

    private void release() {
        endRound();
        if (marker != null) marker.close();
        marker = null;
        goal = null;
        reach = null;
        destination = null;
        target.clear();
    }

    private void save() {
        if (!dirty) return;
        dirty = false;
        saved = atlas.encode();
        if (!saved.equals(settings.get(LEARNED))) settings.set(LEARNED, saved);
        nextSave = clock.millis() + 30000;
    }

    private void changed() {
        dirty = true;
        signs.changed();
        known.set((long) atlas.names(island).size());
    }

    private String current() { return values.get(SkyblockValues.AREA).orElse(""); }
    private boolean alpha() { return values.get(SkyblockValues.ALPHA).orElse(false); }

    private void entered(AreaChanged event) {
        String name = event.current();
        forgotten = false;
        checks.removeIf(check -> check.goal.is(name));
        if (goal != null && goal.is(name)) triggers.fire(GuideLine.GUIDED_ARRIVAL, Map.of());
        if (alpha()) return;
        Vec3 feet = player.feet().orElse(null);
        long now = clock.millis();
        Point point = sampler.change(island, event.previous().orElse(null), name, feet, now);
        if (point != null) {
            if (settings.get(ENTER)) alerts.asked("Entered " + name, 2);
            learn(name, point);
        }
        resume(name, feet, now);
    }

    private void learn(String name, Point point) {
        if (!settings.get(LEARN) || !atlas.add(island, name, point)) return;
        changed();
        triggers.fire(NEW_POINT, Map.of("island", island, "area", name, "x", point.x(), "y", point.y(),
                "z", point.z(), "entrance", point.entrance()));
    }

    private void sample() {
        long now = clock.millis();
        String here = current();
        // No sidebar yet and no local destinations: there is nothing to measure.
        Vec3 feet = goal == null && here.isEmpty() && atlas.names(island).isEmpty() ? null : player.feet().orElse(null);
        if (!alpha()) {
            Point point = sampler.sample(island, here, feet, now, forgotten || atlas.names(island).contains(here));
            if (point != null) learn(here, point);
            checks.replaceAll(check -> check.seen(feet));
            for (int i = checks.size() - 1; i >= 0; i--) {
                Check check = checks.get(i);
                if (now < check.due) continue;
                checks.remove(i);
                if (check.there && !check.goal.is(here) && (check.goal.own() ? atlas.remove(island, check.goal.name(), check.point)
                        : atlas.setAside(island, check.goal.name(), check.point))) changed();
            }
            resume(here, feet, now);
        }
        if (dirty && now >= nextSave) save();
        String name = null;
        double best = Double.POSITIVE_INFINITY;
        if (feet != null) {
            for (String other : atlas.names(island)) {
                if (other.equals(here)) continue;
                Point p = atlas.nearest(island, other, feet);
                double d = p.distance(feet);
                if (d < best) {
                    name = other;
                    best = d;
                }
            }
        }
        publish(name, name == null ? -1 : Math.round(best));
        // No ways are measured while the line waits for a way out of danger.
        if (goal == null || feet == null || lines.outranked(GuideLines.Rank.ASKED)) return;
        if (round != null) advance(feet, destination);
        else if (!goal.each()) closer(feet);
    }

    /** Another entrance can become the closer one on the way, and after a warp the ways load late. */
    private void closer(Vec3 feet) {
        var points = search().points(goal);
        if (points.size() < 2) return;
        var now = reach.to(feet, destination);
        var best = now;
        int tried = 0;
        for (Point point : AreaReach.near(feet, points)) {
            if (point.distance(feet) + 15 > best.cost()) break;
            if (point.equals(destination)) continue;
            if (++tried > 3) break;
            var other = reach.to(feet, point);
            if (other.beats(now) && other.cost() < best.cost()) best = other;
        }
        if (best == now) return;
        if (best.point().distance(feet) > settings.get(GuideLine.RADIUS)) guide(goal, best.point(), feet, true, null);
        else {
            // Already at another entrance: that is the arrival.
            destination = best.point();
            triggers.fire(GuideLine.GUIDED_ARRIVAL, Map.of());
        }
    }

    private void publish(String name, long blocks) {
        if (!java.util.Objects.equals(name, closest)) {
            closest = name;
            if (name == null) nearest.clear();
            else nearest.set(name);
        }
        if (blocks != metres) {
            metres = blocks;
            if (blocks < 0) distance.clear();
            else distance.set(blocks);
        }
    }

    private void resume(String here, Vec3 feet, long now) {
        Wish wish = memory.wish;
        if (wish == null) return;
        if (now >= wish.expires) {
            memory.wish = null;
            return;
        }
        if (here.isEmpty() || here.equalsIgnoreCase("None") || feet == null) return;
        if (!wish.goal.island().equals(island)) {
            if (wish.walks() && !wish.led.equals(island) && settings.get(LINE)) {
                var leg = leg(LandingBook.load(settings, warps), wish.goal.island());
                if (leg == null || !leg.warp.isEmpty()) {
                    // Off the way: they know which warp to take, so this island has nothing to show.
                    memory.wish = new Wish(wish.goal, wish.expires, island);
                    return;
                }
                walk(wish.goal, leg);
                // What the last step asks for was said when it began.
                if (!leg.last) alerts.line(step(leg), 3);
            }
            return;
        }
        memory.wish = null;
        if (wish.goal.is(here) || !settings.get(LINE)) return;
        begin(wish.goal, feet, "arrived_by_warp");
    }

    private void begin(Goal next, Vec3 feet, String source) {
        var points = search().points(next);
        if (points.isEmpty()) return;
        if (next.each()) {
            var all = new AreaRound(next, points, paths, settings);
            pass(all, feet, null);
            lead(all, feet, source);
        } else guide(next, new AreaReach(paths).best(feet, points, DOORS).point(), feet, false, source);
    }

    /** @param source null when the round goes on */
    private void lead(AreaRound all, Vec3 feet, String source) {
        Point to = all.next(feet);
        if (to == null || source == null && to.equals(destination)) return;
        guide(all.goal, to, feet, source == null, source);
        if (goal == null) return;
        round = all;
        steps = context.scheduler().every(10, () -> player.feet().ifPresent(this::step));
    }

    /** Also while the player stands still: ways load in the background. */
    private void step(Vec3 feet) {
        if (lines.outranked(GuideLines.Rank.ASKED)) return;
        round.follow(feet);
        if (pass(round, feet, destination) || round.news()) advance(feet, destination);
    }

    /** @param led where the line leads, or null when that place was reached */
    private void advance(Vec3 feet, Point led) {
        pass(round, feet, led);
        if (round.left() == 0) endRound();
        else lead(round, feet, null);
    }

    private boolean pass(AreaRound all, Vec3 feet, Point led) {
        if (!all.pass(feet, settings.get(GuideLine.RADIUS), led)) return false;
        // The end is always said: the player asked for this round.
        if (all.left() == 0 || settings.get(GuideLine.NOTIFY)) alerts.asked(all.goal.name() + (all.left() == 0
                ? done(all) : " " + all.visited() + " of " + all.total), 2);
        return true;
    }

    private static String done(AreaRound all) {
        return " · " + (all.visited() == all.total ? "all " + all.total : all.visited() + " of " + all.total) + " visited";
    }

    private String skip() {
        if (round == null) return "No round is running";
        AreaRound all = round;
        all.skip(destination);
        if (all.left() == 0) {
            triggers.fire(GuideLine.COMMAND, Map.of("text", "off"));
            return all.goal.name() + done(all);
        }
        lead(all, position(), null);
        return "";
    }

    private String back() {
        if (round == null) return "No round is running";
        Vec3 feet = position();
        if (!round.back(feet, settings.get(GuideLine.RADIUS))) return "Nothing to go back to";
        lead(round, feet, null);
        return "";
    }

    private void guide(Goal next, Point p, Vec3 feet, boolean quiet, String source) {
        guide(next, p, feet, quiet, source, false);
    }

    /** @param offered nobody asked for this line: it waits for whatever the player began */
    private void guide(Goal next, Point p, Vec3 feet, boolean quiet, String source, boolean offered) {
        String name = next.name();
        // Replacing a line synchronously clears its old marker and target.
        replacing = true;
        triggers.fire(GuideLine.GUIDE, Map.of("x", p.x(), "y", p.y(), "z", p.z(), "name", name, "quiet", quiet,
                "silent", !next.kind().area(), "offered", offered));
        replacing = false;
        if (!values.get(GuideLine.ACTIVE).orElse(false)) return;
        goal = next;
        reach = new AreaReach(paths);
        destination = p;
        target.set(name);
        marker = waypoints.temporary(mode, new Waypoint(name, p.x(), p.y(), p.z(), 0xFF7AA2F7));
        if (!quiet) triggers.fire(GUIDE, Map.of("area", name, "distance", Math.round(p.distance(feet)), "source", source));
    }

    private AreaSearch search() { return new AreaSearch(atlas, !alpha()); }

    /** Own areas and the next few others while nothing is typed, then every name that begins with it. */
    @Override
    public List<String> suggest(String typed) {
        Vec3 feet = player.feet().orElse(null);
        var names = new ArrayList<>(atlas.names(island));
        if (feet != null) names.sort(Comparator.comparingDouble(n -> atlas.nearest(island, n, feet).distance(feet)));
        var search = search();
        String key = AreaAtlas.fold(typed.strip());
        var others = search.on(island).stream().filter(g -> !g.own() && AreaAtlas.fold(g.name()).startsWith(key)).toList();
        if (key.isEmpty())
            others = feet == null ? List.of() : near(search, others, feet, true).stream().limit(SHOWN).map(Near::goal).toList();
        for (Goal other : others) {
            boolean twin = other.kind() == Kind.NPC && names.stream().anyMatch(other::same);
            names.add(twin ? other.name() + " (npc)" : other.name());
        }
        if (!key.isEmpty()) names.add("near");
        if (round != null) names.addAll(List.of("skip", "back"));
        names.add("off");
        names.add("forget ");
        return names;
    }

    private record Near(Goal goal, List<Point> points, double straight) {}
    private record Row(Goal goal, Reach to) {}

    private static List<Near> near(AreaSearch search, List<Goal> goals, Vec3 feet, boolean areas) {
        return goals.stream().filter(g -> areas ? g.kind().area() : g.kind() == Kind.NPC).map(g -> {
            var points = AreaReach.near(feet, search.points(g));
            return new Near(g, points, points.getFirst().distance(feet));
        }).sorted(Comparator.comparingDouble(Near::straight)).toList();
    }

    private String list(Vec3 feet) {
        var search = search();
        var goals = search.on(island).stream().filter(g -> !g.is(current())).toList();
        var parts = new ArrayList<String>();
        if (goal != null) {
            var to = reach.to(feet, destination);
            parts.add("To " + goal.name() + " · " + AreaReach.metres(to)
                    + (round == null ? "" : " · " + round.visited() + " of " + round.total + " visited"));
        }
        parts.addAll(nearest(near(search, goals, feet, true), feet, SHOWN));
        var npcs = nearest(near(search, goals, feet, false), feet, NPCS);
        if (!npcs.isEmpty()) parts.add("NPCs: " + String.join(", ", npcs));
        return parts.isEmpty() ? "No areas known here yet. Walk through them once." : String.join(" · ", parts);
    }

    /** The nearest by the way there. A way is hardly ever shorter than the straight line, so most places need no search. */
    private List<String> nearest(List<Near> places, Vec3 feet, int shown) {
        var measure = new AreaReach(paths);
        var rows = new ArrayList<Row>();
        for (Near place : places.subList(0, Math.min(places.size(), 2 * shown))) {
            if (rows.size() >= shown && rows.get(shown - 1).to.length() <= place.straight) break;
            rows.add(new Row(place.goal, measure.best(feet, place.points, 2)));
            rows.sort(Comparator.comparingDouble(row -> row.to.length()));
        }
        return rows.stream().limit(shown).map(row -> {
            Point p = row.to.point();
            return row.goal.name() + " " + AreaReach.metres(row.to) + " "
                    + IncomingShares.compass(p.x() + .5 - feet.x(), p.z() + .5 - feet.z());
        }).toList();
    }

    @Override
    public String run(String input) {
        if (input.isEmpty()) {
            // Let the chat finish closing before the screen opens.
            context.scheduler().after(1, this::open);
            return "";
        }
        // Looking at what is near does not end a way over several islands.
        if (!input.equalsIgnoreCase("near") || memory.wish != null && !memory.wish.walks()) memory.wish = null;
        if (input.equalsIgnoreCase("off") || input.equalsIgnoreCase("stop")) {
            if (goal == null) return "No line to end. Pick a place with /sbu area";
            triggers.fire(GuideLine.COMMAND, Map.of("text", "off"));
            return "";
        }
        if (input.equalsIgnoreCase("skip")) return skip();
        if (input.equalsIgnoreCase("back")) return back();
        if (input.equalsIgnoreCase("near")) return list(position());
        if (input.equalsIgnoreCase("forget"))
            throw new IllegalArgumentException("Say which place, like /sbu area forget Graveyard");
        if (input.regionMatches(true, 0, "forget ", 0, 7)) return forget(input.substring(7).strip());
        String here = current();
        if (AreaSampler.allowed(island, here) && AreaAtlas.fold(here).equals(AreaAtlas.fold(input)))
            return "You are in " + here;
        var search = search();
        // Some names have brackets of their own, so the whole text comes first.
        var found = look(search, new AreaSearch.Query(input, "", false));
        if (found.isEmpty()) found = look(search, AreaSearch.Query.of(input));
        if (found.isEmpty()) throw unknown(search, input);
        // Not a longer name instead of a place whose every entrance was wrong.
        if (found.stream().noneMatch(g -> g.same(input)) && search.area(island, input) != null) throw unknown(search, input);
        if (found.size() > 1) throw ambiguous(found);
        return go(found.getFirst(), "command");
    }

    /** Starts the line, or names the warp to another island. Says what the player has to know. */
    private String go(Goal next, String source) {
        String here = current();
        var search = search();
        if (!next.island().equals(island)) return elsewhere(search, next);
        if (next.is(here)) return "You are in " + next.name();
        requireLine();
        Vec3 feet = position();
        if (search.points(next).isEmpty()) {
            // Its last entrance turned out wrong while a list with it was open.
            String name = next.name();
            next = search.on(island).stream().filter(g -> g.kind().area() && g.same(name)).findFirst()
                    .orElseThrow(() -> unknown(search, name));
        }
        begin(next, feet, source);
        if (round != null) return "All " + round.total + ", one after the other. /sbu area skip, back or off";
        return source.equals("command") && search.twin(next) ? "This is the area. For the NPC: /sbu area " + next.name() + " (npc)" : "";
    }

    /** The list as a screen. Without one, as before the first world, there is nothing to show it on. */
    private void open() {
        if (screen != null) return;
        Vec3 feet = player.feet().orElse(null);
        if (feet == null) {
            alerts.chat("Position unknown, try again");
            return;
        }
        list = new AreaList(search(), new AreaReach(paths), island, current(), feet, goal != null, round, new AreaList.Host() {
            @Override public void lead(Goal next) { leadTo(next, "list"); }
            @Override public void end() { triggers.fire(GuideLine.COMMAND, Map.of("text", "off")); }
            @Override public void skip() { tell(AreaGuide.this.skip()); }
            @Override public void back() { tell(AreaGuide.this.back()); }
            @Override public void close() { closeList(); }
            @Override public void closed() {
                screen = null;
                list = null;
            }
        });
        context.service(ClientMenus.class).open(context.featureId(), list).ifPresentOrElse(handle -> screen = handle, () -> list = null);
    }

    private void tell(String text) {
        if (!text.isEmpty()) alerts.chat(text);
    }

    private void closeList() {
        if (screen != null) screen.close();
        screen = null;
    }

    private void leadTo(Goal next, String source) {
        String text;
        try {
            memory.wish = null;
            text = go(next, source);
        } catch (IllegalArgumentException wrong) {
            text = wrong.getMessage();
        }
        tell(text);
    }

    /** This island first, then all others together. */
    private List<Goal> look(AreaSearch search, AreaSearch.Query query) {
        if (query.text().isEmpty()) return List.of();
        if (!query.island().isEmpty()) return search.find(List.of(query.island()), query.text(), query.npc());
        var here = search.find(List.of(island), query.text(), query.npc());
        if (!here.isEmpty()) return here;
        return search.find(search.islands().stream().filter(id -> !id.equals(island)).toList(), query.text(), query.npc());
    }

    /** Drops what the player taught about a place. What comes with the mod stays, and is trusted again. */
    private String forget(String query) {
        List<String> matches = atlas.find(island, query);
        // The exact name of a bundled area is that area, not a longer name of the player's own.
        if (search().area(island, query) != null) {
            String key = AreaAtlas.fold(query);
            matches = matches.stream().filter(name -> AreaAtlas.fold(name).equals(key)).toList();
        }
        if (matches.size() > 1) throw which(matches);
        if (matches.isEmpty()) {
            var place = search().area(island, query);
            if (place == null) throw new IllegalArgumentException("Nothing to forget: you have not been to \"" + query + "\"");
            if (!atlas.restore(island, place.name())) return place.name() + " comes with the mod, nothing of yours to forget";
            changed();
            return "All entrances of " + place.name() + " count again";
        }
        String name = matches.getFirst();
        if (goal != null && goal.is(name)) triggers.fire(GuideLine.COMMAND, Map.of("text", "off"));
        if (name.equals(current())) forgotten = true;
        atlas.forget(island, name);
        var place = search().area(island, name);
        if (place != null) atlas.restore(island, place.name());
        changed();
        return "Forgot " + name;
    }

    private Vec3 position() {
        return player.feet().orElseThrow(() -> new IllegalArgumentException("Position unknown, try again"));
    }

    private void requireLine() {
        if (!settings.get(LINE)) throw new IllegalArgumentException("Turn on My own guide line first: /sbu settings my own guide line");
    }

    private IllegalArgumentException ambiguous(List<Goal> found) {
        return which(found.stream().map(g -> g.island().equals(island) ? g.name() : g.name() + " (" + AreaList.island(g.island()) + ")").toList());
    }

    private static IllegalArgumentException which(List<String> names) {
        return new IllegalArgumentException("Which one? " + String.join(", ", names.subList(0, Math.min(4, names.size()))));
    }

    private IllegalArgumentException unknown(AreaSearch search, String query) {
        var place = search.area(island, query);
        String key = AreaAtlas.fold(query);
        // These have guides that know which ones the player still misses.
        if (place == null && (key.startsWith("fairy soul") || key.startsWith("enigma soul")))
            return new IllegalArgumentException((key.startsWith("f") ? "Fairy" : "Enigma") + " Souls have a guide of their own: /sbu settings souls");
        if (place == null && key.startsWith("relic")) return new IllegalArgumentException("Relics have a guide of their own: /sbu relics");
        if (place == null && key.startsWith("montezuma")) return new IllegalArgumentException("Montezuma's soul has a guide of its own: /sbu montezuma");
        if (place == null && key.startsWith("wooden button")) return new IllegalArgumentException("The wooden buttons have a guide of their own. Hit the first one");
        return new IllegalArgumentException(place == null ? "No place called \"" + query + "\". Type /sbu area to search the list"
                : "Every known entrance of " + place.name() + " was wrong. Try again: /sbu area forget " + place.name());
    }

    private String elsewhere(AreaSearch search, Goal next) {
        requireLine();
        var leg = alpha() ? null : onFoot(next.island());
        if (leg != null) {
            walk(next, leg);
            return next.name() + (search.elsewhere(next) ? " (" + AreaList.island(next.island()) + ")" : "")
                    + " is on another island \u00b7 no warp yet, " + (leg.warp.isEmpty() ? "so on foot: "
                    : "so /warp " + leg.warp + " first, then ") + step(leg) + gate(leg, next.island());
        }
        memory.wish = new Wish(next, clock.millis() + WARPING, null);
        String warp = warp(search, next);
        return next.name() + (warp.isEmpty() || search.elsewhere(next) ? " (" + AreaList.island(next.island()) + ")" : "")
                + " is on another island" + warp;
    }

    /** The way on foot to an island whose warps the player lacks. Null while one may still work. */
    private Leg onFoot(String to) {
        LandingBook book = LandingBook.load(settings, warps);
        var main = WarpList.BUNDLED.towards(to);
        if (main.isEmpty() || book.access(main.getFirst().id()) != LandingBook.Access.LOCKED
                || WarpList.BUNDLED.on(to).stream().anyMatch(warp -> book.used(warp.id()))) return null;
        return leg(book, to);
    }

    /** From the last island on the way that the player is on or has a warp to. The Hub's own warp is everybody's. */
    private Leg leg(LandingBook book, String to) {
        var steps = IslandWays.to(to);
        for (int i = steps.size() - 1; i >= 0; i--) {
            var way = steps.get(i);
            boolean last = i == steps.size() - 1;
            if (way.before().equals(island)) return new Leg(way, "", last);
            String warp = WarpList.BUNDLED.on(way.before()).getFirst().id();
            if (i == 0 || book.used(warp)) return new Leg(way, warp, last);
        }
        return null;
    }

    /** Draws the line when this step begins here, and goes on after the next arrival. */
    private void walk(Goal next, Leg leg) {
        Vec3 feet = leg.warp.isEmpty() ? player.feet().orElse(null) : null;
        if (feet != null) guide(new Goal(island, Kind.PLACE, leg.way.label(), false), leg.way.at(), feet, true, null);
        memory.wish = new Wish(next, clock.millis() + WALKING, feet == null ? "" : island);
    }

    private String step(Leg leg) {
        String needs = leg.way.needs(Guides.skills(values));
        return leg.way.label() + (needs.isEmpty() ? "" : " \u00b7 " + needs);
    }

    /** What the island itself asks for, when other islands come first. */
    private String gate(Leg leg, String to) {
        String needs = leg.last ? "" : IslandWays.to(to).getLast().needs(Guides.skills(values));
        return needs.isEmpty() ? "" : " \u00b7 " + AreaList.island(to) + " " + needs;
    }

    /**
     * The server just refused the warp the player sent. The chat line says how to get it, this shows the way without. Nobody
     * asked for a line, so it is drawn here only, waits for what the player began, and does not come back on another island.
     * A place asked for with /sbu area before keeps its way over several islands.
     */
    private void refused(String to) {
        if (alpha() || to.equals(island) || !settings.get(LINE)) return;
        var leg = onFoot(to);
        if (leg == null) return;
        var wish = memory.wish;
        var skills = Guides.skills(values);
        // The pad would send them back: what is missing is all there is to say.
        var shut = IslandWays.lacks(leg.way, skills) ? leg.way
                : IslandWays.lacks(IslandWays.to(to).getLast(), skills) ? IslandWays.to(to).getLast() : null;
        if (shut != null) {
            alerts.urgent(AreaList.island(shut.island()) + " " + shut.needs(skills), 5);
            return;
        }
        String text = (leg.warp.isEmpty() ? "" : "/warp " + leg.warp + ", then ") + step(leg) + gate(leg, to);
        // A line that is running was asked for, this one was not: it stays, and the way is only said.
        if (!values.get(GuideLine.ACTIVE).orElse(false)) {
            Vec3 feet = leg.warp.isEmpty() ? player.feet().orElse(null) : null;
            // They may have asked for a place there first.
            if (wish != null && wish.goal.island().equals(to)) walk(wish.goal, leg);
            else if (feet != null) guide(new Goal(island, Kind.PLACE, leg.way.label(), false), leg.way.at(), feet, true, null, true);
        }
        alerts.urgent(text, 5);
    }

    /** The landing closest to one of the points. One the player may not have yet has to be worth the try. */
    private static Optional<String> nearest(LandingBook book, String island, List<Point> points) {
        LandingBook.Landing best = null;
        double least = 0;
        // The first is the island's own, which everybody who has been there has.
        var all = WarpList.BUNDLED.on(island);
        String main = all.isEmpty() ? "" : all.getFirst().id();
        for (var landing : book.usable(island)) {
            double far = points.stream().mapToDouble(p -> p.distance(landing.center())).min().orElse(0)
                    + (landing.id().equals(main) || book.used(landing.id()) ? 0 : UNSURE);
            if (best != null && far >= least) continue;
            best = landing;
            least = far;
        }
        return Optional.ofNullable(best).map(LandingBook.Landing::id);
    }

    private String warp(AreaSearch search, Goal next) {
        LandingBook book = LandingBook.load(settings, warps);
        book.manual(settings.get(WarpSuggest.LANDINGS));
        var warps = WarpList.BUNDLED.towards(next.island()).stream()
                .filter(warp -> book.access(warp.id()) != LandingBook.Access.LOCKED).toList();
        var points = search.points(next);
        // A warp named like the place first, unless it needs a scroll most players do not have.
        return warps.stream().filter(warp -> !next.own() && next.same(warp.name())
                        && (warp.common() || book.access(warp.id()) == LandingBook.Access.UNLOCKED)).map(WarpList.Warp::id).findFirst()
                .or(() -> nearest(book, next.island(), points))
                .or(() -> warps.stream().map(WarpList.Warp::id).findFirst())
                // No warp lands on the Safari itself: this one stops at its entrance in Torrhus Canyon.
                .or(() -> Optional.of("safari").filter(key -> next.island().equals(key)
                        && book.access(key) != LandingBook.Access.LOCKED))
                .map(key -> " · /warp " + key).orElse("");
    }
}
