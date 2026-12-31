package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;
import java.util.BitSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class HubTerrainTest {
    @Test void theBundledMapReads() {
        assertNotNull(HubTerrain.class.getResource("/data/world/hub_terrain.LICENSE.txt"));
        var hub = HubTerrain.hub();
        assertNotSame(HubTerrain.NONE, hub);
        // The first rows of the file, one of its odd blocks, and one block above the first.
        Fit first = new Fit(-62, 74, -204), next = new Fit(-55, 79, -197), odd = new Fit(-186, 75, -8), air = new Fit(-62, 75, -204);
        assertEquals(97, hub.frequency(first));
        assertEquals(96, hub.frequency(next));
        assertEquals(0, hub.frequency(odd));
        assertEquals(0, hub.frequency(air));
        assertEquals(List.of(first), hub.spots(List.of(first, odd, air)));
        assertEquals(50, hub.chance(List.of(next, first)));
        assertEquals(100, hub.chance(List.of(first, odd)));
        assertEquals(0, hub.chance(List.of(first)));
        assertEquals(0, hub.chance(List.of(odd, air)));
        int cells = hub.cells().stream().mapToInt(HubTerrain.Cell::weight).sum();
        assertTrue(cells > 18_000 * 11 && cells < 18_079 * 97, "every block once: " + cells);
    }

    @Test void highGroundAndTreesTakeLonger() {
        byte[] top = new byte[100];
        java.util.Arrays.fill(top, (byte) 70);
        var trees = new BitSet();
        Vec3 from = new Vec3(.5, 71, 0), to = new Vec3(99.5, 71, 0);
        assertEquals(0, new HubTerrain(new long[0], 0, 0, 100, 1, top, trees).detour(from, to));
        for (int x = 20; x < 40; x++) top[x] = 100;
        double hill = new HubTerrain(new long[0], 0, 0, 100, 1, top, trees).detour(from, to);
        assertEquals(20 * .0075, hill, .02);
        trees.set(0, 100);
        assertEquals(hill + .38, new HubTerrain(new long[0], 0, 0, 100, 1, top, trees).detour(from, to), 1e-9);
        assertEquals(0, HubTerrain.NONE.detour(from, to));
        var map = new HubTerrain(new long[0], 0, 0, 100, 1, top, trees);
        var times = new TravelTimes();
        double flat = times.fly(from, to, true);
        assertEquals(flat + hill + .38, times.over(map).fly(from, to, true), 1e-9);
    }

    @Test void whoJumpsStandsOnTheGround() {
        var map = new HubTerrain(new long[0], 10, 20, 2, 1, new byte[] {70, 0}, new BitSet());
        assertEquals(71, map.stand(10, 75, 20));
        assertEquals(71, map.stand(10, 71, 20));
        assertEquals(64, map.stand(10, 64, 20), "in a cave or below a tree");
        assertEquals(75, map.stand(11, 75, 20), "nothing known there");
        assertEquals(75, map.stand(9, 75, 20));
        assertEquals(75, map.stand(10, 75, 21));
    }

    @Test void blocksOffTheMapComeLast() {
        var hub = HubTerrain.hub();
        Fit grass = new Fit(-62, 74, -204), other = new Fit(-62, 79, -204);
        assertFalse(hub.spot(other));
        var chain = ArrowChain.likely(List.of(other, grass), hub);
        assertEquals(List.of(grass), chain.blocks());
        assertEquals(List.of(other), chain.rest().blocks());
        // The one burrows are on most often is tried first, whatever is nearer.
        Fit rare = new Fit(192, 72, 112), often = grass;
        assertEquals(List.of(often, rare), ArrowChain.likely(List.of(rare, often), hub).blocks());
        assertTrue(chain.holds(grass) && chain.holds(other));
        assertEquals(List.of(other), chain.intersect(List.of(other), null).blocks());
        assertNull(ArrowChain.likely(List.of(other), hub).rest());
    }
}
