package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ToolKeyRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final ToolKeyRegistry keys = new ToolKeyRegistry(thread);

    @BeforeEach
    void bind() {
        thread.bindToCurrentThread();
    }

    @Test
    void countsOnlyWhileSomebodyHoldsTheTool() {
        assertFalse(keys.wanted());
        assertFalse(keys.holding());
        var idle = keys.during(() -> false);
        assertTrue(keys.wanted());
        assertFalse(keys.holding());
        var tool = keys.during(() -> true);
        assertTrue(keys.holding());
        tool.close();
        tool.close();
        assertFalse(keys.holding());
        idle.close();
        assertFalse(keys.wanted());
    }

    @Test
    void aBrokenGateIsShut() {
        keys.during(() -> {
            throw new IllegalStateException();
        });
        assertFalse(keys.holding());
        assertFalse(keys.wanted());
    }

    @Test
    void healthIsTheGames() {
        assertFalse(keys.available());
        keys.report(true);
        assertTrue(keys.available());
    }
}
