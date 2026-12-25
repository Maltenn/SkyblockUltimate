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

    @Test void longNamesWidenTheListWhereThereIsRoom() {
        assertEquals(94, MenuButtonsLayout.fit(CHEST, 960, 540, 14, List.of(), "side", 94).occupied().width());
        assertEquals(82, MenuButtonsLayout.fit(CHEST, 960, 540, 14, List.of(), "side", 60).occupied().width());
        assertEquals(106, MenuButtonsLayout.fit(CHEST, 960, 540, 14, List.of(), "side", 300).occupied().width());
        // 90 pixels beside the menu: the names are cut before the list is given up.
        var tight = MenuButtonsLayout.fit(new Rect(90, 24, 176, 222), 356, 270, 14, List.of(), "side", 100);
        assertEquals(82, tight.occupied().width());
        // A 533 pixel window with the recipe book open: the book stands left of the inventory.
        var book = MenuButtonsLayout.fit(new Rect(255, 67, 176, 166), 533, 300, 14, List.of(), "side", 100);
        assertEquals("right", book.side());
        assertEquals(82, book.occupied().width());
    }

    @Test
    void onlyAPageButtonShowsANumber() {
        assertEquals("2", MenuButtonsHost.number("2"));
        assertEquals("1", MenuButtonsHost.number("1 \u2713 \u2605"));
        assertEquals("12", MenuButtonsHost.number("Page 12"));
        assertEquals("", MenuButtonsHost.number("Storage"));
        assertEquals("", MenuButtonsHost.number("100 coins"));
    }
}
