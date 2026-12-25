package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * One beach ball: its bounces, and where it comes down. The ball is read five times a second, so a curve is fitted
 * through all reads since the last bounce instead of trusting two of them.
 */
final class BeachBallFlight {
    /** Less than this up or down is not a turn: the last blocks of a fall are uneven. */
    private static final double TURN = 0.3;
    /** Reads used for the drift sideways, which may slow down on the way. */
    private static final int DRIFT_READS = 4;
    /** Reads that make a curve of their own. With fewer, the curve of the bounce before helps. */
    private static final int OWN_CURVE = 5;
    private static final double FARTHEST_TICKS = 200;

    private record Read(double tick, Vec3 place) {}

    private final List<Read> reads = new ArrayList<>();
    private boolean falling;
    private double turn = Double.NaN;
    /** How fast the ball's rise bends down, per tick squared; 0 until one flight showed it. */
    private double bend;
    /** The ball's height over the player's feet when it bounces. */
    private double contact = 1;
    private boolean contactKnown;
    private int bounces;

    int bounces() {
        return bounces;
    }

    /** The newest place of the ball, or null before the first read. */
    Vec3 last() {
        return reads.isEmpty() ? null : reads.getLast().place();
    }

    /** @param floor height of the player's feet on the ground */
    void read(double tick, Vec3 place, double floor) {
        if (!reads.isEmpty() && tick <= reads.getLast().tick()) return;
        double y = place.y();
        if (Double.isNaN(turn)) turn = y;
        if (falling) {
            turn = Math.min(turn, y);
            if (y > turn + TURN) {
                bounced(turn - floor);
                turn = y;
            }
        } else {
            turn = Math.max(turn, y);
            if (y < turn - TURN) {
                falling = true;
                turn = y;
            }
        }
        reads.add(new Read(tick, place));
    }

    private void bounced(double height) {
        bounces++;
        falling = false;
        // The lowest read is up to three ticks before the touch, so the lowest of all bounces is the closest.
        if (height > -1 && height < 3) {
            contact = contactKnown ? Math.min(contact, height) : height;
            contactKnown = true;
        }
        if (reads.size() > OWN_CURVE) {
            // The newest read is before the turn or right at it.
            double[] curve = curve(reads.subList(0, reads.size() - 1), 0);
            if (curve != null && curve[0] < 0) bend = curve[0];
        }
        reads.clear();
    }

    /** Where to stand, at the height of the floor. Empty until the flight is long enough to tell. */
    Optional<Vec3> landing(double floor) {
        int n = reads.size();
        if (n < (bend < 0 ? 2 : 3)) return Optional.empty();
        double[] curve = curve(reads, n < OWN_CURVE ? bend : 0);
        if (curve == null || curve[0] >= 0) return Optional.empty();
        // Ticks from the newest read until the ball is as low as at a bounce.
        double a = curve[0], b = curve[1], c = curve[2] - (floor + contact);
        double root = b * b - 4 * a * c;
        if (root < 0) return Optional.empty();
        double left = (-b - Math.sqrt(root)) / (2 * a);
        if (!(left >= 0 && left <= FARTHEST_TICKS)) return Optional.empty();
        var recent = reads.subList(Math.max(0, n - DRIFT_READS), n);
        double[] x = line(recent, true), z = line(recent, false);
        return Optional.of(new Vec3(x[0] * left + x[1], floor, z[0] * left + z[1]));
    }

    /** Height as {a, b, c} of a·t² + b·t + c, with t = 0 at the last read. A bend that is not 0 is taken as a. */
    private static double[] curve(List<Read> reads, double bend) {
        double end = reads.getLast().tick();
        if (bend != 0) {
            double[] rest = fit(reads.stream().mapToDouble(r -> r.tick() - end).toArray(),
                    reads.stream().mapToDouble(r -> r.place().y() - bend * (r.tick() - end) * (r.tick() - end)).toArray());
            return new double[] {bend, rest[0], rest[1]};
        }
        double n = reads.size(), t1 = 0, t2 = 0, t3 = 0, t4 = 0, y0 = 0, y1 = 0, y2 = 0;
        for (Read r : reads) {
            double t = r.tick() - end, y = r.place().y();
            t1 += t;
            t2 += t * t;
            t3 += t * t * t;
            t4 += t * t * t * t;
            y0 += y;
            y1 += t * y;
            y2 += t * t * y;
        }
        double whole = det(t4, t3, t2, t3, t2, t1, t2, t1, n);
        if (Math.abs(whole) < 1e-6) return null;
        return new double[] {det(y2, t3, t2, y1, t2, t1, y0, t1, n) / whole,
                det(t4, y2, t2, t3, y1, t1, t2, y0, n) / whole,
                det(t4, t3, y2, t3, t2, y1, t2, t1, y0) / whole};
    }

    private static double det(double a, double b, double c, double d, double e, double f, double g, double h, double i) {
        return a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g);
    }

    private static double[] line(List<Read> reads, boolean x) {
        double end = reads.getLast().tick();
        return fit(reads.stream().mapToDouble(r -> r.tick() - end).toArray(),
                reads.stream().mapToDouble(r -> x ? r.place().x() : r.place().z()).toArray());
    }

    /** The straight line through the points as {slope, value at t = 0}. */
    private static double[] fit(double[] t, double[] v) {
        double n = t.length, st = 0, sv = 0, stt = 0, stv = 0;
        for (int i = 0; i < t.length; i++) {
            st += t[i];
            sv += v[i];
            stt += t[i] * t[i];
            stv += t[i] * v[i];
        }
        double slope = (n * stv - st * sv) / (n * stt - st * st);
        return new double[] {slope, (sv - slope * st) / n};
    }
}
