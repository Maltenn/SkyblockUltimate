package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class TreasureHintsTest {
    static String fixture(String fields) throws IOException {
        try (var stream = TreasureHints.class.getResourceAsStream("/data/world/treasure_hunter.csv")) {
            String bundled = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            String row = "Gorge cave,258,70,-492,SKYBLOCKER,";
            assertTrue(bundled.contains(row));
            return bundled.replace(row, "Gorge cave," + fields);
        }
    }

    @Test
    void bundled() {
        var hints = TreasureHints.BUNDLED.hints();
        assertEquals(23, hints.size());
        assertEquals(23, hints.values().stream().map(hint -> hint.position().orElseThrow()).distinct().count());
        for (var hint : hints.values()) {
            assertFalse(hint.place().isBlank());
            var pos = hint.position().orElseThrow();
            // The Mushroom Desert, from the Glowing Mushroom Cave up to the Observatory.
            assertTrue(pos.x() > 90 && pos.x() < 400 && pos.z() > -600 && pos.z() < -310 && pos.y() > 40 && pos.y() < 190, hint.place());
            assertTrue(BarnPatterns.HINT.compiled().matcher("[NPC] Treasure Hunter: " + hint.text()).matches());
        }
    }

    @Test
    void sourcedCoordinatesAndWhitespace() throws IOException {
        for (String source : new String[]{"WIKI", "RECORDED", "SKYBLOCKER"}) {
            var table = TreasureHints.csv(fixture("10,70,-5," + source + ",test"));
            var hint = table.find(" There's a  treasure chest somewhere in a small cave in the gorge. ").orElseThrow();
            assertEquals(new SoulCatalog.Pos(10, 70, -5), hint.position().orElseThrow());
        }
    }

    @Test
    void malformedFileIsRejectedAsAUnit() throws IOException {
        for (String fields : new String[]{"10,,0,WIKI,", "1,2,3,,", "1,2,3,OTHER,", ",,,RECORDED,", ","})
            assertTrue(TreasureHints.csv(fixture(fields)).hints().isEmpty());
        String data = fixture(",,,,");
        assertTrue(TreasureHints.csv(data + "\n" + data.lines().toList().getLast()).hints().isEmpty());
        assertTrue(TreasureHints.csv(data.substring(0, data.lastIndexOf('"'))).hints().isEmpty());
    }
}
