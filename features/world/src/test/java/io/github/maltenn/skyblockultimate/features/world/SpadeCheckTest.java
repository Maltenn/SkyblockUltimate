package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SpadeCheckTest {
    static SkyblockItem item(String id, String name) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void knownIdsAndConservativeFallback() {
        for (String id : List.of("ANCESTRAL_SPADE", "Archaic_Spade", "deific_spade"))
            assertTrue(SpadeCheck.spade(item(id, "")));
        assertTrue(SpadeCheck.spade(item("NEW_SPADE", "Ancient Deific Spade")));
        assertFalse(SpadeCheck.spade(item("OTHER_SPADE", "Garden Spade")));
        assertFalse(SpadeCheck.spade(item("OTHER", "Archaic Spade")));
        assertFalse(SpadeCheck.spade(item("", "")));
    }
}
