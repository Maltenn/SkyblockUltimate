package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.List;

/**
 * Where the next cast can still find something new. Outside a chain the spade points at the burrow
 * nearest to you (measured by SBO, SpadeGuessOptimizer.kt), so a cast tells two things: where one burrow
 * is, and that nothing lies closer to where you stood. We only add up your own casts and what is already
 * marked; no terrain is read and no burrow is hinted at.
 */
final class SpadeAdvice {
    static final String HERE = "here";
    /** The burrow it points at may be as far as another one next to it. */
    private static final double MARGIN = 3;
    /** With nothing marked, how much ground around a place counts. */
    private static final double FAR = 85;
    private static final double LEAST_OPEN = .25;
    private static final int MOST_CASTS = 32;

    private record Ruled(Vec3 from, double radius) {}

    private final ArrayDeque<Ruled> casts = new ArrayDeque<>();
    /** After a dig inside a chain the spade follows that chain, wherever you stand. */
    private boolean following;
    private boolean repeated;

    void cast(Vec3 eye, Vec3 target, boolean known) {
        if (following) return;
        repeated = known;
        double radius = eye.distanceTo(target) - MARGIN;
        if (radius <= 0) return;
        if (casts.size() == MOST_CASTS) casts.removeFirst();
        casts.add(new Ruled(eye, radius));
    }

    void dug(boolean last) {
        repeated = false;
        following = !last;
        // A finished chain is replaced by a new one, which can start anywhere.
        if (last) casts.clear();
    }

    void reset() {
        casts.clear();
        following = repeated = false;
    }

    /** Worth saying only after a cast, and only when it brought nothing new or nothing is left to dig. */
    boolean useful(boolean nothingLeft) {
        return !following && !casts.isEmpty() && (repeated || nothingLeft);
    }

    /** {@link #HERE}, the id of a warp, or null when no place reaches enough open ground. */
    String place(Vec3 feet, List<Vec3> marked, List<HubLandings.Landing> warps) {
        String best = null;
        double most = 0;
        for (var warp : warps) {
            double open = open(warp.point(), marked);
            if (open > most) {
                most = open;
                best = warp.id();
            }
        }
        double here = open(feet, marked);
        // Staying costs nothing, so a warp has to be clearly better.
        return here > 0 && here >= .6 * most ? HERE : best;
    }

    /** Ground a cast from this place could reach first and no earlier cast ruled out; 0 when too little. */
    private double open(Vec3 place, List<Vec3> marked) {
        double reach = FAR;
        for (Vec3 burrow : marked) reach = Math.min(reach, place.distanceTo(burrow) - MARGIN);
        // Closer than this the held spade already shows every burrow without a cast.
        if (reach < BurrowTracker.SCAN_RANGE) return 0;
        int free = 0, all = 0;
        for (int ring = 1; ring <= 3; ring++) {
            for (int i = 0; i < 8; i++) {
                double angle = Math.PI * (i + ring / 2.0) / 4;
                all++;
                var point = place.add(Math.cos(angle) * reach * ring / 3, 0, Math.sin(angle) * reach * ring / 3);
                // Only the outline of the Hub matters here, not how high this place is.
                if (!HubBounds.contains(new SpadeCurve.Fit((int) Math.floor(point.x()), 80,
                        (int) Math.floor(point.z())))) continue;
                boolean ruled = false;
                for (Ruled cast : casts) ruled |= cast.from.distanceTo(point) <= cast.radius;
                if (!ruled) free++;
            }
        }
        return free < LEAST_OPEN * all ? 0 : reach * reach * free / all;
    }
}
