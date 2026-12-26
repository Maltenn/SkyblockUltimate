package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/** One tree: where it stands, and what the player saw happen to it. All times are in milliseconds, -1 for never. */
final class ForestTree {
    /** Small, big, or any where nobody said. */
    enum Size { SMALL, BIG, ANY }

    /** How far logs of a listed tree are from its trunk, sideways, below and above. */
    private static final double WIDE = 12, BELOW = 8, ABOVE = 34;
    /** The same for a tree that is only known from its logs: beyond the outermost ones. */
    private static final double SIDE = 3, UP = 6;

    final String kind;
    final Size size;
    private final boolean listed;
    /** The lowest corner of the trunk. */
    Vec3 place;
    /** Where a way to it ends: known ground close by, or where the player stood when they cut it. */
    Vec3 stand;
    private double lowX, lowY, lowZ, highX, highY, highZ;
    /** Logs that went since the tree last stood whole, and those that came back after it fell. */
    final Set<Vec3> gone = new HashSet<>(), back = new HashSet<>();
    /** Last log lost, the fall, and the first and last log that came back. */
    long hit = -1, fell = -1, firstBack = -1, lastBack = -1;
    /** When the fall was first seen: {@link #fell} still moves with the last logs of it. */
    long down = -1;
    /** The player cut some of it or got a share. */
    boolean own;
    /** Worth leading to: listed, or it fell once. */
    boolean known;
    /** Only the missing tag says that it fell: the tag may come back. */
    boolean guessed;
    /** Whether others' trees were seen to be gone: asked once after the fall. */
    boolean judged;
    /** Seen with a log at the trunk, or seen without one while nobody knows since when. */
    boolean standing, missing;
    /** A log of the trunk that the player has seen, so that an open view there means the tree is gone. */
    Vec3 trunk;
    /** The time ran out, and the player saw then that it is not back. */
    long overdue = -1;
    boolean guarded, warned;
    /** For so long the player was near with a clear view of a guarded tree and saw no order. */
    long bare;
    int tag = -1, percent, unseen;

    ForestTree(String kind, Size size, Vec3 place, boolean listed) {
        this.kind = kind;
        this.size = size;
        this.place = place;
        stand = place.add(.5, 0, .5);
        this.listed = listed;
        known = listed;
        lowX = highX = place.x();
        lowY = highY = place.y();
        lowZ = highZ = place.z();
    }

    /** How far this log is from the tree, or infinite where it cannot be a part of it. */
    double away(Vec3 log) {
        double side = Math.hypot(log.x() - place.x(), log.z() - place.z());
        double up = log.y() - place.y();
        boolean part = listed ? side <= WIDE && up >= -BELOW && up <= ABOVE
                : log.x() >= lowX - SIDE && log.x() <= highX + SIDE && log.z() >= lowZ - SIDE && log.z() <= highZ + SIDE
                        && log.y() >= lowY - UP && log.y() <= highY + UP;
        return part ? side : Double.POSITIVE_INFINITY;
    }

    void grow(Vec3 log) {
        lowX = Math.min(lowX, log.x());
        lowY = Math.min(lowY, log.y());
        lowZ = Math.min(lowZ, log.z());
        highX = Math.max(highX, log.x());
        highY = Math.max(highY, log.y());
        highZ = Math.max(highZ, log.z());
        if (!listed && !known && log.y() < place.y()) place = log;
    }

    /** The same tree on another server, where nothing about it is known yet. */
    ForestTree elsewhere() {
        var tree = new ForestTree(kind, size, place, listed);
        tree.known = true;
        tree.stand = stand;
        tree.guarded = guarded;
        tree.grow(new Vec3(lowX, lowY, lowZ));
        tree.grow(new Vec3(highX, highY, highZ));
        return tree;
    }

    boolean fallen() { return fell >= 0; }
    /** Cut a moment ago and not down yet. */
    boolean cutting(long now) { return !fallen() && hit >= 0 && now - hit < 60_000; }

    /** Whole again, or nothing is known about it any more. */
    void forget(boolean stands) {
        gone.clear();
        back.clear();
        hit = fell = down = firstBack = lastBack = overdue = -1;
        own = judged = missing = warned = false;
        standing = stands;
        tag = -1;
    }

    /** It is not whole, and that stays so until the player sees a log at the trunk. */
    void lose() {
        if (trunk == null) trunk = gone.stream().min(Comparator.comparingDouble(Vec3::y)).orElse(null);
        forget(false);
        missing = true;
    }
}
