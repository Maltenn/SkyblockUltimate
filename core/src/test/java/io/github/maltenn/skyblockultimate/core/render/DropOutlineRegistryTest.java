package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.render.DropOutlines.Rules;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DropOutlineRegistryTest {
    @Test
    void priorityLimitsAndClose() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new DropOutlineRegistry(thread);
        assertFalse(registry.available());
        registry.report(true);
        assertTrue(registry.available());
        var first = registry.show(new Rules(Map.of(Rarity.COMMON, 1, Rarity.RARE, 2), 5, 0));
        assertEquals(8, registry.current().range());
        assertEquals(1, registry.current().maxItems());
        var last = registry.show(new Rules(Map.of(Rarity.COMMON, 3), 99, 500));
        first.set(new Rules(Map.of(Rarity.COMMON, 4, Rarity.RARE, 5), 16, 10));
        assertEquals(new Rules(Map.of(Rarity.COMMON, 3, Rarity.RARE, 5), 48, 64), registry.current());
        last.close();
        last.close();
        last.set(new Rules(Map.of(), 24, 40));
        assertEquals(0xFF000004, registry.current().outline(Rarity.COMMON));
        assertEquals(16, registry.current().range());
        first.close();
        assertTrue(registry.current().colors().isEmpty());
    }
}
