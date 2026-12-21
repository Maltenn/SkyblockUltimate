package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SpeedCapTest {
    @Test
    void gearAndIsland() {
        var set = List.of("YOUNG_DRAGON_HELMET", "YOUNG_DRAGON_LEGGINGS", "YOUNG_DRAGON_BOOTS",
                "YOUNG_DRAGON_CHESTPLATE");
        Optional<String> none = Optional.empty();
        var knife = Optional.of("CACTUS_KNIFE");
        assertEquals(500, SpeedCap.of(0, Optional.of("RACING_HELMET"), List.of(), none, "hub", "", 100));
        assertEquals(500, SpeedCap.of(0, none, set, none, "hub", "", 100));
        assertEquals(400, SpeedCap.of(0, none, set.subList(0, 3), none, "hub", "", 100));
        assertEquals(400, SpeedCap.of(0, none, List.of(), knife, "hub", "", 100));
        assertEquals(500, SpeedCap.of(0, none, List.of(), knife, "garden", "", 100));
        assertEquals(500, SpeedCap.of(0, none, List.of(), Optional.of("CACTUS_KNIFE_3"), "garden", "", 100));
    }

    @Test
    void petReadingAndOverride() {
        Optional<String> none = Optional.empty();
        assertEquals(400, SpeedCap.of(0, none, List.of(), none, "hub", "", 100));
        assertEquals(500, SpeedCap.of(0, none, List.of(), none, "hub", "Black Cat", 100));
        assertEquals(100, SpeedCap.of(0, none, List.of(), none, "hub", "Snail", 100));
        assertEquals(500, SpeedCap.of(0, none, List.of(), none, "hub", "", 437));
        assertEquals(300, SpeedCap.of(300, none, List.of(), none, "hub", "Black Cat", 437));
    }
}
