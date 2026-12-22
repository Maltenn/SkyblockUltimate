package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.glowing_mushrooms", islands = {"farming_islands", "farming_1"})
public final class GlowingMushrooms implements Feature {
    public static final Setting<Long> RANGE = Setting.wholeNumber("world.glowing_mushrooms.range", 24, 8, 32);
    public static final Setting<Boolean> FILLED = Setting.toggle("world.glowing_mushrooms.filled", false);
    public static final ValueKey<Long> VISIBLE = ValueKey.of("world.mushrooms_visible", Long.class);
    public static final ValueKey<Double> NEAREST = ValueKey.of("world.mushrooms_nearest", Double.class);
    private static final Id FOUND = Id.of("world.mushroom_found");
    private final MushroomWatch watch = new MushroomWatch();
    private final Set<Vec3> current = new HashSet<>();
    private Set<Vec3> drawn = Set.of();
    private boolean filled;
    private Subscription packets;
    private Subscription changes;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> count;
    private ValuePublisher<Double> nearest;
    private Settings settings;
    private PlayerPosition player;

    @Override
    public void activate(FeatureContext context) {
        drawn = Set.of();
        var values = context.service(Values.class);
        var particles = context.service(Particles.class);
        var blocks = context.service(BlockChanges.class);
        var visible = context.service(VisibleBlocks.class);
        var triggers = context.service(Triggers.class);
        var clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        player = context.service(PlayerPosition.class);
        count = context.own(values.publish(VISIBLE));
        nearest = context.own(values.publish(NEAREST));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        context.own((Subscription) this::stop);
        Runnable scope = () -> {
            if (values.get(SkyblockValues.ISLAND).map(Islands::id).filter("farming_islands"::equals).isPresent()
                    && values.get(SkyblockValues.AREA).filter(MushroomSignals.AREA::equals).isPresent()
                    && particles.sentAvailable()) {
                if (packets == null) {
                    packets = particles.watchSent(Set.of(MushroomSignals.EFFECT));
                    changes = blocks.watch(MushroomSignals.BLOCKS);
                }
            } else if (packets != null) {
                stop();
                publish();
            }
        };
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER,
                SkyblockValues.AREA, SkyblockValues.PROFILE_ID)) {
            context.own(values.observe(key, ignored -> {
                stop();
                publish();
                scope.run();
            }));
        }
        context.on(ParticleSent.class, packet -> {
            if (packets == null || !MushroomSignals.EFFECT.equals(packet.type())) return;
            var feet = player.feet().orElse(null);
            if (feet != null) watch.packet(packet.position(), feet, settings.get(RANGE), packet.atMillis());
        });
        context.on(BlockChanged.class, change -> {
            if (packets == null || MushroomSignals.BLOCKS.contains(change.to())) return;
            watch.remove(change.position());
            if (current.remove(change.position())) publish();
        });
        context.scheduler().every(5, () -> {
            scope.run();
            if (packets == null) return;
            var feet = player.feet().orElse(null);
            current.clear();
            if (feet != null) watch.scan(clock.millis(), feet, settings.get(RANGE), visible, (p, first) -> {
                current.add(p);
                if (first) triggers.fire(FOUND, Map.of("x", (long) p.x(), "y", (long) p.y(),
                        "z", (long) p.z(), "distance", distance(p, feet)));
            });
            publish();
        });
        scope.run();
    }

    private static double distance(Vec3 p, Vec3 feet) {
        return p.add(.5, 0, .5).distanceTo(feet);
    }

    private void stop() {
        if (packets != null) {
            packets.close();
            changes.close();
            packets = null;
        }
        current.clear();
        watch.clear();
    }

    private void publish() {
        var feet = player.feet().orElse(null);
        if (feet == null) current.clear();
        if (current.isEmpty()) {
            if (drawn.isEmpty()) return;
            count.clear();
            nearest.clear();
        } else {
            count.set((long) current.size());
            double closest = Double.POSITIVE_INFINITY;
            for (Vec3 p : current) closest = Math.min(closest, distance(p, feet));
            nearest.set(closest);
        }
        boolean fill = settings.get(FILLED);
        if (drawn.equals(current) && filled == fill) return;
        filled = fill;
        drawn = Set.copyOf(current);
        shapes.set(drawn.stream().map(p -> new Shape.Outline(
                Box.around(p.add(.5, 0, .5), .5, .45), 0xFF55AAFF, fill, false)).toList());
    }
}
