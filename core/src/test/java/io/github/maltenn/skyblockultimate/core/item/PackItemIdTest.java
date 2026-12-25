package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PackItemIdTest {
    /** The left side are our keys (Hypixel's list, price keys, NotEnoughUpdates recipe ids), the right side Catharsis' names. */
    @ParameterizedTest
    @CsvSource({
        "HYPERION, hyperion",
        "INK_SACK:4, ink_sack.4",
        "DOUBLE_PLANT:4, double_plant.4",
        "PET:BEE, pets/bee",
        "PET:BEE:BEE_SKIN, pets/bee",
        "BEE;4, pets/bee",
        "MUSIC_RUNE;1, runes/music",
        "POTION_SPEED;3, potions/speed",
        "ENCHANTMENT_SHARPNESS_5, enchantments/sharpness",
        "ENCHANTMENT_ULTIMATE_WISE_5, enchantments/ultimate_wise",
    })
    void namesAsPacksWriteThem(String key, String name) {
        assertEquals(Optional.of(name), PackItemId.of(key));
    }

    @Test
    void whatNoPackCanNameStaysPlain() {
        assertEquals(Optional.empty(), PackItemId.of("ATTRIBUTE_SHARD_MANA_POOL;1"));
        assertEquals(Optional.empty(), PackItemId.of("PET:"));
        assertEquals(Optional.empty(), PackItemId.of("Not an id"));
        assertEquals(Optional.empty(), PackItemId.of(""));
    }
}
