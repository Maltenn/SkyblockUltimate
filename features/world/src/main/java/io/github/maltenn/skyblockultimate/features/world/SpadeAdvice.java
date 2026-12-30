package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Where the next cast can still find something new. Outside a chain the spade points at the burrow
 * nearest to you (measured by SBO, SpadeGuessOptimizer.kt), so a cast tells two things: where one burrow
 * is, and that nothing lies closer to where you stood. We only add up your own casts and what is already
 * marked. How much a place is worth comes from how often players dug burrows on the ground around it ({@link HubTerrain});
 * nothing about the burrows of this lobby is read.
 */
final class SpadeAdvice {
    static final String HERE = "here";
    /** The burrow it points at may be as far as another one next to it. */
    private static final double MARGIN = 3;
    /** With nothing marked, how much ground around a place counts. */
    private static final double FAR = 85;
    private static final double LEAST_OPEN = .25;
    private static final int MOST_CASTS = 32;
    /** A place must reach this share of the ground that is still open. */
    private static final double LEAST_SHARE = .03;
    /** Casts in a row that brought nothing new: then no other chain is near enough to any place. */
    private static final int ENOUGH = 4;

    private record Ruled(Vec3 from, double radius) {}

    private final ArrayDeque<Ruled> casts = new ArrayDeque<>();
    /** After a dig inside a chain the spade follows that chain, wherever you stand. */
    private boolean following;
    private boolean repeated;
    private int repeats, before;
    private final Supplier<HubTerrain> terrain;

    SpadeAdvice(Supplier<HubTerrain> terrain) { this.terrain = terrain; }

    /** @param first false when later points of the same cast correct what the first ones said */
    void cast(Vec3 eye, Vec3 target, boolean known, boolean first) {
        if (following) return;
        repeated = known;
        if (first) before = repeats;
        else if (!casts.isEmpty() && casts.getLast().from.equals(eye)) casts.removeLast();
        repeats = known ? before + 1 : 0;
        double radius = eye.distanceTo(target) - MARGIN;
        if (radius <= 0) return;
        if (casts.size() == MOST_CASTS) casts.removeFirst();
        casts.add(new Ruled(eye, radius));
    }

    void dug(boolean last) {
        repeated = false;
        repeats = 0;
        following = !last;
        // A finished chain is replaced by a new one, which can start anywhere.
        if (last) casts.clear();
    }

    void reset() {
        casts.clear();
        following = repeated = false;
        repeats = 0;
    }

    /** Worth saying only after a cast, and only when it brought nothing new or nothing is left to dig. */
    boolean useful(boolean nothingLeft) {
        return !following && !casts.isEmpty() && (repeated || nothingLeft);
    }

    /** For somebody who wants every chain before digging: from the first cast on, until several bring nothing new. */
    boolean collects() { return !following && repeats < ENOUGH; }

    /** {@link #HERE}, the id of a warp, or null when no place reaches enough open ground. */
    String place(Vec3 feet, List<Vec3> marked, List<HubLandings.Landing> warps) {
        // With nothing known and nothing ruled out, the nearest burrow is a new one wherever you stand (SBO a17bbb2).
        if (marked.isEmpty() && casts.isEmpty()) return HERE;
        String best = null;
        double most = 0;
        List<HubTerrain.Cell> ground = open();
        for (var warp : warps) {
            double open = open(warp.point(), marked, ground);
            if (open > most) {
                most = open;
                best = warp.id();
            }
        }
        double here = open(feet, marked, ground);
        // Staying costs nothing, so a warp has to be clearly better.
        return here > 0 && here >= .6 * most ? HERE : best;
    }

    /** The ground no cast ruled out yet, or null without the map: then the outline of the Hub has to do. */
    private List<HubTerrain.Cell> open() {
        var all = terrain.get().cells();
        if (all.isEmpty()) return null;
        var free = new ArrayList<HubTerrain.Cell>(all.size());
        for (var cell : all) {
            boolean ruled = false;
            for (Ruled cast : casts) if (cast.from.distanceTo(cell.middle()) <= cast.radius) {
                ruled = true;
                break;
            }
            if (!ruled) free.add(cell);
        }
        return free;
    }

    /** Ground a cast from this place could reach first and no earlier cast ruled out; 0 when too little. */
    private double open(Vec3 place, List<Vec3> marked, List<HubTerrain.Cell> ground) {
        double reach = FAR;
        for (Vec3 burrow : marked) reach = Math.min(reach, place.distanceTo(burrow) - MARGIN);
        // Closer than this the held spade already shows every burrow without a cast.
        if (reach < BurrowTracker.SCAN_RANGE) return 0;
        if (ground != null) {
            double sum = 0, total = 0;
            for (var cell : ground) {
                total += cell.weight();
                if (place.distanceTo(cell.middle()) <= reach) sum += cell.weight();
            }
            return sum < LEAST_SHARE * total ? 0 : sum;
        }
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
