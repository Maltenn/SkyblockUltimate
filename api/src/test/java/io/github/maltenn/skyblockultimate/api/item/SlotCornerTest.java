package io.github.maltenn.skyblockultimate.api.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class SlotCornerTest {
    @Test
    void aStackKeepsItsCountBottomRight() {
        assertEquals(SlotCorner.BOTTOM_RIGHT, SlotCorner.BOTTOM_RIGHT.main(false));
        assertEquals(SlotCorner.TOP_LEFT, SlotCorner.BOTTOM_RIGHT.main(true));
        assertEquals(SlotCorner.TOP_RIGHT, SlotCorner.TOP_RIGHT.main(true));
    }

    @Test
    void theSecondTextAvoidsTheMainOne() {
        assertEquals(Optional.of(SlotCorner.TOP_LEFT), SlotCorner.second(SlotCorner.BOTTOM_RIGHT, false));
        assertEquals(Optional.of(SlotCorner.BOTTOM_RIGHT), SlotCorner.second(SlotCorner.TOP_LEFT, false));
        assertEquals(Optional.empty(), SlotCorner.second(SlotCorner.TOP_LEFT, true));
        assertEquals(Optional.of(SlotCorner.TOP_LEFT), SlotCorner.second(SlotCorner.TOP_RIGHT, true));
    }
}
