package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class SocialPlayerRegistryTest {
    @Test void onlyFirstAndLastHandleRefreshAndFailureIsReported() {
        var thread = new ClientThread();
        var registry = new SocialPlayerRegistry(thread);
        assertThrows(IllegalStateException.class, registry::available);
        assertThrows(IllegalStateException.class, () -> registry.filter(v -> {}));
        thread.bindToCurrentThread();
        var changes = new ArrayList<Boolean>();
        var health = new ArrayList<Boolean>();
        registry.install(true, () -> changes.add(registry.active()));
        var first = registry.filter(v -> {});
        var second = registry.filter(health::add);
        first.close();
        first.close();
        assertTrue(registry.active());
        registry.report(false);
        assertFalse(registry.active());
        second.close();
        registry.report(true);
        assertEquals(java.util.List.of(true, false), health);
        assertEquals(java.util.List.of(true, false), changes);
    }
}
