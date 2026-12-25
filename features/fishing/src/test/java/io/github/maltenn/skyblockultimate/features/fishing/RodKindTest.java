package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.fishing.RodKind.Kind.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Map;
import java.util.Optional;

class RodKindTest {
    static SkyblockItem item(String id, String type, String... lore) {
        return new SkyblockItem(id, Optional.empty(), BaitReadings.name(id), List.of(lore), 1,
                Optional.empty(), type, false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
    }

    private RodKind.Kind classify(String id, String type, String... lore) {
        return RodKind.of(Optional.of(item(id, type, lore)), TextPattern::compiled);
    }

    @Test
    void separatesWeaponsFromWaterAndLavaRods() {
        assertEquals(ROD, classify("ROD_OF_THE_SEA", "LEGENDARY FISHING ROD"));
        assertEquals(LAVA_ROD, classify("MAGMA_ROD", ""));
        // Ids from recipes.json and the public item list, whose lore starts with "Lava Rod".
        assertEquals(LAVA_ROD, classify("POLISHED_TOPAZ_ROD", "RARE FISHING ROD"));
        assertEquals(LAVA_ROD, classify("ELLES_LAVA_ROD", "SPECIAL FISHING ROD"));
        assertEquals(WEAPON, classify("FLAMING_FLAY", "LEGENDARY FISHING WEAPON"));
        for (String id : List.of("GRAPPLING_HOOK", "ZOMBIE_COMMANDER_WHIP", "SOUL_WHIP")) {
            assertEquals(TOOL, classify(id, "LEGENDARY SWORD"));
        }
    }

    @Test
    void ignoresUnusableAndUnknownRods() {
        assertEquals(DIRT, classify("DIRT_ROD", ""));
        assertEquals(SKIP, classify("CARNIVAL_ROD", "FISHING ROD"));
        assertEquals(SKIP, classify("MAGMA_ROD", "", "This rod is broken!"));
        assertEquals(NONE, RodKind.of(Optional.empty(), TextPattern::compiled));
    }
}
