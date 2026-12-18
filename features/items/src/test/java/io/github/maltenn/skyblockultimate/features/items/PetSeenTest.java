package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class PetSeenTest {
    private final PetSeen book = new PetSeen();

    private void see(String type, Rarity tier, double exp) {
        book.remember(new PetInfo(type, tier, OptionalInt.empty(), exp, Optional.empty(), Optional.empty()));
    }

    @Test
    void bestCopyAndProfileSwitch() {
        see("BEE", Rarity.COMMON, 0);
        see("BEE", Rarity.EPIC, 100000);
        see("BEE", Rarity.RARE, 0);
        assertEquals("BEE=EPIC", book.save());
        book.load(book.save());
        assertEquals(Rarity.EPIC, book.tier("BEE").orElseThrow());
        book.load("");
        assertTrue(book.tier("BEE").isEmpty());
    }

    @Test
    void bounded() {
        for (int i = 0; i <= 200; i++) see("PET" + i, Rarity.COMMON, 0);
        assertEquals(200, book.save().split(",").length);
        assertTrue(book.tier("PET200").isEmpty());
    }
}
