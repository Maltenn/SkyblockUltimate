package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.BoulderSolver.Press;
import java.util.*;

final class BoulderMarks {
    private final WorldShapes.Handle handle;
    private List<Shape> previous = List.of();

    BoulderMarks(FeatureContext context) {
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

    void draw(BoulderBoard board, List<Press> presses, List<Integer> path, List<Vec3> buttons,
              int done, int next, int later) {
        var shapes = new ArrayList<Shape>();
        for (int i = 0; i < presses.size(); i++) {
            Press p = presses.get(i);
            int color = i == 0 ? next : later;
            Vec3 dir = board.toWorldDirection(p.push());
            Vec3 centre = board.cellCentre(p.row(), p.col());
            Vec3 face = board.faceCentre(p.row(), p.col(), p.push());
            Box box = button(buttons, face, dir);
            shapes.add(new Shape.Outline(box, color, false, false));
            shapes.add(new Shape.Label(box.min().add(.5, 1.1, .5),
                    (done + i + 1) + " push " + switch (p.push()) {
                        case FORWARD -> "↑";
                        case BACK -> "↓";
                        case LEFT -> "←";
                        case RIGHT -> "→";
                    }, color, false, false));
            shapes.add(new Shape.Line(centre, centre.add(1.5 * dir.x(), 0, 1.5 * dir.z()), color, false));
        }
        Vec3 last = null;
        for (int i : path) {
            Vec3 pos = board.cellCentre(i / 7, i % 7).add(0, -1.4, 0);
            if (last != null) shapes.add(new Shape.Line(last, pos, next, false));
            last = pos;
        }
        if (last != null) shapes.add(new Shape.Line(last,
                last.add(-1.5 * board.dx(), 0, -1.5 * board.dz()), next, false));
        if (!board.exact()) shapes.add(new Shape.Label(board.cellCentre(7, 3), "Not sure", later, false, false));
        set(shapes);
    }

    private static Box button(List<Vec3> buttons, Vec3 face, Vec3 dir) {
        Vec3 target = face.add(-.5 * dir.x(), 0, -.5 * dir.z());
        for (Vec3 b : buttons) {
            double x = Math.abs(b.x() + .5 - target.x());
            double z = Math.abs(b.z() + .5 - target.z());
            if (Math.abs(b.y() + .5 - target.y()) <= 1 && x <= Math.abs(dir.z()) && z <= Math.abs(dir.x())) {
                return Box.block((int) b.x(), (int) b.y(), (int) b.z());
            }
        }
        double x = dir.x() == 0 ? .5 : .06;
        double z = dir.z() == 0 ? .5 : .06;
        return new Box(face.add(-x, -.5, -z), face.add(x, .5, z));
    }
}
