package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.CreeperMatch.Beam;
import java.util.*;

final class CreeperMarks {
    private final WorldShapes.Handle handle;
    private List<Shape> previous = List.of();

    CreeperMarks(FeatureContext context) {
        handle = context.own(context.service(WorldShapes.class).add(List.of()));
    }

    void clear() {
        set(List.of());
    }

    private void set(List<Shape> shapes) {
        if (previous.equals(shapes)) return;
        previous = List.copyOf(shapes);
        handle.set(previous);
    }

    void draw(List<Beam> beams, int nearest, Vec3 uncertain, boolean showDone, int next, int later) {
        var shapes = new ArrayList<Shape>();
        for (int i = 0; i < beams.size(); i++) {
            Beam beam = beams.get(i);
            if (beam.done() && !showDone) continue;
            int color = beam.done() ? (later & 0xFFFFFF) | 0x44000000 : i == nearest ? next : later;
            for (Vec3 p : List.of(beam.a(), beam.b())) {
                shapes.add(new Shape.Outline(Box.block((int) p.x(), (int) p.y(), (int) p.z()), color, false, false));
                if (!beam.done()) shapes.add(new Shape.Label(p.add(.5, 1.15, .5),
                        Integer.toString(i + 1), color, false, false));
            }
            if (!beam.done()) shapes.add(new Shape.Line(CreeperMatch.mid(beam.a()), CreeperMatch.mid(beam.b()),
                    color, false));
        }
        if (uncertain != null) shapes.add(new Shape.Label(uncertain, "Not sure", later, false, false));
        set(shapes);
    }
}
