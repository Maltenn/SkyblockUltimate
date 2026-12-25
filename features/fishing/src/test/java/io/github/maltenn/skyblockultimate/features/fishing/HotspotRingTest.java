package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class HotspotRingTest {
    @Test
    void filter() {
        String dust = "minecraft:dust", smoke = "minecraft:smoke";
        assertTrue(HotspotRing.accepts("hub", dust, 0, 1.01));
        assertFalse(HotspotRing.accepts("hub", dust, 0, .98));
        assertFalse(HotspotRing.accepts("hub", dust, 1, 1));
        assertFalse(HotspotRing.accepts("hub", smoke, 2, 0));
        assertFalse(HotspotRing.accepts("crimson_isle", dust, 0, 1));
        assertFalse(HotspotRing.accepts("crimson_isle", smoke, 3, 0));
        assertTrue(HotspotRing.accepts("crimson_isle", smoke, 2, 0));
        assertTrue(HotspotRing.accepts("crimson_isle", smoke, 5, 0));
        assertTrue(HotspotRing.pink(0xFF69B4));
        assertTrue(HotspotRing.pink(0xFF6EB9), "A shade off");
        for (int other : new int[] {-1, 0xFF0000, 0xFFFFFF, 0xFF55FF, 0xAA00AA}) assertFalse(HotspotRing.pink(other));
        assertEquals(5, HotspotRing.cap("torrhus_canyon"));
        assertEquals(4, HotspotRing.cap("jerrys_workshop"));
        assertEquals(3, HotspotRing.cap("the_park"));
    }

    private static HotspotRead.Spot spot(HotspotRead read) {
        var spot = new HotspotRead.Spot(new io.github.maltenn.skyblockultimate.api.world.NameTag(1, "HOTSPOT",
                new Vec3(0, 65, 0)), false);
        read.live.add(spot);
        return spot;
    }

    @Test
    void anotherColourIsReadOnlyUntilThePinkComes() {
        var read = new HotspotRead();
        var spot = spot(read);
        for (int i = 0; i < 20; i++) read.particle(new Vec3(1, 64, 0), 4, 0xFF0000);
        assertEquals(1, spot.ring.radius(), "No pink came: any dust counts, as it did before");
        assertEquals(-1, read.dust());
        for (int i = 0; i < 8; i++) {
            read.particle(new Vec3(3, 64, 0), 4, 0xFF6EB9);
            read.particle(new Vec3(1, 64, 0), 4, 0xFF0000);
        }
        assertEquals(3, spot.ring.radius(), "The pet's dust is forgotten");
        assertEquals(0xFF6EB9, read.dust(), "Hidden by the colour that really came");
        for (int i = 0; i < 20; i++) read.particle(new Vec3(1, 64, 0), 4, 0xFF0000);
        assertEquals(3, spot.ring.radius());
    }

    @Test
    void nearestVotesAndMedian() {
        var read = new HotspotRead();
        var origin = new Vec3(0, 65, 0);
        var far = new HotspotRead.Spot(new io.github.maltenn.skyblockultimate.api.world.NameTag(1, "HOTSPOT", origin), false);
        var near = new HotspotRead.Spot(new io.github.maltenn.skyblockultimate.api.world.NameTag(2, "HOTSPOT", origin.add(6, 0, 0)), false);
        read.live.add(far);
        read.live.add(near);
        for (int i = 0; i < 20; i++) read.particle(new Vec3(9.6, 80, 0), 3);
        for (int i = 0; i < 7; i++) {
            read.particle(new Vec3(4.5, 42, 0), 3);
            read.particle(new Vec3(3.1, 64, 0), 3);
        }
        assertEquals(0, near.ring.radius());
        assertEquals(53, near.ring.surface(0));
        read.particle(new Vec3(3.1, 64, 0), 3);
        assertEquals(3, near.ring.radius());
        assertEquals(64, near.ring.surface(0));
        assertEquals(0, far.ring.radius());
    }
}
