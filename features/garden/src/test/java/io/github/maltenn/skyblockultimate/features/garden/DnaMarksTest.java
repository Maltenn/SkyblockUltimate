package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;

class DnaMarksTest {
    @Test void priorities() {
        var swaps = new ArrayList<DnaPlan.Swap>();
        assertTrue(DnaMarks.marks(new DnaPlan(swaps), true).isEmpty());
        for (int i = 9; i < 18; i++) swaps.add(new DnaPlan.Swap(i, i + 9));
        var plan = new DnaPlan(swaps);
        var marks = DnaMarks.marks(plan, true);
        assertEquals(16, marks.size());
        assertEquals(SlotDecoration.highlight(0x603adf86), marks.get(9));
        assertEquals(marks.get(9), marks.get(18));
        assertEquals(SlotDecoration.text("2", 0xffffff), marks.get(10));
        assertEquals(SlotDecoration.text("8", 0xffffff), marks.get(25));
        assertFalse(marks.containsKey(17));
        assertEquals(2, DnaMarks.marks(plan, false).size());
    }
}
