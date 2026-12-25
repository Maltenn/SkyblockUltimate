package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Map;
import java.util.TreeMap;

/** A late /7 alone cannot distinguish sections 1, 3 and 4. Zero means unidentified. */
final class TermSections {
    record Split(int number, long millis) {}

    private final Map<String, Long> counts = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private int number, previous, previousTotal;
    private Long start;
    private boolean gate, ended;

    void greeting(long now) {
        number = 1;
        start = now;
    }

    int number() { return number; }
    boolean ended() { return ended; }
    long mine(String self) { return counts.getOrDefault(self, 0L); }
    boolean timed() { return start != null; }
    long elapsed(long now) { return timed() ? Math.max(0, now - start) : 0; }

    boolean progress(String player, String action, int done, int total) {
        if (ended || done <= 0 || done > total || done == previous) return false;
        if (previous > 0 && total != previousTotal && done < previous) {
            // Missed the boundary. We know the section, but not when it started.
            if (number == 4) return false;
            if (number > 0) number++;
            start = null;
            gate = false;
        } else if (done < previous) {
            // From one /7 to the next: three to four, or after missing all of section two unknown.
            if (number == 2 || number == 4) return false;
            number = number == 1 ? 0 : 4;
            start = null;
            gate = false;
        } else if (previous > 0 && total != previousTotal) {
            return false;
        }
        if (number == 0 && total == 8) number = 2;
        if (action.equals("activated a terminal")) counts.merge(player, 1L, Long::sum);
        previous = done;
        previousTotal = total;
        return true;
    }

    void gateDestroyed() { gate = true; }

    // The gate can open before or after the last task. Section four has no gate.
    Split finishIfReady(long now) {
        if (!gate || number == 4 || previous == 0 || previous != previousTotal) return null;
        var split = timed() && number > 0 ? new Split(number, elapsed(now)) : null;
        if (number > 0) number++;
        previous = previousTotal = 0;
        gate = false;
        start = now;
        return split;
    }

    Split coreOpened(long now) {
        if (ended) return null;
        ended = true;
        return number == 4 && timed() ? new Split(number, elapsed(now)) : null;
    }
}
