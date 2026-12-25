package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;

class PracticeBoardsTest {
    @Test
    void realLayoutsAndSolvablePlans() {
        var random = new Random(738);
        var letters = new TreeSet<Character>();
        var dyes = new HashSet<String>();
        for (var kind : PracticeKind.values()) {
            for (int i = 0; i < 500; i++) {
                var board = PracticeBoards.create(kind, random, 10);
                var menu = board.asMenu();
                assertEquals(kind.id(), TermKind.of(menu).orElseThrow().id());
                assertFalse(board.solved());
                assertTrue(board.bestClicks() > 0);
                switch (kind) {
                    case ORDER -> {
                        var order = OrderBoard.read(menu, 0).orElseThrow();
                        assertEquals(14, order.total());
                        int n = 0;
                        for (var pane : order.panes()) {
                            assertEquals(++n, pane.number());
                            assertFalse(pane.done());
                            assertTrue(pane.slot() / 9 >= 1 && pane.slot() / 9 <= 2);
                            assertTrue(pane.slot() % 9 >= 1 && pane.slot() % 9 <= 7);
                        }
                    }
                    case PANES -> {
                        var panes = PaneBoard.read(menu).orElseThrow();
                        assertEquals(15, panes.total());
                        assertEquals(board.bestClicks(), PaneSolver.solve(panes, PaneRule.SINGLE).orElseThrow().size());
                    }
                    case STARTS_WITH -> {
                        var letter = StartsWith.read(menu).orElseThrow();
                        letters.add(letter.letter());
                        assertEquals(21, letter.targets().size() + letter.others().size());
                        assertEquals(board.bestClicks(), letter.targets().size());
                        var pattern = MenuTypes.ALL.stream().filter(t -> t.id().equals(menu.type())).findFirst()
                                .orElseThrow().pattern().compiled().matcher(menu.title());
                        assertTrue(pattern.matches());
                        assertEquals(menu.titleDetail().orElseThrow(), pattern.group("detail"));
                    }
                    case COLOR -> {
                        var color = ColorBoard.read(menu).orElseThrow();
                        dyes.add(color.colour());
                        assertEquals(28, color.targets().size() + color.others().size());
                        assertEquals(board.bestClicks(), color.targets().size());
                        if (color.colour().equals("light_gray")) assertTrue(menu.title().contains("SILVER"));
                    }
                    case SAME_COLOR -> {
                        var steps = SameColorBoard.read(menu).orElseThrow().steps();
                        assertEquals(Set.of(12, 13, 14, 21, 22, 23, 30, 31, 32), steps.keySet());
                        assertEquals(board.bestClicks(), ColorCycle.plan(steps, true).total());
                    }
                    case MELODY -> assertEquals(3, board.bestClicks());
                }
            }
        }
        assertEquals(11, letters.size());
        assertEquals(16, dyes.size());
    }

    @Test
    void constantRandomCannotTrapGenerator() {
        for (var kind : List.of(PracticeKind.PANES, PracticeKind.SAME_COLOR)) {
            assertFalse(PracticeBoards.create(kind, () -> 0L, 10).solved());
        }
    }
}
