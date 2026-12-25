package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayDeque;

/**
 * Items that left the bag and may turn up in a sack or in the bag again: those were counted already.
 * A sack tells its changes within 30 seconds, so what has not turned up by then was sold or dropped.
 */
final class PutAway {
    static final long KEEP_MILLIS = 35_000;

    private static final class Batch {
        final long at;
        long left;

        Batch(long at, long left) {
            this.at = at;
            this.left = left;
        }
    }

    private final ArrayDeque<Batch> moved = new ArrayDeque<>();

    void away(long count, long now) {
        forget(now);
        moved.addLast(new Batch(now, count));
    }

    /** Reported by a sack or picked up. Answers how many of them did not come out of the bag. */
    long arrived(long count, long now) {
        forget(now);
        long fresh = count;
        while (fresh > 0 && !moved.isEmpty()) {
            var batch = moved.getFirst();
            long known = Math.min(batch.left, fresh);
            batch.left -= known;
            fresh -= known;
            if (batch.left == 0) moved.removeFirst();
        }
        return fresh;
    }

    private void forget(long now) {
        while (!moved.isEmpty() && now - moved.getFirst().at > KEEP_MILLIS) moved.removeFirst();
    }

    void clear() {
        moved.clear();
    }
}
