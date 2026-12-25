package io.github.maltenn.skyblockultimate.features.combat;

/** Items that left the bag and may turn up in a sack or in the bag again: those were counted already. */
final class PutAway {
    private long moved;

    void away(long count) {
        moved += count;
    }

    /** Reported by a sack or picked up. Answers how many of them did not come out of the bag. */
    long arrived(long count) {
        long known = Math.min(moved, count);
        moved -= known;
        return count - known;
    }

    void clear() {
        moved = 0;
    }
}
