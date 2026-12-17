package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class MinionSkillsTest {
    @Test
    void categories() {
        assertEquals(Optional.of("Mining"), MinionSkills.skillOf("Cobblestone Minion"));
        assertEquals(Optional.of("Farming"), MinionSkills.skillOf("Wheat Minion"));
        assertEquals(Optional.of("Fishing"), MinionSkills.skillOf("Clay Minion"));
        assertEquals(Optional.of("Foraging"), MinionSkills.skillOf("Oak Minion"));
        assertEquals(Optional.of("Combat"), MinionSkills.skillOf("Revenant Minion"));
        assertTrue(MinionSkills.skillOf("Mystery Minion").isEmpty());
    }
}
