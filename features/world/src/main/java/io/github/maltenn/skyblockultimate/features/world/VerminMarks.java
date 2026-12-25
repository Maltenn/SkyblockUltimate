package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Outlines what the vacuum can take while it is in the hand. Which mobs those are is an idea from SkyHanni
 * VerminHighlighter.kt: two head skins, and silverfish with eight health.
 */
final class VerminMarks {
    static final ValueKey<Long> NEAR = ValueKey.of("world.vermin_near", Long.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("world.vermin_distance", Double.class);
    static final String SILVERFISH = "minecraft:silverfish";
    private static final double HEALTH = 8, RANGE = 32;
    private static final int COLOR = 0x9058C4FF, NEAREST = 0xFF58C4FF;
    private static final int MOST = 24;

    private record Seen(Box box, double distance) {}

    private final Mobs mobs;
    private final WorldShapes.Handle shapes;
    private final ValuePublisher<Long> near;
    private final ValuePublisher<Double> distance;
    private Subscription need, watch;
    private List<Shape> drawn = List.of();

    VerminMarks(FeatureContext context) {
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        Values values = context.service(Values.class);
        near = context.own(values.publish(NEAR));
        distance = context.own(values.publish(DISTANCE));
        context.own((Subscription) () -> want(false));
    }

    void want(boolean on) {
        if (on == (need != null)) return;
        if (on) {
            need = mobs.need();
            watch = mobs.watchBodies(Set.of(SILVERFISH));
            return;
        }
        watch.close();
        need.close();
        need = watch = null;
        draw(List.of());
        near.clear();
        distance.clear();
    }

    void read() {
        Vec3 feet = need == null ? null : mobs.player().orElse(null);
        if (feet == null) return;
        var found = new ArrayList<Seen>();
        for (var head : mobs.heads())
            if (RiftSkins.VERMIN.contains(head.texture()))
                add(found, Box.around(head.position().add(0, 1.4, 0), .7, .7), feet);
        for (var body : mobs.bodies())
            if (body.type().equals(SILVERFISH) && body.maxHealth().orElse(0) == HEALTH) add(found, body.box(), feet);
        found.sort(Comparator.comparingDouble(Seen::distance));
        near.set((long) found.size());
        if (found.isEmpty()) distance.clear();
        else distance.set(Math.round(found.getFirst().distance * 10) / 10.0);
        var next = new ArrayList<Shape>();
        for (Seen one : found.subList(0, Math.min(MOST, found.size())))
            next.add(new Shape.Outline(one.box, next.isEmpty() ? NEAREST : COLOR, false, false));
        draw(next);
    }

    private static void add(List<Seen> found, Box box, Vec3 feet) {
        double away = box.center().distanceTo(feet);
        if (away <= RANGE) found.add(new Seen(box, away));
    }

    private void draw(List<Shape> next) {
        if (next.equals(drawn)) return;
        drawn = List.copyOf(next);
        shapes.set(drawn);
    }
}
