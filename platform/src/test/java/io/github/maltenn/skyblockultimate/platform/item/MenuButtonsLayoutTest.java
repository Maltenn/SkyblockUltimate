package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.List;
import org.junit.jupiter.api.Test;

class MenuButtonsLayoutTest {
    private static final Rect CHEST = new Rect(392, 187, 176, 166);
    /** Six rows at GUI scale 4: 24 pixels above and below. */
    private static final Rect TALL = new Rect(152, 24, 176, 222);

    @Test void tabsStandOnBothEdgesInsideTheMenusWidth() {
        for (Rect frame : List.of(CHEST, TALL)) {
            var layout = MenuButtonsLayout.fit(frame, 960, frame == TALL ? 270 : 540, 14, List.of(), "top");
            assertEquals("top", layout.side());
            assertEquals(7, layout.tabs().stream().filter(t -> t.bottom() == frame.y()).count());
            assertEquals(7, layout.tabs().stream().filter(t -> t.y() == frame.bottom()).count());
            for (var tab : layout.tabs()) {
                assertTrue(tab.x() >= frame.x() && tab.right() <= frame.right());
            }
        }
    }

    @Test void aFewTabsStayOnTop() {
        var layout = MenuButtonsLayout.fit(CHEST, 960, 540, 8, List.of(), "top");
        assertTrue(layout.tabs().stream().allMatch(t -> t.bottom() == CHEST.y()));
    }

    @Test void theSideListIsAsTallAsTheMenu() {
        for (Rect frame : List.of(CHEST, TALL)) {
            for (int count : new int[] {4, 9, 14}) {
                var layout = MenuButtonsLayout.fit(frame, 960, 540, count, List.of(), "side");
                assertEquals("right", layout.side());
                assertEquals(frame.y(), layout.occupied().y());
                assertEquals(frame.height(), layout.occupied().height());
                assertTrue(layout.tabs().getLast().bottom() <= layout.occupied().bottom() - 3);
            }
        }
        var left = MenuButtonsLayout.fit(CHEST, 960, 540, 14, List.of(new Rect(580, 190, 100, 100)), "side");
        assertEquals("left", left.side());
        assertFalse(left.occupied().intersects(CHEST));
    }

    @Test void namedRowsKeepTheMenusWidthAndFallBackWithoutRoom() {
        var layout = MenuButtonsLayout.fit(CHEST, 960, 540, 14, List.of(), "named");
        assertEquals("named", layout.side());
        assertEquals(CHEST.x(), layout.tabs().getFirst().x());
        assertEquals(CHEST.right(), layout.tabs().get(3).right());
        // A tall menu: one row over it and one under it, all on the screen.
        Rect tall = new Rect(152, 25, 176, 220);
        var split = MenuButtonsLayout.fit(tall, 480, 270, 14, List.of(), "named");
        assertEquals("named", split.side());
        for (var tab : split.tabs()) {
            assertFalse(tab.intersects(tall));
            assertTrue(tab.x() >= 0 && tab.y() >= 0 && tab.right() <= 480 && tab.bottom() <= 270);
        }
    }
}
