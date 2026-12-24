package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/**
 * The hive places that come with the mod and where the player knows no hive yet. Nothing is known about what is
 * there, so they are never counted, timed or saved.
 */
final class HivePlaces {
    /**
     * A hive this close is the one the place was meant for. A hand reaches about six blocks from the feet, and the
     * listed places are 24 blocks or more apart, so a hive never stands for two of them.
     */
    static final double SAME = 10;
    private static final double AT = 6;
    /** Reads at a place, five a second, before it counts as empty: blocks may load late. */
    private static final int LOOKS = 10;

    private Set<Vec3> passed = new HashSet<>();
    private Vec3 target, looking;
    private int looks;

    /** @param passed the places where no hive was, kept across warps */
    void open(Set<Vec3> passed) {
        this.passed = passed;
        target = looking = null;
        looks = 0;
    }

    List<Vec3> left(HiveBook book) {
        var left = new ArrayList<Vec3>();
        for (var place : HuntPlaces.of("honeyhive")) {
            if (!passed.contains(place) && book.nearest(place, SAME).isEmpty()) left.add(place);
        }
        return left;
    }

    /** One read of the blocks around the player. */
    void visit(Vec3 feet, HiveBook book) {
        Vec3 here = null;
        for (var place : left(book)) if (place.distanceTo(feet) <= AT) here = place;
        looks = here != null && here.equals(looking) ? looks + 1 : 1;
        looking = here;
        if (here != null && looks >= LOOKS) passed.add(here);
    }

    /** The nearest one, held until another is less than half as far, so that the guide does not swing between two. */
    Vec3 next(Vec3 feet, List<Vec3> left) {
        if (left.isEmpty()) return target = null;
        var nearest = Collections.min(left, Comparator.comparingDouble(feet::distanceTo));
        if (target == null || !left.contains(target) || nearest.distanceTo(feet) * 2 < target.distanceTo(feet)) target = nearest;
        return target;
    }
}
