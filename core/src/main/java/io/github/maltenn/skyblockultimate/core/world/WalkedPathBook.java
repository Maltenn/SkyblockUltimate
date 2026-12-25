package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.data.WayFix;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.core.storage.SaveSlot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The {@link WalkedPaths} service: one file per public island in {@code paths/}, read and written on the
 * background worker. Places whose blocks differ per lobby stay in memory only. The ways that come with the mod
 * ({@link MappedWays}) are held beside the player's own while on their island, and never mixed into them.
 */
public final class WalkedPathBook implements WalkedPaths {
    /** The same map for everyone, on every server. A new island is left out until it is known to be one. All have mapped ways. */
    private static final Set<String> SHARED = Set.of("hub", "farming_islands", "the_park", "galatea", "torrhus_canyon",
            "gold_mine", "deep_caverns", "dwarven_mines", "spiders_den", "the_end", "crimson_isle", "backwater_bayou",
            "jerrys_workshop", "the_rift", "dungeon_hub", "safari", "lotus_atoll");
    private static final Set<String> PER_LOBBY = Set.of("crystal_hollows", "glacite_mineshafts");
    /** Of those, the ones whose tunnels are the same in every lobby. Only the structures differ, and what they close is found out on the way. */
    private static final Set<String> SAME_TUNNELS = Set.of("crystal_hollows");
    /** Hollows lobbies close after about this long, and their names are used again. */
    private static final long LOBBY_MILLIS = 520 * 60_000L;
    private static final int KEPT = 4;
    private static final int SAVE_TICKS = 1200;
    /** Ticks between two searches while nothing helps or the player leaves the way. */
    private static final int REST = 10;
    /** Blocks beside the way that still count as on it, that count as having left it, and to a way nearby. */
    private static final double ON = 1.5, OFF = 5, APPROACH = 16;
    /** Steps looked at ahead of the player: for progress, and for new walls within sight. */
    private static final int AHEAD = 6, CHECKED = 3;
    private static final double SIGHT = 8;
    /** A mapped way ends this close to its last point, and is looked for again after this many blocks without one. */
    private static final double ARRIVED = 3, MOVED = 8;
    /** The same, where a place to avoid may be all that is in the way: a few steps can change the answer. */
    private static final double STEPPED = 2;

    /**
     * @param file null for a lobby, which is never saved
     * @param map the island whose mapped ways fit, or null
     */
    private record Place(String key, Path file, String map, long since) {}

    private static final class Known {
        final WalkGraph graph;
        /** False when the file is there but could not be read: what it holds is worth more than the last minutes. */
        final boolean saves;
        long saved;

        Known(WalkGraph graph, boolean saves) {
            this.graph = graph;
            this.saves = saves;
            saved = graph.version();
        }
    }

    /** @param graph null when the file could not be read */
    private record Loaded(Place place, WalkGraph graph) {}

    /** Where the mapped ways of an island come from. Null when there are none. */
    interface Maps { MappedWays load(String island, List<WayFix> fixes) throws IOException; }

    /** @param ground null when there is nothing usable */
    private record Mapped(long visit, String map, MappedGround ground) {}

    private final ClientThread thread;
    private final Values values;
    private final Function<Id, Scheduler> scheduler;
    private final InstantSource clock;
    private final Path folder;
    private final Executor io;
    private final Consumer<String> problems;
    private final SaveSlot saves;
    private final LinkedHashMap<Place, Known> kept = new LinkedHashMap<>(8, 0.75f, true);
    private final AtomicReference<Loaded> loaded = new AtomicReference<>();
    private final AtomicReference<Mapped> mapped = new AtomicReference<>();
    /** Mapped steps that a wall closed, by island or lobby, until the game ends. */
    private final Map<String, BitSet> closed = new HashMap<>();
    /** Islands whose file did not load. It is not tried again. */
    private final Set<String> unmapped = new HashSet<>();
    private final Footing.Step step = new Footing.Step();
    private final WalkSearch search = new WalkSearch();
    private final Footing footing;
    private final WalkLearner learner;
    private Footing source;
    private Maps maps = MappedWays::load;
    private Place place;
    private Known known;
    private MappedGround ground;
    /** The steps of {@link #ground} for a map, null until somebody asks. */
    private List<Stretch> stretches;
    /** What the data repository corrects in the mapped ways. */
    private List<WayFix> fixes = List.of();
    private int learners, mappers;
    private final Map<Dangers, List<Avoided>> told = new LinkedHashMap<>();
    /** All of {@link #told}. A new list with every change, so that a trail sees it by looking at the list itself. */
    private List<Avoided> dangers = List.of();
    private long ticks, nextSave, epoch, visit;

    public WalkedPathBook(ClientThread thread, Values values, Function<Id, Scheduler> scheduler, InstantSource clock,
            Path folder, Executor io, Consumer<String> problems) {
        this.thread = Objects.requireNonNull(thread);
        this.values = Objects.requireNonNull(values);
        this.scheduler = Objects.requireNonNull(scheduler);
        this.clock = Objects.requireNonNull(clock);
        this.folder = Objects.requireNonNull(folder);
        this.io = Objects.requireNonNull(io);
        this.problems = Objects.requireNonNull(problems);
        saves = new SaveSlot(io, e -> problems.accept("Walked paths could not be saved: " + e));
        footing = new Footing() {
            @Override public boolean read(Step into) { return source != null && source.read(into); }
            @Override public boolean walkable(double x, double y, double z, double toX, double toY, double toZ) {
                return source != null && source.walkable(x, y, z, toX, toY, toZ);
            }
            @Override public boolean blocked(double x, double y, double z, double toX, double toY, double toZ) {
                return source != null && source.blocked(x, y, z, toX, toY, toZ);
            }
        };
        learner = new WalkLearner(footing);
        values.observe(SkyblockValues.ISLAND, ignored -> move());
        values.observe(SkyblockValues.SERVER, ignored -> move());
        values.observe(SkyblockValues.ALPHA, ignored -> move());
        move();
    }

    public void setFooting(Footing next) {
        source = Objects.requireNonNull(next);
    }

    /** For tests. */
    void setMaps(Maps next) {
        maps = Objects.requireNonNull(next);
    }

    /** Takes corrections to the mapped ways. New ones count at once, also on the island the player is on. */
    public void setWayFixes(List<WayFix> next) {
        thread.check("WalkedPaths.setWayFixes");
        if (fixes.equals(next)) return;
        fixes = List.copyOf(next);
        // The steps have other numbers now.
        closed.clear();
        unmapped.clear();
        map();
        epoch++;
    }

    private Place locate() {
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        String network = values.get(SkyblockValues.ALPHA).orElse(false) ? "alpha-" : "";
        if (SHARED.contains(island)) {
            // The test network can have a newer map.
            return new Place(network + island, folder.resolve(network + island + ".bin"), network.isEmpty() ? island : null, 0);
        }
        String server = values.get(SkyblockValues.SERVER).orElse("");
        if (!PER_LOBBY.contains(island) || server.isEmpty()) return null;
        String key = network + island + "@" + server;
        long now = clock.millis();
        for (Place old : kept.keySet()) {
            if (old.key.equals(key) && now - old.since <= LOBBY_MILLIS) return old;
        }
        return new Place(key, null, network.isEmpty() && SAME_TUNNELS.contains(island) ? island : null, now);
    }

    private void move() {
        Place next = locate();
        // Another server of the same island has the same map, but the player did not walk there.
        learner.stop();
        if (Objects.equals(next, place)) return;
        save();
        place = next;
        known = next == null ? null : kept.get(next);
        if (next != null && known == null) {
            if (next.file == null) open(new WalkGraph(), true);
            else load(next);
        }
        attach();
    }

    private void load(Place wanted) {
        io.execute(() -> loaded.set(new Loaded(wanted, read(wanted.file))));
        collect();
    }

    /** Null when it is there but cannot be read right now, for example held by another program. */
    private WalkGraph read(Path file) {
        try {
            var bytes = AtomicFiles.read(file, b -> WalkGraph.decode(b) != null);
            if (bytes.isPresent()) return WalkGraph.decode(bytes.get());
            if (Files.exists(file)) problems.accept("Walked paths in " + file.getFileName() + " are damaged; learning them again");
        } catch (IOException | RuntimeException e) {
            problems.accept("Walked paths could not be read: " + e);
            return null;
        }
        return new WalkGraph();
    }

    private void collect() {
        Loaded ready = known == null ? loaded.getAndSet(null) : null;
        if (ready != null && ready.place.equals(place)) {
            open(ready.graph == null ? new WalkGraph() : ready.graph, ready.graph != null);
            attach();
        }
    }

    private void open(WalkGraph graph, boolean saves) {
        known = new Known(graph, saves);
        kept.put(place, known);
        while (kept.size() > KEPT) kept.pollFirstEntry();
    }

    private void attach() {
        learner.use(known == null ? null : known.graph);
        epoch++;
        map();
    }

    /** Loads the mapped ways of this island for this visit, and drops those of the last. */
    private void map() {
        ground = null;
        stretches = null;
        long wanted = ++visit;
        if (mappers == 0 || known == null || place.map == null || unmapped.contains(place.map)) return;
        String island = place.map;
        double[][] walked = known.graph.places();
        int trims = known.graph.trims();
        BitSet walls = closed.computeIfAbsent(place.key, ignored -> new BitSet());
        var corrected = fixes.stream().filter(fix -> fix.island().equals(island)).toList();
        io.execute(() -> mapped.set(new Mapped(wanted, island, map(island, corrected, walls, walked, trims))));
        collectMapped();
    }

    private MappedGround map(String island, List<WayFix> corrected, BitSet walls, double[][] walked, int trims) {
        try {
            var ways = maps.load(island, corrected);
            if (ways != null) {
                var next = new MappedGround(ways, walls);
                next.join(walked, trims);
                return next;
            }
            problems.accept("Mapped paths for " + island + " are missing");
        } catch (IOException | RuntimeException e) {
            problems.accept("Mapped paths for " + island + " could not be read: " + e);
        }
        return null;
    }

    private void collectMapped() {
        Mapped ready = ground == null ? mapped.getAndSet(null) : null;
        if (ready == null) return;
        if (ready.ground == null && ready.visit == visit) unmapped.add(ready.map);
        if (ready.visit != visit) return;
        ground = ready.ground;
        epoch++;
    }

    @Override
    public Subscription mapped(Id owner) {
        thread.check("WalkedPaths.mapped");
        Objects.requireNonNull(owner);
        if (mappers++ == 0) map();
        return new Subscription() {
            private boolean closed;

            @Override public void close() {
                if (closed) return;
                closed = true;
                if (--mappers > 0) return;
                map();
                epoch++;
            }
        };
    }

    @Override
    public Subscription learn(Id owner) {
        thread.check("WalkedPaths.learn");
        if (learners++ == 0) learner.stop();
        Subscription task = scheduler.apply(owner).every(1, this::tick);
        return new Subscription() {
            private boolean closed;

            @Override public void close() {
                if (closed) return;
                closed = true;
                task.close();
                if (--learners == 0) {
                    learner.stop();
                    save();
                }
            }
        };
    }

    private void tick() {
        ticks++;
        if (place == null) return;
        if (known == null) {
            collect();
            return;
        }
        collectMapped();
        if (footing.read(step)) learner.step(step);
        else learner.stop();
        if (ticks >= nextSave) save();
    }

    private void save() {
        nextSave = ticks + SAVE_TICKS;
        if (known == null || place.file == null || !known.saves || known.saved == known.graph.version()) return;
        known.saved = known.graph.version();
        saves.later(place.file, known.graph.encode());
    }

    /** Saves what is pending before it returns. For shutdown. */
    public void flush() {
        save();
        saves.flush();
    }

    @Override
    public boolean here() {
        return place != null;
    }

    @Override
    public List<Stretch> mappedGround() {
        thread.check("WalkedPaths.mappedGround");
        if (ground == null) return List.of();
        if (stretches == null) {
            var ways = ground.ways;
            var all = new ArrayList<Stretch>(ways.steps() / 2);
            for (int step = 0; step < ways.steps(); step++) {
                // Once for both directions.
                if (ways.twin(step) > step || !ways.level(step) || !ground.open(step)) continue;
                all.add(new Stretch(place(ways, ways.from(step)), place(ways, ways.to(step))));
            }
            stretches = List.copyOf(all);
        }
        return stretches;
    }

    private static Vec3 place(MappedWays ways, int place) {
        return new Vec3(ways.x(place), ways.y(place), ways.z(place));
    }

    @Override
    public long known() {
        return known == null ? 0 : Math.round(known.graph.length());
    }

    @Override
    public boolean forget() {
        thread.check("WalkedPaths.forget");
        if (place == null || known == null || known.graph.size() == 0) return false;
        open(new WalkGraph(), true);
        attach();
        if (place.file != null) {
            Path backup = AtomicFiles.backupOf(place.file);
            Path broken = AtomicFiles.brokenOf(place.file);
            saves.later(place.file, known.graph.encode());
            io.execute(() -> {
                try {
                    Files.deleteIfExists(backup);
                    Files.deleteIfExists(broken);
                } catch (IOException e) {
                    problems.accept("Old walked paths could not be deleted: " + e);
                }
            });
        }
        return true;
    }

    @Override
    public Trail trail() {
        return new Following();
    }

    @Override
    public Dangers dangers(Id owner) {
        thread.check("WalkedPaths.dangers");
        Objects.requireNonNull(owner);
        return new Dangers() {
            private boolean closed;

            @Override public void set(List<Avoided> places) {
                if (closed || places.equals(told.getOrDefault(this, List.of()))) return;
                if (places.isEmpty()) told.remove(this);
                else told.put(this, List.copyOf(places));
                dangers = told.values().stream().flatMap(List::stream).toList();
            }

            @Override public void close() {
                set(List.of());
                closed = true;
            }
        };
    }

    @Override
    public Round round() {
        return new Touring();
    }

    /** The place last passed on foot, or -1 when the way does not begin where the player is. */
    private int at(Vec3 feet) {
        return learner.at(feet.x(), feet.y(), feet.z());
    }

    /** Where a way over own ground can begin: on foot the last place passed, else one close by. */
    private int from(Vec3 feet) {
        var graph = known.graph;
        int here = at(feet);
        if (here >= 0 && graph.link(here, 0) >= 0) return here;
        // A place that leads nowhere yet, such as a pillar: a way beside it helps more, unless the player just came from there.
        int beside = graph.near(feet.x(), feet.y(), feet.z(), APPROACH, APPROACH / 4, here);
        return here >= 0 && (beside < 0 || graph.linked(beside, here)) ? here : beside;
    }

    /** Whether mapped ways for this visit are still being read. */
    private boolean mapping() {
        return mappers > 0 && ground == null && place.map != null && !unmapped.contains(place.map);
    }

    /** Whether a block came up on a known step close by. An own step is forgotten then, a mapped one closed for this session. */
    private boolean closed(WalkWay way, int next, Vec3 feet) {
        for (int i = Math.max(next, 1); i < Math.min(way.size(), next + CHECKED); i++) {
            Vec3 a = way.points.get(i - 1), b = way.points.get(i);
            if (b.distanceTo(feet) > SIGHT) return false;
            int ref = way.a(i);
            if (way.kind(i) == WalkWay.OWN) {
                if (!footing.blocked(a.x(), a.y(), a.z(), b.x(), b.y(), b.z())) continue;
                known.graph.cut(ref, way.b(i));
                known.graph.cut(way.b(i), ref);
            } else {
                if (!walled(way.kind(i) == WalkWay.STEP ? ref : -1, a, b)) continue;
                if (way.kind(i) == WalkWay.STEP) ground.close(ref);
                else ground.cut(ref);
            }
            epoch++;
            return true;
        }
        return false;
    }

    /**
     * A mapped step is a straight line over ground nobody measured in between: it may pass below the top of a rise, so
     * it takes a wall that also stands a block higher. Drops, ladders and leaps are no lines to walk along.
     */
    private boolean walled(int step, Vec3 a, Vec3 b) {
        if (step >= 0 && !ground.ways.level(step)) return false;
        return footing.blocked(a.x(), a.y(), a.z(), b.x(), b.y(), b.z())
                && footing.blocked(a.x(), a.y() + 1, a.z(), b.x(), b.y() + 1, b.z());
    }

    private final class Following implements Trail {
        private double x, y, z;
        private long made = -1, rested;
        private int trims;
        /** The walked place the last search began at, and where the player was. */
        private int start = -1;
        private Vec3 origin;
        /** How far the player goes from there before no way is asked for again. */
        private double again;
        private WalkWay way;
        private int next;
        private boolean joined;
        private Route route = Route.NONE;
        private WalkAvoid avoid;
        /** What this trail alone keeps out of, and the dangers it last heard of. */
        private List<Avoided> own = List.of(), heard = List.of();
        /** The point of the way beside the player that the line goes to first, or null for the next one on it. */
        private Vec3 bend;

        @Override
        public void avoid(List<Avoided> places) {
            if (places.equals(own)) return;
            own = List.copyOf(places);
            keepOut();
        }

        private void keepOut() {
            heard = dangers;
            var all = new ArrayList<>(own);
            all.addAll(heard);
            avoid = all.isEmpty() ? null : new WalkAvoid(all);
            made = -1;
        }

        @Override
        public Route to(Vec3 feet, Vec3 target) {
            return kept(feet, target.x(), target.y(), target.z());
        }

        @Override
        public Route to(Vec3 feet, double x, double z) {
            return kept(feet, x, Double.NaN, z);
        }

        private Route kept(Vec3 feet, double tx, double ty, double tz) {
            if (heard != dangers) keepOut();
            follow(feet, tx, ty, tz);
            if (avoid == null || route.isEmpty() || beginsClear(feet)) return route;
            // The way keeps out, but not the straight stretch to it from here. Another may begin on this side.
            if (ticks < rested) return Route.NONE;
            search(feet);
            return route.isEmpty() || beginsClear(feet) ? route : Route.NONE;
        }

        /** Whether the straight stretch from the player to the line keeps out, if need be by way of the ground beside them. */
        private boolean beginsClear(Vec3 feet) {
            avoid.stand(feet);
            if (avoid.open(feet, way.points.get(next))) {
                if (bend != null) show();
                return true;
            }
            if (next == 0 || way.ground.get(next) == Ground.LEAP) return false;
            Vec3 a = way.points.get(next - 1), b = way.points.get(next);
            double t = along(a, b, feet);
            Vec3 beside = a.add((b.x() - a.x()) * t, (b.y() - a.y()) * t, (b.z() - a.z()) * t);
            if (!avoid.open(feet, beside)) return false;
            if (bend == null || bend.distanceTo(beside) > 1 || !avoid.open(feet, bend)) show(beside);
            return true;
        }

        private Route follow(Vec3 feet, double tx, double ty, double tz) {
            if (learners == 0 || known == null) {
                made = -1;
                return route = Route.NONE;
            }
            if (made == epoch && trims == known.graph.trims() && tx == x && tz == z && Double.compare(ty, y) == 0) {
                if (way == null ? !moved(feet) : advance(feet)) return route;
                if (made == epoch && ticks < rested) return route;
            }
            x = tx;
            y = ty;
            z = tz;
            search(feet);
            return route;
        }

        private boolean moved(Vec3 feet) {
            return start != from(feet) || (ground != null || avoid != null) && origin.distanceTo(feet) > again;
        }

        private void search(Vec3 feet) {
            var graph = known.graph;
            rested = ticks + REST;
            route = Route.NONE;
            origin = feet;
            again = avoid == null ? MOVED : STEPPED;
            // Each try ends at a way that is still open or closes a step that is not.
            do {
                start = from(feet);
                way = start < 0 && ground == null ? null
                        : search.find(graph, start, start == at(feet), ground, footing, feet, x, y, z, avoid);
                next = 0;
            } while (way != null && closed(way, 0, feet));
            made = epoch;
            trims = graph.trims();
            if (way == null) return;
            joined = own(0) ? start == at(feet) : way.gap <= ON;
            show();
            advance(feet);
        }

        private boolean own(int point) {
            return way.ground.get(point) == Ground.WALKED;
        }

        /** Moves along with the player. False when they left the way or it is closed now. */
        private boolean advance(Vec3 feet) {
            int best = -1;
            double nearest = OFF;
            for (int i = Math.max(next, 1); i < Math.min(way.size(), next + AHEAD); i++) {
                double d = aside(i, feet);
                if (d < nearest) {
                    nearest = d;
                    best = i;
                }
            }
            if (nearest > ON) {
                if (best < 0 || own(best)) {
                    if (joined) return best >= 0;
                    return own(0) ? start == from(feet) : way.points.get(next).distanceTo(feet) <= way.gap + OFF;
                }
                // Nobody walks exactly where the map says. Beside it, go on step by step, so that no bend is cut through a wall.
                int here = Math.max(next, 1);
                if (best > here) {
                    double on = aside(here, feet), after = aside(here + 1, feet);
                    if (Math.min(on, after) > OFF) return false;
                    best = after < on ? here + 1 : here;
                }
            } else if (best == next && joined && best < way.size() - 1) return true;
            else joined = true;
            if (best == way.size() - 1 && way.points.getLast().distanceTo(feet) <= (own(best) ? ON : ARRIVED)) {
                way = null;
                start = from(feet);
                origin = feet;
                again = MOVED;
                route = Route.NONE;
                return true;
            }
            if (best == next && !route.isEmpty() && route.joined() == joined) return true;
            next = best;
            if (closed(way, next, feet)) return false;
            show();
            return true;
        }

        /** Blocks beside the step to this point. A leap has no ground: only its far end counts. */
        private double aside(int point, Vec3 feet) {
            Vec3 to = way.points.get(point);
            return way.ground.get(point) == Ground.LEAP ? to.distanceTo(feet) : beside(way.points.get(point - 1), to, feet);
        }

        private void show() {
            show(null);
        }

        private void show(Vec3 begin) {
            bend = begin;
            var points = way.points.subList(next, way.size());
            var made = way.ground.subList(next, way.size());
            if (begin != null) {
                points = new ArrayList<>(points);
                points.addFirst(begin);
                made = new ArrayList<>(made);
                made.addFirst(made.getFirst());
            }
            // A column has no height of its own: end at eye level, as the straight line does.
            route = new Route(points, joined, new Vec3(x, Double.isNaN(y) ? way.points.getLast().y() + 1 : y, z), made);
        }
    }

    /** One piece of work for the worker: the distances between places, or an order over them. */
    private static final class Job {
        final long epoch;
        final boolean orders;
        WalkLegs legs;
        List<Integer> order;
        /** Written last by the worker: what it found is read only after it. */
        volatile boolean done;
        volatile boolean dropped;

        Job(long epoch, boolean orders) {
            this.epoch = epoch;
            this.orders = orders;
        }
    }

    /**
     * The distances between all places are worked out once and serve every later order. On the client thread an order
     * takes one search from the player, as a way does, and new distances a copy of the known ground.
     */
    private final class Touring implements Round {
        private List<Vec3> places = List.of();
        private List<Integer> before = List.of(), order;
        private long made;
        private Vec3 origin;
        private WalkLegs legs;
        private Job job;

        @Override
        public void over(List<Vec3> next, List<Integer> followed) {
            places = List.copyOf(next);
            before = List.copyOf(followed);
            order = null;
            if (job != null && job.orders) drop();
        }

        @Override
        public List<Integer> from(Vec3 feet) {
            if (learners == 0 || place == null || places.isEmpty()) {
                drop();
                origin = null;
                return order = List.of();
            }
            if (known == null || mapping()) return null;
            if (order != null) {
                boolean stuck = order.isEmpty() && (origin == null || origin.distanceTo(feet) > 2 * MOVED);
                if (made == epoch && !stuck) return order;
                if (!order.isEmpty()) before = order;
                order = null;
            }
            if (job != null && job.epoch != epoch) drop();
            while (true) {
                if (job != null) {
                    if (!job.done) return null;
                    Job ready = job;
                    job = null;
                    if (ready.order != null) return found(ready.order);
                    legs = ready.legs;
                }
                if (legs == null || !legs.serve(epoch, known.graph, places)) measure();
                else {
                    origin = feet;
                    int own = WalkedPathBook.this.from(feet);
                    double[] starts = search.reach(known.graph, own, own == at(feet), ground, footing, feet, legs.spots(places));
                    if (Arrays.stream(starts).allMatch(Double::isInfinite)) return found(List.of());
                    arrange(starts);
                }
            }
        }

        private List<Integer> found(List<Integer> next) {
            made = epoch;
            return order = next;
        }

        private void measure() {
            if (ground != null) ground.join(known.graph);
            var graph = known.graph.copy();
            var mapped = ground == null ? null : ground.copy();
            var wanted = places;
            run(new Job(epoch, false), next -> next.legs = WalkLegs.measure(next.epoch, graph, mapped, wanted, () -> next.dropped));
        }

        private void arrange(double[] starts) {
            var from = legs;
            var wanted = places;
            var followed = before;
            run(new Job(epoch, true), next -> next.order = from.order(starts, wanted, followed));
        }

        private void run(Job next, Consumer<Job> work) {
            job = next;
            io.execute(() -> {
                try {
                    if (!next.dropped) work.accept(next);
                } catch (RuntimeException e) {
                    problems.accept("No round over known paths: " + e);
                    next.order = List.of();
                }
                next.done = true;
            });
        }

        private void drop() {
            if (job != null) job.dropped = true;
            job = null;
        }
    }

    /** How far along the line from a to b the point nearest to p is, 0 to 1. */
    private static double along(Vec3 a, Vec3 b, Vec3 p) {
        double dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z();
        double length = dx * dx + dy * dy + dz * dz;
        return length == 0 ? 0 : Math.clamp(((p.x() - a.x()) * dx + (p.y() - a.y()) * dy + (p.z() - a.z()) * dz) / length, 0, 1);
    }

    private static double beside(Vec3 a, Vec3 b, Vec3 p) {
        double dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z(), t = along(a, b, p);
        double ox = p.x() - a.x() - t * dx, oy = p.y() - a.y() - t * dy, oz = p.z() - a.z() - t * dz;
        return Math.sqrt(ox * ox + oy * oy + oz * oz);
    }
}
