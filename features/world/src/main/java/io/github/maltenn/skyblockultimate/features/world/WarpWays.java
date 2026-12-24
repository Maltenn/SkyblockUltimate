package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.AreaReach.Reach;
import io.github.maltenn.skyblockultimate.features.world.LandingBook.Landing;
import java.util.HashMap;
import java.util.Map;

/**
 * How far one target is on foot, for the player and from landings. Landings and target stand still, so each is measured
 * once, and only a few at a time.
 */
final class WarpWays {
    /** Calls in a row without a way, about two seconds. */
    private static final int JUMP = 4;
    private final WalkedPaths paths;
    private final Map<Landing, Reach> landings = new HashMap<>();
    private AreaReach player;
    private Point target;
    private int left, lost;
    private double walk = -1;

    WarpWays(WalkedPaths paths) { this.paths = paths; }

    /** @param measures how many landings may be searched for until the next call */
    void begin(Vec3 to, int measures) {
        left = measures;
        Point next = to == null ? null : new Point((int) Math.floor(to.x()), (int) Math.floor(to.y()), (int) Math.floor(to.z()), "", true);
        if (next != null && next.equals(target)) return;
        target = next;
        landings.clear();
        player = new AreaReach(paths);
        walk = -1;
    }

    /** The whole way from the player, or -1 where it is not known. A jump off the way does not lose it at once. */
    double from(Vec3 feet) {
        Reach reach = player.to(feet, target);
        if (reach.walked()) {
            walk = reach.length();
            lost = 0;
        } else if (++lost > JUMP) walk = -1;
        return walk;
    }

    /** What walking from a landing counts as, or -1 when that has to wait. Longer than the straight line where no way is known. */
    double from(Landing landing) {
        Reach known = landings.get(landing);
        if (known == null) {
            if (left-- <= 0) return -1;
            known = new AreaReach(paths).to(new Vec3(landing.x() + .5, landing.y(), landing.z() + .5), target);
            landings.put(landing, known);
        }
        return known.cost();
    }
}
