package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.domain.world.BiteMarker.Candidate;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class BiteMarkerTest {
    private static final Vec3 OWN = new Vec3(2, 60, 1);
    private static final Candidate NEAR = new Candidate(7, 2.5, 61, 1, "0.5");
    private static final Candidate EDGE = new Candidate(4, 2, 63, 2.5, "!!!");

    @Test
    void markerExamplesAndKillSwitch() {
        PatternCatalog catalog = new PatternCatalog();
        BiteMarker.register(catalog);
        for (String example : BiteMarker.MARKER.examples()) {
            assertTrue(catalog.compiled(BiteMarker.MARKER).matcher(example).matches());
        }
        assertEquals(OptionalLong.of(0), BiteMarker.parse("!!!"));
        assertEquals(OptionalLong.of(12), BiteMarker.parse("1.2"));
        assertEquals(OptionalLong.of(5), BiteMarker.parse("§e§l0.5"));
        assertEquals(OptionalLong.of(10), BiteMarker.parse("1"));
        assertEquals(OptionalLong.of(6), BiteMarker.parse("0.55"));
        for (String invalid : List.of("Hello!!!", "100.1", "0x5", "1.", ".55", "0.5.5", "36", "§772")) {
            assertTrue(BiteMarker.parse(invalid).isEmpty());
        }
        catalog.setRemote(Map.of(), BiteMarker.MARKER.key()::equals);
        assertTrue(BiteMarker.pick(OWN, List.of(), List.of(NEAR), catalog.compiled(BiteMarker.MARKER)).isEmpty());
    }

    @Test
    void nearestUnambiguousMarkerWins() {
        assertEquals(OptionalInt.of(7), BiteMarker.pick(OWN, List.of(), List.of(EDGE, NEAR)));
        assertEquals(OptionalInt.of(4), BiteMarker.pick(OWN, List.of(new Vec3(2.6, 60, 1)), List.of(NEAR, EDGE)));
        assertTrue(BiteMarker.pick(OWN, List.of(new Vec3(3, 60, 1)), List.of(NEAR)).isEmpty());
    }

    @Test
    void rejectsUnrelatedNamesAndOutOfRangeStands() {
        assertTrue(BiteMarker.pick(OWN, List.of(), List.of(
                new Candidate(1, 2, 59.9, 1, "!!!"), new Candidate(2, 2, 63.1, 1, "!!!"),
                new Candidate(3, 3.1, 60, 2.1, "!!!"), new Candidate(4, 2, 60, 1, "Time 1.2"))).isEmpty());
    }
}
