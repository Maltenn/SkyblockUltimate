package io.github.maltenn.skyblockultimate.features.dungeons;

/**
 * One visit to a terminal. Hypixel answers each click by closing the screen and opening it again, so the same
 * unsolved terminal showing its board again within half a second is still the same visit.
 */
final class TerminalVisit {
    enum Step { SAME, REOPENED, NEW }

    static final int REOPEN_MS = 500;

    private String title = "";
    private boolean fresh = true;
    private boolean cleared;
    private boolean closed = true;
    private long closedAt;
    private long openedAt;
    private long start;
    private int done;

    /** A screen opened, whichever it is. */
    void opened(long now) {
        closed(now);
        openedAt = now;
        fresh = true;
    }

    /** No screen is open any more. */
    void closed(long now) {
        if (closed) return;
        closed = true;
        closedAt = now;
    }

    /** The terminal's board can be read. */
    Step board(String name, long now) {
        if (!fresh) return Step.SAME;
        boolean again = !cleared && name.equals(title) && now - closedAt <= REOPEN_MS;
        fresh = closed = false;
        if (again) return Step.REOPENED;
        title = name;
        cleared = false;
        start = openedAt;
        done = 0;
        return Step.NEW;
    }

    /** Remembers how much is done and gives what was done before. */
    int done(int now) {
        int before = done;
        done = now;
        return before;
    }

    /** True once per visit. */
    boolean clear() {
        if (cleared) return false;
        cleared = true;
        return true;
    }

    double seconds(long now) {
        return Math.max(0, now - start) / 1000.0;
    }
}
