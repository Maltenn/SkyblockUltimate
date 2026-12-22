package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class WeightInputsTest {
    @Test
    void snapshotAndSpending() {
        var first = new WeightInputs();
        first.powder("mithril", true, 20000, 1);
        assertFalse(first.get("mithril").present());
        first.powder("mithril", false, 5000, 2);
        String saved = first.encode();
        var second = WeightInputs.decode(saved);
        assertEquals(saved, second.encode());
        second.powder("mithril", true, 10000, 3);
        assertEquals(25000, second.get("mithril").amount());
        second.powder("mithril", false, 15000, 4);
        assertEquals(25000, second.get("mithril").amount());
        assertEquals(20000, first.get("held_mithril").amount());
        first.powder("mithril", false, 15000, 3);
        assertEquals(25000, first.get("mithril").amount());
        first.powder("mithril", true, 10000, 4);
        assertEquals(25000, first.get("mithril").amount());
        second.powder("mithril", true, 30000, 1);
        assertEquals(10000, second.get("held_mithril").amount());
    }
}
