package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Which places on this server are known to hold no egg for the player: they looked there and saw none, or they took the
 * one that was there. Every new egg can be anywhere, so it opens the places that were looked at again.
 *
 * <p>Only a look tells. An egg behind a wall is never told from no egg: neither clears a place, nor brings one back.
 *
 * <p>Numbers from a capture of 2026-12-30 with four eggs in the Dwarven Mines: the stand is 1.45 blocks under the corner of
 * the listed block, its client knows it from 85 blocks on and within 0.4 seconds after a warp.
 */
final class EggLooks {
    /** Looks, five a second, before a place without an egg is empty. */
    static final int LOOKS = 3;
    /** Inside the 48 blocks in which stands are read. */
    static final double REACH = 44;
    /** From a place to the egg at it, and from a spot that is only known roughly. */
    private static final double AT = 1.5, ROUGH = 7;

    /** What the head on a stand is to the player. */
    enum Head { WANTED, TAKEN, OTHER }

    /** One place and what is known of it here. */
    static final class Site {
        private final Vec3 point, middle, stand;
        private final boolean rough;
        private int looks;
        private EggMeal taken;

        private Site(EggSpots.Spot place) {
            point = place.point();
            middle = point.add(.5, .5, .5);
            stand = point.add(.5, -1.5, .5);
            rough = place.approximate();
        }

        private boolean empty() { return taken != null || looks >= LOOKS; }
        private boolean near(Vec3 feet) { return middle.distanceTo(feet) <= REACH; }
    }

    private final Map<Vec3, Site> sites = new HashMap<>();

    Site site(EggSpots.Spot place) { return sites.computeIfAbsent(place.point(), ignored -> new Site(place)); }

    static boolean anyNear(List<Site> places, Vec3 feet) {
        for (var place : places) if (place.near(feet)) return true;
        return false;
    }

    /**
     * One look around.
     *
     * @param inSight whether a stand with its feet here would be seen
     * @return whether a place became empty or is open again
     */
    boolean look(Vec3 feet, List<Site> places, List<HeadStand> heads, Function<HeadStand, Head> kind, Predicate<Vec3> inSight) {
        boolean changed = false;
        for (var place : places) {
            if (place.taken != null || !place.near(feet)) continue;
            boolean egg = holds(place, heads, kind);
            // Nothing to learn, so no need to ask what is in sight.
            if (egg ? place.looks == 0 : place.looks >= LOOKS) continue;
            if (!inSight.test(place.stand)) continue;
            boolean before = place.empty();
            place.looks = egg ? 0 : place.looks + 1;
            changed |= before != place.empty();
        }
        return changed;
    }

    private static boolean holds(Site place, List<HeadStand> heads, Function<HeadStand, Head> kind) {
        for (var head : heads) {
            Vec3 at = head.position();
            double x = at.x() - place.middle.x(), y = at.y() + 2 - place.middle.y(), z = at.z() - place.middle.z();
            double reach = place.rough ? ROUGH : AT;
            if (x * x + y * y + z * z > reach * reach) continue;
            Head is = kind.apply(head);
            // Right at the place a head we do not know may be an egg with a new skin. Further off it is a Fairy Soul.
            if (is == Head.WANTED || is == Head.OTHER && !place.rough) return true;
        }
        return false;
    }

    /** The player has the egg of this meal from here. */
    void took(EggSpots.Spot place, EggMeal meal) { site(place).taken = meal; }

    /**
     * A new egg is out. One that was taken stands there until its own meal is replaced.
     *
     * @return whether a place is open again
     */
    boolean spawned(Predicate<EggMeal> found) {
        boolean changed = false;
        for (var place : sites.values()) {
            boolean before = place.empty();
            place.looks = 0;
            if (place.taken != null && !found.test(place.taken)) place.taken = null;
            changed |= before != place.empty();
        }
        return changed;
    }

    void clear() { sites.clear(); }

    boolean empty(EggSpots.Spot place) {
        var site = sites.get(place.point());
        return site != null && site.empty();
    }

    /** Whether an empty place is within so many blocks of this one. */
    boolean emptyNear(EggSpots.Spot place, double blocks) {
        for (var site : sites.values()) if (site.empty() && site.point.distanceTo(place.point()) <= blocks) return true;
        return false;
    }
}
