package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.AreaSearch.Goal;
import io.github.maltenn.skyblockultimate.features.world.collect.Lead;
import java.util.ArrayList;
import java.util.List;

/** Several things of one name, such as the Safari Bells, each visited once. A visit is standing there. */
final class AreaRound {
    final Goal goal;
    final int total;
    private final List<Point> open;
    private final Lead<Point> lead;

    AreaRound(Goal goal, List<Point> points, WalkedPaths paths, Settings settings) {
        this.goal = goal;
        total = points.size();
        open = new ArrayList<>(points);
        lead = new Lead<>(paths, settings, p -> new Vec3(p.x() + .5, p.y() + .5, p.z() + .5), Point::distance, true);
    }

    int left() { return open.size(); }
    int visited() { return total - open.size(); }

    /** Ticks off where the player stands, but for {@code led}: the guide line itself sees the arrival there. */
    boolean pass(Vec3 feet, double radius, Point led) {
        return open.removeIf(p -> !p.equals(led) && p.distance(feet) <= radius);
    }

    /** Where to lead now, or null when all were visited. */
    Point next(Vec3 feet) { return lead.choose(feet, List.copyOf(open), false); }

    void follow(Vec3 feet) { lead.follow(feet, true); }
    boolean news() { return lead.news(); }
}
