package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Tracker labels are key-addressed, so keep a bounded index on the same profile. */
final class MetalSpots {
    private static final int LIMIT = 200;
    private static final Pattern KEY = Pattern.compile("(Diamond|Gold|Emerald|Lapis)\\|(-?\\d{1,4}),(-?\\d{1,4}),(-?\\d{1,4})");
    private final Tracker tracker;

    MetalSpots(Tracker tracker) {
        this.tracker = tracker;
    }

    record Anchor(String gem, Vec3 block) {}

    static Anchor nearest(List<Mob> mobs, Vec3 feet) {
        Anchor result = null;
        double closest = Double.POSITIVE_INFINITY;
        for (Mob mob : mobs) {
            switch (mob.name()) {
                case "Keeper of Diamond", "Keeper of Gold", "Keeper of Emerald", "Keeper of Lapis" -> {
                    Vec3 p = mob.position();
                    double distance = p.distanceTo(feet);
                    if (distance >= closest) continue;
                    closest = distance;
                    result = new Anchor(mob.name().substring("Keeper of ".length()),
                            new Vec3(Math.floor(p.x()), Math.floor(p.y()), Math.floor(p.z())));
                }
                default -> { }
            }
        }
        return result;
    }

    private int count(String key) {
        try {
            return Math.max(0, Integer.parseInt(tracker.label(key).orElse("0")));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private Set<String> keys() {
        Set<String> keys = new LinkedHashSet<>();
        for (String key : tracker.label("spots").orElse("").split(";", LIMIT + 1)) {
            if (KEY.matcher(key).matches() && count(key) > 0) keys.add(key);
            if (keys.size() == LIMIT) break;
        }
        return keys;
    }

    void learn(Anchor anchor, Vec3 chest) {
        Vec3 p = anchor.block;
        String key = anchor.gem + "|" + (int) (chest.x() - p.x()) + "," + (int) (chest.y() - p.y())
                + "," + (int) (chest.z() - p.z());
        Set<String> keys = keys();
        if (!keys.contains(key) && keys.size() >= LIMIT) return;
        if (keys.add(key)) tracker.setLabel("spots", String.join(";", keys));
        tracker.setLabel(key, Integer.toString(Math.min(Integer.MAX_VALUE - 1, count(key)) + 1));
    }

    List<Vec3> targets(Anchor anchor) {
        List<Vec3> targets = new ArrayList<>();
        for (String key : keys()) {
            var m = KEY.matcher(key);
            if (m.matches() && anchor.gem.equals(m.group(1))) {
                targets.add(anchor.block.add(Integer.parseInt(m.group(2)),
                        Integer.parseInt(m.group(3)) + MetalSolver.REFERENCE_ABOVE_CHEST,
                        Integer.parseInt(m.group(4))));
            }
        }
        return targets;
    }
}
