package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class RegrowTimesTest {
    private static ForestTree tree(String kind, ForestTree.Size size) { return new ForestTree(kind, size, new Vec3(0, 60, 0), true); }

    private final ForestTree fig = tree("fig", ForestTree.Size.SMALL), helix = tree("helix", ForestTree.Size.ANY);
    private final RegrowTimes times = new RegrowTimes();

    @Test void startsWithAboutAndLearnsPerKindAndSize() {
        assertEquals(43_000, times.of(fig).full());
        assertEquals(55_000, times.of(tree("fig", ForestTree.Size.BIG)).full());
        assertNull(times.of(helix), "nobody published one");
        assertFalse(times.sure(fig) || times.learned(fig));
        assertTrue(times.learn(fig, 20_000, 30_000));
        assertTrue(times.learned(fig));
        assertEquals(30_000, times.of(fig).full(), "what was seen wins at once");
        assertFalse(times.sure(fig));
        times.learn(fig, 20_500, 31_000);
        times.learn(fig, 20_000, 30_500);
        assertTrue(times.sure(fig));
        assertEquals(30_500, times.of(fig).full());
        assertEquals(55_000, times.of(tree("fig", ForestTree.Size.BIG)).full());
    }

    @Test void oneOddTreeChangesLittleAndANewTimeIsLearned() {
        for (long full : new long[] {30_000, 30_000, 90_000, 30_000}) times.learn(fig, 10_000, full);
        assertEquals(30_000, times.of(fig).full());
        assertTrue(times.sure(fig));
        for (int i = 0; i < 4; i++) times.learn(fig, 10_000, 20_000);
        assertEquals(20_000, times.of(fig).full());
        assertFalse(times.learn(fig, 100, 900), "blocks put back at once");
        assertFalse(times.learn(fig, 100, 16 * 60_000));
    }

    @Test void survivesARestartAndDamage() {
        times.learn(fig, 20_000, 30_000);
        times.learn(helix, 40_000, 70_000);
        var again = new RegrowTimes();
        again.decode(times.encode());
        assertEquals(times.encode(), again.encode());
        assertEquals(70_000, again.of(helix).full());
        again.decode("fig.SMALL:abc,20000/30000,5/1;;helix;x:1/2/3");
        assertEquals(30_000, again.of(fig).full());
        assertNull(again.of(helix));
        again.decode("");
        assertEquals(43_000, again.of(fig).full());
    }
}
