package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.AreaSearch.Goal;
import io.github.maltenn.skyblockultimate.features.world.collect.Lead;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Several things of one name, such as the Safari Bells, each visited once. A visit is standing there. */
final class AreaRound {
    /** Somebody who runs on to the next place once you clicked him there: only the order of the data works. */
    static final Set<String> IN_ORDER = Set.of("Spot's Places");

    final Goal goal;
    private final boolean ordered;
    final int total;
    private final List<Point> open;
    private final Lead<Point> lead;
    /** Visited and skipped ones, the last at the end, and which of them were skipped. */
    private final List<Point> gone = new ArrayList<>();
    private final Set<Point> skipped = new HashSet<>();
    /** The one gone back to. It comes first until the player stands there. */
    private Point back;

    AreaRound(Goal goal, List<Point> points, WalkedPaths paths, Settings settings) {
        this.goal = goal;
        ordered = IN_ORDER.contains(goal.name());
        total = points.size();
        open = new ArrayList<>(points);
        lead = new Lead<>(paths, settings, p -> new Vec3(p.x() + .5, p.y() + .5, p.z() + .5), Point::distance, true);
    }

    int left() { return open.size(); }
    int visited() { return total - open.size() - skipped.size(); }

    /** Ticks off where the player stands, but for {@code led}: the guide line itself sees the arrival there. */
    boolean pass(Vec3 feet, double radius, Point led) {
        var here = candidates().stream().filter(p -> !p.equals(led) && p.distance(feet) <= radius).toList();
        here.forEach(this::close);
        return !here.isEmpty();
    }

    private List<Point> candidates() {
        return ordered && !open.isEmpty() ? List.of(open.getFirst()) : List.copyOf(open);
    }

    private void close(Point point) {
        open.remove(point);
        gone.add(point);
        if (point.equals(back)) back = null;
    }

    void skip(Point led) {
        if (!open.contains(led)) return;
        close(led);
        skipped.add(led);
    }

    /** Opens the last visited or skipped one again that the player does not stand at. */
    boolean back(Vec3 feet, double radius) {
        for (int i = gone.size() - 1; i >= 0; i--) {
            Point point = gone.get(i);
            if (point.distance(feet) <= radius) continue;
            gone.remove(i);
            skipped.remove(point);
            if (ordered) open.addFirst(point);
            else open.add(point);
            back = point;
            return true;
        }
        return false;
    }

    boolean begun() { return !gone.isEmpty(); }

    /** Where to lead now, or null when all were visited. */
    Point next(Vec3 feet) {
        return lead.choose(feet, back == null ? candidates() : List.of(back), false);
    }

    void follow(Vec3 feet) { lead.follow(feet, true); }
    boolean news() { return lead.news(); }
}
