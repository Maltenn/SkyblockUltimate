package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.HashMap;
import java.util.Map;

/** What the collection counter remembers of one profile across warps, until the game closes. */
final class TierLive {
    private static final long OWED_MS = 35_000;
    private record Owed(long amount, long at) {}

    final ProfitBasket basket = new ProfitBasket(0);
    final Map<String, Long> grew = new HashMap<>();
    /** The collection whose own page was opened last. */
    String opened = "";
    /** Items that left the inventory: a compactor may still hand them back in another form. */
    private final Map<String, Owed> owed = new HashMap<>();

    void owe(String id, long amount, long now) {
        var old = owed.get(id);
        long rest = old != null && now - old.at() <= OWED_MS ? old.amount() : 0;
        owed.put(id, new Owed(rest + amount, now));
    }

    /** How much of an arrival is explained by what left before. */
    long claim(String id, long amount, long now) {
        var old = owed.get(id);
        if (old == null) return 0;
        long part = now - old.at() <= OWED_MS ? Math.min(amount, old.amount()) : 0;
        if (part == 0 || part == old.amount()) owed.remove(id);
        else owed.put(id, new Owed(old.amount() - part, old.at()));
        return part;
    }
}
