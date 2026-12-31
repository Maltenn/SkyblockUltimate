package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.HashMap;
import java.util.Map;

/** Session arithmetic. Only actual measurements feed the profile average. */
final class TreasureBook {
    private static final long WAIT = 2_000;
    private static final long ECHO = 300;
    private static final long VISIBLE = 300_000;

    static final class Entry {
        final String item;
        long finds;
        long amount;
        long measured;
        private Long waiting;

        Entry(String item, long finds, long amount, long measured) {
            this.item = item;
            this.finds = finds;
            this.amount = amount;
            this.measured = measured;
        }

        long missing() {
            return finds - measured - (waiting == null ? 0 : 1);
        }

        /** Saved counts exclude this session. Pending finds contribute nothing until settled. */
        Double quantity(long savedAmount, long savedMeasured) {
            if (measured == 0 && (missing() == 0 || savedMeasured == 0)) return null;
            return amount + missing() * (double) (savedAmount + amount) / (savedMeasured + measured);
        }

        private void measure(long count) {
            waiting = null;
            amount += count;
            measured++;
        }
    }

    final Map<String, Entry> entries = new HashMap<>();
    private final Map<String, Long> recent = new HashMap<>();
    long compact;
    long finds;
    String lastItem;
    private long lastFind;
    private Long lastActivity;

    boolean echo(String line, long now) {
        Long previous = recent.get(line);
        return previous != null && now - previous < ECHO;
    }

    /** Whether this line is new, for a find that a pause keeps out of the counts. */
    boolean fresh(String line, long now) {
        if (echo(line, now)) return false;
        recent.values().removeIf(time -> now - time >= ECHO);
        recent.put(line, now);
        return true;
    }

    boolean find(String line, String id, String item, Long amount, long now) {
        if (!fresh(line, now)) return false;
        lastItem = item;
        lastActivity = lastFind = now;
        finds++;
        var entry = entries.computeIfAbsent(id, ignored -> new Entry(item, 0, 0, 0));
        entry.finds++;
        // Replacing a wait leaves the previous find in missing().
        entry.waiting = now;
        if (amount != null) entry.measure(amount);
        return true;
    }

    String gain(String id, String key, long count, long now) {
        if (count <= 0) return null;
        if (measure(id, count, now)) return id;
        return measure(key, count, now) ? key : null;
    }

    private boolean measure(String id, long count, long now) {
        Entry entry = entries.get(id);
        if (entry == null || entry.waiting == null || now - entry.waiting > WAIT) return false;
        entry.measure(count);
        return true;
    }

    boolean expire(long now) {
        boolean changed = false;
        for (var entry : entries.values()) {
            if (entry.waiting != null && now - entry.waiting > WAIT) {
                entry.waiting = null;
                changed = true;
            }
        }
        return changed;
    }

    void resolve(String provisional, String id) {
        var old = entries.remove(provisional);
        var entry = entries.putIfAbsent(id, old);
        if (entry == null) return;
        entry.finds += old.finds;
        entry.measured += old.measured;
        entry.amount += old.amount;
        if (old.waiting != null && (entry.waiting == null || old.waiting > entry.waiting)) entry.waiting = old.waiting;
    }

    void leaveWorld() {
        recent.clear();
        lastItem = null;
        lastActivity = null;
        entries.values().forEach(entry -> entry.waiting = null);
    }

    void proc(long now) {
        compact++;
        lastActivity = now;
    }

    Long since(long now) {
        return lastItem == null ? null : (now - lastFind) / 1000;
    }

    boolean visible(long now) {
        return finds > 0 && lastActivity != null && now - lastActivity < VISIBLE;
    }

    static long ice(String id) {
        return switch (id) {
            case "ICE" -> 1;
            case "PACKED_ICE" -> 9;
            case "ENCHANTED_ICE" -> 160;
            case "ENCHANTED_PACKED_ICE" -> 25_600;
            default -> 0;
        };
    }
}
