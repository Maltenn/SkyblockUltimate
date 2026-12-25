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
        // The first two rows of the file, and one block above the first.
        assertEquals(List.of(new Fit(-21, 70, -21)), hub.spots(List.of(new Fit(-21, 70, -21), new Fit(-21, 71, -21))));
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
        Fit grass = new Fit(-21, 70, -21), other = new Fit(-21, 75, -21);
        assertFalse(hub.spot(other));
        var chain = ArrowChain.onGrass(List.of(other, grass), hub);
        assertEquals(List.of(grass), chain.blocks());
        assertEquals(List.of(other), chain.rest().blocks());
        assertTrue(chain.holds(grass) && chain.holds(other));
        assertEquals(List.of(other), chain.intersect(List.of(other), null).blocks());
        assertNull(ArrowChain.onGrass(List.of(other), hub).rest());
    }
}
