package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class ArrowMarks {
    record View(ArrowBoard board, ArrowSolver.Result solution, boolean showDone, int next, int unsure) {}

    private final WorldShapes.Handle handle;
    private View previous;

    ArrowMarks(FeatureContext context) {
        handle = context.own(context.service(WorldShapes.class).add(List.of()));
    }

    void clear() {
        if (previous == null) return;
        previous = null;
        handle.set(List.of());
    }

    void update(View view) {
        if (view.equals(previous)) return;
        previous = view;
        var shapes = new ArrayList<Shape>();
        view.board().arrows().forEach((i, frame) -> {
            int clicks = view.solution().clicks(i, frame.rotation());
            boolean unsure = view.solution().targets().get(i).size() > 1;
            int color = unsure ? view.unsure() : view.next();
            if (clicks > 0) {
                var pos = view.board().labelPos(i / 5, i % 5);
                shapes.add(new Shape.Label(pos, clicks + (unsure ? "?" : ""), color, false, false));
            } else if (view.showDone()) {
                var b = frame.block();
                shapes.add(new Shape.Outline(Box.block((int) b.x(), (int) b.y(), (int) b.z()),
                        (color & 0xFFFFFF) | 0x40000000, false, false));
            }
        });
        handle.set(shapes);
    }
}
