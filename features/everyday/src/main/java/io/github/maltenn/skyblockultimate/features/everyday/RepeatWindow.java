package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.ChatFormatPatterns;
import java.util.LinkedHashMap;
import java.util.concurrent.TimeUnit;

/** Exact plain-text sightings in access order. Even a suppressed copy renews the window. */
final class RepeatWindow {
    enum Outcome { SHOW, HIDE_REPEAT, HIDE_BLANK }

    record Rules(long windowSeconds, boolean adjacent, boolean blankLines, boolean keepHover,
                 long minLength, long burst) {}

    private static final class Entry {
        final long firstSeenNanos;
        long lastSeenNanos;
        long copies;
        long hiddenCount;
        boolean fired;

        Entry(long now) {
            firstSeenNanos = now;
        }
    }

    private final LinkedHashMap<String, Entry> recent = new LinkedHashMap<>(64, 0.75f, true);
    private String newest;
    private Entry current;
    private boolean burst;

    Outcome offer(String line, boolean noHover, long now, Rules rules) {
        boolean adjacent = line.equals(newest);
        newest = line;
        current = null;
        burst = false;
        if (!noHover && rules.keepHover()) return Outcome.SHOW;
        if (line.isBlank()) return rules.blankLines() ? Outcome.HIDE_BLANK : Outcome.SHOW;
        // The closing edge of a block equals its opening edge. It says nothing twice.
        if (line.length() < rules.minLength() || ChatFormatPatterns.isSeparator(line)) return Outcome.SHOW;

        current = recent.get(line);
        if (current == null || now - current.lastSeenNanos > TimeUnit.SECONDS.toNanos(rules.windowSeconds())) {
            current = new Entry(now);
            recent.put(line, current);
            if (recent.size() > 64) recent.pollFirstEntry();
        }
        current.lastSeenNanos = now;
        current.copies++;
        if (!current.fired && current.copies == rules.burst()) {
            current.fired = true;
            burst = true;
        }
        if (current.copies == 1 || adjacent && !rules.adjacent()) return Outcome.SHOW;
        current.hiddenCount++;
        return Outcome.HIDE_REPEAT;
    }

    long copies() {
        return current == null ? 0 : current.copies;
    }

    long hiddenCount() {
        return current == null ? 0 : current.hiddenCount;
    }

    boolean burst() {
        return burst;
    }
}
