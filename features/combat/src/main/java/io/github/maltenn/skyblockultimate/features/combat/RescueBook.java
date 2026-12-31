package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class RescueBook {
    static final int LIMIT = 150;
    /** A later stop this near takes over, if the way to it is no longer than {@link #SHORTCUT}. */
    private static final double NEAR = 8;
    private static final double SHORTCUT = 40;
    enum Phase { NONE, AGENT, ROUTE }

    private Phase phase = Phase.NONE;
    private RescueRoutes.Path path = RescueRoutes.Path.EMPTY;
    private int index;
    /** The last stop passed far along the route, and how many were passed in order. */
    private int far, passed;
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
    /** Whether a ready-made route still has to be joined: its first stop is not where the agent stands. */
    boolean toStart() { return index == 0 && source().equals("bundled"); }
    /** The first stop is still ahead: after the briefing, and again after a capture. */
    boolean approaching() { return phase == Phase.ROUTE && index == 0 && target() != null; }
    Vec3 target() { return stops().isEmpty() ? null : stops().get(index); }

    /** The stops that are left, for a trail over the ground. The player walked them, or they come with the mod. */
    Route left() {
        if (phase != Phase.ROUTE || target() == null) return Route.NONE;
        var ahead = stops().subList(index, stops().size()).stream().map(p -> p.add(.5, 0, .5)).toList();
        return new Route(ahead, true, ahead.getLast(),
                Collections.nCopies(ahead.size(), source().equals("bundled") ? Ground.MAPPED : Ground.WALKED));
    }

    /** From the middle of a stop's block, where the player stands. A stop itself is the block's corner. */
    static double away(Vec3 feet, Vec3 stop) { return feet.distanceTo(stop.add(.5, 0, .5)); }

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
        restart();
    }

    void capture() {
        if (phase != Phase.ROUTE) return;
        caught++;
        restart();
        discard();
    }

    private void restart() {
        index = far = passed = 0;
    }

    void discard() {
        last = null;
        samples.clear();
    }

    void end() {
        phase = Phase.NONE;
        path = RescueRoutes.Path.EMPTY;
        restart();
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
        double nearest = away(feet, target());
        // Routes cross themselves and can end beside their start, so a stop far along the way does not count at once.
        double way = 0, distant = NEAR;
        int best = index, other = 0;
        for (int i = index + 1; i < stops().size(); i++) {
            way += stops().get(i).distanceTo(stops().get(i - 1));
            double distance = away(feet, stops().get(i));
            if (distance > NEAR) continue;
            if (way <= SHORTCUT) {
                if (distance < nearest) {
                    nearest = distance;
                    best = i;
                }
            } else if (distance < distant) {
                distant = distance;
                other = i;
            }
        }
        if (best == index && nearest > NEAR && other > 0) {
            // The player took another way: three later stops in order prove it.
            if (other != far) passed = other > far ? passed + 1 : 1;
            far = other;
            if (passed == 3) {
                best = other;
                nearest = distant;
            }
        }
        if (best != index) {
            index = best;
            far = passed = 0;
        }
        if (nearest <= radius && index + 1 < stops().size()) index++;
    }

    boolean save(RescueRoutes routes, String key, boolean record, boolean bundled) {
        return save(routes, key, record, bundled, "1");
    }

    boolean save(RescueRoutes routes, String key, boolean record, boolean bundled, String layout) {
        return phase == Phase.ROUTE && routes.save(key, samples, record, bundled, layout);
    }
}
