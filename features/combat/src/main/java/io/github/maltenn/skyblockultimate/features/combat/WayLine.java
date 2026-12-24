package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;

/** The line along a known way. Nothing where none is known; blocks in front always hide it. */
final class WayLine {
    private final WorldShapes.Handle shapes;
    private Route drawn = Route.NONE;
    private Vec3 start;
    private int color;

    WayLine(FeatureContext context) {
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.ROUTE);
    }

    void hide() {
        show(Route.NONE, null, 0);
    }

    /** @param from where the line begins, or null to begin at the player */
    void show(Route way, Vec3 from, int argb) {
        if (way == drawn && (way.isEmpty() || argb == color && near(from))) return;
        drawn = way;
        start = from;
        color = argb;
        if (way.isEmpty()) {
            shapes.set(List.of());
            return;
        }
        List<Shape> lines = new ArrayList<>(way.lines(argb, false));
        int first = from == null && way.firm() ? argb : Route.faint(argb);
        lines.addFirst(from == null ? new Shape.Guide(way.first(), false, first, false)
                : new Shape.Line(from, way.first(), first, false));
        shapes.set(lines);
    }

    /** A pile that only bobs is not worth a redraw. */
    private boolean near(Vec3 from) {
        return from == null ? start == null : start != null && start.distanceTo(from) <= 1;
    }
}
