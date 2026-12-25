package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** One triangulation session per Hollows lobby. Only a local compass use opens a trail window. */
@RegisterFeature(id = "mining.compass", islands = {MiningTab.CRYSTAL_HOLLOWS})
public final class WishingCompass implements Feature {
    public static final Setting<Boolean> WAYPOINT = Setting.toggle("mining.compass.waypoint", true);
    public static final Setting<Boolean> BEAM = Setting.toggle("mining.compass.beam", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("mining.compass.chat", true);
    public static final Setting<Long> MAX_ERROR = Setting.wholeNumber("mining.compass.max_error", 12, 0, 100);
    public static final Setting<Boolean> AIM = Setting.toggle("mining.compass.aim_fallback", true);

    static final ValueKey<String> STATE = ValueKey.of("mining.compass_state", String.class);
    static final ValueKey<String> TARGET = ValueKey.of("mining.compass_target", String.class);
    static final ValueKey<Long> X = ValueKey.of("mining.compass_x", Long.class);
    static final ValueKey<Long> Y = ValueKey.of("mining.compass_y", Long.class);
    static final ValueKey<Long> Z = ValueKey.of("mining.compass_z", Long.class);
    static final ValueKey<Double> ERROR = ValueKey.of("mining.compass_error", Double.class);
    static final ValueKey<Long> RAYS = ValueKey.of("mining.compass_rays", Long.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("mining.compass_distance", Long.class);
    static final ValueKey<String> HINT = ValueKey.of("mining.compass_hint", String.class);
    static final String PARTICLE = "minecraft:happy_villager";
    private static final String NOTHING = "The Wishing Compass can't seem to locate anything!";
    /** Source: Skyblocker WishingCompassSolver.java; OBSERVED */
    static final TextPattern LOST = TextPattern.anchored("chat.mining.compass_nothing", "Wishing Compass",
            NOTHING, NOTHING);
    private static final int COLOR = 0xff55aaff;

    private final List<CompassSolver.Ray> rays = new ArrayList<>();
    private final Map<String, Integer> charges = new HashMap<>();
    private final List<Vec3> points = new ArrayList<>();
    private FeatureContext context;
    private Settings settings;
    private Particles particles;
    private Triggers triggers;
    private ValuePublisher<String> state, name, hint;
    private ValuePublisher<Long> x, y, z, count, distance;
    private ValuePublisher<Double> error;
    private WorldShapes.Handle shapes;
    private Subscription marker;
    private Subscription watch;
    private ItemUsed pending;
    private Vec3 latest;
    private long last;
    private boolean announced;
    private Waypoint destination;
    private Vec3 position;

    @Override
    public void activate(FeatureContext ctx) {
        context = ctx;
        settings = ctx.service(Settings.class);
        particles = ctx.service(Particles.class);
        triggers = ctx.service(Triggers.class);
        Values values = ctx.service(Values.class);
        state = ctx.own(values.publish(STATE));
        name = ctx.own(values.publish(TARGET));
        hint = ctx.own(values.publish(HINT));
        x = ctx.own(values.publish(X));
        y = ctx.own(values.publish(Y));
        z = ctx.own(values.publish(Z));
        count = ctx.own(values.publish(RAYS));
        distance = ctx.own(values.publish(DISTANCE));
        error = ctx.own(values.publish(ERROR));
        shapes = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        ctx.own((Subscription) () -> {
            stop();
            if (marker != null) marker.close();
        });
        ctx.own(values.observe(SkyblockValues.AREA, ignored -> reset()));
        ctx.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        ctx.own(triggers.listen(Id.of("mining.compass_reset"), ignored -> reset()));
        ctx.own(ctx.service(ChatPatterns.class).on(ctx.featureId(), LOST, ignored -> {
            reset();
            failed("Nothing located");
        }));
        ctx.own(settings.onChange(BEAM, ignored -> draw()));
        ctx.own(settings.onChange(WAYPOINT, ignored -> draw()));
        ctx.own(settings.onChange(MAX_ERROR, ignored -> {
            if (pending == null && rays.size() >= 2) solve();
        }));
        ctx.on(ItemUsed.class, this::use);
        ctx.on(ParticleSeen.class, this::particle);
        InstantSource clock = ctx.service(InstantSource.class);
        ctx.scheduler().every(2, () -> {
            if (pending != null) expire(clock.millis());
        });
        reset();
    }

    private void reset() {
        stop();
        rays.clear();
        charges.clear();
        count.set(0L);
        announced = false;
        clearAnswer();
        state.set("idle");
        hint.clear();
    }

    private void stop() {
        if (watch != null) watch.close();
        watch = null;
        pending = null;
        points.clear();
    }

    private void use(ItemUsed event) {
        latest = event.eye();
        if (destination != null) distance.set(Math.round(latest.distanceTo(position)));
        if (!event.item().id().equals("WISHING_COMPASS")) return;
        expire(event.atMillis());
        if (pending != null) {
            if (watch == null) {
                finish(Optional.of(new CompassSolver.Ray(pending.eye(), event.look())));
                return;
            }
            finish(CompassSolver.fit(pending.eye(), points));
        }
        if (event.item().uuid().map(id -> charges.getOrDefault(id, 0) >= 3).orElse(false)) return;
        if (particles.available()) {
            watch = particles.watch(Set.of(PARTICLE));
            hint.set("Following the trail");
        } else if (settings.get(AIM)) {
            hint.set("Aim along the trail");
        } else {
            state.set("unavailable");
            hint.set("Cannot read the particles");
            failed("Particles unavailable");
            return;
        }
        pending = event;
        last = event.atMillis();
        state.set("tracing");
    }

    private void particle(ParticleSeen event) {
        if (watch == null || !PARTICLE.equals(event.type()) || event.atMillis() < last) return;
        expire(event.atMillis());
        if (watch == null || points.size() >= 128) return;
        if (points.isEmpty() && pending.eye().distanceTo(event.position()) > 4) return;
        points.add(event.position());
        last = event.atMillis();
    }

    private void expire(long now) {
        if (pending == null) return;
        long elapsed = now - pending.atMillis();
        if (watch == null) {
            if (elapsed > 5000) finish(Optional.of(new CompassSolver.Ray(pending.eye(), pending.look())));
        } else if (elapsed >= 3000 || now - last >= 2000) {
            finish(CompassSolver.fit(pending.eye(), points));
        }
    }

    private void finish(Optional<CompassSolver.Ray> ray) {
        var uuid = pending.item().uuid();
        stop();
        if (ray.isEmpty()) {
            failed("Trail lost");
            state.set(destination == null ? "need_second" : "solved");
            hint.set("Trail lost, use it again");
            return;
        }
        uuid.ifPresent(id -> charges.merge(id, 1, Integer::sum));
        rays.add(ray.get());
        count.set((long) rays.size());
        solve();
    }

    private void solve() {
        var result = CompassSolver.solve(rays, settings.get(MAX_ERROR));
        if (result.isEmpty()) {
            clearAnswer();
            state.set("need_second");
            String reason = rays.size() < 2 ? "Use again 8+ blocks away" : "Use again from further away";
            hint.set(reason);
            if (rays.size() >= 2) failed(reason);
            return;
        }
        var answer = result.get();
        var tab = context.service(SkyblockState.class).tabList();
        boolean scent = Stream.concat(tab.footer().stream(), tab.widgets().stream()
                .flatMap(w -> Stream.concat(Stream.of(w.header()), w.lines().stream())))
                .anyMatch(line -> MiningPatterns.SCENT.compiled().matcher(line).matches());
        boolean key = context.service(InventoryQuery.class).contains(item -> item.id().equals("JUNGLE_KEY"));
        var target = CompassSolver.destination(answer.point(), key ? Optional.of(true) : Optional.empty(),
                scent ? Optional.of(true) : Optional.empty());
        Vec3 p = target.point();
        position = p;
        destination = new Waypoint(target.name(), (int) Math.round(p.x()), (int) Math.round(p.y()),
                (int) Math.round(p.z()), COLOR);
        name.set(target.name());
        x.set(Math.round(p.x()));
        y.set(Math.round(p.y()));
        z.set(Math.round(p.z()));
        error.set(answer.error());
        distance.set(Math.round(latest.distanceTo(position)));
        hint.clear();
        state.set("solved");
        draw();
        if (announced) {
            triggers.fire(Id.of("mining.compass_refined"), Map.of("error", answer.error(), "rays", (long) rays.size()));
        } else {
            announced = true;
            if (settings.get(CHAT)) context.service(Alerts.class).chat(target.name() + " at "
                    + destination.x() + ", " + destination.y() + ", " + destination.z());
            triggers.fire(Id.of("mining.compass_solved"), Map.of("name", target.name(), "x", Math.round(p.x()),
                    "y", Math.round(p.y()), "z", Math.round(p.z()), "error", answer.error()));
        }
    }

    private void failed(String reason) {
        triggers.fire(Id.of("mining.compass_failed"), Map.of("reason", reason));
    }

    private void clearAnswer() {
        destination = null;
        position = null;
        name.clear();
        x.clear();
        y.clear();
        z.clear();
        distance.clear();
        error.clear();
        draw();
    }

    private void draw() {
        if (marker != null) marker.close();
        marker = null;
        List<Shape> output = new ArrayList<>();
        if (destination != null) {
            if (settings.get(WAYPOINT)) {
                output.add(new Shape.Outline(Box.block(destination.x(), destination.y(), destination.z()),
                        COLOR, true, true));
                marker = context.service(Waypoints.class).temporary(MiningTab.CRYSTAL_HOLLOWS, destination);
            }
            if (settings.get(BEAM)) {
                output.add(new Shape.Beam(destination.center(), COLOR));
                output.add(new Shape.Label(destination.center().add(0, 1.5, 0), destination.name(), COLOR, true, true));
            }
        }
        shapes.set(output);
    }
}
