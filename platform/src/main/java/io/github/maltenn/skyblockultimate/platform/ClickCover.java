package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.ClickFaces;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * What is left of a block's faces once everything in front is cut away. All of it is boxes, so what one hides of a face is
 * a convex shape with straight edges, and the cut is exact.
 */
final class ClickCover {
    private static final double EPS = 1e-6;
    /** Pieces smaller than this share of a block's face are nothing anybody can aim at. */
    private static final double CRUMB = 1e-5;
    /** Corners of the shape that stands for the circle of reach. */
    private static final int ROUND = 48;
    /** What an area counts as in {@link ClickFaces}. */
    private static final double UNIT = 10_000;
    /** How far the pieces stand off the face, so that the block does not swallow them. */
    private static final double LIFT = .004;

    private ClickCover() {}

    private record Point(double u, double v) {}

    /** One side of the block as a plane. The other two axes, in their usual order, are its u and v. */
    private record Face(int axis, int sign, double plane, double away, double eyeU, double eyeV, List<Point> square) {
        static Face of(int axis, int sign, Vec3 eye, Box block) {
            double plane = coord(sign > 0 ? block.max() : block.min(), axis);
            int u = axis == 0 ? 1 : 0, v = axis == 2 ? 1 : 2;
            double u0 = coord(block.min(), u), u1 = coord(block.max(), u), v0 = coord(block.min(), v), v1 = coord(block.max(), v);
            return new Face(axis, sign, plane, sign * (coord(eye, axis) - plane), coord(eye, u), coord(eye, v),
                    List.of(new Point(u0, v0), new Point(u1, v0), new Point(u1, v1), new Point(u0, v1)));
        }

        /** The part of the face within reach. */
        List<Point> reachable(double reach) {
            if (away >= reach) return List.of();
            double radius = Math.sqrt(reach * reach - away * away);
            if (square.stream().allMatch(p -> Math.hypot(p.u - eyeU, p.v - eyeV) <= radius)) return square;
            var left = square;
            for (int i = 0; i < ROUND && !left.isEmpty(); i++) left = cut(left, rim(i, radius), rim(i + 1, radius), true);
            return left;
        }

        private Point rim(int i, double radius) {
            double turn = 2 * Math.PI * i / ROUND;
            return new Point(eyeU + radius * Math.cos(turn), eyeV + radius * Math.sin(turn));
        }

        /** What the box hides of the plane, counterclockwise, or null when none of it is between. */
        List<Point> shadow(Box box) {
            double a = sign * (coord(box.min(), axis) - plane), b = sign * (coord(box.max(), axis) - plane);
            double low = Math.max(Math.min(a, b), 0), high = Math.min(Math.max(a, b), away - EPS);
            if (high - low < EPS) return null;
            int u = axis == 0 ? 1 : 0, v = axis == 2 ? 1 : 2;
            var corners = new ArrayList<Point>(8);
            for (double height : new double[] {low, high}) {
                double grow = away / (away - height);
                for (Vec3 cu : List.of(box.min(), box.max())) for (Vec3 cv : List.of(box.min(), box.max()))
                    corners.add(new Point(eyeU + (coord(cu, u) - eyeU) * grow, eyeV + (coord(cv, v) - eyeV) * grow));
            }
            return hull(corners);
        }

        List<Vec3> world(List<Point> part) {
            double at = plane + sign * LIFT;
            return part.stream().map(p -> switch (axis) {
                case 0 -> new Vec3(at, p.u, p.v);
                case 1 -> new Vec3(p.u, at, p.v);
                default -> new Vec3(p.u, p.v, at);
            }).toList();
        }
    }

    /**
     * @param block the part of its cell the clicked block fills
     * @param bodies what is in the way and will be gone
     * @param walls the boxes of the other blocks around, asked for only when a body hides something
     */
    static Optional<ClickFaces> read(Vec3 eye, Vec3 corner, Box block, double reach, List<Box> bodies, Supplier<List<Box>> walls) {
        if (bodies.isEmpty()) return Optional.empty();
        boolean inside = bodies.stream().anyMatch(b -> b.contains(eye));
        var faces = new ArrayList<Face>(3);
        var reachable = new ArrayList<List<Point>>(3);
        boolean any = false;
        for (int axis = 0; axis < 3; axis++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                Face face = Face.of(axis, sign, eye, block);
                if (face.away <= EPS) continue;
                var part = face.reachable(reach);
                if (part.isEmpty()) continue;
                faces.add(face);
                reachable.add(part);
                any |= inside || bodies.stream().map(face::shadow).anyMatch(s -> s != null && !both(s, part).isEmpty());
            }
        }
        if (!any) return Optional.empty();
        var around = walls.get();
        double inView = 0, open = 0;
        var patches = new ArrayList<List<Vec3>>();
        for (int i = 0; i < faces.size(); i++) {
            Face face = faces.get(i);
            var visible = without(List.of(reachable.get(i)), face, around);
            inView += area(visible);
            if (inside) continue;
            var free = without(visible, face, bodies);
            open += area(free);
            free.forEach(part -> patches.add(face.world(part)));
        }
        long seen = Math.round(inView * UNIT), left = Math.round(open * UNIT);
        return left == seen ? Optional.empty() : Optional.of(new ClickFaces(corner, (int) seen, (int) left, patches));
    }

    private static List<List<Point>> without(List<List<Point>> parts, Face face, List<Box> boxes) {
        for (Box box : boxes) {
            if (parts.isEmpty()) return parts;
            var shadow = face.shadow(box);
            if (shadow == null) continue;
            var next = new ArrayList<List<Point>>(parts.size() + 3);
            for (var part : parts) {
                var hidden = both(shadow, part);
                if (hidden.isEmpty()) {
                    next.add(part);
                    continue;
                }
                // Each edge of what is hidden splits off what lies outside of it. That is all that stays.
                var rest = part;
                for (int i = 0; i < hidden.size() && !rest.isEmpty(); i++) {
                    Point from = hidden.get(i), to = hidden.get((i + 1) % hidden.size());
                    var outside = cut(rest, from, to, false);
                    if (size(outside) > CRUMB) next.add(outside);
                    rest = cut(rest, from, to, true);
                }
            }
            parts = next;
        }
        return parts;
    }

    /** What two convex shapes share, or empty when it is next to nothing. */
    private static List<Point> both(List<Point> shadow, List<Point> part) {
        var rest = part;
        for (int i = 0; i < shadow.size() && !rest.isEmpty(); i++)
            rest = cut(rest, shadow.get(i), shadow.get((i + 1) % shadow.size()), true);
        return rest.isEmpty() || size(rest) <= CRUMB ? List.of() : rest;
    }

    /** The part of a convex shape on one side of a line: the left one when {@code left}. Empty without a third corner. */
    private static List<Point> cut(List<Point> shape, Point from, Point to, boolean left) {
        var kept = new ArrayList<Point>(shape.size() + 1);
        for (int i = 0; i < shape.size(); i++) {
            Point a = shape.get(i), b = shape.get((i + 1) % shape.size());
            double da = side(from, to, a) * (left ? 1 : -1), db = side(from, to, b) * (left ? 1 : -1);
            if (da >= 0) kept.add(a);
            if (da > 0 && db < 0 || da < 0 && db > 0) {
                double t = da / (da - db);
                kept.add(new Point(a.u + (b.u - a.u) * t, a.v + (b.v - a.v) * t));
            }
        }
        return kept.size() < 3 ? List.of() : kept;
    }

    private static double side(Point a, Point b, Point p) { return (b.u - a.u) * (p.v - a.v) - (b.v - a.v) * (p.u - a.u); }

    private static double area(List<List<Point>> parts) { return parts.stream().mapToDouble(ClickCover::size).sum(); }

    private static double size(List<Point> shape) {
        double sum = 0;
        for (int i = 1; i + 1 < shape.size(); i++) sum += side(shape.getFirst(), shape.get(i), shape.get(i + 1));
        return sum / 2;
    }

    /** The outline around the points, counterclockwise. */
    private static List<Point> hull(List<Point> points) {
        points.sort(Comparator.comparingDouble(Point::u).thenComparingDouble(Point::v));
        var around = new ArrayList<Point>();
        for (int way = 0; way < 2; way++) {
            int start = around.size();
            for (Point p : way == 0 ? points : points.reversed()) {
                while (around.size() >= start + 2 && side(around.get(around.size() - 2), around.getLast(), p) <= 1e-12) around.removeLast();
                around.add(p);
            }
            around.removeLast();
        }
        return around;
    }

    private static double coord(Vec3 p, int axis) {
        return axis == 0 ? p.x() : axis == 1 ? p.y() : p.z();
    }
}
