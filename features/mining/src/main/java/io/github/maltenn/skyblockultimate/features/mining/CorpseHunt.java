package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.function.Predicate;

/**
 * Which places of this layout can still hold a corpse nobody has seen. Works from the layout, what the player looked at and
 * what the Organ Donor accessories say. It never asks whether a corpse stands behind a wall: a place is dropped only by a look
 * that would have shown one, or by silence.
 */
final class CorpseHunt {
    /** Looks in a row, five a second, before an empty place is empty. */
    static final int LOOKS = 5;
    /** The game shows a stand well before this. */
    private static final double LOOK_REACH = 32;
    /** Comfortably inside the 20 blocks of the accessories. */
    private static final double QUIET_REACH = 16;
    private static final double FITS = 1.8, FITS_AGAIN = 1.2, APART = 1;
    private static final long AFTER_LOOT = 3000;

    private enum State { OPEN, EMPTY, TAKEN }

    private static final class Place {
        final Vec3 feet;
        State state = State.OPEN;
        int looks;
        Place(Vec3 feet) { this.feet = feet; }
    }
    private record Step(long at, Vec3 feet) {}

    /** @param known one of the layout's places. Else worked out from the notes alone */
    record Target(Vec3 feet, boolean known) {}

    private final CorpseDing ding = new CorpseDing();
    private final ArrayDeque<Step> steps = new ArrayDeque<>();
    private List<Place> places = List.of();
    /** Kept until a place changes: it is asked for in every read. */
    private List<Vec3> open = List.of();
    private Target target;
    private long looted;

    void layout(List<Vec3> feet) {
        places = feet.stream().map(Place::new).toList();
        target = null;
        count();
    }

    CorpseDing ding() { return ding; }
    Optional<Target> target() { return Optional.ofNullable(target); }
    List<Vec3> open() { return open; }

    private void set(Place place, State state) {
        if (place.state == state) return;
        place.state = state;
        place.looks = 0;
        count();
    }

    private void count() {
        open = places.stream().filter(p -> p.state == State.OPEN).map(p -> p.feet).toList();
    }

    /** A corpse the player has seen lies here. */
    void taken(Vec3 corpse) {
        for (var place : places) {
            if (place.feet.distanceTo(corpse) <= CorpsePlaces.SAME) set(place, State.TAKEN);
        }
        if (target != null && target.feet().distanceTo(corpse) <= CorpsePlaces.SAME) target = null;
    }

    /** One more corpse in the list than before, and it can lie anywhere. */
    void more() {
        for (var place : places) {
            if (place.state == State.EMPTY) set(place, State.OPEN);
        }
        steps.clear();
    }

    void looted(long now) {
        looted = now;
        ding.forget();
        target = null;
    }

    void look(Vec3 player, Predicate<Vec3> inSight) {
        for (var place : places) {
            if (place.state != State.OPEN) continue;
            boolean seen = place.feet.distanceTo(player) <= LOOK_REACH && inSight.test(place.feet);
            place.looks = seen ? place.looks + 1 : 0;
            if (place.looks >= LOOKS) set(place, State.EMPTY);
        }
    }

    void hear(Vec3 player, double pitch, long now, List<Vec3> seenUnlooted) {
        ding.hear(player, pitch, now);
        aim(seenUnlooted);
    }

    /** Called with every read of the world: silence where the player stood the whole time rules places out. */
    void pass(Vec3 player, long now) {
        // Most players own no such accessory: silence says nothing then.
        if (!ding.heard()) return;
        if (!steps.isEmpty() && now - steps.getLast().at() > 1000) steps.clear();
        steps.addLast(new Step(now, player));
        while (now - steps.getFirst().at() > CorpseDing.QUIET_MILLIS + 500) steps.removeFirst();
        if (!ding.sounding(now)) target = null;
        if (now - Math.max(ding.last(), looted + AFTER_LOOT) < CorpseDing.QUIET_MILLIS
                || now - steps.getFirst().at() < CorpseDing.QUIET_MILLIS) return;
        for (var place : places) {
            if (place.state == State.OPEN && steps.stream().allMatch(s -> s.feet().distanceTo(place.feet) <= QUIET_REACH)) {
                set(place, State.EMPTY);
            }
        }
    }

    private void aim(List<Vec3> seenUnlooted) {
        target = null;
        if (ding.readings() < 2) return;
        // It follows the nearest unlooted corpse, which may be one the player already knows of.
        if (seenUnlooted.stream().anyMatch(at -> ding.off(at) <= FITS)) return;
        Place best = null;
        double off = Double.POSITIVE_INFINITY, second = off;
        for (var place : places) {
            double here = ding.off(place.feet);
            boolean fits = place.state == State.OPEN ? here <= FITS
                    : place.state == State.EMPTY && ding.readings() >= 5 && here <= FITS_AGAIN;
            if (!fits) continue;
            if (here < off) {
                second = off;
                off = here;
                best = place;
            } else second = Math.min(second, here);
        }
        if (best != null) {
            if (second - off < APART) return;
            set(best, State.OPEN);
            target = new Target(best.feet, true);
        } else target = ding.estimate().map(at -> new Target(at, false)).orElse(null);
    }
}
