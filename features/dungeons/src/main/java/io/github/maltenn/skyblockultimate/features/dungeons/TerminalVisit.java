package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;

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

    /**
     * The game can show a menu while its items still arrive from the top (6 in 100 menus of our live recordings, for one
     * tick). Terminals are framed with black panes, so without the last one part of the board is missing, and it would
     * look like a lost or a finished one.
     */
    static boolean filling(Menu menu) {
        return menu.item(0).filter(item -> item.itemId().equals("minecraft:black_stained_glass_pane")).isPresent()
                && menu.item(menu.slots() - 1).isEmpty();
    }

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
