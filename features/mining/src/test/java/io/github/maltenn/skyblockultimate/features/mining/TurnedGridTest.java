package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.HollowsGrid.SIDE;
import static io.github.maltenn.skyblockultimate.features.mining.TurnedGrid.WIDTH;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class TurnedGridTest {
    private static HollowsMapModel turned(int turn) {
        var m = HollowsMapModel.PREVIEW;
        return new HollowsMapModel(m.zones(), m.walked(), m.pins(), 3 * SIDE + 30, m.player(), m.heading(), m.here(), m.below(),
                m.wanted(), m.size(), m.search(), m.missing(), m.tracking(), turn);
    }

    @Test
    void headingGoesToTheTop() {
        assertEquals(0, HollowsMapModel.turn(180));
        assertEquals(6, HollowsMapModel.turn(-90));
        assertEquals(12, HollowsMapModel.turn(0));
        assertEquals(18, HollowsMapModel.turn(90));
        int eastMiddle = 16 * SIDE + 31;
        assertTrue(TurnedGrid.place(eastMiddle, 0) % WIDTH > 36);
        assertTrue(TurnedGrid.place(eastMiddle, 6) / WIDTH < 9, "facing east, the east side is on top");
        assertTrue(TurnedGrid.place(eastMiddle, 12) % WIDTH < 9);
        assertEquals("↑", turned(0).north());
        assertEquals("←", turned(6).north());
        assertEquals("↓", turned(12).north());
    }

    @Test
    void everyAngleKeepsTheWholeMapAndWhatMatters() {
        for (int turn = 0; turn < HollowsMapModel.STEPS; turn++) {
            var model = turned(turn);
            int[] cells = TurnedGrid.cells(model);
            long shown = Arrays.stream(cells).filter(c -> c >= 0).distinct().count();
            assertTrue(shown > HollowsGrid.TOTAL * .8, turn + ": " + shown);
            for (int corner : new int[] {0, SIDE - 1, SIDE * (SIDE - 1), SIDE * SIDE - 1}) {
                int at = TurnedGrid.place(corner, turn);
                assertTrue(at % WIDTH > 0 || at / WIDTH > 0);
            }
            for (var pin : model.pins()) assertTrue(IntStream.of(cells).anyMatch(c -> c == pin.start()));
            assertTrue(IntStream.of(cells).anyMatch(c -> c == model.compass()));
        }
        for (int player = 0; player < HollowsGrid.TOTAL; player++) {
            var m = HollowsMapModel.PREVIEW;
            var model = new HollowsMapModel(m.zones(), m.walked(), m.pins(), -1, player, m.heading(), m.here(), m.below(),
                    m.wanted(), m.size(), m.search(), m.missing(), m.tracking(), player % HollowsMapModel.STEPS);
            assertTrue(TurnedGrid.cells(model)[TurnedGrid.place(player, model.turn())] >= 0, "player in cell " + player);
        }
        var grid = assertInstanceOf(Element.Flow.class, HollowsMapCard.grid(turned(5)));
        assertEquals(WIDTH, grid.children().size());
        assertEquals(HollowsTerrain.SIDE, assertInstanceOf(Element.Flow.class, HollowsMapCard.grid(HollowsMapModel.PREVIEW)).children().size());
    }
}
