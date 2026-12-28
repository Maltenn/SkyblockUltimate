package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.FigureModel;
import io.github.maltenn.skyblockultimate.api.world.FigurePose;
import io.github.maltenn.skyblockultimate.api.world.FigurePose.Turn;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

/**
 * Turns a figure between two poses into the faces the camera sees. Faces that look away are left out, and with a
 * see-through figure those behind another box too: else its eyes would show through the back of its head. Reused for every figure of a frame: it allocates only for a larger model.
 */
public final class FigureMesh {
    /** Takes one corner. Four in a row make a face; places are relative to the camera. */
    @FunctionalInterface
    public interface Corners {
        void add(float x, float y, float z, int argb, float u, float v);
    }

    private static final int RIM = 0x0B0A20;
    /** The corners of a box as bits (1 is x, 2 is y, 4 is z), counter-clockwise seen from outside. */
    private static final int[][] FACES = {
            {6, 7, 3, 2}, // up
            {0, 1, 5, 4}, // down
            {7, 6, 4, 5}, // front, +z
            {2, 3, 1, 0}, // back, -z
            {3, 7, 5, 1}, // the figure's left, +x
            {6, 2, 0, 4}, // the figure's right, -x
    };

    /** Of each part: three rows of a turn and a shift. */
    private double[] frames = new double[0];
    /** Of a pixel, and whether hidden faces are looked for. */
    private double scale;
    private boolean clear;
    private final double[] x = new double[8], y = new double[8], z = new double[8];

    /**
     * The figure, or its rim. The rim is drawn after all of the figure, which then covers it: a rim behind a see-through
     * figure would darken it.
     *
     * @param t how much of the way from one pose to the other is done, 0 to 1
     */
    public void build(FigureModel model, FigurePose from, FigurePose to, double t, double camX, double camY, double camZ,
            boolean rim, Corners out) {
        double opacity = mix(from.opacity(), to.opacity(), t);
        int alpha = (int) Math.round(opacity * 255);
        if (alpha <= 0) return;
        scale = mix(from.scale(), to.scale(), t) / 16;
        clear = alpha < 250;
        place(model, from, to, t, camX, camY, camZ);
        var parts = model.parts();
        if (rim) {
            if (model.rim() == 0) return;
            int dark = alpha << 24 | RIM;
            for (int i = 0; i < parts.size(); i++) {
                var boxes = parts.get(i).boxes();
                for (int k = 0; k < boxes.size(); k++) {
                    if (!boxes.get(k).glows()) box(model, boxes.get(k), i * 12, model.rim(), dark, out);
                }
            }
            return;
        }
        for (int i = 0; i < parts.size(); i++) {
            var boxes = parts.get(i).boxes();
            for (int k = 0; k < boxes.size(); k++) {
                var box = boxes.get(k);
                int own = (int) Math.round((box.argb() >>> 24) * opacity) << 24 | box.argb() & 0xFFFFFF;
                box(model, box, i * 12, 0, own, out);
            }
        }
    }

    private void place(FigureModel model, FigurePose from, FigurePose to, double t, double camX, double camY, double camZ) {
        var parts = model.parts();
        if (frames.length < parts.size() * 12) frames = new double[parts.size() * 12];
        double yaw = Math.toRadians(-angle(from.yaw(), to.yaw(), t));
        double cos = Math.cos(yaw) * scale, sin = Math.sin(yaw) * scale;
        Vec3 a = from.feet(), b = to.feet();
        double rootX = mix(a.x(), b.x(), t) - camX, rootY = mix(a.y(), b.y(), t) - camY, rootZ = mix(a.z(), b.z(), t) - camZ;
        for (int i = 0; i < parts.size(); i++) {
            var part = parts.get(i);
            int parent = parent(model, i);
            double p0, p1, p2, p3, p4, p5, p6, p7, p8, p9, p10, p11;
            if (parent < 0) {
                p0 = cos; p1 = 0; p2 = sin; p3 = rootX;
                p4 = 0; p5 = scale; p6 = 0; p7 = rootY;
                p8 = -sin; p9 = 0; p10 = cos; p11 = rootZ;
            } else {
                int at = parent * 12;
                p0 = frames[at]; p1 = frames[at + 1]; p2 = frames[at + 2]; p3 = frames[at + 3];
                p4 = frames[at + 4]; p5 = frames[at + 5]; p6 = frames[at + 6]; p7 = frames[at + 7];
                p8 = frames[at + 8]; p9 = frames[at + 9]; p10 = frames[at + 10]; p11 = frames[at + 11];
            }
            Turn c = from.turns().getOrDefault(part.name(), Turn.REST), d = to.turns().getOrDefault(part.name(), Turn.REST);
            double sx = part.pivot().x() + mix(c.shift().x(), d.shift().x(), t);
            double sy = part.pivot().y() + mix(c.shift().y(), d.shift().y(), t);
            double sz = part.pivot().z() + mix(c.shift().z(), d.shift().z(), t);
            // Turning about X tips +Y towards +Z, about Y it goes to the figure's right (-X), about Z its top goes there.
            double px = Math.toRadians(angle(c.pitch(), d.pitch(), t)), py = Math.toRadians(-angle(c.yaw(), d.yaw(), t)),
                    pz = Math.toRadians(angle(c.roll(), d.roll(), t));
            double cx = Math.cos(px), nx = Math.sin(px), cy = Math.cos(py), ny = Math.sin(py), cz = Math.cos(pz), nz = Math.sin(pz);
            double r0 = cz * cy, r1 = cz * ny * nx - nz * cx, r2 = cz * ny * cx + nz * nx;
            double r3 = nz * cy, r4 = nz * ny * nx + cz * cx, r5 = nz * ny * cx - cz * nx;
            double r6 = -ny, r7 = cy * nx, r8 = cy * cx;
            int at = i * 12;
            frames[at] = p0 * r0 + p1 * r3 + p2 * r6;
            frames[at + 1] = p0 * r1 + p1 * r4 + p2 * r7;
            frames[at + 2] = p0 * r2 + p1 * r5 + p2 * r8;
            frames[at + 3] = p0 * sx + p1 * sy + p2 * sz + p3;
            frames[at + 4] = p4 * r0 + p5 * r3 + p6 * r6;
            frames[at + 5] = p4 * r1 + p5 * r4 + p6 * r7;
            frames[at + 6] = p4 * r2 + p5 * r5 + p6 * r8;
            frames[at + 7] = p4 * sx + p5 * sy + p6 * sz + p7;
            frames[at + 8] = p8 * r0 + p9 * r3 + p10 * r6;
            frames[at + 9] = p8 * r1 + p9 * r4 + p10 * r7;
            frames[at + 10] = p8 * r2 + p9 * r5 + p10 * r8;
            frames[at + 11] = p8 * sx + p9 * sy + p10 * sz + p11;
        }
    }

    private static int parent(FigureModel model, int part) {
        String name = model.parts().get(part).parent();
        if (name.isEmpty()) return -1;
        int i = part - 1;
        while (!model.parts().get(i).name().equals(name)) i--;
        return i;
    }

    /** With a rim only the faces that look away: the box in front covers all of them but their edge. */
    private void box(FigureModel model, FigureModel.Cube box, int at, double rim, int argb, Corners out) {
        Vec3 low = box.from(), size = box.size();
        for (int i = 0; i < 8; i++) {
            double bx = low.x() + ((i & 1) == 0 ? -rim : size.x() + rim);
            double by = low.y() + ((i & 2) == 0 ? -rim : size.y() + rim);
            double bz = low.z() + ((i & 4) == 0 ? -rim : size.z() + rim);
            x[i] = frames[at] * bx + frames[at + 1] * by + frames[at + 2] * bz + frames[at + 3];
            y[i] = frames[at + 4] * bx + frames[at + 5] * by + frames[at + 6] * bz + frames[at + 7];
            z[i] = frames[at + 8] * bx + frames[at + 9] * by + frames[at + 10] * bz + frames[at + 11];
        }
        for (int f = 0; f < 6; f++) {
            int[] c = FACES[f];
            double ax = x[c[1]] - x[c[0]], ay = y[c[1]] - y[c[0]], az = z[c[1]] - z[c[0]];
            double bx = x[c[3]] - x[c[0]], by = y[c[3]] - y[c[0]], bz = z[c[3]] - z[c[0]];
            double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (length < 1e-12) continue; // a flat box has no sides
            boolean seen = nx * x[c[0]] + ny * y[c[0]] + nz * z[c[0]] < 0;
            if (seen == rim > 0 || rim == 0 && clear && hidden(model, box, c)) continue;
            int color = rim > 0 || box.glows() ? argb : shaded(argb, nx / length, ny / length, nz / length);
            for (int k = 0; k < 4; k++) {
                // Seen from its back a face has to be drawn the other way round.
                int nth = seen ? k : 3 - k;
                int corner = c[nth];
                out.add((float) x[corner], (float) y[corner], (float) z[corner], color,
                        model.texture().isEmpty() || rim > 0 ? 0 : (float) u(box, f, nth) / model.width(),
                        model.texture().isEmpty() || rim > 0 ? 0 : (float) v(box, f, nth) / model.height());
            }
        }
    }

    /** Whether other boxes cover a face: its middle and four points near its corners. */
    private boolean hidden(FigureModel model, FigureModel.Cube own, int[] c) {
        double mx = (x[c[0]] + x[c[2]]) / 2, my = (y[c[0]] + y[c[2]]) / 2, mz = (z[c[0]] + z[c[2]]) / 2;
        if (!covered(model, own, mx, my, mz)) return false;
        for (int corner : c) {
            if (!covered(model, own, mix(x[corner], mx, .1), mix(y[corner], my, .1), mix(z[corner], mz, .1))) return false;
        }
        return true;
    }

    private boolean covered(FigureModel model, FigureModel.Cube own, double px, double py, double pz) {
        var parts = model.parts();
        for (int i = 0; i < parts.size(); i++) {
            var boxes = parts.get(i).boxes();
            for (int k = 0; k < boxes.size(); k++) {
                if (boxes.get(k) != own && between(boxes.get(k), i * 12, px, py, pz)) return true;
            }
        }
        return false;
    }

    /** Whether the line from the camera to a point meets a box before the point, worked out in the box's own pixels. */
    private boolean between(FigureModel.Cube box, int at, double px, double py, double pz) {
        double near = 0, far = .999, shrink = 1 / (scale * scale);
        Vec3 low = box.from(), size = box.size();
        for (int axis = 0; axis < 3; axis++) {
            double a = frames[at + axis], b = frames[at + 4 + axis], c = frames[at + 8 + axis];
            double eye = -(a * frames[at + 3] + b * frames[at + 7] + c * frames[at + 11]) * shrink;
            double step = (a * px + b * py + c * pz) * shrink;
            double from = axis == 0 ? low.x() : axis == 1 ? low.y() : low.z();
            double to = from + (axis == 0 ? size.x() : axis == 1 ? size.y() : size.z());
            if (Math.abs(step) < 1e-9) {
                if (eye < from || eye > to) return false;
                continue;
            }
            double t0 = (from - eye) / step, t1 = (to - eye) / step;
            near = Math.max(near, Math.min(t0, t1));
            far = Math.min(far, Math.max(t0, t1));
            if (near >= far) return false;
        }
        return true;
    }

    /** As the game shades blocks: light from above, a little less on the sides. */
    private static int shaded(int argb, double nx, double ny, double nz) {
        double light = nx * nx * .6 + ny * ny * (ny > 0 ? 1 : .5) + nz * nz * .8;
        int color = argb & 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) color |= (int) Math.round((argb >> shift & 0xFF) * light) << shift;
        return color;
    }

    /**
     * The game's layout: a row with down and up, below it right, front, left, back. Corners begin at the top left of a
     * face seen from outside and go counter-clockwise when read as listed in {@link #FACES}.
     */
    private static double u(FigureModel.Cube box, int face, int corner) {
        double w = box.size().x(), d = box.size().z();
        double left = switch (face) {
            case 0 -> d;
            case 1 -> d + w;
            case 2 -> d;
            case 3 -> d + w + d;
            case 4 -> d + w;
            default -> 0;
        };
        double wide = face == 4 || face == 5 ? d : w;
        return box.u() + left + (right(face, corner) ? wide : 0);
    }

    private static double v(FigureModel.Cube box, int face, int corner) {
        double h = box.size().y(), d = box.size().z();
        double top = face < 2 ? 0 : d, tall = face < 2 ? d : h;
        return box.v() + top + (low(face, corner) ? tall : 0);
    }

    /** Right as seen from outside, with the figure's head up; for the top and the bottom with its front down. */
    private static boolean right(int face, int corner) {
        int c = FACES[face][corner];
        return switch (face) {
            case 0, 1, 2 -> (c & 1) != 0;
            case 3 -> (c & 1) == 0;
            case 4 -> (c & 4) == 0;
            default -> (c & 4) != 0;
        };
    }

    private static boolean low(int face, int corner) {
        int c = FACES[face][corner];
        return face < 2 ? (c & 4) != 0 : (c & 2) == 0;
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** The short way round. */
    private static double angle(double a, double b, double t) {
        double turn = (b - a) % 360;
        if (turn > 180) turn -= 360;
        if (turn < -180) turn += 360;
        return a + turn * t;
    }
}
