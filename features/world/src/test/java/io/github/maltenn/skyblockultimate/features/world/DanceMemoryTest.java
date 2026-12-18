package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class DanceMemoryTest {
    @Test void labelsRoundTripAndStaySeparate() {
        var steps = DanceMemory.parse(" sneak + jump | Don't jump!");
        assertEquals("Sneak + Jump|Don't jump", DanceMemory.encode(steps));
        assertEquals(steps, DanceMemory.parse(DanceMemory.encode(steps)));
        String text = DanceMemory.update("Apple=Move", "Banana", steps);
        assertEquals("Move", DanceMemory.read(text, "Apple"));
        assertEquals(steps, DanceMemory.parse(DanceMemory.read(text, "Banana")));
        assertEquals("", DanceMemory.read(text, "Pear"));
    }

    @Test void rejectsBrokenSequences() {
        for (String bad : List.of("", "Move|", "Jump|Walk", "Move||Punch", "Jump|".repeat(200) + "Stand"))
            assertTrue(DanceMemory.parse(bad).isEmpty());
        assertEquals(200, DanceMemory.parse("Jump|".repeat(199) + "Stand").size());
    }
}
