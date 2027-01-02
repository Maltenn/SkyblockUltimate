package io.github.maltenn.skyblockultimate.api.price;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DraconicAltarTest {
    @Test void guaranteedAmounts() {
        for (String id : List.of("END_HELMET", "END_CHESTPLATE", "END_LEGGINGS", "END_BOOTS", "ENDER_NECKLACE",
                "ENDER_CLOAK", "ENDER_BELT", "ENDER_GAUNTLET", "ENDER_MONOCLE", "END_STONE_BOW", "OBSIDIAN_CHESTPLATE"))
            assertEquals(3, DraconicAltar.essence(id), id);
        Map.of("HELMET", 25, "CHESTPLATE", 40, "LEGGINGS", 35, "BOOTS", 20).forEach((slot, amount) -> {
            for (String kind : List.of("OLD", "WISE", "YOUNG", "STRONG", "UNSTABLE", "PROTECTOR"))
                assertEquals(amount.longValue(), DraconicAltar.essence(kind + "_DRAGON_" + slot));
            assertEquals(amount * 2, DraconicAltar.essence("SUPERIOR_DRAGON_" + slot));
            assertEquals(amount + 10, DraconicAltar.essence("HOLY_DRAGON_" + slot));
        });
        assertEquals(60, DraconicAltar.essence("ASPECT_OF_THE_DRAGON"));
        assertEquals(0, DraconicAltar.essence("FROZEN_DRAGON_HELMET"));
        assertEquals(0, DraconicAltar.essence("ENDER_DRAGON_SWORD"));
    }
}
