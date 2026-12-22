package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class DojoBookTest {
    @Test void isolatedCanonicalLabels() {
        DojoBook first = new DojoBook();
        first.known = true;
        first.menu.put(DojoTest.Force, 0L);
        first.record(DojoTest.Mastery, 640);
        assertFalse(first.record(DojoTest.Mastery, 612));
        String label = first.save();
        var restored = DojoBook.load(label);
        assertEquals(label, restored.save());
        assertEquals(640L, restored.best.get(DojoTest.Mastery));
        assertEquals(0L, restored.menu.get(DojoTest.Force));
        assertNull(restored.menu.get(DojoTest.Control));
        assertTrue(DojoBook.load("").best.isEmpty());
    }
}
