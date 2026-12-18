package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.Objects;

final class ZoneTrail {
    record Sample(long time, Vec3 feet, HollowsZone zone) {}

    private final ArrayDeque<Sample> trail = new ArrayDeque<>();
    private String server;

    void clear() {
        trail.clear();
    }

    int size() {
        return trail.size();
    }

    Sample visit(long now, Vec3 feet, HollowsZone zone, String host) {
        Sample last = trail.peekLast();
        if (feet == null || zone == null) {
            clear();
            return null;
        }
        if (!Objects.equals(server, host) || last != null && (last.zone != zone
                || last.feet.distanceTo(feet) > 8 || now < last.time)) clear();
        server = host;
        while (!trail.isEmpty() && now - trail.getFirst().time > 3000) trail.removeFirst();
        if (!trail.isEmpty() && trail.getLast().time == now) trail.removeLast();
        trail.addLast(new Sample(now, feet, zone));
        return now - trail.getFirst().time >= 2000 ? trail.removeFirst() : null;
    }
}
