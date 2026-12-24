package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws where a deployable's reach ends, as a low fence at the height you stand on. A reach is a ball, so the edge
 * at your feet is nearer than the full range when the deployable hangs above you. Only the piece close to you is
 * drawn, and only when you are close to it.
 */
final class RangeEdge {
    static final int INSIDE = 0xB062D6FF;
    static final int OUTSIDE = 0xB0FF4646;
    /** Blocks along the ground from you to the edge. */
    private static final double NEAR = 8;
    /** Blocks of fence to each side of you. */
    private static final double SIDE = 12;
    /** Blocks between two posts at the widest place. */
    private static final double GAP = 2;
    private static final double LOW = .1;
    private static final double HIGH = 1.2;

    /** @param whole the whole way round, wherever you stand */
    record Reach(Vec3 centre, int range, boolean covered, boolean whole) {}

    /** One fence: posts {@code first} to {@code first + count * stride} of {@code posts} around the centre. */
    private record Piece(double x, double z, double y, double radius, int posts, int first, int count, int stride, int color) {}

    private final WorldShapes.Handle shapes;
    private List<Piece> drawn = List.of();
    private double height = Double.NaN;
    private double lastY = Double.NaN;

    RangeEdge(WorldShapes.Handle shapes) {
        this.shapes = shapes;
    }

    void clear() {
        height = Double.NaN;
        show(List.of());
    }

    void draw(List<Reach> reaches, Vec3 feet) {
        // Follow the ground, not every jump: a height counts once you stay on it, or are far from the old one.
        if (Double.isNaN(height) || feet.y() == lastY || Math.abs(feet.y() - height) > 3) {
            height = feet.y();
        }
        lastY = feet.y();
        var pieces = new ArrayList<Piece>(reaches.size());
        for (var reach : reaches) {
            var piece = piece(reach, feet);
            if (piece != null) {
                pieces.add(piece);
            }
        }
        show(pieces);
    }

    private Piece piece(Reach reach, Vec3 feet) {
        // Orbs bob up and down; quarter blocks keep the fence still.
        double x = quarter(reach.centre().x());
        double z = quarter(reach.centre().z());
        double up = height - quarter(reach.centre().y());
        double radius = Math.sqrt(Math.max(0, reach.range() * reach.range() - up * up));
        double dx = feet.x() - x;
        double dz = feet.z() - z;
        if (radius < 1 || !reach.whole() && Math.abs(Math.hypot(dx, dz) - radius) > NEAR) {
            return null;
        }
        // An even number of posts that do not move when you do.
        int posts = 2 * (int) Math.round(Math.PI * reach.range() / GAP);
        int color = reach.covered() ? INSIDE : OUTSIDE;
        int side = (int) Math.ceil(SIDE / radius * posts / Math.TAU);
        if (reach.whole() || 2 * side >= posts) {
            return new Piece(x, z, height, radius, posts, 0, posts / 2, 2, color);
        }
        int middle = (int) Math.round(Math.atan2(dz, dx) * posts / Math.TAU);
        return new Piece(x, z, height, radius, posts, middle - side, 2 * side, 1, color);
    }

    private static double quarter(double value) {
        return Math.round(value * 4) / 4.0;
    }

    private void show(List<Piece> pieces) {
        if (pieces.equals(drawn)) {
            return;
        }
        drawn = List.copyOf(pieces);
        var lines = new ArrayList<Shape>();
        for (var piece : drawn) {
            Vec3 before = null;
            for (int i = 0; i <= piece.count(); i++) {
                double angle = Math.TAU * (piece.first() + i * piece.stride()) / piece.posts();
                var low = new Vec3(piece.x() + piece.radius() * Math.cos(angle), piece.y() + LOW,
                        piece.z() + piece.radius() * Math.sin(angle));
                var high = low.add(0, HIGH - LOW, 0);
                lines.add(new Shape.Line(low, high, piece.color(), false));
                if (before != null) {
                    lines.add(new Shape.Line(before, low, piece.color(), false));
                    lines.add(new Shape.Line(before.add(0, HIGH - LOW, 0), high, piece.color(), false));
                }
                before = low;
            }
        }
        shapes.set(lines);
    }
}
