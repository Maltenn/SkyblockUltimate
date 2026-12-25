package io.github.maltenn.skyblockultimate.features.garden;

import java.util.*;

final class FarmWeightInputs {
    enum State { KNOWN, APPROX, MISSING }
    record Reading(long amount, State state, long seenAt, long pending) {
        long value() { return amount + pending; }
        boolean present() { return state != State.MISSING || pending > 0; }
    }

    private static final Reading UNKNOWN = new Reading(0, State.MISSING, 0, 0);
    private final Map<String, Reading> data = new TreeMap<>();
    /** Written on every harvest, so its space is kept. */
    private final StringBuilder out = new StringBuilder();
    private long corrections;

    /** Changes with every reading that is not a {@link #gain}. */
    long corrections() { return corrections; }

    Reading get(String id) { return data.getOrDefault(id, UNKNOWN); }

    boolean put(String id, Reading next) {
        var old = get(id);
        if (old.seenAt() > next.seenAt() || old.equals(next)) return false;
        data.put(id, next);
        corrections++;
        return true;
    }

    void gain(String id, long delta) {
        if (delta <= 0) return;
        for (String key : List.of(id, "profile." + id)) {
            var old = get(key);
            data.put(key, new Reading(old.amount(), old.state(), old.seenAt(), old.pending() + delta));
        }
    }

    void merge(FarmWeightInputs pending) {
        pending.data.forEach((id, next) -> {
            if (next.seenAt() > 0) {
                put(id, next);
                return;
            }
            // Only harvested, never read in a menu: it comes on top of what this profile has.
            var old = get(id);
            data.put(id, new Reading(old.amount(), old.state(), old.seenAt(), old.pending() + next.pending()));
            corrections++;
        });
    }

    String encode() {
        out.setLength(0);
        data.forEach((id, r) -> out.append(id).append('|').append(r.amount()).append('|')
                .append(r.state()).append('|').append(r.seenAt()).append('|').append(r.pending()).append('\n'));
        return out.toString();
    }

    static FarmWeightInputs decode(String label) {
        var result = new FarmWeightInputs();
        label.lines().forEach(line -> {
            var fields = line.split("[|]");
            if (fields.length != 5) return;
            try {
                result.put(fields[0], new Reading(Long.parseLong(fields[1]), State.valueOf(fields[2]),
                        Long.parseLong(fields[3]), Long.parseLong(fields[4])));
            } catch (IllegalArgumentException ignored) {
                // Keep the remaining readings when one row is corrupt.
            }
        });
        return result;
    }
}
