package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.DungeonMaps;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DungeonMapsTest {
    @Test void emptyBeforeInstall(@TempDir Path folder) {
        var kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
        var services = new StandardServices(kernel, new ValueRegistry(kernel.clientThread()),
                widget -> () -> {}, InstantSource.system(), folder, Runnable::run, message -> fail(message));
        var view = kernel.services().get(DungeonMaps.class);
        assertFalse(view.available());
        assertTrue(view.latest().isEmpty());
        view.watch().close();
        services.setDungeonMaps(new DungeonMaps() {
            @Override public boolean available() { return true; }
        });
        assertTrue(view.available());
    }
}
