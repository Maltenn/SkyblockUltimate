package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.List;
import org.junit.jupiter.api.Test;

class MenuButtonsLayoutTest {
    @Test void centeredRowsAtScaleTwo() {
        var layout = MenuButtonsLayout.fit(new Rect(392, 187, 176, 166), 960, 540, 14, List.of(), "auto");
        assertEquals("below", layout.side());
        assertEquals(42, layout.occupied().height());
        assertEquals(14, layout.tabs().size());
    }

    @Test void shortWindowAndBlockedRail() {
        Rect frame = new Rect(152, 25, 176, 220);
        Rect search = new Rect(22, 4, 125, 14);
        Rect panel = new Rect(334, 30, 140, 200);
        assertEquals("right", MenuButtonsLayout.fit(frame, 480, 270, 16, List.of(search), "auto").side());
        var left = MenuButtonsLayout.fit(frame, 480, 270, 16, List.of(search, panel), "auto");
        assertEquals("left", left.side());
        assertEquals(16, left.tabs().size());
        for (var tab : left.tabs()) {
            assertFalse(tab.intersects(search) || tab.intersects(panel) || tab.intersects(frame));
            assertTrue(tab.bottom() <= 268);
        }
    }
}
