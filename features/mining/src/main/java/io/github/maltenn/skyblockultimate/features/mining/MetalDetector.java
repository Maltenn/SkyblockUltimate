package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MetalPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TreasureDistance;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "mining.metal", islands = {MiningTab.CRYSTAL_HOLLOWS})
public final class MetalDetector implements Feature {
    public static final Setting<Boolean> WAYPOINT = Setting.toggle("mining.metal.waypoint", true);
    public static final Setting<String> MARK = MarkStyle.place("mining.metal.mark", MarkStyle.BOTH).onlyIf(WAYPOINT);
    public static final Setting<Boolean> BEAM = Setting.toggle("mining.metal.beam", true);
    public static final Setting<Boolean> CANDIDATES = Setting.toggle("mining.metal.candidates", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("mining.metal.chat", false);
    public static final Setting<Boolean> ALL_TOOLS_ALERT = Setting.toggle("mining.metal.all_tools_alert", true);
    public static final Setting<Boolean> LEARN = Setting.toggle("mining.metal.learn", true);
    public static final Setting<Boolean> STOP = Setting.toggle("mining.metal.stop_with_tools", false);

    static final ValueKey<String> STATE = ValueKey.of("mining.metal_state", String.class);
    static final ValueKey<String> HINT = ValueKey.of("mining.metal_hint", String.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("mining.metal_distance", Double.class);
    static final ValueKey<Double> ERROR = ValueKey.of("mining.metal_error", Double.class);
    static final ValueKey<Long> READINGS = ValueKey.of("mining.metal_readings", Long.class);
    static final ValueKey<Long> SPOTS = ValueKey.of("mining.metal_candidates", Long.class);
    static final ValueKey<Long> X = ValueKey.of("mining.metal_x", Long.class);
    static final ValueKey<Long> Y = ValueKey.of("mining.metal_y", Long.class);
    static final ValueKey<Long> Z = ValueKey.of("mining.metal_z", Long.class);
    static final ValueKey<Long> FOUND_SESSION = ValueKey.of("mining.metal_found_session", Long.class);
    static final ValueKey<Long> LAST_SECONDS = ValueKey.of("mining.metal_last_seconds", Long.class);
    private static final List<String> TOOLS = List.of("DWARVEN_LAPIS_SWORD", "DWARVEN_EMERALD_HAMMER",
            "DWARVEN_GOLD_HAMMER", "DWARVEN_DIAMOND_AXE");
    private static final int COLOR = 0xff55aaff;
    private final Vec3[] samples = new Vec3[20];
    private int cursor;
    private int consecutive;
    private FeatureContext context;
    private Settings settings;
    private InstantSource clock;
    private PlayerPosition position;
    private Triggers triggers;
    private Values values;
    private Mobs mobs;
    private MetalSpots memory;
    private MetalSpots.Anchor anchor;
    private Vec3 centre;
    private MetalSolver solver;
    private WorldShapes.Handle shapes;
    private Subscription marker;
    private boolean announced;
    private boolean allTools;
    private long started;
    /** "This session" runs until the game closes, and every warp starts the feature again. */
    private static final AcrossWarps<long[]> COUNTS = new AcrossWarps<>(() -> new long[1]);
    private long[] finds;
    private ValuePublisher<String> state, hint;
    private ValuePublisher<Long> readings, spots, x, y, z, foundSession, lastSeconds;
    private ValuePublisher<Double> distance, error;

    @Override
    public void activate(FeatureContext ctx) {
        context = ctx;
        settings = ctx.service(Settings.class);
        clock = ctx.service(InstantSource.class);
        position = ctx.service(PlayerPosition.class);
        triggers = ctx.service(Triggers.class);
        mobs = ctx.service(Mobs.class);
        ctx.own(mobs.need());
        memory = new MetalSpots(ctx.service(Trackers.class).tracker(Id.of("mining_metal")));
        values = ctx.service(Values.class);
        state = ctx.own(values.publish(STATE));
        hint = ctx.own(values.publish(HINT));
        distance = ctx.own(values.publish(DISTANCE));
        error = ctx.own(values.publish(ERROR));
        readings = ctx.own(values.publish(READINGS));
        spots = ctx.own(values.publish(SPOTS));
        x = ctx.own(values.publish(X));
        y = ctx.own(values.publish(Y));
        z = ctx.own(values.publish(Z));
        foundSession = ctx.own(values.publish(FOUND_SESSION));
        finds = COUNTS.of(values);
        if (finds[0] > 0) foundSession.set(finds[0]);
        lastSeconds = ctx.own(values.publish(LAST_SECONDS));
        shapes = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        shapes.category(MarkerLook.HELPERS);
        ctx.own((Subscription) this::closeMarker);
        ctx.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        ctx.own(values.observe(SkyblockValues.AREA, area -> {
            if (area.filter(a -> !a.isBlank() && !MiningPatterns.DIVAN.compiled().matcher(a.strip()).matches()).isPresent()) reset();
        }));
        ctx.own(triggers.listen(Id.of("mining.metal_reset"), ignored -> {
            finds[0] = 0;
            foundSession.clear();
            reset();
        }));
        ctx.own(ctx.service(ChatPatterns.class).on(ctx.featureId(), MetalPatterns.FOUND, ignored -> found()));
        for (var toggle : List.of(WAYPOINT, BEAM, CANDIDATES)) {
            ctx.own(settings.onChange(toggle, ignored -> draw()));
        }
        ctx.own(settings.onChange(LEARN, ignored -> reset()));
        ctx.on(TreasureDistance.class, this::read);
        ctx.scheduler().every(1, this::sample);
        reset();
    }

    private void reset() {
        anchor = null;
        centre = null;
        consecutive = 0;
        lastSeconds.clear();
        clearSearch();
    }

    private void clearSearch() {
        solver = new MetalSolver();
        announced = false;
        readings.clear();
        spots.clear();
        distance.clear();
        hint.clear();
        clearAnswer();
        draw();
        state.set(position.available() ? "idle" : "unavailable");
        if (!position.available()) hint.set("Cannot read your position");
    }

    private void clearAnswer() {
        x.clear();
        y.clear();
        z.clear();
        error.clear();
    }

    private void sample() {
        Vec3 feet = position.feet().orElse(null);
        if (feet == null) {
            consecutive = 0;
            if (!position.available() && !"unavailable".equals(values.get(STATE).orElse(""))) reset();
            return;
        }
        samples[cursor] = feet;
        cursor = (cursor + 1) % samples.length;
        consecutive = Math.min(samples.length, consecutive + 1);
    }

    private Vec3 stillPosition() {
        if (consecutive < 10) return null;
        Vec3 sum = new Vec3(0, 0, 0);
        for (int i = 1; i <= 10; i++) {
            Vec3 p = samples[(cursor + samples.length - i) % samples.length];
            for (int j = 1; j < i; j++) {
                if (p.distanceTo(samples[(cursor + samples.length - j) % samples.length]) > 0.200000001) return null;
            }
            sum = sum.add(p.x(), p.y(), p.z());
        }
        return new Vec3(sum.x() / 10, sum.y() / 10, sum.z() / 10);
    }

    private void read(TreasureDistance event) {
        if (values.get(SkyblockValues.HELD_ITEM).filter(i -> !"DWARVEN_METAL_DETECTOR".equals(i.id())).isPresent()) return;
        checkTools();
        if (allTools && settings.get(STOP)) {
            if (!"done".equals(values.get(STATE).orElse(""))) clearSearch();
            state.set("done");
            hint.set("All four tools found");
            return;
        }
        if (!position.available()) {
            clearSearch();
            return;
        }
        double meters = event.meters();
        distance.set(meters);
        Vec3 feet = stillPosition();
        if (feet == null) {
            if (solver.readings() == 0) state.set("searching");
            hint.set("Stand still");
            return;
        }
        if (meters > 150 && solver.count() == 0) {
            state.set("searching");
            hint.set("Move closer");
            return;
        }
        if (solver.repeats(feet, meters)) {
            updateHint();
            return;
        }
        updateAnchor(feet);
        Vec3 seen = MetalSpots.centre(mobs.nameTags());
        if (seen != null) centre = seen;
        List<Vec3> own = anchor == null ? List.of() : memory.targets(anchor);
        boolean restarted = solver.add(feet, meters, MetalSpots.with(own, centre));
        if (restarted && meters > 150) {
            clearSearch();
            distance.set(meters);
            state.set("searching");
            hint.set("Move closer");
            triggers.fire(Id.of("mining.metal_failed"), Map.of("reason", "restarted"));
            return;
        }
        if (solver.readings() == 1) started = clock.millis();
        if (restarted) {
            announced = false;
            triggers.fire(Id.of("mining.metal_failed"), Map.of("reason", "restarted"));
        }
        long count = solver.readings();
        readings.set(count);
        spots.set((long) solver.count());
        updateHint();
        draw();
        if (!solver.solved()) {
            clearAnswer();
            state.set(solver.count() > 1 ? "narrowing" : "searching");
            return;
        }
        Waypoint chest = chest(solver.best());
        x.set((long) chest.x());
        y.set((long) chest.y());
        z.set((long) chest.z());
        error.set(solver.error());
        state.set("solved");
        if (!announced) {
            announced = true;
            if (settings.get(CHAT)) context.service(Alerts.class).chat("Treasure at " + chest.x() + ", "
                    + chest.y() + ", " + chest.z() + " · " + count + (count == 1 ? " reading" : " readings"));
            triggers.fire(Id.of("mining.metal_solved"), Map.of("x", (long) chest.x(), "y", (long) chest.y(),
                    "z", (long) chest.z(), "readings", count, "error", solver.error(), "learned", solver.learned() && own.contains(solver.best())));
        }
    }

    private void updateHint() {
        if (solver.count() == 1) hint.clear();
        else hint.set(solver.hint());
    }

    private void updateAnchor(Vec3 feet) {
        if (!settings.get(LEARN)) return;
        var nearest = MetalSpots.nearest(mobs.nearby(), feet);
        if (nearest != null) anchor = nearest;
    }

    private void found() {
        long count = solver.readings();
        long seconds = count == 0 ? 0 : Math.max(0, clock.millis() - started) / 1000;
        if (solver.solved() && settings.get(LEARN)) {
            position.feet().filter(p -> p.distanceTo(solver.best()) <= 8).ifPresent(p -> {
                updateAnchor(p);
                if (anchor != null) memory.learn(anchor, solver.best().add(0, -MetalSolver.REFERENCE_ABOVE_CHEST, 0));
            });
        }
        if (count > 0 && settings.get(CHAT)) context.service(Alerts.class).chat("Treasure found in " + seconds + "s");
        clearSearch();
        foundSession.set(++finds[0]);
        lastSeconds.set(seconds);
        triggers.fire(Id.of("mining.metal_found"), Map.of("seconds", seconds, "readings", count));
    }

    private void checkTools() {
        InventoryQuery inventory = context.service(InventoryQuery.class);
        boolean complete = TOOLS.stream().allMatch(id -> inventory.contains(item -> id.equals(item.id())));
        if (complete && !allTools) {
            if (settings.get(ALL_TOOLS_ALERT)) context.service(Alerts.class).chat("All four Dwarven tools found");
            triggers.fire(Id.of("mining.metal_all_tools"), Map.of());
        }
        allTools = complete;
    }

    private static Waypoint chest(Vec3 p) {
        return new Waypoint("Treasure", (int) p.x(), (int) p.y() - MetalSolver.REFERENCE_ABOVE_CHEST, (int) p.z(), COLOR);
    }

    private void closeMarker() {
        if (marker != null) marker.close();
        marker = null;
    }

    private static Shape outline(Waypoint p) {
        return new Shape.Outline(Box.block(p.x(), p.y(), p.z()), COLOR, true, true);
    }

    private void draw() {
        closeMarker();
        List<Shape> output = new ArrayList<>();
        if (solver.solved()) {
            Waypoint p = chest(solver.best());
            if (settings.get(WAYPOINT)) {
                output.add(outline(p));
                marker = context.service(Waypoints.class).temporary(MiningTab.CRYSTAL_HOLLOWS, p);
            }
            if (settings.get(BEAM)) {
                output.add(new Shape.Beam(p.center(), COLOR));
                output.add(new Shape.Label(p.center().add(0, 1.5, 0), p.name(), COLOR, true, true));
            }
        } else if (settings.get(CANDIDATES) && solver.count() >= 2 && solver.count() <= 12) {
            for (int i = 0; i < solver.count(); i++) output.add(outline(chest(solver.point(i))));
        }
        shapes.set(output);
    }
}
