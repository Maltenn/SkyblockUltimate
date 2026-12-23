package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Random;
import org.junit.jupiter.api.Test;

class HollowsTerrainTest {
    @Test void garbageIsRefusedAndTheRestOfTheLobbyStays() {
        for (String bad : new String[] {"", "!!", "AAAA", "eJwDAAAAAAE", "A".repeat(20000)})
            assertThrows(IllegalArgumentException.class, () -> HollowsTerrain.read(bad), bad);
        var book = new HollowsBook();
        book.load("m1A|1000|AQ|~garbage|ODAWA,300,100,300,NPC;m2B|1000|AQ", 2000);
        assertEquals(1, book.explored("m1A").count());
        assertEquals(1, book.spots("m1A").size());
        assertEquals(0, book.terrain("m1A").version());
        assertEquals("m1A|1000|AQ|ODAWA,300,100,300,NPC;m2B|1000|AQ", book.save(2000), "saves from before the caves stay the same");
    }

    @Test void roundTripStaysSmall() {
        var terrain = new HollowsTerrain();
        var random = new Random(3);
        var feet = new Vec3(500, 100, 500);
        for (int i = 0; i < 18_000; i++) {
            double yaw = random.nextDouble() * 360 - 180;
            var next = feet.add(random.nextGaussian() * 3, random.nextGaussian(), random.nextGaussian() * 3);
            if (ZoneMap.inside(next)) feet = next;
            terrain.see(feet, new Look((float) yaw, 0), null, 64);
        }
        String text = terrain.write();
        assertTrue(text.length() < 8000, "" + text.length());
        var copy = HollowsTerrain.read(text);
        for (int i = 0; i < HollowsTerrain.TOTAL; i++) {
            assertEquals(terrain.level(i), copy.level(i));
            assertEquals(terrain.magma(i), copy.magma(i));
        }
        assertEquals(text, copy.write());
    }

    @Test void outsideTheHollowsIsNothing() {
        var terrain = new HollowsTerrain();
        terrain.see(new Vec3(203, 100, 300), new Look(90, 0), null, 64);
        for (int i = 0; i < HollowsTerrain.TOTAL; i++) if (i != HollowsTerrain.index(203, 300)) assertEquals(0, terrain.level(i));
    }
}
