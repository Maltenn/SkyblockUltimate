package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Spot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.rift_orbs", islands = {"rift", "the_rift"})
public final class RiftOrbs implements Feature {
    public static final Setting<Long> RANGE = Setting.wholeNumber("world.rift_orbs.range", 32, 8, 48);
    public static final Setting<Double> SIZE = Setting.number("world.rift_orbs.size", 1, .5, 2);
    public static final Setting<Boolean> LABEL = Setting.toggle("world.rift_orbs.label", true);
    public static final Setting<Boolean> HIDE_PARTICLES = Setting.toggle("world.rift_orbs.hide_particles", false);
    public static final Setting<Boolean> FILLED = Setting.toggle("world.rift_orbs.filled", false);
    public static final ValueKey<Long> VISIBLE = ValueKey.of("world.rift_orbs_visible", Long.class);
    public static final ValueKey<Double> NEAREST = ValueKey.of("world.rift_orb_nearest", Double.class);
    private static final Id SEEN = Id.of("world.rift_orb_seen");
    private static final int PURPLE = 0xFFCC66FF;
    private static final int MAX_RAYS = 8;
    private final OrbWatch watch = new OrbWatch();
    private final Map<OrbWatch.Track, Box> current = new LinkedHashMap<>();
    private Map<OrbWatch.Track, Box> drawn = Map.of();
    private boolean filled, label;
    private Subscription packets;
    private WorldShapes.Handle shapes;
    private RenderLimits.Handle limits;
    private ValuePublisher<Long> count;
    private ValuePublisher<Double> nearest;
    private Settings settings;
    private PlayerPosition player;
    private VisibleBlocks blocks;
    private Triggers triggers;

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        var particles = context.service(Particles.class);
        var clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        player = context.service(PlayerPosition.class);
        blocks = context.service(VisibleBlocks.class);
        triggers = context.service(Triggers.class);
        count = context.own(values.publish(VISIBLE));
        nearest = context.own(values.publish(NEAREST));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        limits = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        context.own(settings.onChange(HIDE_PARTICLES, ignored -> filter()));
        context.own((Subscription) this::stop);
        Runnable scope = () -> {
            if (particles.sentAvailable()
                    && values.get(SkyblockValues.ISLAND).map(Islands::id).filter("the_rift"::equals).isPresent()) {
                if (packets == null) packets = particles.watchSent(Set.of(OrbSignals.EFFECT));
            } else if (packets != null) stop();
        };
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER, SkyblockValues.PROFILE_ID)) {
            context.own(values.observe(key, ignored -> {
                stop();
                scope.run();
            }));
        }
        context.on(ParticleSent.class, packet -> {
            if (packets == null || !OrbSignals.EFFECT.equals(packet.type())) return;
            var feet = player.feet().orElse(null);
            if (feet != null) watch.packet(packet.position(), feet, packet.alwaysShow(), packet.atMillis());
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), MotesPatterns.ORB, match -> {
            if (packets == null) return;
            long now = clock.millis();
            var feet = player.feet().orElse(null);
            if (feet != null) watch.picked(feet, now);
            update(now, feet);
        }));
        context.scheduler().every(2, () -> {
            scope.run();
            if (packets != null && watch.size() > 0) update(clock.millis(), player.feet().orElse(null));
        });
        scope.run();
    }

    private void stop() {
        if (packets != null) packets.close();
        packets = null;
        watch.clear();
        hide();
    }

    private void hide() {
        current.clear();
        if (drawn.isEmpty()) return;
        drawn = Map.of();
        limits.set(Limits.NONE);
        count.clear();
        nearest.clear();
        shapes.set(List.of());
    }

    private void update(long now, Vec3 feet) {
        if (feet == null) {
            watch.clear();
            hide();
            return;
        }
        current.clear();
        var candidates = watch.candidates(now, feet, settings.get(RANGE));
        Vec3 eyes = feet.add(0, 1.62, 0);
        double size = settings.get(SIZE);
        for (int i = 0; i < Math.min(MAX_RAYS, candidates.size()); i++) {
            var track = candidates.get(i);
            Vec3 p = track.center();
            if (!blocks.available()) {
                hide();
                return;
            }
            if (blocks.pathHit(List.of(eyes, p)).isPresent()) continue;
            // The adapter can become unavailable during the ray itself.
            if (!blocks.available()) {
                hide();
                return;
            }
            current.put(track, Box.around(p.add(0, -size / 2, 0), size, size));
        }
        for (var track : current.keySet()) {
            Vec3 p = track.center();
            if (track.firstSight()) triggers.fire(SEEN, Map.of("x", p.x(), "y", p.y(), "z", p.z(),
                    "distance", track.distance()));
        }
        if (current.isEmpty()) {
            hide();
            return;
        }
        count.set((long) current.size());
        nearest.set(current.keySet().iterator().next().distance());
        boolean fill = settings.get(FILLED);
        boolean show = settings.get(LABEL);
        if (drawn.equals(current) && filled == fill && label == show) return;
        filled = fill;
        label = show;
        List<Shape> next = new ArrayList<>();
        current.forEach((track, box) -> {
            Box from = drawn.get(track);
            if (from == null || from.equals(box)) next.add(new Shape.Outline(box, PURPLE, filled, false));
            else next.add(new Shape.Slide(from, box, now, 100, PURPLE, filled));
            if (label) next.add(new Shape.Label(track.center().add(0, size / 2 + .2, 0), "Motes", PURPLE, false, true));
        });
        drawn = Map.copyOf(current);
        shapes.set(next);
        if (settings.get(HIDE_PARTICLES)) filter();
    }

    private void filter() {
        if (drawn.isEmpty() || !settings.get(HIDE_PARTICLES)) {
            limits.set(Limits.NONE);
            return;
        }
        // The packet origin sits one block below the mark. Cover both with one small sphere.
        var spots = new HashSet<Spot>();
        for (Box box : drawn.values()) {
            Vec3 center = box.center().add(0, -OrbSignals.CENTER_HEIGHT / 2, 0);
            spots.add(new Spot(center, .85, Set.of(OrbSignals.EFFECT)));
        }
        limits.set(Limits.of(Local.particles(spots)));
    }
}
