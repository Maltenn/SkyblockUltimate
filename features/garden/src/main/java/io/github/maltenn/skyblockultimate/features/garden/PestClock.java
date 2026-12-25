package io.github.maltenn.skyblockultimate.features.garden;

import java.util.OptionalLong;

/**
 * When pests can spawn again. The tab list lags by a few seconds and may round down to whole minutes,
 * so a deadline moves only when a reading contradicts it. One warning belongs to one spawn.
 */
final class PestClock {
    private static final long LAG = 6_000;
    private static final long MINUTE = 60_000;

    private enum State { UNKNOWN, WAITING, READY }

    private State state = State.UNKNOWN;
    private long ends;
    /** False while only whole minutes were shown: the end is then up to a minute early. */
    private boolean exact;
    private boolean armed;
    private boolean told;
    private long toldAt;
    /** When the warning was last said, 0 once the player has answered it. */
    private long remindedAt;

    static boolean ready(String text) {
        var match = GardenPatterns.PEST_COOLDOWN.compiled().matcher(text.strip());
        return match.matches() && match.group("ready") != null;
    }

    void read(String text, long now) {
        var match = GardenPatterns.PEST_COOLDOWN.compiled().matcher(text.strip());
        if (!match.matches()) {
            unknown();
        } else if (match.group("ready") != null) {
            state = State.READY;
        } else if (match.group("max") != null) {
            full();
        } else {
            waiting(match.group("time"), now);
        }
    }

    private void waiting(String time, long now) {
        long shown = now + GardenTab.seconds(time).orElseThrow() * 1000;
        boolean seconds = time.contains("s");
        boolean known = state == State.WAITING;
        if (seconds) {
            if (!known || !exact || shown > ends + LAG || shown < ends - 1000) ends = shown;
            exact = true;
        } else if (!known || ends < shown - LAG || ends > shown + MINUTE) {
            ends = shown + MINUTE;
            exact = false;
        }
        state = State.WAITING;
        // Changing gear also restarts or shortens the cooldown: that is not a new spawn right away.
        if (told && now - toldAt >= MINUTE && ends - now >= MINUTE) told = false;
        if (!told) armed = true;
    }

    /** The next spawn waits for the player to kill some, not for the clock. */
    void full() {
        unknown();
        armed = false;
        told = false;
    }

    /** The tab list no longer says, for example because the player hid the widget. */
    void unknown() {
        state = State.UNKNOWN;
    }

    void spawned() {
        answered();
        armed = false;
        told = false;
    }

    /** The first reading after a warp: what is ready by now became so while the player was away. */
    void arrived(long now) {
        answered();
        if (left(now).orElse(1) == 0) armed = false;
    }

    /** Seconds until pests can spawn, 0 when they can; empty while that is not known to the second. */
    OptionalLong left(long now) {
        return switch (state) {
            case READY -> OptionalLong.of(0);
            case WAITING -> exact ? OptionalLong.of(Math.max(0, (ends - now + 999) / 1000)) : OptionalLong.empty();
            case UNKNOWN -> OptionalLong.empty();
        };
    }

    /** The seconds to announce, once per spawn, when no more than {@code lead} are left. */
    OptionalLong warn(long lead, long now) {
        OptionalLong left = left(now);
        if (!armed || left.isEmpty() || left.getAsLong() > lead) return OptionalLong.empty();
        armed = false;
        told = true;
        toldAt = now;
        remindedAt = now;
        return left;
    }

    /** The player went for the gear, or needs it no more. */
    void answered() {
        remindedAt = 0;
    }

    /** The seconds to say again, {@code every} seconds after the last time, until {@link #answered}. */
    OptionalLong repeat(long every, long now) {
        if (every <= 0 || remindedAt == 0 || now - remindedAt < every * 1000) return OptionalLong.empty();
        OptionalLong left = left(now);
        // Unknown again, or a new cooldown runs: this warning is over.
        if (left.isEmpty() || !told || left.getAsLong() * 1000 > MINUTE) {
            answered();
            return OptionalLong.empty();
        }
        remindedAt = now;
        return left;
    }
}
