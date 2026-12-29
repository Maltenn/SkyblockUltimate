package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Which of several places is the shortest walk. In the Tunnels the nearest one is often a level above or below. */
final class ShortestWalk {
    /** Only the nearest few in a straight line are worth a look for a way. */
    private static final int LOOKED_AT = 5;
    /** So near that the way does not matter. */
    private static final double THERE = 12;
    /** Another place has to be this much shorter to turn the player round. */
    private static final double BETTER = .7;

    /** One choice that is made again and again. */
    private final class Choice {
        final WalkedPaths.Walks walks = paths.walks();
        List<Vec3> places = List.of();
        List<Double> lengths;
        /** What was picked, or null while no way is known to any. */
        Vec3 picked;
        boolean asked;

        Vec3 pick(Vec3 feet, Vec3 goal) {
            lengths = walks.from(feet, places);
            int best = -1, kept = -1;
            for (int i = 0; i < places.size(); i++) {
                if (lengths.get(i) == Double.POSITIVE_INFINITY) continue;
                if (best < 0 || lengths.get(i) < lengths.get(best)) best = i;
                if (places.get(i).equals(goal)) kept = i;
            }
            if (best < 0) return null;
            return places.get(kept >= 0 && lengths.get(kept) * BETTER <= lengths.get(best) ? kept : best);
        }
    }

    private final WalkedPaths paths;
    private final Map<String, Choice> choices = new HashMap<>();

    ShortestWalk(WalkedPaths paths) {
        this.paths = paths;
    }

    /** Before all choices of a plan are made again: those not made any more are forgotten with {@link #end}. */
    void begin() {
        choices.values().forEach(c -> c.asked = false);
    }

    void end() {
        choices.values().removeIf(c -> !c.asked);
    }

    /**
     * The one to go to, alone, or all of them when no way is known to any.
     *
     * @param what names the choice, so that {@link #news} can look at it again
     * @param goal where the player is being led already, or null
     */
    <T> List<T> of(String what, List<T> places, Function<T, Vec3> at, Vec3 feet, Vec3 goal) {
        if (places.size() < 2) return places;
        List<T> near = new ArrayList<>(places);
        near.sort(Comparator.comparingDouble(p -> at.apply(p).distanceTo(feet)));
        near = near.subList(0, Math.min(LOOKED_AT, near.size()));
        if (at.apply(near.getFirst()).distanceTo(feet) <= THERE) return List.of(near.getFirst());
        var choice = choices.computeIfAbsent(what, ignored -> new Choice());
        choice.asked = true;
        choice.places = near.stream().map(at).toList();
        choice.picked = choice.pick(feet, goal);
        if (choice.picked == null) return places;
        return List.of(near.get(choice.places.indexOf(choice.picked)));
    }

    /** Whether better lengths came in, or the player went on, and a choice would now be another one. Cheap to ask often. */
    boolean news(Vec3 feet) {
        boolean news = false;
        for (var choice : choices.values()) {
            if (choice.walks.from(feet, choice.places) == choice.lengths) continue;
            Vec3 next = choice.pick(feet, choice.picked);
            news |= next != null && !next.equals(choice.picked);
        }
        return news;
    }
}
