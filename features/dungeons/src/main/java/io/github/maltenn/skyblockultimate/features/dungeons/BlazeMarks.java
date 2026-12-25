package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;

final class BlazeMarks {
    record View(List<BlazeRoster.Entry> entries, boolean unknown, boolean guess, boolean tie,
            boolean markNext, boolean numbers) {}

    private static final int GREEN = 0xFF55FF55;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int ORANGE = 0xFFFFAA00;
    private final WorldShapes.Handle handle;
    private View previous;

    BlazeMarks(FeatureContext context) {
        handle = context.own(context.service(WorldShapes.class).add(List.of()));
        handle.meaning(0x55FF55, Tone.SUCCESS);
        handle.meaning(0xFFAA00, Tone.WARNING);
    }

    void clear() {
        if (previous != null) handle.set(List.of());
        previous = null;
    }

    void update(View view) {
        if (view.equals(previous)) return;
        previous = view;
        var shapes = new ArrayList<Shape>();
        var entries = view.entries();
        Box first = null;
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            if (!entry.visible() || entry.box().isEmpty()) continue;
            Box box = entry.box().get();
            var above = box.center().add(0, (box.max().y() - box.min().y()) / 2 + 0.3, 0);
            if (view.unknown()) {
                if (view.markNext() && (i == 0 || i == entries.size() - 1)) {
                    shapes.add(new Shape.Outline(box.grow(0.1), ORANGE, false, false));
                    shapes.add(new Shape.Label(above, i == 0 ? "Lowest?" : "Highest?", ORANGE, false, false));
                }
                continue;
            }
            if (view.markNext() && i < 2) {
                shapes.add(new Shape.Outline(box.grow(0.1), i == 0 ? GREEN : WHITE, false, false));
                if (i == 0) {
                    first = box;
                    String label = view.tie() ? "Next, same health" : view.guess() ? "Next?" : "Next";
                    shapes.add(new Shape.Label(above, label, GREEN, false, false));
                    above = above.add(0, 0.35, 0);
                } else if (first != null) {
                    shapes.add(new Shape.Line(first.center(), box.center(), WHITE, false));
                }
            }
            if (view.numbers()) shapes.add(new Shape.Label(above, Integer.toString(i + 1), WHITE, false, false));
        }
        handle.set(shapes);
    }
}
