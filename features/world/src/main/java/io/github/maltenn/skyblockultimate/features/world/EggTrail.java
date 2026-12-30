package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * One use of the Egglocator. Its particles fly the first part of the same curve as the Ancestral Spade's (4 blocks along
 * the look, 3 up), so the start of the curve says where it ends. How many particles a flight has is not known, so the
 * exact inverse in {@link SpadeCurve} does not apply.
 *
 * <p>Particle, count, speed, five seconds and the bobber rule: SkyHanni HoppityEggLocator.kt, OBSERVED. Live check:
 * playtest hoppity_locator.
 */
final class EggTrail {
    static final String PARTICLE = "minecraft:happy_villager";
    static final long LISTEN = 5000;
    private static final long PAUSE = 1000;
    private static final int FIRST = 6, UNLISTED = 10, MOST = 150;
    /** How far a listed place may be from the end of the curve, and how far while the curve is still vague. */
    static final double CLOSE = 5;
    private static final double VAGUE = 15;

    /**
     * Where the egg can be, the best place first: one, or two when both fit.
     *
     * @param sure one place, and the curve ends right at it
     * @param listed false for the end of the curve itself, with no known place near it
     */
    record Guess(List<EggSpots.Spot> places, boolean sure, boolean listed) {}

    private record Near(EggSpots.Spot spot, double distance) {}

    private final Vec3 eye;
    private final long start;
    private final List<Vec3> points = new ArrayList<>();
    private long last;

    EggTrail(Vec3 eye, long now) {
        this.eye = eye;
        start = now;
    }

    /** Whether particles flew at all: after a click during the cooldown there are none, or a stray one. */
    boolean flew() { return points.size() >= 3; }

    /** Whether the server answered the click yet. */
    boolean began() { return !points.isEmpty(); }

    /** Another click meanwhile is refused by the item's cooldown and must not cut the trail. */
    boolean flying(long now) { return !points.isEmpty() && now - last < PAUSE && now - start < LISTEN; }

    boolean finished(long now) { return now - start >= LISTEN || !points.isEmpty() && now - last >= PAUSE; }

    boolean accept(ParticleSent packet, List<Vec3> bobbers) {
        long now = packet.atMillis();
        if (!PARTICLE.equals(packet.type()) || packet.count() != 1 || Math.abs(packet.speed()) > 1e-4
                || now < start || now - start > LISTEN || points.size() >= MOST) return false;
        Vec3 p = packet.position();
        for (Vec3 bobber : bobbers) if (p.distanceTo(bobber) <= .3) return false;
        boolean begins = p.distanceTo(eye) <= CLOSE;
        if (points.isEmpty()) {
            if (!begins) return false;
        } else {
            if (now < last) return false;
            // A single particle of something else beside the player must not hold up the real trail.
            if (p.distanceTo(points.getLast()) > 3) {
                if (points.size() > 1 || !begins) return false;
                points.clear();
            }
            // The server repeats positions, also in turns. A repeat would shift every later one along the curve.
            for (Vec3 seen : points) if (p.distanceTo(seen) < .01) return false;
        }
        points.add(p);
        last = now;
        return true;
    }

    /** Null while the trail says too little. */
    Guess guess(String island, List<EggSpots.Spot> known) {
        int size = points.size();
        if (size < FIRST) return null;
        TrailFit fit = TrailFit.cubic(points).orElse(null);
        if (fit == null) return null;
        Vec3 tangent = fit.tangent(0);
        double speed = tangent.distanceTo(new Vec3(0, 0, 0));
        if (!(speed > 1e-6)) return null;
        double pitch = Math.toRadians(TrailFit.pitchFromTangent(tangent, 3));
        // A cubic Bezier starts at three times its first control offset, here 4 look + 3 up.
        double n = 3 * Math.sqrt(25 - 24 * Math.sin(pitch)) / speed;
        if (n < .8 * (size - 1) || n > 2000) return null;
        Vec3 end = fit.at(n);
        if (!(end.distanceTo(points.getFirst()) <= 500) || end.y() < -64 || end.y() > 320) return null;
        // What scatter in the particles does to a cubic this far beyond them.
        double spread = fit.rms() * Math.pow(Math.max(1, n / size), 3);
        double reach = Math.min(VAGUE, CLOSE + spread);
        List<Near> near = known.stream().map(s -> new Near(s, s.point().add(.5, .5, .5).distanceTo(end)))
                .filter(s -> s.distance <= reach).sorted(Comparator.comparingDouble(Near::distance)).limit(2).toList();
        if (near.isEmpty()) {
            if (size < UNLISTED || spread > 2) return null;
            return new Guess(List.of(new EggSpots.Spot(island, (int) Math.floor(end.x()), (int) Math.floor(end.y()),
                    (int) Math.floor(end.z()), "", true)), false, false);
        }
        Near best = near.getFirst();
        if (near.size() == 2 && near.getLast().distance <= 2 * best.distance + 1 + spread)
            return new Guess(List.of(best.spot, near.getLast().spot), false, true);
        return new Guess(List.of(best.spot), best.distance <= CLOSE && spread <= CLOSE, true);
    }
}
