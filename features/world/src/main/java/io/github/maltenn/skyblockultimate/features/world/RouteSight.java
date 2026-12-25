package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Marks the blocks in the line from one stop to the next. Only blocks the player has in sight are asked for more,
 * so a block inside a wall is never told.
 */
final class RouteSight {
    /** A cell of the line, with where the line goes in and out. */
    record Cell(Vec3 corner, Vec3 in, Vec3 out) {}

    static final int LIMIT = 192;
    /** Cells looked at in one go. */
    static final int STEP = 8;
    private static final int COLOR = 0xAAFF5555;

    private final WorldShapes.Handle shapes;
    private final Map<Integer, Shape> marks = new TreeMap<>();
    private Vec3 from, to;
    private List<Cell> cells = List.of();
    private int cursor;

    RouteSight(WorldShapes.Handle shapes) {
        this.shapes = shapes;
    }

    /** Points the line, or ends it with null. The same line goes on where it was. */
    void aim(Vec3 eye, Vec3 goal) {
        if (eye != null && eye.equals(from) && goal.equals(to)) return;
        if (eye == null && from == null) return;
        from = eye;
        to = goal;
        cursor = 0;
        cells = eye == null ? List.of() : cells(eye, goal);
        if (marks.isEmpty()) return;
        marks.clear();
        shapes.set(List.of());
    }

    void look(VisibleBlocks blocks) {
        boolean changed = false;
        for (int n = Math.min(STEP, cells.size()); n > 0; n--) {
            int index = cursor;
            cursor = (cursor + 1) % cells.size();
            if (!blocks(blocks, cells.get(index))) {
                changed |= marks.remove(index) != null;
            } else if (!marks.containsKey(index)) {
                var c = cells.get(index).corner();
                marks.put(index, new Shape.Outline(new Box(c, c.add(1, 1, 1)).grow(.01), COLOR, true, false));
                changed = true;
            }
        }
        if (changed) shapes.set(List.copyOf(marks.values()));
    }

    private static boolean blocks(VisibleBlocks blocks, Cell cell) {
        var seen = blocks.cube(cell.corner(), 0, 0);
        if (seen.isEmpty() || seen.get().visible().isEmpty()) return false;
        // Grass, torches and water are in sight too, but nothing stops at them.
        return blocks.pathHit(List.of(cell.in(), cell.out())).filter(hit -> hit.block().equals(cell.corner())).isPresent();
    }

    /** The cells between the two ends, without the ones both ends are in. */
    static List<Cell> cells(Vec3 from, Vec3 to) {
        double[] a = {from.x(), from.y(), from.z()};
        double[] d = {to.x() - a[0], to.y() - a[1], to.z() - a[2]};
        List<Double> cuts = new ArrayList<>();
        for (int axis = 0; axis < 3; axis++) {
            if (d[axis] == 0) continue;
            double low = Math.min(a[axis], a[axis] + d[axis]), high = Math.max(a[axis], a[axis] + d[axis]);
            for (double plane = Math.floor(low) + 1; plane < high && cuts.size() <= 3 * LIMIT; plane++) {
                cuts.add((plane - a[axis]) / d[axis]);
            }
        }
        cuts.sort(null);
        List<Cell> cells = new ArrayList<>();
        for (int i = 1; i < cuts.size() && cells.size() < LIMIT; i++) {
            double in = cuts.get(i - 1), out = cuts.get(i);
            if (out - in < 1e-6) continue; // Through an edge or a corner.
            Vec3 middle = at(from, d, (in + out) / 2);
            cells.add(new Cell(new Vec3(Math.floor(middle.x()), Math.floor(middle.y()), Math.floor(middle.z())),
                    at(from, d, in), at(from, d, out)));
        }
        return cells;
    }

    private static Vec3 at(Vec3 from, double[] d, double t) {
        return from.add(d[0] * t, d[1] * t, d[2] * t);
    }
}
