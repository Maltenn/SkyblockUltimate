package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.List;

/** One per activation. Both features observe every sidebar, even between score samples. */
final class RunClock {
    private String floor;
    private long seconds;
    private boolean started;

    boolean update(List<String> side) {
        String next = DungeonText.floor(side).orElse(null);
        var elapsed = DungeonText.seconds(side);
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
