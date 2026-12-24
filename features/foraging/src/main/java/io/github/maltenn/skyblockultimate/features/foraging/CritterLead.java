package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.features.foraging.CritterSpots.Spot;
import java.util.*;

/**
 * Which place to check next: the next one of a walking round over the open places nearby, or the nearest where no
 * known way leads to any. Which places the round covers is looked at now and then only, since the nearest ones
 * change with every step.
 */
final class CritterLead {
    /** The most places in one round. The way from each to each other is worked out. */
    static final int MOST = 40;
    /** A place of the round stays in it up to this far beyond the search distance: a way around a cliff may lead away. */
    static final double BEYOND = 32;
    /** How long a place that opens again, or comes into range, may wait for its turn. */
    static final long GATHER_MS = 10_000;
    /** A way ends up to this far from its place. */
    private static final double ENDS = 9;

    private final RoundLead<Spot> lead;
    private Set<Spot> covered = Set.of();
    private long gathered;

    CritterLead(WalkedPaths paths) {
        // Places are checked off by CritterSpots, which also brings them back.
        lead = new RoundLead<>(paths, Spot::position, place -> place.position().add(.5, 0, .5), 0);
    }

    /**
     * The places to mark, the next one first, then the rest of the round, then the nearest others.
     *
     * @param open nearest first, up to {@link #BEYOND} further than {@code range}
     * @param waits whether a line the player asked for leads: the round waits, and the nearest are marked
     */
    List<Spot> order(Vec3 feet, List<Spot> open, double range, int limit, long now, boolean waits) {
        int near = 0;
        while (near < open.size() && open.get(near).position().distanceTo(feet) <= range) near++;
        var inRange = open.subList(0, near);
        if (waits) {
            lead.pause(feet, inRange);
            return inRange.subList(0, Math.min(limit, near));
        }
        var places = open.stream().filter(covered::contains).toList();
        if (places.isEmpty() || now - gathered >= GATHER_MS) {
            covered = new HashSet<>(inRange.subList(0, Math.min(MOST, near)));
            if (lead.target() != null && open.contains(lead.target())) covered.add(lead.target());
            gathered = now;
            places = open.stream().filter(covered::contains).toList();
        }
        Spot next = lead.next(feet, places);
        if (next == null) return inRange.subList(0, Math.min(limit, near));
        var order = new LinkedHashSet<Spot>();
        for (var place : lead.round()) if (order.size() < limit) order.add(place);
        for (var place : inRange) if (order.size() < limit) order.add(place);
        return List.copyOf(order);
    }

    /** At least every 10 ticks. Empty at the end of the way and where none is known. */
    WalkedPaths.Route follow(Vec3 feet) { return lead.follow(feet); }

    /** The place whose way ends here, so that the player cannot be led nearer. */
    Optional<Spot> ended(Vec3 feet, double sight) {
        Spot place = lead.target();
        return place != null && !lead.paused() && place.position().distanceTo(feet) <= Math.min(sight, ENDS) && lead.follow(feet).isEmpty()
                ? Optional.of(place) : Optional.empty();
    }

    void rest() {
        lead.rest();
        covered = Set.of();
    }
}
