package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BlockChangesServiceTest {
    @Test
    void lateSource(@TempDir Path folder) {
        var kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
        var services = new StandardServices(kernel, new ValueRegistry(kernel.clientThread()),
                widget -> () -> {}, InstantSource.system(), folder, Runnable::run, message -> fail(message));
        var view = kernel.services().get(BlockChanges.class);
        var ids = Set.of("minecraft:stone");
        assertFalse(view.available());
        view.watch(ids).close();
        var seen = new HashSet<String>();
        services.setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> blocks) {
                seen.addAll(blocks);
                return seen::clear;
            }
        });
        assertTrue(view.available());
        var watch = view.watch(ids);
        assertEquals(ids, seen);
        watch.close();
        assertTrue(seen.isEmpty());
    }
}
