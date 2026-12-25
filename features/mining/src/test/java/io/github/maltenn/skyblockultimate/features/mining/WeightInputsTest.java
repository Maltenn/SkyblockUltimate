package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class WeightInputsTest {
    @Test
    void aResetMovesPowderWithoutCountingItTwice() {
        var inputs = new WeightInputs();
        inputs.powder("mithril", true, 1000, 1);
        inputs.powder("mithril", false, 50000, 2);
        inputs.forgetSpent();
        inputs.powder("mithril", true, 41000, 3);
        assertEquals(51000, inputs.get("mithril").amount());
        // Spent again at once: the menu says so before the tab balance falls.
        inputs.powder("mithril", false, 30000, 4);
        assertEquals(51000, inputs.get("mithril").amount());
        inputs.powder("mithril", true, 21000, 5);
        assertEquals(51000, inputs.get("mithril").amount());
        inputs.powder("mithril", true, 21500, 6);
        assertEquals(51500, inputs.get("mithril").amount());
    }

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
