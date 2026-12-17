package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

final class NucleusRun {
    enum Status { MISSING, FOUND, PLACED }
    record Target(String name, Vec3 pos) {}
    static final Vec3 NUCLEUS = new Vec3(513, 106, 524);
    private final Map<Crystal, Status> crystals = new EnumMap<>(Crystal.class);

    NucleusRun() {
        completed();
    }

    void completed() {
        for (Crystal c : Crystal.values()) crystals.put(c, Status.MISSING);
    }

    Status status(Crystal c) {
        return crystals.get(c);
    }

    void found(Crystal c) {
        crystals.replace(c, Status.MISSING, Status.FOUND);
    }

    void placed(Crystal c) {
        crystals.put(c, Status.PLACED);
    }

    void fromTab(Map<Crystal, Status> updates) {
        crystals.putAll(updates);
    }

    long count(Status status) {
        return crystals.values().stream().filter(status::equals).count();
    }

    boolean ready() {
        return !crystals.containsValue(Status.MISSING) && crystals.containsValue(Status.FOUND);
    }

    Optional<Target> next(Map<Crystal, Vec3> known, Vec3 player) {
        if (ready()) return Optional.of(new Target("Nucleus", NUCLEUS));
        if (player == null) return Optional.empty();
        Target nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Crystal c : Crystal.values()) {
            Vec3 p = known.get(c);
            if (status(c) != Status.MISSING || p == null) continue;
            double distance = player.distanceTo(p);
            if (distance < best) {
                best = distance;
                nearest = new Target(c.structure, p);
            }
        }
        return Optional.ofNullable(nearest);
    }
}
