package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

/** One cast. Keep accepting points after an answer so lava cannot vote for Treasure. */
final class SpadeTrail {
    static final class Recent {
        private final ParticleSent[] ring = new ParticleSent[40];
        private int next;

        void add(ParticleSent packet) {
            ring[next] = packet;
            next = (next + 1) % ring.length;
        }

        boolean contains(Vec3 position, long now) {
            for (ParticleSent point : ring) {
                if (point == null) break;
                long age = now - point.atMillis();
                if (age >= 0 && age <= 1500 && point.position().distanceTo(position) <= .5) return true;
            }
            return false;
        }
    }

    private final ItemUsed use;
    private final Vec3 previous;
    private final Recent recent;
    private final List<Vec3> points = new ArrayList<>(30);
    private long last;
    private SpadeCurve curve, alternate;
    private List<SpadeCurve.Fit> fits = List.of();
    List<SpadeCurve.Fit> fits() { return fits; }
    int count() { return points.size(); }

    private SpadeGuess placed;
    private boolean answered;

    SpadeTrail(ItemUsed use, Vec3 previous, Recent recent) {
        this.use = use;
        this.previous = previous;
        this.recent = recent;
    }

    boolean doubleClick(long now) { return points.isEmpty() && now - use.atMillis() <= 300; }
    boolean finished(long now) { return now - use.atMillis() >= 3000; }
    boolean owns(SpadeGuess guess) { return placed == guess; }
    void answer() { answered = true; }
    Vec3 eye() { return use.eye(); }

    boolean accept(ParticleSent packet) {
        long now = packet.atMillis(), age = now - use.atMillis();
        if (!BurrowParticles.trail(packet) || age < 0 || age > 3000 || points.size() >= 30) return false;
        Vec3 p = packet.position();
        if (points.isEmpty()) {
            if (age > 1000) return false;
            Vec3 eye = use.eye();
            double length = p.distanceTo(eye);
            if (Math.abs(length - 1) <= .001) {
                curve = new SpadeCurve(p, new Vec3((p.x() - eye.x()) / length,
                        (p.y() - eye.y()) / length, (p.z() - eye.z()) / length));
            } else {
                curve = new SpadeCurve(p, use.look());
                if (previous != null && !previous.equals(use.look())) alternate = new SpadeCurve(p, previous);
            }
        } else {
            if (now < last || now - last > 300 || p.distanceTo(points.getLast()) > 3) return false;
            for (Vec3 seen : points) if (p.distanceTo(seen) < .01) return false;
        }
        recent.add(packet);
        points.add(p);
        last = now;
        return true;
    }

    /** Return only new placements. Ambiguity never replaces a visible guess. */
    SpadeGuess predict() {
        fits = List.of();
        if (answered || points.size() < 2) return null;
        if (placed != null && placed.exact()) {
            var b = placed.stop;
            // A settled block already passed every earlier sample. Check only the new one.
            double error = placed.settled()
                    ? curve.at(b.centre(), (points.size() - 1) / curve.steps(b.centre())).distanceTo(points.getLast())
                    : curve.error(points, b.x(), b.y(), b.z());
            if (error <= SpadeCurve.TOLERANCE) {
                if (!placed.settled()) placed.matched();
                return null;
            }
        }
        List<SpadeCurve.Fit> fits = curve.fits(points);
        if (fits.isEmpty() && alternate != null) {
            fits = alternate.fits(points);
            if (!fits.isEmpty()) {
                SpadeCurve old = curve;
                curve = alternate;
                alternate = old;
            }
        }
        return place(fits);
    }

    SpadeGuess place(List<SpadeCurve.Fit> fits) {
        if (fits.size() > 1) {
            // The first points often match several blocks. Those burrows are known on come first.
            var grass = HubTerrain.hub().spots(fits);
            if (!grass.isEmpty()) fits = grass;
        }
        this.fits = List.copyOf(fits);
        if (fits.size() == 1) {
            placed = new SpadeGuess(fits.getFirst(), 0, points.size(), last);
            return placed;
        }
        if (!fits.isEmpty() || points.size() < 8) return null;
        TrailFit fit = TrailFit.cubic(points).orElse(null);
        if (fit == null) return null;
        Vec3 look = use.look(), zero = new Vec3(0, 0, 0);
        double n = 3 * new Vec3(4 * look.x(), 4 * look.y() + 3, 4 * look.z()).distanceTo(zero)
                / fit.tangent(0).distanceTo(zero);
        Vec3 end = fit.at(n);
        var block = SpadeCurve.Fit.nearest(end);
        if (!SpadeCurve.possible(points.getFirst(), end, n)
                || !SpadeCurve.possible(points.getFirst(), block.top(), n)) {
            System.getLogger(SpadeTrail.class.getName()).log(System.Logger.Level.DEBUG, "Rejected spade end {0}", end);
            return null;
        }
        if (placed != null && !placed.exact() && end.distanceTo(placed.stop.centre()) <= placed.radius) return null;
        int radius = Math.clamp(Math.round(fit.rms() * n / points.size()) + 2, 2, 12);
        placed = new SpadeGuess(block, radius, points.size(), last);
        return placed;
    }
}
