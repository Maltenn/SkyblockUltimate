package io.github.maltenn.skyblockultimate.features.fishing;

/** One server's observations. All times and durations are milliseconds. */
final class VolcanoBook {
    enum Phase { NONE, WAITING, OPEN }
    record Window(Phase phase, long left) {
        static final Window NONE = new Window(Phase.NONE, 0);
    }
    record Reading(String status, boolean erupting, boolean sinceKnown, long age) {}

    private String status;
    private String normalized;
    private boolean erupting;
    private long since;
    private Reading previous;
    private Long missing;
    private Long eruptionStart;
    private Long eruptionEnd;

    void reset() {
        status = null;
        previous = null;
        missing = null;
        eruptionStart = null;
        eruptionEnd = null;
    }

    void gone(long now) {
        if (status != null && missing == null) missing = now;
    }

    Reading current(long now) {
        if (missing != null && now - missing >= 30_000) {
            status = null;
            previous = null;
            missing = null;
        }
        return status == null ? null : new Reading(status, erupting, previous != null, Math.max(0, now - since));
    }

    Reading previous(long now) {
        return current(now) == null ? null : previous;
    }

    /** Returns the completed reading only for an observed transition. */
    Reading read(String text, boolean active, long now) {
        Reading old = current(now);
        missing = null;
        String key = text.strip().replaceAll("\\s+", " ");
        if (old != null && normalized.equalsIgnoreCase(key)) return null;

        if (active && (old == null || !erupting)) {
            // A gap during an eruption cannot establish a new start.
            if (old != null || eruptionEnd != null) eruptionStart = old == null ? null : now;
            eruptionEnd = null;
        } else if (!active && old != null && erupting) {
            eruptionEnd = now;
        }
        previous = old;
        since = now;
        status = text;
        normalized = key;
        erupting = active;
        return old;
    }

    Window window(long now) {
        if (eruptionStart == null && eruptionEnd == null) return Window.NONE;
        long start = eruptionStart == null ? eruptionEnd : eruptionStart;
        long opens = start + 420_000;
        long closes = (eruptionEnd == null ? start : eruptionEnd) + 960_000;
        if (now < opens) return new Window(Phase.WAITING, opens - now);
        return now < closes ? new Window(Phase.OPEN, closes - now) : Window.NONE;
    }
}
