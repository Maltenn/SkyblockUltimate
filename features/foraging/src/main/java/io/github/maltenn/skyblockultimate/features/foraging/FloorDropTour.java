package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import java.util.*;
import java.util.function.Predicate;

/**
 * Which place to look for Floor Drops at next, in walking order. It starts with a pickup and rests a while after the
 * last one. A place the player came close to is not named again this visit: whether a drop comes back is not known.
 */
final class FloorDropTour {
    /** A pickup says for this long that the player collects drops. */
    static final long INTEREST_MS = 5 * 60_000;
    /** Close enough to see whether something lies there. A listed place is beside the drop, not on it. */
    static final double CLOSE = 6;
    /** This close it does not matter what stands in between. */
    private static final double THERE = 2;

    private final RoundLead<Vec3> lead;
    private final List<Vec3> open = new ArrayList<>();
    private boolean started;
    private long last;

    FloorDropTour(WalkedPaths paths) {
        // Visited places are closed here.
        lead = new RoundLead<>(paths, place -> place, place -> place, 0);
    }

    /** The player asked: every place is open again. */
    void start(long now) {
        open.clear();
        started = false;
        pickedUp(null, now);
    }

    /** @param feet null when it is not known where */
    void pickedUp(Vec3 feet, long now) {
        if (!started) for (var place : HuntPlaces.of("floor_drops")) open.add(place.add(.5, 0, .5));
        started = true;
        last = now;
        if (feet != null) open.removeIf(place -> place.distanceTo(feet) <= CLOSE);
    }

    boolean wanted(long now) { return started && now - last < INTEREST_MS && !open.isEmpty(); }

    /** Closes what the player came close to, also while nothing is shown. */
    void check(Vec3 feet, Predicate<Vec3> sees) {
        open.removeIf(place -> {
            double away = place.distanceTo(feet);
            return away <= THERE || away <= CLOSE && sees.test(place);
        });
    }

    /** The place to look at next, or null while no known way leads to any. */
    Vec3 next(Vec3 feet) {
        var place = lead.next(feet, open);
        // The way ends here without a view of the place: this is as close as it gets.
        if (place == null || place.distanceTo(feet) > CLOSE || !lead.follow(feet).isEmpty()) return place;
        open.remove(place);
        return lead.next(feet, open);
    }

    /** Closes the place led to, unseen. */
    void skip() {
        if (lead.target() != null) open.remove(lead.target());
    }

    /** Instead of {@link #next} while another guide leads. */
    void pause(Vec3 feet) { lead.pause(feet, open); }

    /** At least every 10 ticks. */
    WalkedPaths.Route follow(Vec3 feet) { return lead.follow(feet); }

    int left() { return open.size(); }

    /** The next visit starts afresh. */
    void reset() {
        lead.rest();
        open.clear();
        started = false;
    }
}
