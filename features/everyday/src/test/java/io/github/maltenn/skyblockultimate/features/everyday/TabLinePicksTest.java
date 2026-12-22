package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class TabLinePicksTest {
    @Test
    void roundTripAndBadInput() {
        var picks = new TabLinePicks("bad;x=-1;y=0;z=1,,2;commissions=1,3;powders=all");
        assertEquals("commissions=1,3;powders=all", picks.save());
        assertFalse(picks.set("powders", "1,default"));
        assertTrue(picks.set("powders", "default"));
        assertEquals("commissions=1,3", picks.save());
        assertFalse(picks.set("x", "1;other=2"));
    }

    @Test
    void labelOrderAndDetails() {
        var lines = List.of("Mithril: 40", "Other", "Goblin Slayer: 40%");
        var picks = new TabLinePicks("test=Goblin Slayer,MITHRIL");
        assertEquals(List.of(lines.getLast(), lines.getFirst()),
                TabLinePicks.select(lines, picks.choice("test"), 6, false));
        assertEquals(List.of(lines.getLast()), TabLinePicks.select(lines, List.of("3", "1"), 1, false));
        assertEquals(3, TabLinePicks.select(lines, List.of("3", "1"), 1, true).size());
    }
}
