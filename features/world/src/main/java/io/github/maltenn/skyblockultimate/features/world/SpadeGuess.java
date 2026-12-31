package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import java.util.List;

/** One route stop, independent of the source that predicted it. */
final class SpadeGuess {
    static final String ID = "guess";
    /** Source of the idea: Skysoft DianaSpadeGuess.kt, whose guesses are all rough. */
    private static final double ROUGH = 50;
    final String source;
    final ArrowChain chain;
    final Burrow stop;
    final int radius, points;
    /** The chain this guess continues, 0 when it starts a new one. */
    int owner;
    private Burrow parked;
    private Subscription ground;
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
        stop = new Burrow(ID, block.x(), block.y(), block.z(), BurrowKind.GUESS, block.top(), since, since);
    }

    /** The active guess is always stop {@link #ID}. Others need an id of their own for the route. */
    Burrow parked() {
        if (parked == null)
            parked = new Burrow(ID + "-" + (owner == 0 ? stop.x() + "," + stop.y() + "," + stop.z() : owner), stop.x(), stop.y(), stop.z(), stop.kind(), stop.centre(), stop.first(), stop.last());
        return parked;
    }

    /** Whether the burrow can be on this block. */
    boolean holds(Burrow b) {
        if (chain != null) return chain.holds(new SpadeCurve.Fit(b.x(), b.y(), b.z()));
        return radius == 0 && stop.x() == b.x() && stop.y() == b.y() && stop.z() == b.z();
    }

    void watch(Mobs mobs, int limit) {
        if (chain != null) chain.watch(mobs, limit);
        else if (radius == 0 && ground == null) ground = mobs.watchColumn(new Vec3(stop.x(), stop.y(), stop.z()));
    }

    /** Whether the one block it names can hold a burrow. */
    HubGround grounded(List<BlockArea> areas) {
        if (ground == null) return HubGround.UNKNOWN;
        for (BlockArea area : areas) {
            Vec3 at = area.min();
            if (at.x() == stop.x() && at.y() == stop.y() && at.z() == stop.z()) return HubGround.check(area);
        }
        return HubGround.UNKNOWN;
    }

    void close() {
        if (chain != null) chain.close();
        if (ground != null) ground.close();
        ground = null;
        nearby = -1;
    }

    /** One block or a list of them, not a search area. */
    boolean exactBlocks() { return radius == 0; }

    boolean exact() { return radius == 0 && (chain == null || chain.size() == 1); }
    boolean settled() { return exact() && consecutive >= 3; }
    void matched() { consecutive++; }

    String confirm(List<Burrow> known) {
        for (Burrow b : known) {
            double distance = b.centre().distanceTo(stop.centre());
            if (distance <= 3 + radius) return "found";
            // A rough guess is often further off than its circle: the burrow that turns up on the way is the one it meant.
            if (radius > 0 && b.first() > stop.first() && distance <= ROUGH) return "found";
        }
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
