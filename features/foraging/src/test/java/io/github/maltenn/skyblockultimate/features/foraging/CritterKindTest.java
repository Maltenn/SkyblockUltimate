package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.CritterKind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CritterKindTest {
    private BodySeen body(String type, String variant) {
        var point = new Vec3(0, 64, 0);
        return new BodySeen(1, "minecraft:" + type, variant, point, Box.around(point, 1, 1));
    }

    @Test void localSpeciesRequireTheRightIslandAndVariant() {
        for (String island : List.of("galatea", "foraging_2", "torrhus_canyon", "foraging_3")) {
            boolean galatea = island.equals("galatea") || island.equals("foraging_2");
            assertEquals(galatea ? Optional.of(SHELLWISE) : Optional.empty(), of(body("turtle", ""), island));
            assertEquals(galatea ? Optional.of(CORALOT) : Optional.empty(), of(body("axolotl", ""), island));
            for (String color : List.of("red_blue", "blue", "green", "yellow_blue", "gray", "")) {
                assertEquals(!galatea && color.equals("blue") ? Optional.of(BLUE_JAY) : Optional.empty(),
                        of(body("parrot", color), island));
            }
            for (String dye : List.of("yellow", "orange", "brown")) {
                assertEquals(galatea ? Optional.empty() : Optional.of(HIDEONSUN), of(body("shulker", dye), island));
            }
        }
        assertEquals(Optional.of(BLUE_JAY), byName("Blue Jay Shards"));
        assertEquals(Optional.of(CORALOT), byName("Coralot Shard"));
        assertEquals(Optional.of(SHELLWISE), byName("Shellwise"));
    }

    @Test void frogsNeedNames() {
        for (String island : List.of("galatea", "foraging_2", "torrhus_canyon", "foraging_3", "lotus_atoll")) {
            assertTrue(of(body("frog", ""), island).isEmpty());
            assertEquals(island.equals("lotus_atoll"), byName("Lotum", island).isPresent());
        }
        assertEquals(Set.of("minecraft:frog"), typeIds(Set.of(LOTUM)));
    }

    @Test void islandAndDyeMatter() {
        var fish = body("tadpole", "");
        assertEquals(Optional.of(BIRRIES), of(fish, "galatea"));
        assertTrue(of(fish, "hub").isEmpty());
        assertEquals(Optional.of(HIDEONLEAF), of(body("shulker", "green"), "foraging_2"));
        assertTrue(of(body("shulker", "purple"), "galatea").isEmpty());
        assertTrue(of(body("shulker", ""), "galatea").isEmpty());
        var sun = body("shulker", "yellow");
        assertTrue(of(sun, "galatea").isEmpty());
        assertEquals(Optional.of(HIDEONSUN), of(sun, "torrhus_canyon"));
        assertEquals(Optional.of(HIDEONSUN), of(sun, "foraging_3"));
        assertEquals(Optional.of(HIDEONLEAF), byName("Hideonleaf Shard", "galatea"));
        assertEquals(Optional.of(BIRRIES), byName("birries", "foraging_2"));
        assertEquals(Optional.of(BIRRIES), byName("BIRRIES Shards"));
        assertTrue(byName("Birries", "foraging_3").isEmpty());
        assertEquals(Set.of("minecraft:tadpole", "minecraft:shulker", "minecraft:turtle",
                "minecraft:axolotl", "minecraft:parrot"), typeIds());
    }
}
