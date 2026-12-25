package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import java.util.regex.Pattern;

/**
 * Whether a puzzle is over. A failed room opens again when somebody uses Architect's First Draft: the tab,
 * which showed the failure, goes back to an open puzzle. The chat can be ahead of the tab, so an open row
 * counts only after the tab itself has shown the end.
 */
final class PuzzleEnd {
    private boolean over;
    private boolean run;
    private boolean shown;
    private TabList last;

    boolean over() {
        return over;
    }

    void puzzle() {
        if (over) return;
        over = true;
        shown = false;
        last = null;
    }

    /** The tab itself shows the end. */
    void shown() {
        shown = over;
    }

    /** The boss or the end of the run: nothing opens again. */
    void run() {
        over = run = true;
    }

    void clear() {
        over = run = shown = false;
        last = null;
    }

    /** Call while over. True once, when the room is open again. */
    boolean reopened(TabList tab, PuzzleRows rows, Pattern name) {
        if (!over || run || tab == last) return false;
        last = tab;
        for (String state : rows.read(tab, DungeonText.PUZZLE.compiled(), name)) {
            if (!state.equals("✦")) {
                shown = true;
            } else if (shown) {
                clear();
                return true;
            }
            return false;
        }
        return false;
    }
}
