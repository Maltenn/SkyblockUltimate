package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** The hearts a Splatter leaves in Stillgore Château, while they are there and in clear sight. */
@RegisterFeature(id = "world.rift_hearts", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftHearts implements Feature {
    public static final Setting<Long> RANGE = Setting.wholeNumber("world.rift_hearts.range", 24, 8, 32);
    static final ValueKey<Long> VISIBLE = ValueKey.of("world.rift_hearts_visible", Long.class);
    /** Source: SkyHanni SplatterHearts.kt (HEART, three per packet, without speed); OBSERVED */
    static final String EFFECT = "minecraft:heart";
    private static final int PER_PACKET = 3;
    /** Packets repeat for as long as the heart lies there. Source: SkyHanni SplatterHearts.kt. */
    static final long GONE = 300;
    /** One heart moves less than this between two packets. */
    private static final double SAME = 0.6;
    private static final int MOST = 8;
    private static final int RED = 0xFFE05555;

    private record Heart(Vec3 at, long seen) {
        Box box() {
            return Box.around(at.add(0, 0.3, 0), 1, 1);
        }
    }

    private final List<Heart> hearts = new ArrayList<>();
    private List<Box> drawn = List.of();
    private Subscription packets;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> count;
    private Settings settings;
    private PlayerPosition player;
    private VisibleBlocks blocks;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        settings.get(RANGE);
        player = context.service(PlayerPosition.class);
        blocks = context.service(VisibleBlocks.class);
        var values = context.service(Values.class);
        var particles = context.service(Particles.class);
        var clock = context.service(InstantSource.class);
        count = context.own(values.publish(VISIBLE));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        context.own((Subscription) this::stop);
        Runnable scope = () -> {
            boolean here = particles.sentAvailable() && EffigyPatterns.AREA.compiled()
                    .matcher(values.get(SkyblockValues.AREA).orElse("")).matches();
            if (!here) stop();
            else if (packets == null) packets = particles.watchSent(Set.of(EFFECT));
        };
        context.own(values.observe(SkyblockValues.AREA, ignored -> scope.run()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            stop();
            scope.run();
        }));
        context.on(ParticleSent.class, packet -> {
            if (packets != null && packet.type().equals(EFFECT) && packet.count() == PER_PACKET && packet.speed() == 0) {
                seen(packet.position(), packet.atMillis());
            }
        });
        context.scheduler().every(2, () -> {
            if (!hearts.isEmpty() || !drawn.isEmpty()) update(clock.millis());
        });
        scope.run();
    }

    private void seen(Vec3 at, long now) {
        for (int i = 0; i < hearts.size(); i++) {
            if (hearts.get(i).at.distanceTo(at) > SAME) continue;
            hearts.set(i, new Heart(at, now));
            return;
        }
        if (hearts.size() < 32) hearts.add(new Heart(at, now));
    }

    private void stop() {
        if (packets != null) packets.close();
        packets = null;
        hearts.clear();
        draw(List.of());
    }

    private void update(long now) {
        hearts.removeIf(heart -> now - heart.seen > GONE);
        Vec3 feet = player.feet().orElse(null);
        if (feet == null || hearts.isEmpty()) {
            draw(List.of());
            return;
        }
        long range = settings.get(RANGE);
        draw(hearts.stream().filter(heart -> heart.at.distanceTo(feet) <= range)
                .sorted(Comparator.comparingDouble(heart -> heart.at.distanceTo(feet)))
                // Hidden ones take no place; the stream stops looking once it has enough.
                .filter(heart -> blocks.clearTo(feet, heart.at.add(0, 0.8, 0))).limit(MOST).map(Heart::box).toList());
    }

    private void draw(List<Box> next) {
        if (next.equals(drawn)) return;
        drawn = next;
        if (next.isEmpty()) count.clear();
        else count.set((long) next.size());
        shapes.set(next.stream().map(box -> (Shape) new Shape.Outline(box, RED, true, false)).toList());
    }
}
