package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.TeleportPads.Pad;
import java.util.*;

final class TeleportMarks {
    record View(Set<Pad> used, Set<Pad> candidates, TeleportLog.Answer answer, Optional<Pad> next,
                Optional<Pad> start, Optional<Pad> end, boolean known, int good, int wrong) {}

    private final WorldShapes.Handle handle;
    private View previous;

    TeleportMarks(FeatureContext context) {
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
        for (Pad pad : view.used) shapes.add(outline(pad, view.wrong, false));
        if (view.answer.pad().isPresent()) {
            var pad = view.answer.pad().get();
            shapes.add(outline(pad, view.good, true));
            shapes.add(label(pad, view.answer.exact() ? "Go" : "Go?", view.good, true));
        } else {
            int faded = (view.good & 0xffffff) | ((view.good >>> 25) << 24);
            for (Pad pad : view.candidates) {
                if (view.next.filter(pad::equals).isPresent()) continue;
                shapes.add(outline(pad, faded, false));
                shapes.add(label(pad, "Maybe", view.good, false));
            }
        }
        view.next.ifPresent(pad -> {
            shapes.add(outline(pad, view.good, false));
            shapes.add(label(pad, "Next", view.good, false));
        });
        view.start.ifPresent(p -> shapes.add(label(p, "Start", view.good, false)));
        view.end.ifPresent(p -> shapes.add(label(p, view.known ? "End" : "End?", view.good, false)));
        handle.set(List.copyOf(shapes));
    }

    private static Shape outline(Pad p, int color, boolean fill) {
        return new Shape.Outline(Box.block(p.x(), p.y(), p.z()), color, fill, false);
    }

    private static Shape label(Pad p, String text, int color, boolean distance) {
        return new Shape.Label(p.top().add(0, .6, 0), text, color, false, distance);
    }
}
