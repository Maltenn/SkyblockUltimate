package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.ClockPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/** Wall-clock milliseconds. A zero deadline never implies readiness. */
record ClockCharge(State state, long at, boolean hours, boolean told) {
    enum State { READY, PROBLEM, CHARGING }
    static final long HOUR = 3_600_000;
    static final long PERIOD = 48 * HOUR;
    private static final ClockCharge UNKNOWN_TIME = new ClockCharge(State.CHARGING, 0, false, true);

    static ClockCharge used(long now) {
        return new ClockCharge(State.CHARGING, now + PERIOD, false, false);
    }

    static ClockCharge read(MenuItem item, long now) {
        State state = null;
        ClockCharge timing = UNKNOWN_TIME;
        for (String line : item.lore()) {
            var status = ClockPatterns.STATUS.compiled().matcher(line);
            if (status.matches()) {
                state = State.valueOf(status.group("state"));
                continue;
            }
            var cooldown = ClockPatterns.COOLDOWN.compiled().matcher(line);
            if (!cooldown.matches()) continue;
            boolean hours = cooldown.group("unit").equals("hour");
            try {
                int count = Integer.parseInt(cooldown.group("count").replace(",", ""));
                // Hours are truncated. Wait through the last possible hour, capped by a full use.
                long duration = hours ? (count + 1L) * HOUR : count * 60_000L;
                if (count <= (hours ? 48 : 2880)) {
                    timing = new ClockCharge(State.CHARGING, now + Math.min(duration, PERIOD), hours, false);
                }
            } catch (NumberFormatException ignored) {
                timing = UNKNOWN_TIME;
            }
        }
        if (state == null) return null;
        return state == State.CHARGING ? timing : new ClockCharge(state, 0, false, true);
    }

    ClockCharge reconcile(ClockCharge previous, long now) {
        if (previous != null && state == State.READY && previous.state == State.READY) return previous;
        if (previous == null || previous.state != State.CHARGING || previous.at == 0) return this;
        if (state == State.READY) return new ClockCharge(state, 0, false, false);
        if (at == 0 || previous.at <= now) return this;
        // A fresh use overrides any estimate. Preserve a finer deadline inside the displayed bucket.
        if (hours && previous.at >= at - HOUR && previous.at <= at) return previous;
        if (!hours && at != now + PERIOD && !previous.hours && Math.abs(previous.at - at) <= 60_000) return previous;
        return this;
    }

    boolean ready(long now) {
        return state == State.READY || at > 0 && at <= now;
    }

    long left(long now) {
        return Math.max(0, (at - now + 999) / 1000);
    }

    static String save(Map<String, ClockCharge> charges) {
        var data = new StringJoiner("\n");
        charges.forEach((name, c) -> data.add(c.state + "," + c.at + "," + c.hours + "," + c.told + "," + name));
        return data.toString();
    }

    static Map<String, ClockCharge> load(String data, long now) {
        Map<String, ClockCharge> charges = new LinkedHashMap<>();
        for (String line : data.lines().toList()) {
            String[] parts = line.split(",", 5);
            if (parts.length != 5 || parts[4].isBlank()) continue;
            try {
                State state = State.valueOf(parts[0]);
                long at = Long.parseLong(parts[1]);
                boolean hours = Boolean.parseBoolean(parts[2]);
                boolean told = Boolean.parseBoolean(parts[3]);
                if (!parts[2].equals(Boolean.toString(hours)) || !parts[3].equals(Boolean.toString(told))
                        || at < 0 || at > now + PERIOD || at != 0 && state != State.CHARGING
                        || hours && at == 0 || state == State.PROBLEM && !told
                        || state == State.CHARGING && (at == 0) != told) continue;
                charges.put(parts[4], new ClockCharge(state, at, hours, told));
            } catch (IllegalArgumentException ignored) {
                // Keep the other activities even if one row was damaged.
            }
        }
        return charges;
    }
}
