package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class SafariSearch {
    record Result(long seconds, long checked, String reason) {}

    private final long start;
    private final List<Vec3> remaining = new ArrayList<>();
    private long checked;

    SafariSearch(long now, SafariSpots spots, Vec3 previous) {
        start = now;
        for (var spot : spots.places()) {
            if (previous == null || previous.distanceTo(spot.position()) > 4) remaining.add(spot.position());
        }
    }

    long seconds(long now) { return Math.max(0, now - start) / 1000; }
    long left() { return remaining.size(); }

    List<Vec3> visit(Vec3 player, List<SafariSight.Tag> tags) {
        int before = remaining.size();
        remaining.removeIf(p -> p.distanceTo(player) <= 6 && tags.stream()
                .noneMatch(t -> t.hideyho() && t.position().distanceTo(p) <= 10));
        checked += before - remaining.size();
        remaining.sort(Comparator.comparingDouble(player::distanceTo));
        return List.copyOf(remaining);
    }

    Result finish(long now, String reason) { return new Result(seconds(now), checked, reason); }
}
