package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.RaffleRead.State.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.features.everyday.RaffleRead.Slot;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RaffleMarksTest {
    @Test void independentMarks() {
        var slots = List.of(new Slot(1, "A", TASK_OPEN), new Slot(2, "B", TASK_DONE),
                new Slot(3, "C", PRIZE_WAITING), new Slot(4, "D", PRIZE_CLAIMED));
        var red = SlotDecoration.highlight(0x60F7768E);
        var green = new SlotDecoration(java.util.Optional.of("✔"), 0x55FF88,
                java.util.OptionalInt.of(0x403adf86));
        assertEquals(Map.of(1, red, 3, red), RaffleMarks.build(slots, true, true, false));
        assertEquals(Map.of(1, red, 2, green, 3, red, 4, green), RaffleMarks.build(slots, true, true, true));
        assertEquals(Map.of(2, green, 4, green), RaffleMarks.build(slots, false, false, true));
        assertEquals(Map.of(1, red), RaffleMarks.build(slots, true, false, false));
        assertEquals(Map.of(3, red), RaffleMarks.build(slots, false, true, false));
        assertTrue(RaffleMarks.build(slots, false, false, false).isEmpty());
    }
}
