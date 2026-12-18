package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SprayTableTest {
    @Test
    void baitIds() {
        assertEquals("Tasty Cheese", SprayTable.materialForId("CHEESE_FUEL").orElseThrow());
        assertEquals("Dung", SprayTable.materialForId("DUNG").orElseThrow());
        assertTrue(SprayTable.materialForId("WHEAT").isEmpty());
    }

    @Test
    void materialsAndTools() {
        for (String pest : List.of("Fly", "Beetle", "Cricket", "Moth", "Locust", "Slug", "Rat", "Mite",
                "Mosquito", "Earthworm", "Firefly", "Dragonfly", "Praying Mantis", "Lunar Moth")) {
            assertTrue(SprayTable.pestsFor(SprayTable.materialForPest(pest).orElseThrow()).contains(pest));
        }
        assertEquals(List.of("Mosquito", "Earthworm"), SprayTable.pestsFor("Compost"));
        assertEquals("Compost", SprayTable.materialForCrop("Melon").orElseThrow());
        assertEquals("Jelly", SprayTable.materialForCrop("Wild Rose").orElseThrow());
        assertFalse(SprayTable.materialForPest("Field Mouse").isPresent());
        assertTrue(SprayTable.pestsFor("?").isEmpty());
        assertEquals(30, SprayTable.sprayonatorMinutes("SPRAYONATOR"));
        assertEquals(30, SprayTable.sprayonatorMinutes("?"));
    }
}
