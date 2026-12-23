package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CooldownShadeRegistryTest {
    private static final Id OWNER = Id.of("test.shade");
    private final List<String> errors = new ArrayList<>();
    private final List<SkyblockItem> asked = new ArrayList<>();
    private CooldownShadeRegistry registry;

    @BeforeEach
    void start() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        registry = new CooldownShadeRegistry(thread, (owner, during, error) -> errors.add(owner + " " + during));
    }

    private static SkyblockItem item(String id) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "BOW", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private boolean rule(SkyblockItem item) {
        asked.add(item);
        return item.id().equals("A");
    }

    @Test
    void asksOncePerSnapshotAndAgainWhenRulesChange() {
        var a = item("A");
        var b = item("B");
        assertTrue(registry.isEmpty());
        var first = registry.hide(OWNER, this::rule);
        assertFalse(registry.isEmpty());
        for (int frame = 0; frame < 100; frame++) {
            assertTrue(registry.hides(a));
            assertFalse(registry.hides(b));
        }
        assertEquals(List.of(a, b), asked);
        // Equal content in a new snapshot is a new question: nothing is hashed.
        assertTrue(registry.hides(item("A")));
        assertEquals(3, asked.size());

        var second = registry.hide(OWNER, item -> item.id().equals("B"));
        assertTrue(registry.hides(b));
        assertTrue(registry.hides(a));
        first.close();
        first.close();
        assertFalse(registry.hides(a));
        assertTrue(registry.hides(b));
        second.close();
        assertTrue(registry.isEmpty());
        assertFalse(registry.hides(b));
    }

    @Test
    void failingRuleKeepsTheShadeAndReportsOnce() {
        var a = item("A");
        registry.hide(OWNER, item -> {
            throw new IllegalStateException("test");
        });
        assertFalse(registry.hides(a));
        assertFalse(registry.hides(a));
        assertEquals(List.of("test.shade cooldown shade for A"), errors);
    }

    @Test
    void manyStacksStayBounded() {
        registry.hide(OWNER, this::rule);
        var a = item("A");
        for (int i = 0; i < CooldownShadeRegistry.CACHE_SIZE * 3; i++) assertFalse(registry.hides(item("B" + i)));
        assertTrue(registry.hides(a));
    }
}
