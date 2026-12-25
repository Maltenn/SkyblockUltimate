package io.github.maltenn.skyblockultimate.features.fishing;

import java.time.Duration;
import java.time.Instant;

/**
 * Bait used, from what the game itself shows: the count goes down by one, and comes back by one when a cast caught
 * nothing. Bigger steps are the player's own doing.
 */
final class BaitSpend {
    private static final Duration CAST = Duration.ofSeconds(5);
    private static final Duration REFUND = Duration.ofSeconds(60);

    private String id = "";
    private boolean reserve;
    private long last;
    private Instant used = Instant.MIN;

    /** Forget the count, after a menu or another profile. */
    void rebase() {
        id = "";
    }

    /**
     * @param reserve whether the count includes the sack, as the bait beside the rod says it
     * @param cast when the bobber was last out
     * @return 1 for a bait used, -1 for one that came back, else 0
     */
    int read(String bait, boolean reserve, long count, Instant cast, Instant now) {
        boolean same = !bait.isEmpty() && bait.equals(id) && reserve == this.reserve;
        long step = last - count;
        id = bait;
        this.reserve = reserve;
        last = count;
        if (!same) return 0;
        if (step == 1 && !cast.isBefore(now.minus(CAST))) {
            used = now;
            return 1;
        }
        if (step == -1 && used.isAfter(now.minus(REFUND))) {
            used = Instant.MIN;
            return -1;
        }
        return 0;
    }
}
