package io.github.maltenn.skyblockultimate.features.world;

import java.util.ArrayDeque;

final class LootWindow {
    private record Receipt(String id, long count, long time) {}
    /** The last drop counted from its chat line. */
    record Booked(String id, long count, boolean shared, long time) {}
    private Booked booked;
    private final ArrayDeque<Receipt> receipts = new ArrayDeque<>();
    private long dig = -60000, kill = -60000, share = -60000;
    private boolean paid;

    void dig(long now) { dig = now; paid = false; }
    void kill(long now) { kill = now; }
    void share(long now) { share = now; }
    void coins() { paid = true; }
    boolean shared(long now) { return within(now, share, 5000); }
    boolean sack(long now) { return within(now, kill, 30000); }
    boolean pickup(long now) {
        return within(now, dig, 3000) || within(now, kill, 5000) || shared(now);
    }

    private static boolean within(long now, long start, long duration) {
        return now >= start && now - start <= duration;
    }

    String purse(long now, long rise) {
        if (rise <= 0 || rise > 150000) return "";
        if (!paid && rise <= 10000 && within(now, dig, 1500) && dig >= kill) {
            paid = true;
            return "burrow";
        }
        return within(now, kill, 4000) ? "scavenger" : "";
    }

    private void expire(long now) {
        while (!receipts.isEmpty() && now - receipts.getFirst().time > 10000) receipts.removeFirst();
    }

    void chat(String id, long count, long now) {
        expire(now);
        receipts.add(new Receipt(id, count, now));
    }

    void booked(String id, long count, boolean shared, long now) { booked = new Booked(id, count, shared, now); }

    /**
     * What a helmet line right behind a drop line is about, or null. Sacks, the inventory and shard lines
     * already show what is left, so only a drop line needs it. Its item then arrives twice or not at all.
     */
    Booked gamble(String id, long count, boolean doubled, long now) {
        Booked drop = booked;
        if (drop == null || !drop.id.equals(id) || drop.count != count || !within(now, drop.time, 2000)) return null;
        booked = null;
        if (doubled) chat(id, count, now);
        else duplicate(id, count, now);
        return drop;
    }

    boolean duplicate(String id, long count, long now) {
        expire(now);
        for (var it = receipts.iterator(); it.hasNext();) {
            var receipt = it.next();
            if (receipt.id.equals(id) && receipt.count == count) {
                it.remove();
                return true;
            }
        }
        // Two halves of a doubled drop can come as one stack.
        long sum = 0;
        for (var receipt : receipts) if (receipt.id.equals(id)) sum += receipt.count;
        if (sum == 0 || sum != count) return false;
        receipts.removeIf(receipt -> receipt.id.equals(id));
        return true;
    }
}
