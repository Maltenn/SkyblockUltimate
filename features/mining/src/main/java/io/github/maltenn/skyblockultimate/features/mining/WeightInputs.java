package io.github.maltenn.skyblockultimate.features.mining;

import java.util.Map;
import java.util.TreeMap;

final class WeightInputs {
    enum State { KNOWN, APPROX, MISSING }

    record Reading(long amount, State state, long seenAt) {
        boolean present() {
            return state != State.MISSING;
        }
    }

    private final Map<String, Reading> readings = new TreeMap<>();
    private int version;
    private static final Reading UNKNOWN = new Reading(0, State.MISSING, 0);

    /** Counts the readings taken, so that two looks at the same inputs can be told apart. */
    int version() {
        return version;
    }

    void merge(WeightInputs pending) {
        pending.readings.forEach(this::put);
    }

    Reading get(String id) {
        return readings.getOrDefault(id, UNKNOWN);
    }

    void put(String id, Reading next) {
        Reading old = get(id);
        if (next.seenAt < old.seenAt || next.amount < 0 || next.amount > Long.MAX_VALUE / 1000) return;
        if (next.amount < old.amount && !id.startsWith("held_") && !id.startsWith("spent_")
                && !id.equals("level") && !id.equals("xp") && !id.equals("worm") && !id.equals("scatha")) return;
        readings.put(id, next);
        version++;
    }

    /** A reset gives the spent powder back, so the old amounts may not be added to the new balance. */
    void forgetSpent() {
        if (readings.keySet().removeIf(id -> id.startsWith("spent_"))) version++;
    }

    void powder(String id, boolean held, long amount, long now) {
        Reading oldSpent = get("spent_" + id);
        Reading total = get(id);
        put((held ? "held_" : "spent_") + id, new Reading(amount, State.KNOWN, now));
        Reading balance = get("held_" + id);
        Reading invested = get("spent_" + id);
        // HotM may update before the tab balance falls. Wait for the matching balance
        // instead of permanently counting the transferred amount twice.
        // The same when the last amount is unknown, after a reset.
        if (!held && total.present() && amount > oldSpent.amount
                && (!oldSpent.present() || balance.amount + oldSpent.amount >= total.amount)) return;
        if (balance.present() && invested.present()) {
            put(id, new Reading(balance.amount + invested.amount, State.KNOWN, now));
        }
    }

    String encode() {
        var out = new StringBuilder(readings.size() * 48);
        readings.forEach((id, r) -> {
            if (!out.isEmpty()) out.append(';');
            write(out, id, r);
        });
        return out.toString();
    }

    /** One reading, in the same form. */
    String encode(String id) {
        var out = new StringBuilder(48);
        write(out, id, get(id));
        return out.toString();
    }

    private static void write(StringBuilder out, String id, Reading r) {
        out.append(id).append(',').append(r.amount).append(',').append(r.state).append(',').append(r.seenAt);
    }

    static WeightInputs decode(String data) {
        var inputs = new WeightInputs();
        for (String entry : data.split(";")) {
            String[] f = entry.split(",");
            if (f.length != 4) continue;
            try {
                inputs.put(f[0], new Reading(Long.parseLong(f[1]), State.valueOf(f[2]), Long.parseLong(f[3])));
            } catch (IllegalArgumentException ignored) {
                // Keep the other readings if one entry was damaged.
            }
        }
        return inputs;
    }
}
