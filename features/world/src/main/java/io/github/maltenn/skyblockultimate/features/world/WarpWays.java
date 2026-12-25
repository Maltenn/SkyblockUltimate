package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.AreaReach.Reach;
import io.github.maltenn.skyblockultimate.features.world.LandingBook.Landing;
import java.util.HashMap;
import java.util.Map;

/**
 * How far one target is on foot, for the player and from landings. Landings stand still, so each is measured once, and only
 * a few at a time. A target that moves a little, as a shared mob does, keeps what was measured until it is measured again.
 */
final class WarpWays implements WarpPlanner.Travel {
    /** Calls in a row without a way, about two seconds. */
    private static final int JUMP = 4;
    /** Blocks a target may be from where a landing was measured before that says nothing any more. */
    private static final double NEARBY = 24;
    private record Measured(Reach reach, Point target) {}
    private final WalkedPaths paths;
    private final Map<Landing, Measured> landings = new HashMap<>();
    private AreaReach player;
    private Point target;
    private int left, lost;
    /** Some landing was not measured at all yet: those go before the ones that only need it again. */
    private boolean missing, again;
    private double walk = -1;

    WarpWays(WalkedPaths paths) { this.paths = paths; }

    /** @param measures how many landings may be searched for until the next call */
    void begin(Vec3 to, int measures) {
        left = measures;
        again = !missing;
        missing = false;
        Point next = to == null ? null : new Point((int) Math.floor(to.x()), (int) Math.floor(to.y()), (int) Math.floor(to.z()), "", true);
        if (next != null && next.equals(target)) return;
        boolean near = next != null && target != null && apart(next, target) <= NEARBY;
        target = next;
        player = new AreaReach(paths);
        if (near) {
            landings.values().removeIf(m -> apart(m.target, next) > NEARBY);
            return;
        }
        landings.clear();
        walk = -1;
        lost = 0;
    }

    /** The whole way from the player, or -1 where it is not known. A jump off the way does not lose it at once. */
    @Override
    public double from(Vec3 feet) {
        Reach reach = player.to(feet, target);
        if (reach.walked()) {
            walk = reach.length();
            lost = 0;
        } else if (++lost > JUMP) walk = -1;
        return walk;
    }

    /** What walking from a landing counts as, or -1 when that has to wait. Longer than the straight line where no way is known. */
    @Override
    public double from(Landing landing) {
        Measured known = landings.get(landing);
        if (left > 0 && (known == null || again && !known.target.equals(target))) {
            left--;
            known = new Measured(new AreaReach(paths).to(new Vec3(landing.x() + .5, landing.y(), landing.z() + .5), target), target);
            landings.put(landing, known);
        }
        if (known == null) {
            missing = true;
            return -1;
        }
        // Walking on to where it went by now is at most that much more.
        return known.reach.cost() + apart(known.target, target);
    }

    private static double apart(Point a, Point b) {
        return Math.sqrt(Math.pow(a.x() - b.x(), 2) + Math.pow(a.y() - b.y(), 2) + Math.pow(a.z() - b.z(), 2));
    }
}
