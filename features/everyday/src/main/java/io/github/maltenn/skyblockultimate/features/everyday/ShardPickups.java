package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps one shard one pickup: a shard that goes into the Hunting Box is told by the chat, one that lands in the
 * inventory by the inventory, and one sent from there to the box leaves without being lost.
 */
final class ShardPickups {
    /** The two tellings of one shard come this close together. */
    static final long SAME_MS = 2_000;

    enum Way { BOX, BAG, SENT }

    private static final class Move {
        final Way way;
        final String key;
        final long time;
        long left;

        Move(Way way, String key, long time, long left) {
            this.way = way;
            this.key = key;
            this.time = time;
            this.left = left;
        }
    }

    private final List<Move> moves = new ArrayList<>();

    /** How many of these the other way did not tell already. */
    long gained(Way way, String key, long count, long now) {
        long fresh = count - take(way == Way.BOX ? Way.BAG : Way.BOX, key, count, now);
        if (fresh > 0) moves.add(new Move(way, key, now, fresh));
        return fresh;
    }

    void sent(String key, long count, long now) {
        prune(now);
        moves.add(new Move(Way.SENT, key, now, count));
    }

    /** How many of those that left the inventory did not go to the box. */
    long lost(String key, long count, long now) {
        return count - take(Way.SENT, key, count, now);
    }

    void clear() { moves.clear(); }

    private void prune(long now) { moves.removeIf(move -> move.left <= 0 || now - move.time > SAME_MS); }

    private long take(Way way, String key, long count, long now) {
        prune(now);
        long taken = 0;
        for (var move : moves) {
            if (move.way != way || !move.key.equals(key)) continue;
            long part = Math.min(count - taken, move.left);
            move.left -= part;
            taken += part;
        }
        return taken;
    }
}
