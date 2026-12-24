package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A head is only a candidate until it moves. No skin or item identities are needed. */
final class BloodMotion {
    static final class Track {
        final Vec3 start;
        private final double initialRange;
        Vec3 current, direction;
        int wave;
        long launched;
        private int samples, still;
        private long seen;
        private boolean present, arrived;

        Track(Vec3 start, double initialRange) {
            this.start = current = start;
            this.initialRange = initialRange;
        }

        boolean moving() { return wave != 0 && !arrived && present; }

        Vec3 predictedStop(double distance) {
            return start.add(direction.x() * distance, direction.y() * distance, direction.z() * distance);
        }

        void step(Vec3 next) {
            if (next.distanceTo(current) > 0.1) {
                still = 0;
                double length = next.distanceTo(start);
                if (samples < 3 && length > 0.1) {
                    direction = new Vec3((next.x() - start.x()) / length, (next.y() - start.y()) / length,
                            (next.z() - start.z()) / length);
                    samples++;
                }
            } else still++;
            current = next;
        }
    }

    private final Map<Integer, Track> heads = new HashMap<>();
    // Remember rejected ids so crossing the boundary cannot create a new launch.
    private final Map<Integer, Long> outside = new HashMap<>();
    private final List<Double> later = new ArrayList<>();
    private Long firstMove, firstArrival;
    private double firstDistance;
    private boolean accepting = true;

    Collection<Track> tracks() { return heads.values(); }
    Long firstArrival() { return firstArrival; }
    double firstDistance() { return firstDistance; }
    double laterDistance() { return BloodBook.median(later.stream().mapToDouble(Double::doubleValue)).orElse(0); }
    void stopAccepting() {
        accepting = false;
        heads.values().removeIf(t -> t.wave == 0);
        outside.clear();
    }

    void restrict(double radius) {
        heads.forEach((id, t) -> {
            if (t.initialRange > radius) outside.put(id, t.seen);
        });
        heads.values().removeIf(t -> t.initialRange > radius);
    }

    void update(List<HeadStand> stands, Optional<Vec3> watcher, Vec3 anchor, double radius, long now) {
        Vec3 center = watcher.orElse(anchor);
        outside.values().removeIf(seen -> now - seen >= 5000);
        for (Track t : heads.values()) t.present = false;
        for (HeadStand stand : stands) {
            Track t = heads.get(stand.id());
            if (t == null) {
                if (!accepting || center == null) continue;
                double range = stand.position().distanceTo(center);
                if (range > radius || outside.containsKey(stand.id())) {
                    outside.put(stand.id(), now);
                    continue;
                }
                t = new Track(stand.position(), range);
                heads.put(stand.id(), t);
            }
            t.seen = now;
            t.present = true;
            if (t.arrived) continue;
            t.step(stand.position());
            if (t.direction != null && t.wave == 0) {
                if (firstMove == null) firstMove = now;
                t.launched = now;
                t.wave = now - firstMove <= 1000 ? 1 : 2;
            }
        }
        for (var iterator = heads.values().iterator(); iterator.hasNext();) {
            Track t = iterator.next();
            double distance = t.start.distanceTo(t.current);
            if (!t.arrived && t.wave != 0 && (!t.present || t.still >= 2 && distance >= 1)) {
                t.arrived = true;
                if (t.wave == 1 && firstArrival == null) {
                    firstArrival = now;
                    firstDistance = distance;
                } else if (t.wave == 2) later.add(distance);
            }
            if (!t.present && now - t.seen >= 5000) iterator.remove();
        }
    }
}
