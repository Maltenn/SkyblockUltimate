package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.ArrayList;
import java.util.List;

final class IceMarks {
    record View(List<Vec3> route, int ahead, List<Vec3> turns, int base, int next,
                boolean obstaclesRead, Vec3 entry, boolean preview) {}

    private final WorldShapes.Handle handle;
    private View previous;

    IceMarks(FeatureContext context) {
        handle = context.own(context.service(WorldShapes.class).add(List.of()));
    }

    void clear() {
        if (previous != null) handle.set(List.of());
        previous = null;
    }

    void update(View view) {
        if (view.equals(previous)) return;
        previous = view;
        var shapes = new ArrayList<Shape>();
        var points = view.route();
        for (int i = 1; i < points.size(); i++) {
            shapes.add(new Shape.Line(points.get(i - 1), points.get(i),
                    i <= view.ahead() ? view.next() : view.base(), false));
        }
        if (!view.preview() && points.size() > 1) {
            var next = points.get(1);
            var block = Box.block((int) Math.floor(next.x()), (int) Math.floor(next.y()), (int) Math.floor(next.z()));
            var slab = new Box(block.min(), block.max().add(0, -.9, 0));
            shapes.add(new Shape.Outline(slab, view.next(), false, false));
        }
        for (var turn : view.turns()) {
            shapes.add(new Shape.Label(turn.add(0, .4, 0), "turn", 0xFFE0AF68, false, false));
        }
        if (!view.obstaclesRead()) {
            shapes.add(new Shape.Label(view.entry().add(0, .4, 0), "Not sure", 0xFFE0AF68, false, false));
        }
        handle.set(shapes);
    }
}
