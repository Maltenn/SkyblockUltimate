package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.world.CoordinateParser.Found;
import java.util.List;
import org.junit.jupiter.api.Test;

class CoordinateParserTest {
    private final CoordinateParser parser = new CoordinateParser(true);

    @Test
    void explicitAxesTakePriorityEvenWithBareDisabled() {
        for (String input : List.of("x: 12, y: 70, z: -30", "X:12 Y:70 Z:-30", "x=12 y=70 z=-30",
                "x :12|Y=70 / z:-30")) {
            assertEquals(new Found(12, 70, -30, ""), new CoordinateParser(false).parse(input).orElseThrow());
        }
        assertEquals(new Found(12, 70, -30, "Hub"), parser.parse("x: 12 y: 70 z: -30 | Hub").orElseThrow());
        assertEquals(12, parser.parse("100 70 30 x:12 y:70 z:-30 x:40 y:50 z:60").orElseThrow().x());
    }

    @Test
    void namedSharesAreExplicitAndKeepBounds() {
        var explicit = new CoordinateParser(false);
        String prefix = "A MINOS INQUISITOR has spawned near [Foraging Island ] at Coords ";
        assertEquals(new Found(1, 2, -3, "Minos Inquisitor Foraging Island"),
                explicit.parse(prefix + "1 2 -3").orElseThrow());
        assertTrue(explicit.parse(prefix + "1 320 -3").isEmpty());
        assertEquals(new Found(12, 70, -30, "Hub"),
                explicit.parse("[SBO] x: 12, y: 70, z: -30 | Hub").orElseThrow());
        assertEquals(new Found(2, 4, -7, ""), explicit.parse("x: 2.3, y: 4.5, z: -6.7").orElseThrow());
    }

    @Test
    void handlesWrappersFormattingNotesAndFlooring() {
        for (String input : List.of("12 70 -30", "12, 70, -30", "(12, 70, -30)", "[12 70 -30]")) {
            assertEquals(new Found(12, 70, -30, ""), parser.parse(input).orElseThrow());
            assertTrue(new CoordinateParser(false).parse(input).isEmpty());
        }
        assertEquals(new Found(120, 72, -45, "boss here"), parser.parse("boss here 120 72 -45").orElseThrow());
        assertEquals(new Found(-13, 70, 33, ""), parser.parse("-12.5 70.0 33.7").orElseThrow());
        assertEquals(new Found(10, -64, -10000, "boss here Hub"),
                parser.parse("§aboss   here at [10\u00a0-64 -10000] | Hub").orElseThrow());
    }

    /** Some languages and mods write a narrow no-break space (Skyblocker pull request 2825). */
    @Test
    void anyKindOfSpaceSeparates() {
        for (String space : List.of("\u202f", "\u00a0", "\u2009", " \u202f ")) {
            assertEquals(new Found(143, 108, 93, ""),
                    parser.parse(String.join("," + space, "143", "108", "93")).orElseThrow());
            assertEquals(new Found(143, 108, -93, ""), new CoordinateParser(false)
                    .parse(String.join(space, "x:", "143", "y:", "108", "z:", "-93")).orElseThrow());
        }
        assertTrue(parser.parse("1\u202f250\u202f000 coins").isEmpty(), "one number");
    }

    @Test
    void rejectsOrdinaryChatAndAmbiguousRuns() {
        for (String input : List.of("sold 3 for 1,250,000", "1,250,000 coins", "need 2 3 4", "1 2 3 4 5",
                "stats 120 340 560", "bin 15 20 25k", "x: 2, y: 3, z: 4broken", "20000 70 10", "12:30:45",
                "version 1.21.4 is out", "at 100 72 -45 or 110 72 -40", "10 20 30 40", "10, 20, 30, 40",
                "a-12 70 30", "12 70 30%", "12 70 30,000", "$12 70 30", "12 70 30.1234", "12 -65 30",
                "ax:12 y:70 z:30", "00000012 70 30", "12 70 30/50")) {
            assertTrue(parser.parse(input).isEmpty(), input);
        }
    }
}
