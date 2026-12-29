package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AreaChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.features.mining.NucleusRun.Status;
import io.github.maltenn.skyblockultimate.features.mining.StructureLocations.Source;
import io.github.maltenn.skyblockultimate.features.mining.StructureLocations.Visit;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import java.time.InstantSource;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.WeakHashMap;

@RegisterFeature(id = "mining.nucleus", islands = {MiningTab.CRYSTAL_HOLLOWS})
public final class CrystalNucleus implements Feature {
    public static final Setting<Boolean> WAYPOINTS = Setting.toggle("mining.nucleus.waypoints", true);
    public static final Setting<Boolean> NUCLEUS_WAYPOINT = Setting.toggle("mining.nucleus.nucleus_waypoint", true);
    public static final Setting<Boolean> HUD = Setting.toggle("mining.nucleus.hud", true);
    public static final Setting<Boolean> PARTY_COORDS = Setting.toggle("mining.nucleus.party_coords", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("mining.nucleus.chat", false);
    public static final Setting<Boolean> ALERT_READY = Setting.toggle("mining.nucleus.alert_ready", true);

    static final ValueKey<Long> FOUND = ValueKey.of("mining.nucleus_found", Long.class);
    static final ValueKey<Long> PLACED = ValueKey.of("mining.nucleus_placed", Long.class);
    static final ValueKey<String> MISSING = ValueKey.of("mining.nucleus_missing", String.class);
    static final ValueKey<String> BRING = ValueKey.of("mining.nucleus_bring", String.class);
    static final ValueKey<String> NEXT = ValueKey.of("mining.nucleus_next", String.class);
    static final ValueKey<Long> NEXT_DISTANCE = ValueKey.of("mining.nucleus_next_distance", Long.class);
    static final ValueKey<Long> KNOWN = ValueKey.of("mining.nucleus_known", Long.class);
    static final ValueKey<Long> RUNS = ValueKey.of("mining.nucleus_runs", Long.class);
    static final ValueKey<Boolean> SHOW_HUD = ValueKey.of("mining.nucleus_show_hud", Boolean.class);
    static final ValueKey<String> DETAILS = ValueKey.of("mining.nucleus_details", String.class);

    // Feature instances are short-lived. Keep only session data, without retaining the service registry.
    private static final Map<Values, Session> SESSIONS = new WeakHashMap<>();
    private static final class Session {
        final StructureLocations locations;

        Session(Values values) {
            locations = new StructureLocations(HollowsBook.of(values));
        }
        long runs;
    }

    private final NucleusRun run = new NucleusRun();
    private final Map<Waypoint, Subscription> markers = new HashMap<>();
    private final Map<Crystal, Vec3> positions = new EnumMap<>(Crystal.class);
    private Session session;
    private long bookVersion;
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private InstantSource clock;
    private PlayerPosition player;
    private Waypoints waypoints;
    private Alerts alerts;
    private WorldShapes.Handle shapes;
    private boolean compassChanged;
    /** The next tab reading is the first of this lobby: what it says happened before we arrived. */
    private boolean arriving = true;
    private SkyblockState state;
    private String server;
    private Visit visit;
    private long line;
    private long lastNameLine;
    private long deadline;
    private ValuePublisher<Long> found, placed, known, distance, runs;
    private ValuePublisher<String> missing, next, details, bring;
    private NucleusBring checklist;
    private NucleusBring.HandIns used;
    private TabList lastTab;
    private ValuePublisher<Boolean> showHud;

    @Override
    public void activate(FeatureContext ctx) {
        values = ctx.service(Values.class);
        session = SESSIONS.computeIfAbsent(values, Session::new);
        settings = ctx.service(Settings.class);
        triggers = ctx.service(Triggers.class);
        clock = ctx.service(InstantSource.class);
        player = ctx.service(PlayerPosition.class);
        waypoints = ctx.service(Waypoints.class);
        shapes = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        alerts = ctx.service(Alerts.class);
        state = ctx.service(SkyblockState.class);
        found = ctx.own(values.publish(FOUND));
        placed = ctx.own(values.publish(PLACED));
        missing = ctx.own(values.publish(MISSING));
        bring = ctx.own(values.publish(BRING));
        next = ctx.own(values.publish(NEXT));
        distance = ctx.own(values.publish(NEXT_DISTANCE));
        known = ctx.own(values.publish(KNOWN));
        runs = ctx.own(values.publish(RUNS));
        showHud = ctx.own(values.publish(SHOW_HUD));
        details = ctx.own(values.publish(DETAILS));
        showHud.set(settings.get(HUD));
        ctx.own(settings.onChange(HUD, showHud::set));
        for (var toggle : List.of(WAYPOINTS, NUCLEUS_WAYPOINT)) {
            ctx.own(settings.onChange(toggle, ignored -> draw()));
        }
        ctx.own((Subscription) this::closeMarkers);
        server = values.get(SkyblockValues.SERVER).orElse("");
        arrive(false);
        ctx.own(values.observe(SkyblockValues.SERVER, id -> {
            if (server.equals(id.orElse(""))) return;
            closeMarkers();
            boolean identifying = server.isEmpty();
            if (identifying) session.locations.forget(server);
            server = id.orElse("");
            arriving = true;
            arrive(identifying);
            reset();
        }));
        ctx.own(triggers.listen(Id.of("mining.nucleus_reset"), ignored -> {
            session.locations.forget(server);
            used.clear();
            reset();
        }));
        ctx.own(values.observe(SkyblockValues.AREA, area -> enter(area.orElse(""))));
        ctx.on(AreaChanged.class, event -> enter(event.current()));
        // The compass publishes before drawing its own marker. Reconcile after its update.
        ctx.own(values.observe(WishingCompass.STATE, ignored -> compassChanged = true));
        ctx.own(settings.onChange(WishingCompass.WAYPOINT, ignored -> compassChanged = true));
        ctx.on(InventorySnapshot.class, snapshot -> {
            if (checklist.inventory(snapshot, values.get(SkyblockValues.AREA).orElse(""))) publishChecklist();
        });
        ctx.own(values.observe(SackStock.STOCK, stock -> {
            checklist.sacks(stock.orElse(null));
            publishChecklist();
        }));
        listen(ctx);
        ctx.own(triggers.listen(HollowsLocations.LEARNED, fields ->
                Crystal.byStructure((String) fields.get("place")).ifPresent(c -> {
                    boolean fresh = !positions.containsKey(c);
                    publish();
                    String source = (String) fields.get("evidence");
                    announce(c, fresh, "manual".equals(source) ? "npc" : source);
                })));
        ctx.own(triggers.listen(HollowsLocations.EDIT, fields -> {
            if ("reset".equals(fields.get("action")) || visit != null && "remove".equals(fields.get("action"))
                    && visit.crystal().structure.equals(fields.get("place"))) visit = null;
        }));
        reset();
        MiningTab.watch(ctx, "Crystals", widget -> widget.ifPresent(this::tab));
        values.get(SkyblockValues.AREA).ifPresent(this::enter);
        compass();
        ctx.scheduler().every(5, this::sample);
    }

    private void arrive(boolean identifying) {
        var book = session.locations.book;
        book.arrive(server, clock.millis());
        used = server.isBlank() ? new NucleusBring.HandIns() : book.handIns(server);
        if (identifying) checklist.identify(used);
        else checklist = new NucleusBring(used);
        checklist.sacks(values.get(SackStock.STOCK).orElse(null));
    }

    private void reset() {
        compassChanged = false;
        visit = null;
        lastNameLine = -1;
        run.completed();
        publish();
    }

    private void listen(FeatureContext ctx) {
        ChatPatterns chat = ctx.service(ChatPatterns.class);
        // GameSession dispatches matches before posting ChatReceived for the same line.
        ctx.on(ChatReceived.class, ignored -> line++);
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.HEADER, m -> {
            lastNameLine = line + 2;
            deadline = clock.millis() + 1000;
        }));
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.NAME, m -> {
            if (line <= lastNameLine && clock.millis() <= deadline) {
                lastNameLine = -1;
                Crystal.byName(m.group("gem")).ifPresent(c -> update(Map.of(c, Status.FOUND), false));
            }
        }));
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.PLACED, m ->
                Crystal.byName(m.group("gem")).ifPresent(c -> update(Map.of(c, Status.PLACED), false))));
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.KEEPER, m -> update(Map.of(Crystal.JADE, Status.FOUND), false)));
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.BUNDLE, m -> {
            session.runs++;
            session.locations.book.clearHandIns();
            used.clear();
            reset();
            triggers.fire(Id.of("mining.nucleus_completed"), Map.of("runs", session.runs));
        }));
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.PROFESSOR, m -> {
            used.professor(m);
            publishChecklist();
        }));
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.NPC, m -> player.feet().ifPresent(p -> {
            if (session.locations.book.locationsActive) return;
            var place = HollowsPlace.structureNpc(m.group("npc"));
            if (place == HollowsPlace.KING_YOLKAR)
                session.locations.book.learn(server, place, p, HollowsBook.Evidence.NPC, clock.millis());
            else learn(place.crystal().orElseThrow(), p, Source.NPC);
        })));
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.SHARE, m -> {
            if (settings.get(PARTY_COORDS) && !session.locations.book.locationsActive) {
                HollowsPlace.byName(m.group("place")).flatMap(HollowsPlace::crystal).ifPresent(c ->
                    learn(c, new Vec3(m.number("x"), m.number("y"), m.number("z")), Source.CHAT_SHARE, m.group("sender")));
            }
        }));
    }

    private void tab(TabWidget widget) {
        Map<Crystal, Status> updates = new EnumMap<>(Crystal.class);
        var pattern = state.compiled(NucleusPatterns.STATUS);
        for (Crystal c : Crystal.values()) {
            widget.value(c.display).ifPresent(text -> {
                var match = pattern.matcher(text);
                if (!match.matches()) {
                    state.reportUnparsed("tab.mining.crystal_status", text);
                    return;
                }
                updates.put(c, switch (match.group("status").toLowerCase(Locale.ROOT)) {
                    case "placed" -> Status.PLACED;
                    case "found", "not placed" -> Status.FOUND;
                    default -> Status.MISSING;
                });
            });
        }
        update(updates, true);
    }

    private void update(Map<Crystal, Status> updates, boolean tab) {
        boolean ready = run.ready();
        Map<Crystal, Status> changed = new EnumMap<>(Crystal.class);
        updates.forEach((c, s) -> {
            if (run.status(c) != s && (tab || run.status(c) != Status.PLACED)) changed.put(c, s);
        });
        if (changed.isEmpty()) {
            if (tab && !updates.isEmpty()) arriving = false;
            return;
        }
        if (tab) run.fromTab(changed);
        else changed.forEach((c, s) -> {
            if (s == Status.PLACED) run.placed(c);
            else run.found(c);
        });
        publish();
        if (tab && arriving) {
            arriving = false;
            return;
        }
        changed.forEach((c, s) -> {
            if (s == Status.MISSING) return;
            String action = s == Status.FOUND ? "found" : "placed";
            triggers.fire(Id.of("mining.nucleus_crystal_" + action),
                    Map.of("crystal", c.display, action, s == Status.FOUND ? total() : run.count(Status.PLACED)));
        });
        if (!ready && run.ready()) {
            triggers.fire(Id.of("mining.nucleus_ready"), Map.of());
            if (settings.get(ALERT_READY)) {
                alerts.notice("JADE_CRYSTAL|minecraft:end_crystal", "All five crystals · Go to the Nucleus", 3);
                alerts.sound(Alerts.Sound.LEVEL_UP);
            }
        }
    }

    private void compass() {
        if (session.locations.book.locationsActive) return;
        if (!values.get(WishingCompass.STATE).filter("solved"::equals).isPresent()) return;
        values.get(WishingCompass.TARGET).flatMap(Crystal::byStructure).ifPresent(c ->
                learn(c, new Vec3(values.get(WishingCompass.X).orElse(0L), values.get(WishingCompass.Y).orElse(0L),
                        values.get(WishingCompass.Z).orElse(0L)), Source.COMPASS));
    }

    private void enter(String area) {
        Crystal c = Crystal.byStructure(area).orElse(null);
        if (visit != null && c == visit.crystal()) return;
        visit = null;
        if (c == null) return;
        visit = new Visit(c, null, clock.millis());
        sample();
    }

    private void sample() {
        if (bookVersion != session.locations.book.version()) publish();
        else if (readScent()) publishChecklist();
        if (compassChanged) {
            compassChanged = false;
            compass();
            draw();
        }
        Vec3 feet = player.feet().orElse(null);
        if (visit != null && clock.millis() - visit.start() > 60_000) visit = null;
        if (!session.locations.book.locationsActive && visit != null && feet != null && StructureLocations.inside(feet)) {
            Crystal c = visit.crystal();
            if (visit.entry() == null) visit = new Visit(c, feet, visit.start());
            Vec3 previous = positions.get(c);
            if (previous == null || visit.deeper(feet, previous)) learn(c, feet, Source.AREA_ENTRY);
        }
        route(feet);
    }

    private void learn(Crystal c, Vec3 p, Source source) {
        learn(c, p, source, "");
    }

    private void learn(Crystal c, Vec3 p, Source source, String sender) {
        var old = session.locations.spots(server).get(c);
        if (!session.locations.learn(server, c, p, source, clock.millis(), sender)) return;
        publish();
        if (old != null && old.source() == source) return;
        announce(c, old == null, source.name().toLowerCase(Locale.ROOT));
    }

    private void announce(Crystal c, boolean fresh, String source) {
        if (fresh && settings.get(CHAT)) alerts.chat("Found " + c.structure);
        triggers.fire(Id.of("mining.nucleus_structure_learned"), Map.of("structure", c.structure,
                "source", source));
    }

    private long total() {
        return 5 - run.count(Status.MISSING);
    }

    private void publish() {
        bookVersion = session.locations.book.version();
        positions.clear();
        session.locations.spots(server).forEach((c, spot) -> positions.put(c, spot.pos()));
        StringJoiner names = new StringJoiner(", ");
        for (Crystal c : Crystal.values()) {
            if (run.status(c) == Status.MISSING) names.add(c.display);
        }
        missing.set(names.toString());
        publishChecklist();
        placed.set(run.count(Status.PLACED));
        known.set((long) positions.size());
        runs.set(session.runs);
        found.set(total());
        route(player.feet().orElse(null));
        draw();
    }

    private boolean readScent() {
        TabList tab = state.tabList();
        if (lastTab == tab) return false;
        lastTab = tab;
        boolean scent = MiningTab.kingsScent(tab);
        // The scent ends after 20 minutes and in water, and then the King wants another egg. Right after a warp the
        // footer is only the server's one line about its store, without the effects (live recordings): that says nothing.
        if (used.egg == scent || !scent && tab.footer().stream().filter(line -> !line.isBlank()).count() < 2) return false;
        used.egg = scent;
        return true;
    }

    private void publishChecklist() {
        if (!MiningTab.CRYSTAL_HOLLOWS.equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))) return;
        readScent();
        var items = new StringJoiner(" · ");
        var lines = new StringJoiner("\n");
        var needs = new EnumMap<Crystal, NucleusBring.Need>(Crystal.class);
        for (Crystal c : List.of(Crystal.AMETHYST, Crystal.AMBER, Crystal.SAPPHIRE)) {
            if (run.status(c) != Status.MISSING) continue;
            var need = checklist.need(c);
            needs.put(c, need);
            if (!need.bring().isEmpty()) items.add(need.bring());
        }
        for (Crystal c : Crystal.values()) {
            lines.add(switch (run.status(c)) {
                case FOUND -> "Found";
                case PLACED -> "Placed";
                case MISSING -> (positions.containsKey(c) ? "Missing · place known" : "Missing · place not found")
                        + (needs.containsKey(c) ? " · " + needs.get(c).detail() : "");
            });
        }
        bring.set(total() > 0 ? items.toString() : "");
        details.set(lines.toString());
    }

    private void route(Vec3 feet) {
        var target = run.next(positions, feet);
        next.set(target.map(NucleusRun.Target::name).orElse(""));
        if (feet == null || target.isEmpty()) distance.clear();
        else distance.set(Math.round(feet.distanceTo(target.get().pos())));
    }

    private void closeMarkers() {
        markers.values().forEach(Subscription::close);
        markers.clear();
    }

    private void draw() {
        var wanted = new java.util.HashSet<Waypoint>();
        if (settings.get(WAYPOINTS)) {
            session.locations.spots(server).forEach((c, spot) -> {
                if (run.status(c) != Status.MISSING) return;
                if (spot.source() == Source.COMPASS && waypoints.on(MiningTab.CRYSTAL_HOLLOWS).stream()
                        .anyMatch(w -> !markers.containsKey(w) && Crystal.byStructure(w.name()).orElse(null) == c)) return;
                boolean uncertain = spot.source() == Source.AREA_ENTRY || spot.source() == Source.CHAT_SHARE;
                wanted.add(marker(c.structure + (uncertain ? ", about here" : ""), spot.pos(), c.argb));
            });
        }
        if (run.ready() && settings.get(NUCLEUS_WAYPOINT)) {
            wanted.add(marker("Nucleus", NucleusRun.NUCLEUS, 0xff55ffff));
        }
        markers.entrySet().removeIf(entry -> {
            if (wanted.contains(entry.getKey())) return false;
            entry.getValue().close();
            return true;
        });
        shapes.set(wanted.stream().map(w -> new Shape.Label(w.center(), w.name(), w.argb(), true, true)).toList());
        for (Waypoint w : wanted) markers.computeIfAbsent(w, p -> waypoints.temporary(MiningTab.CRYSTAL_HOLLOWS, p));
    }

    private static Waypoint marker(String name, Vec3 p, int color) {
        return new Waypoint(name, (int) p.x(), (int) p.y(), (int) p.z(), color);
    }
}
