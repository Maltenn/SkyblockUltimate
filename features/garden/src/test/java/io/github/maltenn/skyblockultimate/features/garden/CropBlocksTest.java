package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CropBlocksTest {
    @Test
    void matchesToolNames() {
        String[] ids = "wheat carrots potatoes sugar_cane nether_wart melon pumpkin carved_pumpkin cactus cocoa red_mushroom brown_mushroom sunflower rose_bush".split(" ");
        String[] crops = "Wheat,Carrot,Potato,Sugar Cane,Nether Wart,Melon,Pumpkin,Pumpkin,Cactus,Cocoa Beans,Mushroom,Mushroom,Sunflower,Wild Rose".split(",");
        for (int i = 0; i < ids.length; i++) {
            String name = CropBlocks.crop("minecraft:" + ids[i]).orElseThrow();
            assertEquals(crops[i], name);
            assertTrue(FarmingRate.TOOLS.values().stream().anyMatch(c -> c.name().equals(name)));
        }
        for (String id : "melon_stem pumpkin_stem short_grass farmland red_mushroom_block oak_leaves".split(" ")) {
            assertTrue(CropBlocks.crop("minecraft:" + id).isEmpty());
        }
        assertEquals("Moonflower", CropBlocks.resolve("Sunflower", "Moonflower"));
        assertEquals("sugar_cane", CropBlocks.key("Sugar Cane"));
        assertEquals("cocoa_beans", CropBlocks.key("Cocoa Beans"));
    }
}
