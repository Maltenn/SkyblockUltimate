package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

final class RescueBook {
    static final int LIMIT = 150;
    enum Phase { NONE, AGENT, ROUTE }

    private Phase phase = Phase.NONE;
    private RescueRoutes.Path path = RescueRoutes.Path.EMPTY;
    private int index;
    private long caught;
    private long started;
    private Vec3 last;
    private final List<Vec3> samples = new ArrayList<>();

    Phase phase() { return phase; }
    long caught() { return caught; }
    long seconds(long now) { return Math.max(0, now - started) / 1000; }
    List<Vec3> stops() { return path.stops(); }
    int stop() { return stops().isEmpty() ? 0 : index + 1; }
    String source() { return path.source(); }
    Vec3 target() { return stops().isEmpty() ? null : stops().get(index); }

    void recruit(long now) {
        end();
        started = now;
        phase = Phase.AGENT;
    }

    void start() {
        if (phase == Phase.AGENT) phase = Phase.ROUTE;
    }

    void follow(RescueRoutes.Path next) {
        if (phase != Phase.ROUTE || path.equals(next)) return;
        path = next;
        index = 0;
    }

    void capture() {
        if (phase != Phase.ROUTE) return;
        caught++;
        index = 0;
        discard();
    }

    void discard() {
        last = null;
        samples.clear();
    }

    void end() {
        phase = Phase.NONE;
        path = RescueRoutes.Path.EMPTY;
        index = 0;
        caught = 0;
        discard();
    }

    void sample(Vec3 feet, double radius, boolean learn) {
        if (phase != Phase.ROUTE) return;
        if (learn && samples.size() < LIMIT && (last == null || last.distanceTo(feet) >= 3)) {
            samples.add(new Vec3(Math.floor(feet.x()), Math.floor(feet.y()), Math.floor(feet.z())));
            last = feet;
        }
        if (target() == null) return;
        double nearest = feet.distanceTo(target());
        for (int i = index + 1; i < stops().size(); i++) {
            double distance = feet.distanceTo(stops().get(i));
            if (distance <= 8 && distance < nearest) {
                nearest = distance;
                index = i;
            }
        }
        if (nearest <= radius && index + 1 < stops().size()) index++;
    }

    boolean save(RescueRoutes routes, String key, boolean record, boolean bundled) {
        return phase == Phase.ROUTE && routes.save(key, samples, record, bundled);
    }
}
