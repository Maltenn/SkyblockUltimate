package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.BurrowParticles.*;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import java.util.ArrayList;

/** OBSERVED (references: SkyHanni, SBO, Skysoft). Live check: playtest diana_arrow.
 * A shaft starts two blocks above the dug corner. Its neck has two off-axis neighbours. */
final class ArrowShape {
    record Ray(Vec3 origin, Vec3 direction, ArrowBand band) {}
    private record Seen(Ray ray, long time) {}

    private final ArrayList<Seen> recent = new ArrayList<>();
    private final ParticleSent[] points = new ParticleSent[64];
    private int size;
    private Vec3 feet, anchor;
    private long since;

    void begin(Burrow dug, Vec3 player, long now) {
        size = 0;
        feet = player;
        anchor = dug == null ? null : new Vec3(dug.x() + .5, dug.y() + 2, dug.z() + .5);
        since = now;
        recent.removeIf(s -> now - s.time >= 18_000);
    }

    boolean finished(long now) { return now - since >= 4000; }
    int size() { return size; }

    Ray accept(ParticleSent packet) {
        long now = packet.atMillis();
        if (now < since || finished(now) || size == points.length || !arrow(packet)
                || packet.position().distanceTo(feet) > 8) return null;
        points[size++] = packet;
        if (size < ARROW_POINTS + 2) return null;
        if (anchor != null) return from(anchor, now);
        for (int i = 0; i < size; i++) {
            Vec3 p = points[i].position();
            Vec3 start = new Vec3(Math.floor(p.x()) + .5, Math.rint(p.y()), Math.floor(p.z()) + .5);
            if (Math.abs(start.x() - p.x()) > .001 || Math.abs(start.y() - p.y()) > .001
                    || Math.abs(start.z() - p.z()) > .001 || start.distanceTo(feet) > 6) continue;
            Ray ray = from(start, now);
            if (ray != null) return ray;
        }
        return null;
    }

    private Ray from(Vec3 start, long now) {
        for (int i = 0; i < size; i++) {
            Vec3 tip = points[i].position();
            double length = tip.distanceTo(start);
            if (Math.abs(length - (ARROW_POINTS - 1) * ARROW_STEP) > ARROW_TOLERANCE) continue;
            Vec3 d = new Vec3((tip.x() - start.x()) / length, (tip.y() - start.y()) / length,
                    (tip.z() - start.z()) / length);
            ArrowBand range = band(points[i].spread());
            if (!complete(start, d, range)) continue;
            Ray ray = new Ray(start.add(0, -1.5, 0), d, range);
            boolean duplicate = false;
            for (Seen s : recent) {
                if (now - s.time < 18_000 && s.ray.origin.equals(ray.origin)
                        && s.ray.direction.distanceTo(d) <= 1e-6) duplicate = true;
            }
            if (duplicate) continue;
            recent.add(new Seen(ray, now));
            return ray;
        }
        return null;
    }

    // Each point votes for its nearest shaft slot, independent of packet order.
    private boolean complete(Vec3 s, Vec3 d, ArrowBand range) {
        int mask = 0;
        double neck = (ARROW_POINTS - 2) * ARROW_STEP;
        Vec3 n = s.add(neck * d.x(), neck * d.y(), neck * d.z());
        Vec3 head = null;
        boolean pair = false;
        for (int i = 0; i < size; i++) {
            if (band(points[i].spread()) != range) continue;
            Vec3 p = points[i].position();
            if (Math.abs(p.distanceTo(n) - ARROW_HEAD) <= ARROW_TOLERANCE) {
                if (head == null) head = p;
                else if (head.distanceTo(p) > ARROW_TOLERANCE) pair = true;
            }
            int slot = (int) Math.round(p.distanceTo(s) / ARROW_STEP);
            if (slot >= ARROW_POINTS) continue;
            double step = slot * ARROW_STEP;
            double x = p.x() - s.x() - step * d.x();
            double y = p.y() - s.y() - step * d.y();
            double z = p.z() - s.z() - step * d.z();
            if (x*x + y*y + z*z <= ARROW_TOLERANCE * ARROW_TOLERANCE) mask |= 1 << slot;
        }
        return pair && mask == (1 << ARROW_POINTS) - 1;
    }
}
