package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

@RegisterFeature(id = "garden.pest_finder", islands = {"garden"}, ownOnly = true)
public final class PestFinder implements Feature {
    public static final ValueKey<String> PLOT = ValueKey.of("garden.plot", String.class);
    public static final ValueKey<Long> PLOT_PESTS = ValueKey.of("garden.plot_pests", Long.class);
    public static final ValueKey<Long> INFESTED = ValueKey.of("garden.infested_plots", Long.class);
    public static final ValueKey<String> NEXT_PLOT = ValueKey.of("garden.pest_next_plot", String.class);
    public static final ValueKey<Long> NEXT_DISTANCE = ValueKey.of("garden.pest_next_distance", Long.class);
    public static final ValueKey<Long> NEXT_COUNT = ValueKey.of("garden.pest_next_count", Long.class);
    public static final ValueKey<Boolean> NEXT_EXACT = ValueKey.of("garden.pest_next_exact", Boolean.class);
    public static final ValueKey<Long> VISIBLE = ValueKey.of("garden.pests_visible", Long.class);
    public static final ValueKey<Double> NEAREST = ValueKey.of("garden.pest_nearest_distance", Double.class);
    public static final ValueKey<String> GUESS_PLOT = ValueKey.of("garden.pest_guess_plot", String.class);
    public static final ValueKey<Long> GUESS_DISTANCE = ValueKey.of("garden.pest_guess_distance", Long.class);
    public static final ValueKey<String> GUESS_KIND = ValueKey.of("garden.pest_guess_kind", String.class);
    public static final ValueKey<String> LAYOUT = ValueKey.of("garden.plot_layout", String.class);

    private static final String PREFIX = "garden.pest_finder.";
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<String> SHOW_WHEN = Setting.choice(PREFIX + "show_when", "always", "always", "vacuum").onlyIf(MARKERS);
    public static final Setting<Long> VACUUM_SECONDS = Setting.wholeNumber(PREFIX + "vacuum_seconds", 10, 0, 60).onlyIf(SHOW_WHEN, "vacuum");
    public static final Setting<Boolean> THROUGH_WALLS = Setting.toggle(PREFIX + "through_walls", false);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true).onlyIf(MARKERS);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true).onlyIf(MARKERS);
    public static final Setting<Boolean> HIDE_CURRENT = Setting.toggle(PREFIX + "hide_current", true).more().onlyIf(MARKERS);
    public static final Setting<Long> MAX_MARKERS = Setting.wholeNumber(PREFIX + "max_markers", 8, 1, 24).onlyIf(MARKERS);
    public static final Setting<String> PLOT_COLOR = Setting.color(PREFIX + "plot_color", "FFFF5555").onlyIf(MARKERS);
    public static final Setting<Boolean> PEST_OUTLINES = Setting.toggle(PREFIX + "pest_outlines", true);
    /** Their name tags show the name already, so with a name this adds how far they are. */
    public static final Setting<String> MARK = MarkStyle.seen(PREFIX + "pest_mark", MarkStyle.OUTLINE).onlyIf(PEST_OUTLINES);
    public static final Setting<String> PEST_COLOR = Setting.color(PREFIX + "pest_color", "FFFFAA00").onlyIf(PEST_OUTLINES);
    public static final Setting<String> WANTED_COLOR = Setting.color(PREFIX + "wanted_color", "FF55FF55");
    public static final Setting<Boolean> GUESS = Setting.toggle(PREFIX + "guess", true).more();
    public static final Setting<Long> GUESS_SECONDS = Setting.wholeNumber(PREFIX + "guess_seconds", 20, 5, 60).onlyIf(GUESS);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", false).more();
    public static final Setting<Boolean> CLEAR_TITLE = Setting.toggle(PREFIX + "clear_title", false).more();

    // 2026-12-14 recording, after private-use icons are removed: "Plot - 14 \uE07F x1" becomes two spaces.
    /** Source: testkit recordings/live/2026-12-14-guide-1.jsonl, SkyHanni PestApi.kt (scoreboard.plot.pests); VERIFIED */
    static final TextPattern SIDEBAR = TextPattern.of("sidebar.garden.plot_pests",
            "(?:Plot - (?<plot>.+?)|The Garden)  ?x(?<count>\\d+)", "Plot - 14  x1", "The Garden  x8",
            "The Garden  x1", "Plot - 4  x1");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni GardenPlotApi.kt, Skyblocker GardenPlots.java; VERIFIED */
    static final TextPattern CONFIGURE = TextPattern.of("menu.garden.configure_plots",
            "Configure Plots", "Configure Plots");
    /** Five features ask for this title. */
    static final TitleMatch CONFIGURE_MENU = new TitleMatch(CONFIGURE);
    /**
     * Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni PestApi.kt (inventory), SkyOcean DeskPestHighlight.kt; VERIFIED.
     * The pest icon is private-use (removed by CleanText, leaving two spaces); the optional ൠ is the
     * form SkyOcean matches, kept so a visible glyph does not break the read.
     */
    static final TextPattern LORE = TextPattern.anchored("menu.garden.plot_pests", "This plot has ",
            "(?:ൠ )?This plot has (?<count>\\d+) +(?:ൠ +)?Pests?!", "This plot has 1  Pest!", "This plot has 2  Pests!",
            "This plot has 5  Pests!", "ൠ This plot has 2 ൠ Pests!");
    static final String TRAIL_PARTICLE = "minecraft:angry_villager"; // SkyHanni PestParticleWaypoint.kt; not in a capture.
    private static final int FLOOR_Y = 66; // Unverified.
    private final TextMemo<Boolean> species = new TextMemo<>(name ->
            GardenPatterns.PEST.compiled().matcher(name).matches());
    private String plotText = "";
    private Set<String> parsedPlots = Set.of();

    // Like CrystalNucleus, keep only plain data across island activations, scoped to this session.
    private record Session(String profile, PlotGrid grid) {}
    private static final Map<Values, Session> SESSIONS = new WeakHashMap<>();
    private final Map<String, PlotCounts.Reading> menu = new HashMap<>();
    private PlotGrid grid;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Mobs mobs;
    private PlayerPosition position;
    private Particles particles;
    private WorldShapes.Handle shapes, bodies;
    private List<Shape> drawn = List.of(), drawnBodies = List.of();
    private Subscription scanning, watching;
    private TrailSolver trail = new TrailSolver();
    private TrailSolver.Guess guess;
    private long guessedAt, cleared;
    private Long putAway;
    private boolean vacuum;
    private Set<String> previous = Set.of();
    private String server;
    private String current = "";
    private int sidebarCount;
    private boolean pendingLearn;
    private ValuePublisher<String> plot;
    private ValuePublisher<Long> plotPests;
    private ValuePublisher<Long> infested;
    private ValuePublisher<String> nextPlot;
    private ValuePublisher<Long> nextDistance;
    private ValuePublisher<Long> nextCount;
    private ValuePublisher<Boolean> nextExact;
    private ValuePublisher<Long> visible;
    private ValuePublisher<Double> nearest;
    private ValuePublisher<String> guessPlot;
    private ValuePublisher<Long> guessDistance;
    private ValuePublisher<String> guessKind;
    private ValuePublisher<String> layout;
    record Plot(String tab, String learned, double distance, int pests, boolean exact, boolean standing) {}
    record Route(List<Plot> plots, String here) {}
    static final ValueKey<Route> ROUTE = ValueKey.of("garden.pest_route", Route.class);
    private ValuePublisher<Route> snapshot;

    @Override
    public void activate(FeatureContext ctx) {
        GardenReadings.PESTS.join(ctx);
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        alerts = ctx.service(Alerts.class);
        triggers = ctx.service(Triggers.class);
        clock = ctx.service(InstantSource.class);
        mobs = ctx.service(Mobs.class);
        position = ctx.service(PlayerPosition.class);
        particles = ctx.service(Particles.class);
        shapes = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        bodies = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        bodies.category(MarkerLook.HELPERS);
        bodies.living();
        bodies.style(MARK);
        shapes.meaning(0xFF5555, Tone.DANGER);
        bodies.meaning(0xFFAA00, Tone.WARNING);
        shapes.meaning(0xFFAA00, Tone.WARNING);
        shapes.category(MarkerLook.HELPERS);
        shapes.living();
        snapshot = ctx.own(values.publish(ROUTE));
        plot = ctx.own(values.publish(PLOT));
        plotPests = ctx.own(values.publish(PLOT_PESTS));
        infested = ctx.own(values.publish(INFESTED));
        nextPlot = ctx.own(values.publish(NEXT_PLOT));
        nextDistance = ctx.own(values.publish(NEXT_DISTANCE));
        nextCount = ctx.own(values.publish(NEXT_COUNT));
        nextExact = ctx.own(values.publish(NEXT_EXACT));
        visible = ctx.own(values.publish(VISIBLE));
        nearest = ctx.own(values.publish(NEAREST));
        guessPlot = ctx.own(values.publish(GUESS_PLOT));
        guessDistance = ctx.own(values.publish(GUESS_DISTANCE));
        guessKind = ctx.own(values.publish(GUESS_KIND));
        layout = ctx.own(values.publish(LAYOUT));
        ctx.own((Subscription) this::stop);
        profile(values.get(SkyblockValues.PROFILE_ID));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            profile(id);
            // After a warp the plot on the sidebar came before the id and does not repeat itself.
            if (id.isPresent()) {
                sidebar(ctx.service(SkyblockState.class).sidebar());
                refresh();
            }
        }));
        server = values.get(SkyblockValues.SERVER).orElse("");
        ctx.own(values.observe(SkyblockValues.SERVER, id -> {
            if (!server.isEmpty()) reset();
            server = id.orElse("");
        }));
        ctx.on(SidebarChanged.class, e -> sidebar(e.sidebar()));
        ctx.on(MobsUpdated.class, e -> {
            if (e.self().isEmpty() && mobs.player().isEmpty()) reset();
        });
        // A new world may have the same alive total and plot list. Resume on fresh tab data
        // even when publishing the same values did not notify observers.
        ctx.on(TabWidgetChanged.class, e -> {
            if (scanning == null && e.name().equals("Pests") && e.widget().isPresent()) {
                alive(values.get(Pests.ALIVE));
            }
        });
        ctx.on(MenuChanged.class, e -> e.menu().ifPresent(this::readMenu));
        ctx.on(ParticleSeen.class, this::particle);
        ctx.own(values.observe(Pests.ALIVE, this::alive));
        ctx.own(values.observe(Pests.PLOTS, ignored -> {
            if (scanning == null) alive(values.get(Pests.ALIVE));
            refresh();
        }));
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> held()));
        ctx.own(settings.onChange(GUESS, ignored -> watches()));
        sidebar(ctx.service(SkyblockState.class).sidebar());
        held();
        ctx.scheduler().every(5, this::refresh);
    }

    private void profile(Optional<String> id) {
        String key = id.orElse("");
        Session session = SESSIONS.get(values);
        boolean first = grid == null;
        // A warp hides the profile id for a moment: that is no other profile.
        if (session == null || !key.isEmpty() && !session.profile.equals(key)) {
            session = new Session(key, new PlotGrid());
            SESSIONS.put(values, session);
        }
        boolean same = grid == session.grid;
        grid = session.grid;
        layout.set(grid.layout());
        // The id comes after the tab list. What was read since the warp stays, and is not told again.
        if (same && !first && !key.isEmpty()) return;
        reset();
        alive(values.get(Pests.ALIVE));
    }

    private void reset() {
        stop();
        menu.clear();
        current = "";
        pendingLearn = false;
        sidebarCount = 0;
        cleared = 0;
        previous = Set.of();
        putAway = null;
        clearValues();
    }

    private void stop() {
        species.clear();
        plotText = "";
        parsedPlots = Set.of();
        snapshot.clear();
        if (scanning != null) scanning.close();
        scanning = null;
        watches();
        trail = new TrailSolver();
        guess = null;
    }

    private void clearValues() {
        setShapes(List.of(), List.of());
        plot.clear();
        plotPests.clear();
        infested.clear();
        visible.clear();
        nearest.clear();
        clearNext();
        clearGuess();
    }

    private void alive(Optional<Long> total) {
        if (total.orElse(0L) > 0) {
            if (scanning == null) scanning = mobs.need();
            watches();
            return;
        }
        boolean announce = scanning != null && total.isPresent();
        stop();
        clearValues();
        if (announce) {
            changes(Set.of(), List.of());
            triggers.fire(Id.of("garden.pests_clear"), Map.of("plots_cleared", cleared));
            if (settings.get(CLEAR_TITLE)) {
                alerts.notice(GardenHud.PEST_ICON, "Garden clear", 1.5);
                alerts.sound(Alerts.Sound.PING);
            }
        }
        previous = Set.of();
        cleared = 0;
        menu.clear();
    }

    private void held() {
        boolean holding = values.get(SkyblockValues.HELD_ITEM).filter(i -> i.id().contains("VACUUM")).isPresent();
        if (vacuum && !holding) putAway = clock.millis();
        vacuum = holding;
        watches();
    }

    private void watches() {
        if (vacuum && scanning != null && settings.get(GUESS) && particles.available()) {
            if (watching == null) watching = particles.watch(Set.of(TRAIL_PARTICLE));
        } else if (watching != null) {
            watching.close();
            watching = null;
            if (!settings.get(GUESS)) trail = new TrailSolver();
        }
    }

    private Optional<Vec3> feet() {
        return position.feet().or(mobs::player);
    }

    private void sidebar(Sidebar board) {
        var area = SprayPatterns.PLOT.compiled().matcher(values.get(SkyblockValues.AREA).orElse(""));
        current = area.matches() ? area.group("plot").strip() : "";
        sidebarCount = 0;
        var match = SIDEBAR.compiled().matcher("");
        for (String line : board.lines()) {
            if (match.reset(line).matches()) {
                if (current.equals(match.group("plot"))) sidebarCount = count(match.group("count"));
                break;
            }
        }
        // On another player's Garden these are that player's plot names.
        pendingLearn = !current.isEmpty() && !values.get(SkyblockValues.GUEST).orElse(false);
        if (pendingLearn) position.feet().ifPresent(this::learn);
    }

    private static int count(String raw) {
        return (int) Math.min(8, GardenTab.number(raw).orElse(0));
    }

    private void learn(Vec3 p) {
        String before = grid.layout();
        grid.learn(current, p.x(), p.z());
        pendingLearn = false;
        check(before);
    }

    private void check(String before) {
        layout.set(grid.layout());
        if (!before.equals(grid.layout()) && grid.layout().equals("corrected")) {
            System.getLogger(PestFinder.class.getName()).log(System.Logger.Level.INFO,
                    "Garden plot layout differs from the table. Using learned cells.");
        }
    }

    private void readMenu(Menu screen) {
        if (!CONFIGURE_MENU.test(screen.title())) return;
        String before = grid.layout();
        var plot = new LineMatcher(SprayPatterns.MENU_PLOT);
        var pests = new LineMatcher(LORE);
        for (var item : screen.items()) {
            var match = plot.of(item.name());
            if (match == null) continue;
            String name = match.group("plot").strip();
            var cell = new PlotGrid.Cell(item.slot() % 9 - 2, item.slot() / 9);
            if (cell.col() < 0 || cell.col() > 4 || cell.row() > 4 || cell.equals(new PlotGrid.Cell(2, 2))) continue;
            grid.learn(name, cell);
            menu.remove(name);
            for (String line : item.lore()) {
                var lore = pests.of(line.strip());
                if (lore != null) {
                    menu.put(name, new PlotCounts.Reading(count(lore.group("count")), clock.millis()));
                    break;
                }
            }
        }
        check(before);
    }

    /** Tab numbers can name the same cells as custom sidebar and menu names. */
    private String tabName(String name, Set<String> plots) {
        if (plots.contains(name) || name.isEmpty()) return name;
        var cell = grid.cell(name);
        if (cell.isEmpty()) return name;
        for (String candidate : plots) if (cell.equals(grid.cell(candidate))) return candidate;
        return name;
    }

    private void changes(Set<String> plots, List<PlotCounts.Count> counts) {
        if (previous.equals(plots)) return;
        for (String old : previous) {
            if (!plots.contains(old)) {
                cleared++;
                triggers.fire(Id.of("garden.pest_plot_cleared"), Map.of("plot", old));
                menu.keySet().removeIf(name -> tabName(name, previous).equals(old));
            }
        }
        for (var count : counts) {
            if (!previous.contains(count.plot())) {
                triggers.fire(Id.of("garden.pest_plot_infested"),
                        Map.of("plot", count.plot(), "pests", (long) count.pests()));
            }
        }
        previous = plots;
    }

    private record Target(PlotCounts.Count count, double distance) {
        String name() { return count.plot(); }
    }
    private static final Comparator<Target> ROUTE_ORDER = Comparator.comparingDouble(Target::distance)
            .thenComparingInt(t -> -t.count.pests());

    private void refresh() {
        if (scanning == null) return;
        long now = clock.millis();
        Vec3 player = feet().orElse(null);
        if (player != null && pendingLearn && !current.isEmpty()) learn(player);
        String raw = values.get(Pests.PLOTS).orElse("");
        if (!raw.equals(plotText)) {
            parsedPlots = PlotCounts.parse(raw);
            plotText = raw;
        }
        Set<String> plots = parsedPlots;
        int total = (int) Math.min(8, values.get(Pests.ALIVE).orElse(0L));
        String here = current;
        if (here.isEmpty() && player != null) here = grid.plotAt(player.x(), player.z()).orElse("");
        if (here.isEmpty()) {
            plot.clear();
            plotPests.clear();
        } else {
            plot.set(here);
            plotPests.set((long) sidebarCount);
        }
        String standing = tabName(here, plots);
        infested.set((long) plots.size());
        species.begin(GardenPatterns.PEST.compiled());
        List<Mob> pests = new ArrayList<>(total);
        Vec3 closest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        Map<String, Integer> seen = new HashMap<>();
        for (Mob mob : mobs.nearby()) {
            if (pests.size() == total) break;
            if (!species.get(mob.name())) continue;
            pests.add(mob);
            Vec3 pos = mob.position();
            if (player != null) {
                double distance = player.distanceTo(pos);
                if (closest == null || distance < nearestDistance) {
                    closest = pos;
                    nearestDistance = distance;
                }
            }
            var name = grid.plotAt(pos.x(), pos.z());
            if (name.isPresent()) seen.merge(tabName(name.get(), plots), 1, Integer::sum);
        }
        visible.set((long) pests.size());
        if (closest == null) nearest.clear();
        else nearest.set(Math.round(nearestDistance * 10) / 10.0);
        Map<String, PlotCounts.Reading> readings = new HashMap<>();
        menu.forEach((name, reading) -> readings.put(tabName(name, plots), reading));
        Set<String> covered = new HashSet<>();
        if (player != null) {
            for (String name : plots) {
                if (grid.cell(name).filter(c -> c.covered(player, 40)).isPresent()) covered.add(name);
            }
        }
        var counts = PlotCounts.resolve(plots, total, standing, sidebarCount, seen, covered, readings, now);
        changes(plots, counts);
        List<Plot> summary = new ArrayList<>(counts.size());
        List<Target> route = new ArrayList<>(counts.size());
        for (var count : counts) {
            String tab = count.plot();
            var cell = grid.cell(tab);
            String learned = "";
            double distance = Double.POSITIVE_INFINITY;
            if (cell.isPresent()) {
                String name = grid.plotAt(cell.get()).orElse("");
                if (!name.equals(tab)) learned = name;
                if (player != null) distance = cell.get().distance(player);
                route.add(new Target(count, distance));
            }
            summary.add(new Plot(tab, learned, distance, count.pests(), count.exact(), tab.equals(standing)));
        }
        snapshot.set(new Route(List.copyOf(summary), here));
        route.sort(ROUTE_ORDER);
        Target next = null;
        if (player != null) {
            for (Target target : route) {
                if (!target.name().equals(standing)) {
                    next = target;
                    break;
                }
            }
        }
        if (next == null) {
            clearNext();
        } else {
            nextPlot.set(next.name());
            nextDistance.set(Math.round(next.distance));
            nextCount.set((long) next.count.pests());
            nextExact.set(next.count.exact());
        }
        updateGuess(now, player, plots, pests);
        draw(now, route, next, standing, pests, Optional.ofNullable(closest));
    }

    private void clearNext() {
        nextPlot.clear();
        nextDistance.clear();
        nextCount.clear();
        nextExact.clear();
    }

    private void particle(ParticleSeen event) {
        if (watching == null || !TRAIL_PARTICLE.equals(event.type())) return;
        if (trail.ended(event.atMillis())) refresh();
        feet().ifPresent(p -> {
            if (trail.accept(event, p)) clearGuess();
        });
    }

    private void clearGuess() {
        guess = null;
        guessPlot.clear();
        guessKind.clear();
        guessDistance.clear();
    }

    private void updateGuess(long now, Vec3 player, Set<String> plots, List<Mob> pests) {
        boolean fresh = trail.ended(now);
        if (fresh) {
            guess = trail.finish(grid, plots, pests.stream().map(Mob::position).toList()).orElse(null);
            guessedAt = now;
        }
        if (guess == null || player == null || !settings.get(GUESS)
                || now - guessedAt >= 1000 * settings.get(GUESS_SECONDS)
                || player.distanceTo(guess.point()) <= 4 || !plots.contains(tabName(guess.plot(), plots))) {
            clearGuess();
            return;
        }
        String kind = guess.plotOnly() ? "plot" : "spot";
        long distance = Math.round(player.distanceTo(guess.point()));
        guessPlot.set(guess.plot());
        guessKind.set(kind);
        guessDistance.set(distance);
        if (fresh) triggers.fire(Id.of("garden.pest_guess"),
                Map.of("plot", guess.plot(), "kind", kind, "distance", distance));
    }

    private void draw(long now, List<Target> route, Target next, String standing, List<Mob> pests,
            Optional<Vec3> closest) {
        List<Shape> output = new ArrayList<>();
        int color = ColorCode.of(settings.get(PEST_COLOR), PEST_COLOR);
        boolean show = settings.get(SHOW_WHEN).equals("always") || vacuum
                || putAway != null && now - putAway < 1000 * settings.get(VACUUM_SECONDS);
        if (settings.get(MARKERS) && show) {
            int red = ColorCode.of(settings.get(PLOT_COLOR), PLOT_COLOR);
            boolean walls = settings.get(THROUGH_WALLS);
            long remaining = settings.get(MAX_MARKERS);
            boolean hideCurrent = settings.get(HIDE_CURRENT);
            for (Target target : route) {
                if (hideCurrent && target.name().equals(standing)) continue;
                if (remaining-- == 0) break;
                plotMarker(output, target, target == next, red, walls);
            }
        }
        List<Shape> seen = new ArrayList<>();
        if (settings.get(PEST_OUTLINES)) {
            String wanted = wanted();
            int special = ColorCode.of(settings.get(WANTED_COLOR), WANTED_COLOR);
            for (Mob mob : pests) {
                int tint = mob.name().equalsIgnoreCase(wanted) ? special : color;
                Box box = mob.box().orElseGet(() -> Box.around(mob.position(), 0.8, 0.8)).grow(0.1);
                seen.add(new Shape.Outline(box, tint, false, false));
                Vec3 top = new Vec3(box.center().x(), box.max().y() + 1, box.center().z());
                // Its name already stands over it, so only how far, and above that name.
                seen.add(new Shape.Label(top, "", tint, false, true));
            }
        }
        if (guess != null) {
            Vec3 point = guess.point();
            output.add(new Shape.Beam(point, color));
            output.add(new Shape.Outline(Box.around(point, 1, 1), color, false, false));
            output.add(new Shape.Label(point.add(0, 1.5, 0),
                    guess.plotOnly() ? "Pest · Plot " + guess.plot() : "Pest", color, false, true));
        }
        if (settings.get(LINE)) {
            Vec3 destination = guess != null ? guess.point() : closest.orElseGet(() ->
                    next == null ? null : grid.centre(next.name(), FLOOR_Y));
            if (destination != null) mobs.player().ifPresent(p ->
                    output.add(new Shape.Line(p.add(0, 1.62, 0), destination, color, false)));
        }
        setShapes(output, seen);
    }

    /** The pest worth going for first: it drops the crop of your contest, or else the one your disc calls. */
    private String wanted() {
        var contest = values.get(ContestMedals.CROP).flatMap(crop -> SprayTable.target(crop, true));
        return contest.isPresent() ? contest.get().pest() : values.get(GardenStereo.PEST).orElse("");
    }

    private void setShapes(List<Shape> output, List<Shape> pests) {
        if (!drawnBodies.equals(pests)) bodies.set(drawnBodies = List.copyOf(pests));
        if (drawn.equals(output)) return;
        drawn = List.copyOf(output);
        shapes.set(drawn);
    }

    private void plotMarker(List<Shape> output, Target t, boolean next, int color, boolean walls) {
        Vec3 base = grid.centre(t.name(), FLOOR_Y);
        if (settings.get(OUTLINE)) {
            output.add(new Shape.Outline(grid.box(t.name(), FLOOR_Y, 12), color, false, walls));
        }
        if (settings.get(BEAM)) {
            // Beam has no depth override. A filled column keeps guide lines depth-tested.
            if (walls) output.add(new Shape.Outline(Box.around(base, 0.3, 320 - FLOOR_Y), color, true, true));
            else output.add(new Shape.Beam(base, color));
        }
        String text = (next ? "Next · " : "") + "Plot " + t.name() + " · " + t.count.pests()
                + (t.count.exact() ? t.count.pests() == 1 ? " pest" : " pests" : "+ pests");
        int brighter = (color & 0xff000000) | ((color & 0xfefefe) >>> 1) + 0x808080;
        output.add(new Shape.Label(base.add(0, 8, 0), text, next ? brighter : color, walls, true));
    }
}
