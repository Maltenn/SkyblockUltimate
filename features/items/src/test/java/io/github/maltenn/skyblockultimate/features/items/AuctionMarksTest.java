package io.github.maltenn.skyblockultimate.features.items;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.FairPrice.*;
import static org.junit.jupiter.api.Assertions.*;

class AuctionMarksTest {
    @Test
    void colorsAndLabels() {
        var colors = Map.of(Level.STEAL, 0x7050FA7B, Level.CHEAP, 0x4050FA7B,
                Level.OVER, 0x40FF9E64, Level.FAR_OVER, 0x70F7768E);
        for (Level level : Level.values()) {
            var v = new Verdict(level, 45, 100, "3d", false, "");
            var marks = AuctionMarks.marks(Map.of(9, v), false);
            if (!colors.containsKey(level)) {
                assertTrue(marks.isEmpty());
                continue;
            }
            assertTrue(marks.get(9).text().isEmpty());
            assertEquals(colors.get(level), marks.get(9).highlight().orElseThrow());
        }
        for (long percent : new long[]{-100, -23, 45, 100, 150, 895, 99999, Long.MAX_VALUE}) {
            var v = new Verdict(Level.FAR_OVER, percent, 100, "3d", true, "bid can rise");
            var mark = AuctionMarks.marks(Map.of(2, v), true).get(2);
            assertEquals(0x38F7768E, mark.highlight().orElseThrow());
            String text = mark.text().orElseThrow();
            assertTrue(text.length() <= 4, text);
            if (percent == 150) assertEquals("2.5x", text);
            if (percent == -23 || percent == 45) assertEquals(percent == 45 ? "+45%" : "-23%", text);
        }
    }
}
