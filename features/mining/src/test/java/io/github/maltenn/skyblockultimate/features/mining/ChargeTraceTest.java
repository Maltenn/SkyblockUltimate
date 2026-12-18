package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChargeTraceTest {
    private final ChargeTrace trace = new ChargeTrace();

    private void read(String name, String... lore) {
        var item = new MenuItem(1, "stone", Optional.empty(), 1, name, List.of(lore));
        trace.read(new Menu("unknown", "Fossil Excavator", Optional.empty(), 54, List.of(item)), 0);
    }

    @Test
    void countsFromFirstToLowest() {
        read("Start Excavator");
        assertTrue(trace.ready());
        read("Chisel", "Chisel Charges Remaining: 18");
        read("Chisel", "Chisel Charges Remaining: 17");
        read("Chisel", "Chisel Charges Remaining: 4", "Fossil Excavation Progress: 8.3%");
        read("Chisel", "Chisel Charges Remaining: 5");
        assertTrue(trace.digging());
        assertEquals(8.3, trace.progress());
        assertEquals(new ChargeTrace.Usage(18, 14), trace.finish().orElseThrow());
        assertTrue(trace.finish().isEmpty());
    }

    @Test
    void reopenedAndAbandoned() {
        read("Chisel", "Chisel Charges Remaining: 7", "Fossil Excavation Progress: 42%");
        assertEquals(7, trace.left());
        assertTrue(trace.finish().isEmpty());
        read("Chisel", "Chisel Charges Remaining: 22", "Fossil Excavation Progress: 0%");
        trace.clear();
        assertFalse(trace.digging());
        assertTrue(trace.finish().isEmpty());
    }
}
