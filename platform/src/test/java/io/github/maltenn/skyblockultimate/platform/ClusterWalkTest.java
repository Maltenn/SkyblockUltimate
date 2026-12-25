package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.FacePlane;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ClusterWalkTest {
    private static final Vec3 EYES = new Vec3(.5, 1.6, -4.5), TARGET = new Vec3(0, 1, 0);
    private final Set<Vec3> same = new HashSet<>(), other = new HashSet<>();

    private void fill(Set<Vec3> into, int x0, int x1, int y0, int y1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) into.add(new Vec3(x, y, z));
    }

    /** The first full block on the way, in small steps. */
    private Vec3 blocker(Vec3 end) {
        double x = end.x() - EYES.x(), y = end.y() - EYES.y(), z = end.z() - EYES.z();
        int steps = 4000;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            var at = new Vec3(Math.floor(EYES.x() + x * t), Math.floor(EYES.y() + y * t), Math.floor(EYES.z() + z * t));
            if (same.contains(at) || other.contains(at)) return at;
        }
        return null;
    }

    private FacePlane read(int max) {
        return ClusterWalk.read(EYES, "minecraft:stone", TARGET, "north", max, p -> same.contains(p) ? FaceWalk.Cell.SAME
                : other.contains(p) ? FaceWalk.Cell.OTHER : FaceWalk.Cell.AIR, this::blocker, List.of()).orElseThrow();
    }

    @Test
    void onlyTheVisibleSkinOfAThickWall() {
        fill(same, -2, 2, 0, 4, 0, 3);
        var found = read(164);
        assertEquals(25, found.cells().size());
        assertTrue(found.cells().stream().allMatch(p -> p.z() == 0));
        assertEquals(TARGET, found.cells().getFirst());
        assertFalse(found.partial());
        // What stands behind changes nothing.
        same.removeIf(p -> p.z() > 0);
        assertEquals(found, read(164));
    }

    @Test
    void aroundACornerButNotOverAGap() {
        fill(same, 0, 2, 1, 1, 0, 0);
        fill(same, 2, 2, 0, 0, 0, 0);
        fill(same, 4, 5, 1, 1, 0, 0);
        assertEquals(4, read(164).cells().size());
    }

    @Test
    void aCornerOutOfSightEndsTheWalk() {
        fill(same, 0, 0, 1, 1, 0, 0);
        // The block in the corner shows none of its sides from here, so what it leads to is not told either.
        fill(same, 1, 1, 1, 1, -2, 0);
        assertEquals(List.of(TARGET), read(164).cells());
    }

    @Test
    void whatSomethingElseHidesIsNotTold() {
        fill(same, 0, 3, 1, 1, 0, 0);
        fill(other, 2, 3, 0, 3, -1, -1);
        fill(other, 0, 3, 2, 2, 0, 0);
        var found = read(164);
        assertTrue(found.cells().size() < 4, found.cells().toString());
        same.remove(new Vec3(3, 1, 0));
        assertEquals(found, read(164));
    }

    @Test
    void stopsAtTheLimit() {
        fill(same, -8, 8, -6, 8, 0, 0);
        var found = read(164);
        assertEquals(164, found.cells().size());
        assertTrue(found.partial());
    }
}
