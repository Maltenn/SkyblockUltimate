package io.github.maltenn.skyblockultimate.api.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PointersTest {
    private static final Element MAP = new Element.Spacer(100, 60);

    @Test
    void theArrowSignsAreEighthsOfATurn() {
        assertEquals(0, Pointers.degrees("↑"));
        assertEquals(90, Pointers.degrees("→"));
        assertEquals(180, Pointers.degrees("↓"));
        assertEquals(315, Pointers.degrees("↖"));
        assertEquals(-1, Pointers.degrees(""));
        assertEquals(-1, Pointers.degrees("north"));
        assertEquals(0, Pointers.turn(355));
        assertEquals(12, Pointers.turn(-90));
    }

    /** The view lies on the side the player looks to. */
    @Test
    void theViewIsWhereThePlayerLooks() {
        double[][] ways = {{0, 0, -1}, {90, 1, 0}, {180, 0, 1}, {270, -1, 0}, {45, .7, -.7}};
        for (double[] way : ways) {
            double[] sum = new double[2];
            int[] dots = new int[1];
            Pointers.you(way[0], (x, y, w, h, color) -> {
                int argb = ((ColorRef.Fixed) color).argb();
                if (argb == 0xFFFFFFFF) dots[0] += w * h;
                else if ((argb & 0xFFFFFF) == 0xFFFFFF) for (int i = 0; i < w; i++) {
                    sum[0] += x + i;
                    sum[1] += y;
                }
            });
            assertEquals(9, dots[0]);
            double far = Math.hypot(sum[0], sum[1]);
            assertEquals(way[1], sum[0] / far, .1);
            assertEquals(way[2], sum[1] / far, .1);
        }
    }

    private static float left(Element you) {
        return ((Element.Box) ((Element.Stack) you).children().get(1)).style().padding().left();
    }

    private static int width(Element you) {
        var dot = (Element.Flow) ((Element.Box) ((Element.Stack) you).children().get(1)).child();
        int wide = 0;
        for (var run : ((Element.Flow) dot.children().getFirst()).children()) {
            wide += (int) (run instanceof Element.Bar b ? b.width() : ((Element.Spacer) run).width());
        }
        return wide;
    }

    @Test
    void atAnEdgeTheViewIsCutAndTheDotStays() {
        assertEquals(50 - 7.5f, left(Pointers.you(MAP, 100, 60, 50, 30, 0)));
        assertEquals(15, width(Pointers.you(MAP, 100, 60, 50, 30, 0)));
        var edge = Pointers.you(MAP, 100, 60, 2.5f, 30, 0);
        assertEquals(0, left(edge));
        assertEquals(10, width(edge));
        assertEquals(9, width(Pointers.you(MAP, 100, 60, 98.5f, 30, 0)));
        var outside = Pointers.you(MAP, 100, 60, 400, 30, 0);
        assertTrue(left(outside) + width(outside) <= 100);
    }

    @Test
    void everyDirectionHasItsOwnArrow() {
        List<Element> seen = new ArrayList<>();
        for (int i = 0; i < Pointers.TURNS; i++) {
            var arrow = Pointers.arrow(9, i * 22.5, ThemeTokens.TEXT);
            for (var other : seen) assertNotEquals(other, arrow);
            seen.add(arrow);
        }
        assertSame(MAP, Pointers.you(MAP, 0, 0, 0, 0, 0));
    }
}
