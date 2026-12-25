package io.github.maltenn.skyblockultimate.api.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class RarityTest {
    @Test
    void hypixelsItemListCallsDivineSupreme() {
        assertEquals(Optional.of(Rarity.DIVINE), Rarity.parse("SUPREME"));
        assertEquals(Optional.of(Rarity.DIVINE), Rarity.parse("divine"));
        assertEquals(Optional.of(Rarity.VERY_SPECIAL), Rarity.parse("VERY SPECIAL"));
        assertEquals(Optional.empty(), Rarity.parse("SUPER"));
    }
}
