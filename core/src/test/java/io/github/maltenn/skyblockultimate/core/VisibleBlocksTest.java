package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockCube;
import io.github.maltenn.skyblockultimate.api.world.BlockLine;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.ClickFaces;
import io.github.maltenn.skyblockultimate.api.world.FacePlane;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
        var corner = new Vec3(1, 2, 3);
        assertTrue(view.aimed(.5, 20).isEmpty());
        assertTrue(view.cube(corner, 3, 2).isEmpty());
        var target = new TargetBlock("minecraft:clay", corner);
        var visible = new ArrayList<>(List.of(target));
        var cube = new BlockCube(corner, visible);
        visible.clear();
        assertThrows(UnsupportedOperationException.class, () -> cube.visible().clear());
        assertEquals(List.of(target), cube.visible());
        var blocks = List.of(new VisibleBlock("minecraft:clay", new Vec3(1, 2, 3), 1, 2));
        assertTrue(view.facePlane(12).isEmpty());
        var cells = new ArrayList<>(List.of(corner.add(0, 1, 0)));
        var plane = new FacePlane("minecraft:clay", corner, "up", cells, false);
        cells.clear();
        assertEquals(1, plane.cells().size());
        assertThrows(UnsupportedOperationException.class, () -> plane.cells().clear());
        assertTrue(view.line(12).isEmpty());
        var line = new BlockLine("minecraft:clay", corner, "up", true, List.of(corner), false, List.of());
        assertTrue(view.clickFaces(corner).isEmpty());
        var patch = new Box(corner, corner.add(1, 0, .5));
        var patches = new ArrayList<>(List.of(patch));
        var faces = new ClickFaces(corner, 64, 32, patches);
        patches.clear();
        assertEquals(List.of(patch), faces.patches());
        assertThrows(UnsupportedOperationException.class, () -> faces.patches().clear());
        services.setVisibleBlocks(new VisibleBlocks() {
            public Optional<ClickFaces> clickFaces(Vec3 p) {
                assertEquals(corner, p);
                return Optional.of(faces);
            }
            public Optional<BlockLine> line(int max) {
                assertEquals(12, max);
                return Optional.of(line);
            }
            public Optional<FacePlane> facePlane(int max) {
                assertEquals(12, max);
                return Optional.of(plane);
            }
            public Optional<TargetBlock> aimed(double raise, int reach) {
                assertEquals(.5, raise);
                assertEquals(20, reach);
                return Optional.of(target);
            }
            public Optional<BlockCube> cube(Vec3 p, int low, int high) {
                assertEquals(corner, p);
                assertEquals(3, low);
                assertEquals(2, high);
                return Optional.of(cube);
            }
            public boolean available() { return true; }
            public List<VisibleBlock> near(Set<String> requested, int radius) {
                assertEquals(ids, requested);
                assertEquals(6, radius);
                return blocks;
            }
        });
        assertTrue(view.available());
        assertSame(faces, view.clickFaces(corner).orElseThrow());
        assertSame(plane, view.facePlane(12).orElseThrow());
        assertSame(line, view.line(12).orElseThrow());
        assertSame(target, view.aimed(.5, 20).orElseThrow());
        assertSame(cube, view.cube(corner, 3, 2).orElseThrow());
        assertEquals(blocks, view.near(ids, 6));
    }
}
