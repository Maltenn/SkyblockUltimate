package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import static io.github.maltenn.skyblockultimate.features.garden.FortuneSnapshot.*;
import static io.github.maltenn.skyblockultimate.features.garden.FortuneCards.*;

class FortuneCardsTest {
    @Test void quietAndExpanded() {
        assertSame(Element.EMPTY, hud(null, true, true));
        assertSame(Element.EMPTY, hud(PREVIEW, false, true));
        assertTrue(hud(new Card("wheat", null, 0, null, List.of()), true, false).toString().contains("Open Stats & Equipment"));
        String small = hud(PREVIEW, true, false).toString();
        assertFalse(small.contains("Pests"));
        assertFalse(small.contains("Armor"));
        assertFalse(small.contains("Anita"));
        var expanded = hud(PREVIEW, true, true).toString();
        assertTrue(expanded.contains("Armor"));
        assertTrue(expanded.contains("Anita"));
        for (var source : Source.values()) {
            var card = new Card("wheat", new Total(100, source, 7200), 15,
                    new Breakdown(List.of(new Row("Other", -12)), -12), List.of());
            String text = hud(card, true, true).toString();
            assertTrue(text.contains("Pests") && text.contains("−15%"));
            assertEquals(source == Source.MENU, text.contains("counts as 85"));
            assertEquals(source == Source.MENU, text.contains("2h"));
            assertTrue(text.contains("Gear changed since the menu"));
        }
    }

    @Test void panelOrderAndAccent() {
        var menu = FortuneRead.equipment(FortuneReadTest.SCREEN, 1);
        String panel = panel(menu, "Wheat").toString();
        assertTrue(panel.indexOf("Potato") < panel.indexOf("Wheat"));
        assertFalse(panel.contains("Sunflower"), "the best five are enough");
        assertTrue(panel.contains("+8 more"), panel);
        assertTrue(panel(menu, "Sunflower").toString().contains("Sunflower"), "the crop on the field always shows");
        assertTrue(panel.contains(Ui.keyRow("Wheat", "564").toString()));
        assertTrue(panel.contains("Farming Fortune"));
    }
}
