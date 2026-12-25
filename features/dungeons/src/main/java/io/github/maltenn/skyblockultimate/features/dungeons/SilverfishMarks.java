package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.SilverfishSolver.Push;
import java.util.*;

final class SilverfishMarks {
    record View(SilverfishBoard board, List<Push> pushes, boolean full, boolean hit, int next, int later) {}

    private final WorldShapes.Handle handle;
    private View previous;

    SilverfishMarks(FeatureContext context) {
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
        var words = new ArrayList<Shape.Label>();
        var board = view.board;
        var first = view.pushes.getFirst();
        for (int i = 0; i < view.pushes.size() && (i == 0 || view.full); i++) {
            var p = view.pushes.get(i);
            var stop = board.centre(p.to());
            shapes.add(new Shape.Line(board.centre(p.from()), stop, i == 0 ? view.next : view.later, false));
            if (i == 0) {
                shapes.add(slab(stop, view.next));
                words.add(new Shape.Label(stop.add(0, .35, 0), "1", view.next, false, false));
            }
            else shapes.add(new Shape.Label(stop.add(0, .35, 0), Integer.toString(i + 1), view.later, false, false));
        }
        if (view.hit) {
            var hit = board.centre(first.hitCell());
            shapes.add(slab(hit, view.next));
            shapes.add(new Shape.Label(hit.add(0, .35, 0), first.hitBlocked() ? "Hit from this side" : "Stand here and hit",
                    view.next, false, false));
        }
        var exit = board.centre(view.pushes.getLast().to());
        if (view.pushes.size() > 1) shapes.add(slab(exit, view.next));
        if (!board.certain()) shapes.add(new Shape.Label(exit.add(0, .75, 0), "Not sure", view.next, false, false));
        handle.set(shapes, words);
    }

    private static Shape slab(Vec3 centre, int color) {
        return new Shape.Outline(new Box(centre.add(-.48, 0, -.48), centre.add(.48, .04, .48)),
                color, false, false);
    }
}
