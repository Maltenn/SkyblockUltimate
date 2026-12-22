package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import java.util.List;

/** One route stop, independent of the source that predicted it. */
final class SpadeGuess {
    final String source;
    final ArrowChain chain;
    final Burrow stop;
    final int radius, points;
    private long nearby = -1;
    private int consecutive = 1;

    SpadeGuess(SpadeCurve.Fit block, int radius, int points, long since) {
        this(block, radius, points, since, "spade", null);
    }

    SpadeGuess(ArrowChain chain, String source, int points, long since) {
        this(chain.current(), 0, points, since, source, chain);
    }

    private SpadeGuess(SpadeCurve.Fit block, int radius, int points, long since, String source, ArrowChain chain) {
        this.source = source;
        this.chain = chain;
        this.radius = radius;
        this.points = points;
        stop = new Burrow("guess", block.x(), block.y(), block.z(), BurrowKind.GUESS, block.top(), since, since);
    }

    boolean exact() { return radius == 0 && (chain == null || chain.size() == 1); }
    boolean settled() { return exact() && consecutive >= 3; }
    void matched() { consecutive++; }

    String confirm(List<Burrow> known) {
        for (Burrow b : known) if (b.centre().distanceTo(stop.centre()) <= 3) return "found";
        return null;
    }

    String dug(Vec3 feet) { return feet.distanceTo(stop.centre()) <= 4 ? "dug" : null; }
    String expire(long now) { return now - stop.first() >= 600_000 ? "expired" : null; }

    String disprove(Vec3 feet, long heldSince, long now) {
        if (feet == null || heldSince < 0 || feet.distanceTo(stop.centre()) > BurrowTracker.SCAN_RANGE) {
            nearby = -1;
            return null;
        }
        if (nearby < 0) nearby = now;
        return now - Math.max(nearby, heldSince) >= BurrowTracker.SCAN_MILLIS ? "disproven" : null;
    }
}
