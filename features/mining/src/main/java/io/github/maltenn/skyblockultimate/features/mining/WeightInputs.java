package io.github.maltenn.skyblockultimate.features.mining;

import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

final class WeightInputs {
    enum State { KNOWN, APPROX, MISSING }

    record Reading(long amount, State state, long seenAt) {
        boolean present() {
            return state != State.MISSING;
        }
    }

    private final Map<String, Reading> readings = new TreeMap<>();
    private static final Reading UNKNOWN = new Reading(0, State.MISSING, 0);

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
    }

    void powder(String id, boolean held, long amount, long now) {
        Reading oldSpent = get("spent_" + id);
        Reading total = get(id);
        put((held ? "held_" : "spent_") + id, new Reading(amount, State.KNOWN, now));
        Reading balance = get("held_" + id);
        Reading invested = get("spent_" + id);
        // HotM may update before the tab balance falls. Wait for the matching balance
        // instead of permanently counting the transferred amount twice.
        if (!held && total.present() && amount > oldSpent.amount
                && balance.amount + oldSpent.amount >= total.amount) return;
        if (balance.present() && invested.present()) {
            put(id, new Reading(balance.amount + invested.amount, State.KNOWN, now));
        }
    }

    String encode() {
        return readings.entrySet().stream().map(e -> {
            Reading r = e.getValue();
            return e.getKey() + "," + r.amount + "," + r.state + "," + r.seenAt;
        }).collect(Collectors.joining(";"));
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
