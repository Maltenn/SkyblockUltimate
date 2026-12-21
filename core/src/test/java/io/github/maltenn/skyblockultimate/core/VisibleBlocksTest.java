package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VisibleBlocksTest {
    @Test
    void connectsAnExistingView(@TempDir Path folder) {
        var kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
        var services = new StandardServices(kernel, new ValueRegistry(kernel.clientThread()),
                widget -> () -> {}, InstantSource.system(), folder, Runnable::run, message -> fail(message));
        var view = kernel.services().get(VisibleBlocks.class);
        var ids = Set.of("minecraft:clay");
        assertFalse(view.available());
        assertTrue(view.near(ids, 6).isEmpty());
        var blocks = List.of(new VisibleBlock("minecraft:clay", new Vec3(1, 2, 3), 1, 2));
        services.setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return true; }
            public List<VisibleBlock> near(Set<String> requested, int radius) {
                assertEquals(ids, requested);
                assertEquals(6, radius);
                return blocks;
            }
        });
        assertTrue(view.available());
        assertEquals(blocks, view.near(ids, 6));
    }
}
