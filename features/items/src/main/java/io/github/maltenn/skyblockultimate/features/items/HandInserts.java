package io.github.maltenn.skyblockultimate.features.items;

import java.util.HashMap;
import java.util.Map;

/** What the player put into the sacks in a sack menu, so it is not taken for a drop. */
final class HandInserts {
    /** A summary reaches back at most this long, with room for one that arrives late. */
    private static final long KEEP = 60_000;

    private final Map<String, Integer> put = new HashMap<>();
    private boolean open, sacks;
    private long since;

    /** A menu shows; {@code sack} when it is one that takes items into the sacks. */
    void opened(boolean sack) {
        if (!open) sacks = false;
        open = true;
        sacks |= sack;
    }

    /** @return whether it was a sack screen, to be settled once the inventory was compared */
    boolean closed() {
        open = false;
        return sacks;
    }

    /** The inventory was compared; later screens are not about sacks. */
    void settle() {
        sacks &= open;
    }

    /** Whether items may be on their way that no reading has counted yet. */
    boolean busy() {
        return open && sacks;
    }

    /** Net changes of the inventory across the screens that just closed. */
    void shifted(Map<String, Integer> net, long now) {
        if (!sacks) return;
        sacks = open;
        expire(now);
        net.forEach((key, count) -> {
            if (count < 0) put.merge(key, -count, Integer::sum);
        });
        since = now;
    }

    /** How many of these gained items came from the inventory, counted once. */
    long take(String id, long gained, long now) {
        expire(now);
        int known = put.getOrDefault(id, 0);
        int used = (int) Math.min(known, Math.max(0, gained));
        if (used > 0) put.put(id, known - used);
        return used;
    }

    private void expire(long now) {
        if (now - since > KEEP) put.clear();
    }

    void clear() {
        put.clear();
        open = sacks = false;
    }
}
