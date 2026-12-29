package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A way that was found: its points, and for every point what the step to it was made of. */
final class WalkWay {
    /** What leads to a point: a step between two walked places, a mapped step, or a change between the two,
     * or ground whose blocks were seen. */
    static final byte START = 0, OWN = 1, STEP = 2, JOIN = 3, TERRAIN = 4;
    /** Mapped steps are cut into pieces of about this length, as close together as walked places. */
    private static final double PIECE = 4;

    final List<Vec3> points = new ArrayList<>();
    final List<Ground> ground = new ArrayList<>();
    /** Blocks from the player to the first point when the search began. */
    final double gap;
    private byte[] kind = new byte[32];
    private int[] a = new int[32], b = new int[32];

    WalkWay(double gap) {
        this.gap = gap;
    }

    int size() { return points.size(); }
    byte kind(int point) { return kind[point]; }
    /** The walked place a step begins at, the mapped step, or the join. */
    int a(int point) { return a[point]; }
    /** The walked place a step ends at. */
    int b(int point) { return b[point]; }

    void add(Vec3 point, Ground made, byte kind, int a, int b) {
        int at = points.size();
        if (at == this.kind.length) {
            this.kind = Arrays.copyOf(this.kind, at * 2);
            this.a = Arrays.copyOf(this.a, at * 2);
            this.b = Arrays.copyOf(this.b, at * 2);
        }
        points.add(point);
        ground.add(made);
        this.kind[at] = kind;
        this.a[at] = a;
        this.b[at] = b;
    }

    /** From the last point straight to this one, in pieces. */
    void mapped(Vec3 to, byte kind, int ref) {
        Vec3 from = points.getLast();
        double dx = to.x() - from.x(), dy = to.y() - from.y(), dz = to.z() - from.z();
        int pieces = Math.max(1, (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz) / PIECE));
        for (int i = 1; i < pieces; i++) {
            double t = i / (double) pieces;
            add(from.add(dx * t, dy * t, dz * t), Ground.MAPPED, kind, ref, -1);
        }
        add(to, Ground.MAPPED, kind, ref, -1);
    }
}
