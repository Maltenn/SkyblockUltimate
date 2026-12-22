package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class MonolithSpotsTest {
    @Test void emptyUntilRecorded() throws Exception {
        try (var input = getClass().getResourceAsStream(MonolithSpots.PATH)) {
            String csv = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            assertEquals(java.util.List.of("island,place,x,y,z,source,note"),
                    csv.lines().filter(s -> !s.startsWith("#")).toList());
            assertTrue(MonolithSpots.load(csv).isEmpty());
            var spots = MonolithSpots.load(csv + "\nmining_3,Test,1,2,3,RECORDED,\nmining_3,Bad,x,2,3,RECORDED,");
            assertEquals(1, spots.size());
            assertEquals("Test", spots.getFirst().place());
        }
    }
}
