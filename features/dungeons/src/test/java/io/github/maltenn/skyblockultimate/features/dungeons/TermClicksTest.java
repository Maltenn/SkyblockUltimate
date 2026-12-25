package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TermClicksTest {
    /** What a player who follows the helper clicks next: slot and button, or null when nothing is marked. */
    private static int[] next(TermKind kind, Menu view, int[] held) {
        return switch (kind) {
            case ORDER -> OrderBoard.read(view, 0).orElseThrow().nextSlots().stream().findFirst()
                    .map(s -> new int[] {s, 0}).orElse(null);
            case PANES -> PaneSolver.solve(PaneBoard.read(view).orElseThrow(), PaneRule.SINGLE).orElseThrow().stream()
                    .findFirst().map(s -> new int[] {s, 0}).orElse(null);
            case STARTS_WITH -> StartsWith.read(view).orElseThrow().targets().stream().findFirst()
                    .map(s -> new int[] {s, 0}).orElse(null);
            case COLOR -> ColorBoard.read(view).orElseThrow().targets().stream().findFirst()
                    .map(s -> new int[] {s, 0}).orElse(null);
            case SAME_COLOR -> {
                var plan = ColorCycle.plan(SameColorBoard.read(view).orElseThrow().steps(), true, held[0]);
                held[0] = plan.target();
                yield plan.clicks().entrySet().stream().filter(e -> e.getValue() != 0).findFirst()
                        .map(e -> new int[] {e.getKey(), e.getValue() < 0 ? 1 : 0}).orElse(null);
            }
            case MELODY -> null;
        };
    }

    private record Answer(long at, int[] click) {}

    /** A server some ticks away that loses some clicks. Whoever follows the marks always gets there. */
    @ParameterizedTest
    @EnumSource(value = TermKind.class, names = "MELODY", mode = EnumSource.Mode.EXCLUDE)
    void followingTheMarksSolvesEveryBoardAtAnyPing(TermKind kind) {
        var random = new Random(99);
        for (int run = 0; run < 400; run++) {
            var server = PracticeBoards.create(PracticeKind.valueOf(kind.name()), random, 10);
            var clicks = new TermClicks(kind);
            clicks.server(server.asMenu());
            int ping = random.nextInt(1, 10) * 50;
            boolean lossy = run % 2 == 1;
            var queue = new ArrayDeque<Answer>();
            int[] held = {-1};
            long now = 0;
            for (; !server.solved() && now < 600_000; now += 50) {
                while (!queue.isEmpty() && queue.getFirst().at() <= now) {
                    var click = queue.removeFirst().click();
                    server.click(click[0], click[1]);
                    // Two changes can arrive as one picture.
                    if (random.nextInt(4) > 0 || queue.isEmpty()) clicks.server(server.asMenu());
                }
                clicks.expire(now);
                var step = next(kind, clicks.view(), held);
                if (step == null || random.nextBoolean()) continue;
                assertTrue(clicks.click(step[0], step[1], true, now), "the terminal takes a marked slot");
                if (!lossy || random.nextInt(10) > 0) queue.add(new Answer(now + ping, step));
            }
            assertTrue(server.solved(), kind + " run " + run);
            if (!lossy) {
                assertEquals(0, server.misses(), kind + " run " + run);
                assertEquals(server.bestClicks(), server.clicks());
            }
        }
    }

    private static MenuItem named(int slot, String id, String name, boolean glint) {
        return new MenuItem(slot, "minecraft:" + id, Optional.empty(), 1, name, List.of(), glint);
    }

    private static Menu letter(MenuItem... items) {
        return new Menu("terminal_starts_with", "What starts with: 'E'?", Optional.of("E"), 45, List.of(items));
    }

    private static List<Integer> targets(TermClicks clicks) {
        return StartsWith.read(clicks.view()).orElseThrow().targets();
    }

    @Test
    void alwaysShinyItemIsRememberedUntilItLooksLost() {
        var bottle = named(10, "experience_bottle", "Experience Bottle", true);
        var clicks = new TermClicks(TermKind.STARTS_WITH);
        clicks.server(letter(bottle, named(11, "egg", "Egg", false), named(12, "stone", "Stone", false)));
        assertEquals(List.of(10, 11), targets(clicks));
        // Also without instant marks: nothing else would ever tell.
        assertTrue(clicks.click(10, 0, false, 0));
        assertEquals(List.of(11), targets(clicks));
        assertFalse(clicks.click(10, 0, false, 0));
        assertFalse(clicks.settled());
        assertFalse(clicks.expire(5000));
        clicks.server(letter(bottle, named(11, "egg", "Egg", true), named(12, "stone", "Stone", false)));
        assertEquals(List.of(), targets(clicks));
        assertTrue(clicks.expire(5000));
        assertEquals(List.of(10), targets(clicks));
    }

    @Test
    void resetBringsAlwaysShinyItemsBackButALiftedItemDoesNot() {
        var bottle = named(10, "experience_bottle", "Experience Bottle", true);
        var done = named(11, "egg", "Egg", true);
        var left = named(12, "emerald", "Emerald", false);
        var clicks = new TermClicks(TermKind.STARTS_WITH);
        clicks.server(letter(bottle, done, left));
        clicks.click(10, 0, true, 0);
        clicks.server(letter(bottle, left));
        assertEquals(List.of(12), targets(clicks));
        clicks.server(letter(bottle, done, left));
        clicks.server(letter(bottle, named(11, "egg", "Egg", false), left));
        assertEquals(List.of(10, 11, 12), targets(clicks));
    }

    /** Whoever keeps clicking never waits long enough for the time limit. A later answer tells as well. */
    @Test
    void laterAnswerShowsAnEarlierClickWasLost() {
        var clicks = new TermClicks(TermKind.STARTS_WITH);
        var egg = named(10, "egg", "Egg", false);
        var emerald = named(11, "emerald", "Emerald", false);
        var elytra = named(12, "elytra", "Elytra", false);
        clicks.server(letter(egg, emerald, elytra));
        assertTrue(clicks.click(10, 0, true, 0));
        assertTrue(clicks.click(11, 0, true, 100));
        clicks.server(letter(egg, named(11, "emerald", "Emerald", true), elytra));
        assertTrue(clicks.click(12, 0, true, 200));
        assertFalse(clicks.expire(200));
        assertEquals(List.of(), targets(clicks));
        assertTrue(clicks.expire(200 + TermClicks.PASSED));
        assertEquals(List.of(10), targets(clicks));
        // The newest click still waits for its own answer.
        assertFalse(clicks.settled());
    }

    @Test
    void answersOfOneMomentInTwoPicturesLoseNothing() {
        var clicks = new TermClicks(TermKind.STARTS_WITH);
        var egg = named(10, "egg", "Egg", false);
        var emerald = named(11, "emerald", "Emerald", false);
        clicks.server(letter(egg, emerald));
        clicks.click(10, 0, true, 0);
        clicks.click(11, 0, true, 50);
        clicks.server(letter(egg, named(11, "emerald", "Emerald", true)));
        assertFalse(clicks.expire(100));
        clicks.server(letter(named(10, "egg", "Egg", true), named(11, "emerald", "Emerald", true)));
        assertFalse(clicks.expire(400));
        assertTrue(clicks.settled());
        assertEquals(List.of(), targets(clicks));
    }

    @Test
    void lostClickComesBackAndLiftedPaneStays() {
        var clicks = new TermClicks(TermKind.ORDER);
        var one = PracticeBoards.pane(11, "red", 1);
        var two = PracticeBoards.pane(12, "red", 2);
        clicks.server(new Menu(Menu.UNKNOWN, "Click in order!", Optional.empty(), 36, List.of(one, two)));
        assertFalse(clicks.click(12, 0, true, 0));
        assertFalse(clicks.click(11, 0, false, 0), "off");
        assertTrue(clicks.click(11, 0, true, 0));
        clicks.server(new Menu(Menu.UNKNOWN, "Click in order!", Optional.empty(), 36, List.of(two)));
        var board = OrderBoard.read(clicks.view(), 0).orElseThrow();
        assertEquals(2, board.total());
        assertEquals(List.of(12), board.nextSlots());
        assertFalse(clicks.expire(TermClicks.WAIT - 1));
        clicks.server(new Menu(Menu.UNKNOWN, "Click in order!", Optional.empty(), 36, List.of(one, two)));
        assertFalse(clicks.settled());
        assertTrue(clicks.expire(TermClicks.WAIT));
        assertTrue(clicks.settled());
        assertEquals(List.of(11), OrderBoard.read(clicks.view(), 0).orElseThrow().nextSlots());
    }
}
