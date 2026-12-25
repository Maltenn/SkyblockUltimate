package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class SimonMarks {
    record View(List<Vec3> cells, Vec3 normal, int progress, long ahead, boolean numbers, boolean fill,
                int next, int later) {}

    private final WorldShapes.Handle handle;
    private View previous;

    SimonMarks(FeatureContext context) {
        handle = context.own(context.service(WorldShapes.class).add(List.of()));
    }

    void update(View view) {
        if (Objects.equals(previous, view)) return;
        previous = view;
        var shapes = new ArrayList<Shape>();
        var words = new ArrayList<Shape.Label>();
        if (view != null) {
            var steps = new LinkedHashMap<Vec3, List<Integer>>();
            for (int i = view.progress(); i < view.cells().size(); i++) {
                steps.computeIfAbsent(view.cells().get(i), ignored -> new ArrayList<>()).add(i + 1);
            }
            steps.forEach((cell, indices) -> draw(shapes, words, view, cell, indices));
        }
        handle.set(shapes, words);
    }

    private static void draw(List<Shape> shapes, List<Shape.Label> words, View view, Vec3 cell, List<Integer> indices) {
        int offset = indices.getFirst() - 1 - view.progress();
        int color = offset == 0 ? view.next() : view.later();
        var n = view.normal();
        var center = cell.add(.5, .5, .5);
        double x = .5, y = .5, z = .5;
        if (n != null) {
            center = center.add(.575 * n.x(), 0, .575 * n.z());
            x = n.x() == 0 ? .2 : .075;
            y = .13;
            z = n.z() == 0 ? .2 : .075;
        }
        if (offset < view.ahead()) {
            var box = new Box(center.add(-x, -y, -z), center.add(x, y, z));
            shapes.add(new Shape.Outline(box, color, false, false));
            if (offset == 0 && view.fill()) {
                shapes.add(new Shape.Outline(box, (color & 0xFFFFFF) | 0x34000000, true, false));
            }
        }
        String text = String.join(", ", indices.stream().map(Object::toString).toList());
        var label = new Shape.Label(center.add(0, y + .1, 0), text, color, false, false);
        if (view.numbers()) shapes.add(label);
        else if (offset < view.ahead()) words.add(label);
    }
}
