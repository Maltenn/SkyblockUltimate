package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class MapPuzzleLinksTest {
    private final MapPuzzleLinks links = new MapPuzzleLinks();
    private void tab(PuzzleEntry.State state, long time) {
        links.tab(new MapPuzzleLinks.Board(List.of(new PuzzleEntry("Three Weirdos", "three", state, "", 0, 0))), time);
    }
    private void solve(long time) {
        tab(PuzzleEntry.State.OPEN, 0);
        tab(PuzzleEntry.State.SOLVED, 1000);
        links.changed(new MapRoom(List.of(2), Kind.PUZZLE, State.WHITE, ""), time);
    }

    @Test void justOne() {
        solve(500);
        assertTrue(links.resolve(4001));
        assertEquals("Three Weirdos", links.name(2));
    }
    @Test void ambiguous() {
        solve(1200);
        links.changed(new MapRoom(List.of(4), Kind.PUZZLE, State.WHITE, ""), 3900);
        assertFalse(links.resolve(4001));
        assertFalse(links.resolve(7500));
        assertTrue(links.name(2).isEmpty());
    }
    @Test void late() {
        solve(4001);
        assertFalse(links.resolve(8000));
    }
}
