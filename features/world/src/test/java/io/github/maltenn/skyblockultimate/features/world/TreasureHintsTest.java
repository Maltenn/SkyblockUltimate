package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class TreasureHintsTest {
    static String fixture(String fields) throws IOException {
        try (var stream = TreasureHints.class.getResourceAsStream("/data/world/treasure_hunter.csv")) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8)
                    .replace("Gorge cave,,,,,", "Gorge cave," + fields);
        }
    }

    @Test
    void bundled() {
        var hints = TreasureHints.BUNDLED.hints();
        assertEquals(23, hints.size());
        for (var hint : hints.values()) {
            assertFalse(hint.place().isBlank());
            assertTrue(hint.position().isEmpty());
            assertTrue(BarnPatterns.HINT.compiled().matcher("[NPC] Treasure Hunter: " + hint.text()).matches());
        }
    }

    @Test
    void sourcedCoordinatesAndWhitespace() throws IOException {
        for (String source : new String[]{"WIKI", "RECORDED"}) {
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
