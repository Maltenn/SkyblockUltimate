package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * When a gate of the Rift is worth a word: once the player asks for the way to a place behind it, counting the walk, and
 * once on the way to a zone they have been in before, so nobody hears of zones they cannot enter yet.
 */
final class GateWatch {
    /** Blocks per second on a sprint without extra speed. */
    static final double SPRINT = 5.6;
    /** Asks for a way, half a second apart, until it counts as unknown: ways load in the background. */
    private static final int ASKS = 6;
    private static final double NEAR = 30, FLOOR = 8, CLOSER = 1;
    /** Readings in a row that have to come closer. */
    private static final int STEPS = 3;

    private record Goal(Vec3 target, String zone, WalkedPaths.Trail trail) {}
    private static final class Approach { double distance = Double.POSITIVE_INFINITY; int closer; }

    private RiftGates gates;
    private final Set<String> passed = new HashSet<>();
    private final Set<String> told = new HashSet<>();
    private final Map<String, Approach> approaches = new HashMap<>();
    private Set<String> known = new TreeSet<>();
    private Goal goal;
    private int asked;

    GateWatch(String times) { times(times); }

    void times(String text) {
        gates = new RiftGates(text);
        approaches.clear();
    }

    /** Zones this profile has been in, as {@link #known()} gave them. */
    void known(String text) {
        known = new TreeSet<>(Arrays.stream(text.split(",")).filter(name -> RiftGates.zone(name).filter(name::equals).isPresent()).toList());
    }

    String known() { return String.join(",", known); }

    /** @return whether a zone is new for this profile */
    boolean area(String name) {
        var zone = RiftGates.zone(name);
        if (zone.isEmpty()) return false;
        passed.addAll(RiftGates.passed(zone.get()));
        return known.add(zone.get());
    }

    /** The player asks for the way to this place. */
    void lead(Vec3 target, String name, WalkedPaths.Trail trail) {
        goal = new Goal(target, RiftGates.zone(name).orElse(""), trail);
        asked = 0;
    }

    void stop() { goal = null; }
    boolean asking() { return goal != null; }

    /** The answer for the asked way, once: the first gate the player would stand at with too little time. */
    Optional<String> ask(Vec3 feet, long left, double rate) {
        if (goal == null) return Optional.empty();
        Route way = goal.trail.to(feet, goal.target);
        if (way.isEmpty() && ++asked < ASKS) return Optional.empty();
        var all = new ArrayList<>(gates.along(feet, way, passed));
        String zone = goal.zone;
        // The zone itself was asked for, and no way there is known or it ends beside the entrance we have.
        if (gates.seconds(zone) > 0 && !passed.contains(zone) && all.stream().noneMatch(g -> g.zone().equals(zone)))
            all.add(new RiftGates.Gate(zone, gates.seconds(zone), goal.target.distanceTo(feet)));
        goal = null;
        for (var gate : all) {
            long then = left - Math.round(gate.metres() / SPRINT * rate);
            if (gate.seconds() == 0 || then >= gate.seconds()) continue;
            told.add(gate.zone());
            return Optional.of(text(gate.zone(), gate.seconds()) + (left < gate.seconds() ? "you have " + RiftClock.format(left)
                    : "about " + RiftClock.format(Math.max(0, then)) + " left when you get there"));
        }
        return Optional.empty();
    }

    /** With every reading of the time, about once a second. */
    Optional<String> approach(Vec3 feet, long left) {
        for (String zone : known) {
            if (left >= gates.seconds(zone) || passed.contains(zone) || told.contains(zone)) continue;
            double nearest = Double.POSITIVE_INFINITY;
            for (Point p : RiftGates.entrances(zone))
                if (Math.abs(p.y() - feet.y()) <= FLOOR) nearest = Math.min(nearest, p.distance(feet));
            var last = approaches.computeIfAbsent(zone, ignored -> new Approach());
            last.closer = nearest <= NEAR && nearest <= last.distance - CLOSER ? last.closer + 1 : 0;
            last.distance = nearest;
            if (last.closer < STEPS) continue;
            told.add(zone);
            return Optional.of(text(zone, gates.seconds(zone)) + "you have " + RiftClock.format(left));
        }
        return Optional.empty();
    }

    private static String text(String zone, long seconds) {
        return zone + " needs about " + RiftClock.format(seconds) + " · ";
    }
}
