package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Outlines the players in sight that are not on the Punchcard yet, the nearest one brighter. NPCs have no player profile. */
final class PunchMarks {
    private static final double RANGE = 32;
    private static final int MOST = 24, COLOR = 0x9058C4FF, NEAREST = 0xFF58C4FF;

    private final Mobs mobs;
    private final WorldShapes.Handle shapes;
    private Subscription need, watch;
    private List<Shape> drawn = List.of();

    PunchMarks(FeatureContext context) {
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own((Subscription) () -> want(false));
    }

    void want(boolean on) {
        if (on == (need != null)) return;
        if (on) {
            need = mobs.need();
            watch = mobs.watchBodies(Set.of("minecraft:player"));
            return;
        }
        watch.close();
        need.close();
        need = watch = null;
        draw(List.of());
    }

    void read(PunchBook book, String self) {
        Vec3 feet = need == null || self.isEmpty() ? null : mobs.player().orElse(null);
        if (feet == null) return;
        var next = new ArrayList<Shape>();
        mobs.bodies().stream().filter(body -> body.type().equals("minecraft:player") && body.position().distanceTo(feet) <= RANGE)
                .filter(body -> mobs.profile(body.id()).filter(who -> !who.name().equalsIgnoreCase(self) && !book.has(who.name())).isPresent())
                .sorted(Comparator.comparingDouble((BodySeen body) -> body.position().distanceTo(feet))).limit(MOST)
                .forEach(body -> next.add(new Shape.Outline(body.box(), next.isEmpty() ? NEAREST : COLOR, false, false)));
        draw(next);
    }

    private void draw(List<Shape> next) {
        if (next.equals(drawn)) return;
        drawn = List.copyOf(next);
        shapes.set(drawn);
    }
}
