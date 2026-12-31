package io.github.maltenn.skyblockultimate.features.world.relic;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.relic.RelicCatalog.Relic;
import java.util.ArrayList;
import java.util.List;

/** Marks beside the relics. Only changed ones are sent on. */
final class RelicMarks implements AutoCloseable {
    static final int COLOR = 0xFFFF9F6B;
    private static final int DIM = 0x80A9B1D6;

    /** @param guide whether the player looks for relics: then it is a destination, and may shine through a near wall */
    record Mark(Relic relic, boolean ticked, boolean guide, boolean near, boolean beam) {}

    private final WorldShapes.Handle shapes;
    private final Waypoints waypoints;
    private final List<Subscription> targets = new ArrayList<>();
    private List<Mark> last = List.of();

    RelicMarks(FeatureContext context) {
        waypoints = context.service(Waypoints.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        shapes.style(Relics.MARK);
    }

    void show(String island, List<Mark> marks) {
        if (marks.equals(last)) return;
        close();
        last = marks;
        var next = new ArrayList<Shape>();
        for (Mark mark : marks) {
            Relic r = mark.relic;
            int color = mark.ticked ? DIM : COLOR;
            boolean through = mark.guide && mark.near;
            next.add(new Shape.Outline(Box.block(r.x(), r.y(), r.z()), color, false, through));
            if (mark.ticked) continue;
            next.add(new Shape.Label(r.center().add(0, 1.2, 0), "Relic", color, through, true));
            if (mark.beam) next.add(new Shape.Beam(r.center(), color));
        }
        // Warp suggestions follow the newest target: the nearest relic comes last.
        for (Mark mark : marks.reversed()) {
            Relic r = mark.relic;
            if (mark.guide) targets.add(waypoints.temporary(island, new Waypoint("Relic", r.x(), r.y(), r.z(), COLOR)));
        }
        shapes.set(List.copyOf(next));
    }

    @Override
    public void close() {
        targets.forEach(Subscription::close);
        targets.clear();
    }
}
