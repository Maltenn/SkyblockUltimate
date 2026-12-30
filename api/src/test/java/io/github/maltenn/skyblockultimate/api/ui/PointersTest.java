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
            for (var run : Pointers.you(way[0]).runs()) {
                int argb = ((ColorRef.Fixed) run.color()).argb();
                if (argb == 0xFFFFFFFF) dots[0] += run.width();
                else if ((argb & 0xFFFFFF) == 0xFFFFFF) for (int i = 0; i < run.width(); i++) {
                    sum[0] += run.x() + i - Pointers.YOU / 2;
                    sum[1] += run.y() - Pointers.YOU / 2;
                }
            }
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
        return ((Element.Pixels) ((Element.Box) ((Element.Stack) you).children().get(1)).child()).width();
    }

    @Test
    void atAnEdgeTheViewIsCutAndTheDotStays() {
        assertEquals(43, left(Pointers.you(MAP, 100, 60, 50, 30, 0)));
        assertEquals(15, width(Pointers.you(MAP, 100, 60, 50, 30, 0)));
        var edge = Pointers.you(MAP, 100, 60, 2.5f, 30, 0);
        assertEquals(0, left(edge));
        assertEquals(10, width(edge));
        assertEquals(9, width(Pointers.you(MAP, 100, 60, 98.5f, 30, 0)));
        var outside = Pointers.you(MAP, 100, 60, 400, 30, 0);
        assertTrue(left(outside) + width(outside) <= 100);
    }

    private static Element picture(Element you) {
        return ((Element.Box) ((Element.Stack) you).children().get(1)).child();
    }

    @Test
    void alongAnEdgeTheCutPictureIsMadeOnce() {
        var first = picture(Pointers.you(MAP, 100, 60, 30, 2.5f, 90));
        assertSame(first, picture(Pointers.you(MAP, 100, 60, 60, 2.5f, 90)));
        var corner = picture(Pointers.you(MAP, 100, 60, 2.5f, 2.5f, 90));
        assertNotEquals(first, corner);
        assertNotEquals(corner, picture(Pointers.you(MAP, 100, 60, 2.5f, 2.5f, 180)));
        assertEquals(first, picture(Pointers.you(MAP, 100, 60, 30, 2.5f, 90)));
    }

    @Test
    void everyDirectionHasItsOwnArrow() {
        List<Element> seen = new ArrayList<>();
        for (int i = 0; i < Pointers.TURNS; i++) {
            var arrow = Pointers.arrow(17, i * 22.5, ThemeTokens.TEXT);
            for (var other : seen) assertNotEquals(other, arrow);
            seen.add(arrow);
        }
        // A small one has eight: up fills the top of the middle column, right the end of the middle row.
        assertSame(Pointers.arrow(9, 0, ThemeTokens.TEXT), Pointers.arrow(9, 10, ThemeTokens.TEXT));
        var up = Pointers.arrow(9, 0, ThemeTokens.TEXT).runs().getFirst();
        assertEquals(new Element.Pixels.Run(4, 0, 1, 1, ThemeTokens.TEXT), up);
        assertTrue(Pointers.arrow(9, 90, ThemeTokens.TEXT).runs().stream().anyMatch(r -> r.y() == 4 && r.x() + r.width() == 9));
        var corner = Pointers.arrow(9, 45, ThemeTokens.TEXT).runs().getFirst();
        assertEquals(9, corner.x() + corner.width());
        assertEquals(0, corner.y());
        assertSame(MAP, Pointers.you(MAP, 0, 0, 0, 0, 0));
    }
}
