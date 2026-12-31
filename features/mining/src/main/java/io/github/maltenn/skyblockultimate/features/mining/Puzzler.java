package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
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

/**
 * Reads only the Puzzler's own arrow line in the Dwarven Mines. Marks the block without editing
 * the world. Skyblocker's start block and directions still need confirmation from a recording.
 */
@RegisterFeature(id = "mining.puzzler", islands = {MiningTab.DWARVEN_MINES})
public final class Puzzler implements Feature {
    public static final Setting<Boolean> CHAT = Setting.toggle("mining.puzzler.chat", true);
    public static final Setting<Boolean> WAYPOINT = Setting.toggle("mining.puzzler.waypoint", true);
    public static final Setting<String> MARK = MarkStyle.place("mining.puzzler.mark", MarkStyle.BOTH).onlyIf(WAYPOINT);
    public static final Setting<Boolean> BEAM = Setting.toggle("mining.puzzler.beam", false);
    public static final Setting<Boolean> PATH = Setting.toggle("mining.puzzler.path", false);
    public static final Setting<Long> TIMEOUT_MINUTES = Setting.wholeNumber("mining.puzzler.timeout_minutes", 10, 0, 60);

    static final ValueKey<Long> X = ValueKey.of("mining.puzzler_x", Long.class);
    static final ValueKey<Long> Y = ValueKey.of("mining.puzzler_y", Long.class);
    static final ValueKey<Long> Z = ValueKey.of("mining.puzzler_z", Long.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("mining.puzzler_distance", Long.class);
    static final ValueKey<String> ARROWS = ValueKey.of("mining.puzzler_arrows", String.class);
    static final ValueKey<String> OFFSET = ValueKey.of("mining.puzzler_offset", String.class);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of("mining.puzzler_active", Boolean.class);
    private static final int COLOR = 0xff55aaff;

    private Settings settings;
    private InstantSource clock;
    private PlayerPosition player;
    private Waypoints waypoints;
    private Alerts alerts;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private Subscription marker;
    private ValuePublisher<Long> x, y, z, distance;
    private ValuePublisher<String> arrows, offset;
    private ValuePublisher<Boolean> active;
    private PuzzlerSolver.Answer answer;
    private Waypoint target;
    private long shownAt;
    private String profile;
    private String server;

    @Override
    public void activate(FeatureContext ctx) {
        settings = ctx.service(Settings.class);
        clock = ctx.service(InstantSource.class);
        player = ctx.service(PlayerPosition.class);
        waypoints = ctx.service(Waypoints.class);
        alerts = ctx.service(Alerts.class);
        triggers = ctx.service(Triggers.class);
        Values values = ctx.service(Values.class);
        x = ctx.own(values.publish(X));
        y = ctx.own(values.publish(Y));
        z = ctx.own(values.publish(Z));
        distance = ctx.own(values.publish(DISTANCE));
        arrows = ctx.own(values.publish(ARROWS));
        offset = ctx.own(values.publish(OFFSET));
        active = ctx.own(values.publish(ACTIVE));
        active.set(false);
        shapes = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        shapes.category(MarkerLook.HELPERS);
        ctx.own((Subscription) this::clear);
        profile = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        server = values.get(SkyblockValues.SERVER).orElse(null);
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, next -> next.ifPresent(id -> {
            if (profile != null && !profile.equals(id)) clear();
            profile = id;
        })));
        ctx.own(values.observe(SkyblockValues.SERVER, next -> next.ifPresent(id -> {
            if (server != null && !server.equals(id)) clear();
            server = id;
        })));
        ctx.own(values.observe(SkyblockValues.ISLAND, next -> {
            if (!MiningTab.DWARVEN_MINES.equals(next.orElse(null))) clear();
        }));
        ctx.own(triggers.listen(Id.of("mining.puzzler_reset"), ignored -> clear()));
        ctx.own(ctx.service(ChatPatterns.class).on(ctx.featureId(), PuzzlerPatterns.CLUE, match -> {
            if (!MiningTab.DWARVEN_MINES.equals(values.get(SkyblockValues.ISLAND).orElse(null))) return;
            String clue = match.group("arrows");
            PuzzlerSolver.solve(clue).ifPresent(result -> show(clue, result));
        }));
        for (var toggle : List.of(WAYPOINT, BEAM, PATH)) {
            ctx.own(settings.onChange(toggle, ignored -> draw()));
        }
        ctx.on(BlockMined.class, this::broken);
        ctx.scheduler().every(20, this::tick);
    }

    private void show(String clue, PuzzlerSolver.Answer result) {
        shownAt = clock.millis();
        if (result.equals(answer)) return;
        answer = result;
        target = new Waypoint("Puzzler", result.x(), result.y(), result.z(), COLOR);
        String text = PuzzlerSolver.offsetText(result.east(), result.south());
        x.set((long) result.x());
        y.set((long) result.y());
        z.set((long) result.z());
        arrows.set(clue);
        offset.set(text);
        updateDistance();
        draw();
        active.set(true);
        if (settings.get(CHAT)) {
            alerts.chat("Puzzler: mine " + result.x() + ", " + result.y() + ", " + result.z() + " · " + text);
        }
        triggers.fire(Id.of("mining.puzzler_clue"), Map.of("arrows", clue, "x", (long) result.x(),
                "y", (long) result.y(), "z", (long) result.z(), "east", (long) result.east(),
                "south", (long) result.south()));
    }

    private void broken(BlockMined event) {
        Vec3 pos = event.position();
        if (answer == null || Math.round(pos.x()) != answer.x() || Math.round(pos.y()) != answer.y()
                || Math.round(pos.z()) != answer.z()) return;
        var mined = answer;
        long seconds = Math.max(0, event.atMillis() - shownAt) / 1000;
        clear();
        triggers.fire(Id.of("mining.puzzler_mined"), Map.of("x", (long) mined.x(), "y", (long) mined.y(),
                "z", (long) mined.z(), "block", event.block(), "seconds", seconds));
    }

    private void tick() {
        if (answer == null) return;
        long minutes = settings.get(TIMEOUT_MINUTES);
        if (minutes > 0 && clock.millis() - shownAt >= minutes * 60_000) {
            clear();
            triggers.fire(Id.of("mining.puzzler_expired"), Map.of());
        } else {
            updateDistance();
        }
    }

    private void updateDistance() {
        if (!player.available()) distance.clear();
        else player.feet().ifPresentOrElse(feet -> distance.set(Math.round(feet.distanceTo(target.center()))),
                distance::clear);
    }

    private void clear() {
        answer = null;
        target = null;
        x.clear();
        y.clear();
        z.clear();
        arrows.clear();
        offset.clear();
        distance.clear();
        active.set(false);
        draw();
    }

    private void draw() {
        if (marker != null) marker.close();
        marker = null;
        if (answer == null) {
            shapes.set(List.of());
            return;
        }
        List<Shape> output = new ArrayList<>();
        output.add(new Shape.Outline(Box.block(answer.x(), answer.y(), answer.z()), COLOR, true, true));
        if (answer.east() != 0 || answer.south() != 0) {
            if (settings.get(WAYPOINT)) {
                marker = waypoints.temporary(MiningTab.DWARVEN_MINES, target);
                output.add(new Shape.Label(target.center().add(0, 1.5, 0), target.name(), COLOR, true, true));
            }
            if (settings.get(BEAM)) output.add(new Shape.Beam(target.center(), COLOR));
            if (settings.get(PATH)) {
                Vec3 previous = top(PuzzlerSolver.START_X, PuzzlerSolver.START_Z);
                for (var step : answer.path()) {
                    Vec3 next = top(step.x(), step.z());
                    output.add(new Shape.Line(previous, next, COLOR, false));
                    previous = next;
                }
            }
        }
        shapes.set(output);
    }

    private static Vec3 top(int x, int z) {
        return new Vec3(x + 0.5, PuzzlerSolver.FLOOR_Y + 1.02, z + 0.5);
    }
}
