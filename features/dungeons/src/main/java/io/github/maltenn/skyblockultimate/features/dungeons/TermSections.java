package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Map;
import java.util.TreeMap;

/** A late /7 alone cannot distinguish sections 1, 3 and 4. Zero means unidentified. */
final class TermSections {
    record Split(int number, long millis) {}

    private final Map<String, Long> counts = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private int number, previous;
    /** The last counter shown. Unlike {@link #previous} it outlives the section. */
    private int shown, shownTotal;
    private Long start;
    private boolean ended;

    void greeting(long now) {
        number = 1;
        start = now;
    }

    int number() { return number; }
    boolean ended() { return ended; }
    long mine(String self) { return counts.getOrDefault(self, 0L); }
    long elapsed(long now) { return start == null ? -1 : now - start; }

    Split progress(String player, String action, int done, int total, long now) {
        if (ended) return null;
        // A device done ahead of its section leaves the counter as it was. A terminal or lever always
        // raises it, so for those a repeat means the section changed unseen.
        if (action.equals("completed a device") && (done == 0 || done == shown && total == shownTotal)) return null;
        shown = done;
        shownTotal = total;
        if (done <= previous || previous > 0 && number == 2 && total == 7) {
            start = null;
            if (number > 0) number++;
            if (number > 4) {
                ended = true;
                return null;
            }
        }
        if (total == 8 && number != 2) {
            if (number != 0 || previous > 0) start = null;
            number = 2;
        }
        if (action.equals("activated a terminal")) counts.merge(player, 1L, Long::sum);
        previous = done;
        if (done != total) return null;

        var split = new Split(number, elapsed(now));
        previous = 0;
        ended = number == 4;
        if (number > 0 && !ended) number++;
        start = ended ? null : now;
        return split;
    }
}
