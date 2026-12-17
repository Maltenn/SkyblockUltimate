package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class LividMarks {
    record View(Box box, int argb, boolean outline, boolean label) {}

    private final WorldShapes.Handle handle;
    private View previous;

    LividMarks(FeatureContext context) {
        handle = context.own(context.service(WorldShapes.class).add(List.of()));
    }

    void update(View view) {
        if (Objects.equals(view, previous)) return;
        previous = view;
        var shapes = new ArrayList<Shape>();
        if (view != null) {
            if (view.outline) shapes.add(new Shape.Outline(view.box.grow(.1), view.argb, false, false));
            if (view.label) {
                var center = view.box.center();
                var above = new Vec3(center.x(), view.box.max().y() + .6, center.z());
                shapes.add(new Shape.Label(above, "Real Livid", view.argb, false, false));
            }
        }
        handle.set(shapes);
    }
}
