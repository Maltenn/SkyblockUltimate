package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Integer sphere intersections. All positions here refer to the corner above the chest. */
final class MetalSolver {
    static final int REFERENCE_ABOVE_CHEST = 1;
    private static final double SLACK = 0.300000001;
    private static final String[] MOVES = {"east", "west", "south", "north", "up", "down"};

    private record Reading(Vec3 feet, double meters) {
        double residual(Vec3 target) {
            return Math.abs(feet.distanceTo(target) - meters);
        }
    }

    private final List<Reading> history = new ArrayList<>();
    private long[] points = new long[256];
    private int size;
    private Vec3 best;
    private double error;
    private boolean learned;
    private String suggestion;

    int readings() { return history.size(); }
    int count() { return size; }
    Vec3 best() { return best; }
    boolean solved() { return size > 0 && error <= 1.5; }
    boolean learned() { return learned; }
    double error() { return error; }

    boolean repeats(Vec3 feet, double meters) {
        return !history.isEmpty() && history.getLast().meters == meters
                && history.getLast().feet.distanceTo(feet) <= 0.1;
    }

    // Signed 28-bit x and z, unsigned 8-bit y.
    Vec3 point(int i) {
        long p = points[i];
        return new Vec3(p >> 36, p & 255, p << 28 >> 36);
    }

    private void append(int x, int y, int z) {
        if (size == points.length) points = Arrays.copyOf(points, size * 2);
        points[size++] = ((long) x << 36) | ((z & 0xfffffffL) << 8) | y;
    }

    /** Returns true when the new sphere is far from all previous possibilities. */
    boolean add(Vec3 feet, double meters, List<Vec3> known) {
        Reading next = new Reading(feet, meters);
        // A near miss can temporarily empty the set before the fourth read.
        // Give that read a chance to recover, then restart if there is still no fit.
        boolean far = size > 0 || readings() >= 3;
        for (int i = 0; far && i < size; i++) far = next.residual(point(i)) > 3;
        history.add(next);
        evaluate(known);
        if (!far || size != 0) return false;
        history.clear();
        history.add(next);
        evaluate(known);
        return true;
    }

    private void evaluate(List<Vec3> known) {
        suggestion = null;
        Vec3 match = null;
        for (Vec3 p : known) {
            if (p.y() < 31 || p.y() > 188 || history.stream().anyMatch(r -> r.residual(p) > SLACK)) continue;
            if (match != null) {
                match = null;
                break;
            }
            match = p;
        }
        boolean rebuild = learned || size == 0;
        learned = match != null;
        error = 0;
        best = match;
        if (learned) {
            size = 0;
            append((int) match.x(), (int) match.y(), (int) match.z());
            return;
        }

        // At four readings reconsider even points excluded by the first reading.
        boolean forgive = readings() >= 4;
        if (rebuild || readings() == 4) seed(history.getFirst(), forgive ? 1.500000001 : SLACK);
        int kept = 0;
        double lowest = Double.POSITIVE_INFINITY;
        candidates:
        for (int i = 0; i < size; i++) {
            Vec3 p = point(i);
            double squares = 0;
            boolean spare = forgive;
            for (Reading reading : history) {
                double r = reading.residual(p);
                if (r > SLACK) {
                    if (!spare || r > 1.500000001) continue candidates;
                    spare = false;
                }
                squares += r * r;
            }
            points[kept++] = points[i];
            // Same sample count, so ordering by sum of squares gives the RMS order.
            if (squares < lowest) {
                lowest = squares;
                best = p;
            }
        }
        size = kept;
        for (int i = 0; i < size; i++) error = Math.max(error, best.distanceTo(point(i)));
    }

    private void seed(Reading first, double tolerance) {
        size = 0;
        if (first.meters > 150) return;
        Vec3 p = first.feet;
        double outer = first.meters + tolerance;
        double inner = Math.max(0, first.meters - tolerance);
        for (int x = (int) Math.ceil(p.x() - outer); x <= p.x() + outer; x++) {
            double dx = x - p.x();
            for (int z = (int) Math.ceil(p.z() - outer); z <= p.z() + outer; z++) {
                double dz = z - p.z();
                double horizontal = dx * dx + dz * dz;
                if (horizontal > outer * outer) continue;
                double hi = Math.sqrt(outer * outer - horizontal);
                double lo = Math.sqrt(Math.max(0, inner * inner - horizontal));
                column(x, z, p.y() - hi, p.y() - lo);
                column(x, z, Math.max(Math.floor(p.y()) + 1, p.y() + lo), p.y() + hi);
            }
        }
    }

    private void column(int x, int z, double from, double to) {
        for (int y = Math.max(31, (int) Math.ceil(from)); y <= Math.min(188, to); y++) append(x, y, z);
    }

    String hint() {
        if (size == 0) return "Try another spot";
        if (suggestion != null) return suggestion;
        Vec3 p = history.getLast().feet;
        Vec3[] moves = {p.add(8, 0, 0), p.add(-8, 0, 0), p.add(0, 0, 8),
                p.add(0, 0, -8), p.add(0, 8, 0), p.add(0, -8, 0)};
        int winner = 0;
        int most = 0;
        // Predicted distances differ from the latest reading by at most 8 + 1.5 m.
        int[] seen = new int[256];
        for (int m = 0; m < moves.length; m++) {
            int groups = 0;
            for (int i = 0; i < size; i++) {
                int bin = (int) Math.round(10 * moves[m].distanceTo(point(i))) & 255;
                if (seen[bin] != m + 1) {
                    seen[bin] = m + 1;
                    groups++;
                }
            }
            if (groups > most) {
                most = groups;
                winner = m;
            }
        }
        suggestion = "Move 8 m " + MOVES[winner];
        return suggestion;
    }
}
