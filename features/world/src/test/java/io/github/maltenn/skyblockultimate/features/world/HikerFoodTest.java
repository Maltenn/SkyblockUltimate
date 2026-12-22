package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class HikerFoodTest {
    static SkyblockItem stack(String id, String name) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void answersAndVanillaIcons() {
        var answers = Map.of("from a cow.", "Steak", "meat from a fowl.", "Cooked Chicken",
                "red on the inside, green on the outside.", "Melon Slice", "a cooked potato.", "Baked Potato",
                "a stew.", "Rabbit Stew", "a grilled meat.", "Cooked Porkchop",
                "red and crunchy.", "Apple", "made of wheat.", "Bread");
        assertEquals(answers.size(), HikerFood.values().length);
        answers.forEach((description, item) -> {
            var food = HikerFood.find(description);
            assertEquals(item, food.item);
            assertTrue(food.matches(stack("", item)));
            assertTrue(food.matches(stack(food.icon, "?")));
        });
        assertTrue(HikerFood.STEAK.matches(stack("", "sTeAk")));
        assertTrue(HikerFood.STEAK.matches(stack("", "COOKED BEEF")));
        assertTrue(HikerFood.MELON.matches(stack("", "melon")));
        assertTrue(HikerFood.MELON.matches(stack("", "MELON SLICE")));
        assertFalse(HikerFood.MELON.matches(stack("", "Enchanted Melon")));
        assertNull(HikerFood.find("a snack."));
    }
}
