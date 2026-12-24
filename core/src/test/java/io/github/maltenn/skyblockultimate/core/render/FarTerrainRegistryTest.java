package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.FarTerrain.Request;
import io.github.maltenn.skyblockultimate.api.render.FarTerrain.State;
import io.github.maltenn.skyblockultimate.api.render.FarTerrain.Status;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import org.junit.jupiter.api.Test;

class FarTerrainRegistryTest {
    @Test
    void newestRequestWinsAndNoneMeansOff() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new FarTerrainRegistry(thread);
        registry.report(new Status(State.ON, 5, 2));
        assertEquals(Status.OFF, registry.status());
        var first = registry.request(new Request(16, true));
        var second = registry.request(new Request(99, false));
        assertEquals(new Request(32, false), registry.current().orElseThrow());
        first.set(new Request(12, true));
        assertEquals(32, registry.current().orElseThrow().distance());
        second.close();
        assertEquals(12, registry.current().orElseThrow().distance());
        assertEquals(5, registry.status().known());
        first.close();
        assertTrue(registry.current().isEmpty());
    }
}
