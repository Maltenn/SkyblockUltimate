package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;
import java.util.Set;

class FishingArmorTest {
    private Optional<SkyblockItem> piece(String id, String... lore) {
        return Optional.of(RodKindTest.item(id, "", lore));
    }

    @Test
    void loreAndFallback() {
        var set = List.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS");
        var full = set.stream().map(slot -> piece("MAGMA_LORD_" + slot, "Sea Creature Chance: +4.5%")).toList();
        var first = FishingArmor.count(full, Set.of(), TextPattern::compiled);
        assertEquals(4, first.fishing());
        var partial = FishingArmor.count(List.of(piece("MAGMA_LORD_HELMET"), piece("MAGMA_LORD_CHESTPLATE"),
                piece("MAGMA_LORD_LEGGINGS"), piece("OTHER")), Set.of(), TextPattern::compiled);
        assertEquals(3, partial.fishing());
        assertEquals(1, partial.unknown());
        assertNotEquals(first.fingerprint(), partial.fingerprint());
    }

    @Test
    void extraSetAndTrophyStat() {
        var worn = List.of(piece("FROZEN_BLAZE_CHESTPLATE", "Health: +100"),
                piece("BRONZE_HUNTER_HELMET", "Trophy Fish Chance: +10%"), piece("NEW", "Trophy Fish Chance: +5%"));
        assertEquals(2, FishingArmor.count(worn, Set.of(), TextPattern::compiled).fishing());
        assertEquals(3, FishingArmor.count(worn, Set.of("FROZEN_BLAZE_"), TextPattern::compiled).fishing());
    }
}
