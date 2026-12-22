package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.List;
import java.util.regex.Matcher;

/** One per activation. Both features observe every sidebar, even between score samples. */
final class RunClock {
    private Matcher floorMatch;
    private Matcher timeMatch;
    private String floor;
    private long seconds;
    private boolean started;

    boolean update(List<String> side) {
        // Matchers are private to this clock. Follow live overrides and kill switches.
        var floors = DungeonText.FLOOR.compiled();
        var times = DungeonText.TIME.compiled();
        if (floorMatch == null || floorMatch.pattern() != floors) floorMatch = floors.matcher("");
        if (timeMatch == null || timeMatch.pattern() != times) timeMatch = times.matcher("");
        String next = DungeonText.find(side, floorMatch).map(m -> m.group("floor")).orElse(null);
        var elapsed = DungeonText.seconds(DungeonText.find(side, timeMatch));
        started = next != null && elapsed.orElse(0) > 0;
        if (next == null) {
            return false;
        }
        boolean reset = !next.equals(floor) || elapsed.orElse(seconds) < seconds;
        floor = next;
        seconds = elapsed.orElse(reset ? 0 : seconds);
        return reset;
    }

    boolean started() {
        return started;
    }

    long seconds() {
        return seconds;
    }

    String floor() {
        return floor;
    }
}
