package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.TempleSpots.*;
import static io.github.maltenn.skyblockultimate.features.foraging.TempleFloorTest.glass;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TemplePressTest {
    private final TemplePress sequence = new TemplePress(TempleFloor.read(List.of(
            glass("brown", 0, 0), glass("pink", 1, 0), glass("red", 2, 0), glass("red", 3, 0)),
            FLOOR, 12, null));

    @Test void acceptsEitherTieOrderAndDebouncesPerCorner() {
        assertEquals("brown", sequence.next());
        sequence.use(BUTTONS.get("pink"), 0);
        assertEquals("brown", sequence.next());
        assertTrue(sequence.use(BUTTONS.get("pink"), 250).isEmpty());
        assertEquals(1, sequence.count());
        sequence.use(BUTTONS.get("brown"), 260);
        assertEquals("red", sequence.next());
        assertTrue(sequence.use(BUTTONS.get("red"), 300).orElseThrow().done());
        assertNull(sequence.next());
        assertEquals(3, sequence.count());
        assertTrue(sequence.use(BUTTONS.get("red"), 800).isEmpty());
    }

    @Test void wrongResetsAndUnnumberedClicksDoNothing() {
        sequence.use(BUTTONS.get("brown"), 0);
        assertTrue(sequence.use(WHEEL, 1).isEmpty());
        assertTrue(sequence.use(BUTTONS.get("cyan"), 2).isEmpty());
        assertEquals("pink", sequence.next());
        assertEquals(new TemplePress.Result("pink", "red", true, false),
                sequence.use(BUTTONS.get("red"), 300).orElseThrow());
        assertEquals("brown", sequence.next());
        assertEquals(0, sequence.count());
        assertNull(sequence.started());
    }
}
