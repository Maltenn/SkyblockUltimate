package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** When this profile last did what, in epoch seconds, so that the card only asks for things the player does. */
final class WaitingHabits {
    private static final long HOUR = 3_600, DAY = 24 * HOUR;
    /** Not done for this long, it is no habit any more. */
    private static final long HABIT = 14 * DAY;

    private final Map<String, Long> last = new TreeMap<>();

    WaitingHabits(String saved) {
        for (String part : saved.split(";")) {
            int split = part.indexOf('=');
            if (split < 1 || !part.substring(split + 1).matches("\\d{1,12}")) continue;
            last.put(part.substring(0, split), Long.parseLong(part.substring(split + 1)));
        }
    }

    /** Returns whether it is worth saving: something that goes on is noted once an hour. */
    boolean did(String what, long now) {
        Long before = last.get(what);
        if (before != null && now >= before && now - before < HOUR) return false;
        last.put(what, now);
        return true;
    }

    /** Something done at one moment, from which its next time counts. */
    void doneNow(String what, long now) {
        last.put(what, now);
    }

    boolean within(String what, long now, long seconds) {
        Long at = last.get(what);
        return at != null && now - at < seconds;
    }

    boolean daily(String what, long now) {
        return within(what, now, HABIT);
    }

    /** Done before, but not in the last 24 hours. */
    boolean openAgain(String what, long now) {
        return daily(what, now) && !within(what, now, DAY);
    }

    String encode() {
        return last.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining(";"));
    }
}
