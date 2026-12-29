package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/** Which of several places is the shortest walk. In the Tunnels the nearest one is often a level above or below. */
final class ShortestWalk {
    /** Only the nearest few in a straight line are worth a look for a way. */
    private static final int LOOKED_AT = 5;
    /** So near that the way does not matter. */
    private static final double THERE = 12;
    /** Another place has to be this much shorter to turn the player round. */
    private static final double BETTER = .7;
    private final List<WalkedPaths.Trail> trails = new ArrayList<>();

    ShortestWalk(WalkedPaths paths) {
        for (int i = 0; i < LOOKED_AT; i++) trails.add(paths.trail());
    }

    /**
     * The one to go to, alone, or all of them when no way is known to any.
     *
     * @param goal where the player is being led already, or null
     */
    <T> List<T> of(List<T> places, Function<T, Vec3> at, Vec3 feet, Vec3 goal) {
        if (places.size() < 2) return places;
        var near = places.stream().sorted(Comparator.comparingDouble(p -> at.apply(p).distanceTo(feet)))
                .limit(LOOKED_AT).toList();
        if (at.apply(near.getFirst()).distanceTo(feet) <= THERE) return List.of(near.getFirst());
        T best = null, kept = null;
        double least = Double.MAX_VALUE, underway = Double.MAX_VALUE;
        for (int i = 0; i < near.size(); i++) {
            Vec3 to = at.apply(near.get(i));
            var way = trails.get(i).to(feet, to);
            // Ground that ends far from the place says nothing about the rest of the walk.
            if (way.isEmpty() || way.points().getLast().distanceTo(to) > THERE) continue;
            double length = length(way, feet, to);
            if (length < least) {
                least = length;
                best = near.get(i);
            }
            if (to.equals(goal)) {
                underway = length;
                kept = near.get(i);
            }
        }
        if (best == null) return places;
        return List.of(underway * BETTER <= least ? kept : best);
    }

    private static double length(WalkedPaths.Route way, Vec3 feet, Vec3 to) {
        double sum = 0;
        Vec3 from = feet;
        for (int i = 0; i < way.points().size(); i++) {
            Vec3 point = way.points().get(i);
            if (i == 0 || way.ground().get(i) != WalkedPaths.Ground.LEAP) sum += from.distanceTo(point);
            from = point;
        }
        return sum + from.distanceTo(to);
    }
}
