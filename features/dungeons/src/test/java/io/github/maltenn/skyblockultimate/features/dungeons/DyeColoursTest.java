package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DyeColoursTest {
    @Test
    void wordsAndAliases() {
        for (String word : List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink",
                "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black")) {
            assertEquals(Optional.of(word), DyeColours.fromTitle(word));
        }
        assertEquals(Optional.of("light_blue"), DyeColours.fromTitle("LIGHT BLUE"));
        assertEquals(Optional.of("light_gray"), DyeColours.fromTitle("light gray"));
        assertEquals(Optional.of("light_gray"), DyeColours.fromTitle("SILVER"));
        assertTrue(DyeColours.fromTitle("GOLD").isEmpty());
        assertTrue(DyeColours.fromTitle(null).isEmpty());
    }

    @Test
    void fullPrefixesAndFamilies() {
        for (String word : List.of("light_blue", "blue", "light_gray", "gray", "red")) {
            for (String family : List.of("dye", "wool", "stained_glass", "stained_glass_pane", "terracotta",
                    "concrete", "concrete_powder", "carpet", "candle", "bed", "banner", "shulker_box")) {
                assertEquals(Optional.of(word), DyeColours.ofItem("minecraft:" + word + "_" + family));
            }
        }
    }

    @Test
    void plainDyesAndUnknownIds() {
        assertEquals(Optional.of("white"), DyeColours.ofItem("minecraft:bone_meal"));
        assertEquals(Optional.of("blue"), DyeColours.ofItem("minecraft:lapis_lazuli"));
        assertEquals(Optional.of("brown"), DyeColours.ofItem("minecraft:cocoa_beans"));
        assertEquals(Optional.of("black"), DyeColours.ofItem("minecraft:ink_sac"));
        for (String id : List.of("", "minecraft:stone", "minecraft:red_sand", "minecraft:silver_dye",
                "minecraft:dark_blue_wool", "other:red_wool", "red_wool", "other:bone_meal")) {
            assertTrue(DyeColours.ofItem(id).isEmpty(), id);
        }
        assertTrue(DyeColours.ofItem(null).isEmpty());
    }
}
