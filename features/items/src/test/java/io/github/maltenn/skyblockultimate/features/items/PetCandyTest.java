package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;

class PetCandyTest {
    private Optional<LoreEdit> edit(int level, int candy, String... lore) {
        var data = Map.<String, Object>of("id", "PET", "petInfo",
                Map.of("type", "WITCH", "tier", "LEGENDARY", "candyUsed", candy));
        return PetCandy.edit(ItemReader.read(data, "[Lvl " + level + "] Witch", List.of(lore), 1).orElseThrow());
    }

    @Test
    void insertOnceBeforeMaxRegardlessOfLevelCap() {
        for (int level : List.of(100, 200)) {
            var edit = edit(level, 6, "", "MAX LEVEL").orElseThrow();
            assertEquals(1, edit.from());
            assertEquals(edit.from(), edit.to());
            assertEquals("(6/10) Pet Candy Used", edit.lines().getFirst().plain());
            assertEquals(TooltipLine.GREEN, edit.lines().getFirst().spans().getFirst().rgb());
            assertEquals("", edit.lines().getLast().plain());
        }
    }

    @Test
    void existingLineZeroOrLeveling() {
        assertTrue(edit(100, 6, "(6/10) Pet Candy Used", "", "MAX LEVEL").isEmpty());
        assertTrue(edit(100, 10, "MAX LEVEL", "(10/10) Pet Candy Used").isEmpty());
        assertTrue(edit(100, 0, "MAX LEVEL").isEmpty());
        assertTrue(edit(98, 6, "Progress to Level 99: 23.3%").isEmpty());
    }
}
