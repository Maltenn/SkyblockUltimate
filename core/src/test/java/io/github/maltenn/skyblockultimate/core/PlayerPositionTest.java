package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerPositionTest {
    @Test
    void aimIsIndependentOfMovement(@TempDir Path folder) {
        var kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
        var services = new StandardServices(kernel, new ValueRegistry(kernel.clientThread()),
                widget -> () -> {}, InstantSource.system(), folder, Runnable::run, message -> fail(message));
        var view = kernel.services().get(PlayerPosition.class);
        assertFalse(view.aimAvailable());
        assertTrue(view.aim(24).isEmpty());
        services.setPlayerPosition(new PlayerPosition() {
            public boolean available() { return false; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public boolean aimAvailable() { return true; }
            public Optional<Vec3> aim(double reach) { return Optional.of(new Vec3(0, 0, reach)); }
        });
        assertFalse(view.available());
        assertTrue(view.aimAvailable());
        assertEquals(new Vec3(0, 0, 24), view.aim(24).orElseThrow());
    }

    @Test
    void crosshairIsIndependentOfMovement(@TempDir Path folder) {
        var kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
        var services = new StandardServices(kernel, new ValueRegistry(kernel.clientThread()),
                widget -> () -> {}, InstantSource.system(), folder, Runnable::run, message -> fail(message));
        var view = kernel.services().get(PlayerPosition.class);
        assertFalse(view.targetAvailable());
        assertTrue(view.target().isEmpty());
        var block = new TargetBlock("minecraft:stone", new Vec3(1, 2, 3));
        services.setPlayerPosition(new PlayerPosition() {
            public boolean available() { return false; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public boolean targetAvailable() { return true; }
            public Optional<TargetBlock> target() { return Optional.of(block); }
        });
        assertTrue(view.targetAvailable());
        assertEquals(block, view.target().orElseThrow());
    }

    @Test
    void delegatesWhenConnected(@TempDir Path folder) {
        var kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
        var services = new StandardServices(kernel, new ValueRegistry(kernel.clientThread()),
                widget -> () -> {}, InstantSource.system(), folder, Runnable::run, message -> fail(message));
        var view = kernel.services().get(PlayerPosition.class);
        assertTrue(view.look().isEmpty());
        assertTrue(view.walkSpeed().isEmpty());
        assertFalse(view.blinded());
        assertFalse(view.inWater());
        services.setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public Optional<Look> look() { return Optional.of(new Look(30, 10)); }
            public OptionalDouble walkSpeed() { return OptionalDouble.of(120); }
            public boolean blinded() { return true; }
            public boolean inWater() { return true; }
        });
        assertEquals(new Look(30, 10), view.look().orElseThrow());
        assertEquals(120, view.walkSpeed().orElseThrow());
        assertTrue(view.blinded());
        assertTrue(view.inWater());
    }
}
