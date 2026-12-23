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
        book.load(book.save(), book.saveMixed());
        assertEquals(Rarity.EPIC, book.tier("BEE").orElseThrow());
        assertTrue(book.onlyTier("BEE").isEmpty(), "two rarities seen, so not certain");
        book.load("", "BEE");
        assertTrue(book.tier("BEE").isEmpty());
    }

    @Test
    void oneRarityIsCertainUntilAnotherIsSeen() {
        see("BEE", Rarity.EPIC, 100000);
        see("BEE", Rarity.EPIC, 0);
        assertEquals(Rarity.EPIC, book.onlyTier("BEE").orElseThrow());
        assertTrue(book.remember(new PetInfo("BEE", Rarity.RARE, OptionalInt.empty(), 0,
                Optional.empty(), Optional.empty())), "a lower copy changes what is saved");
        assertTrue(book.onlyTier("BEE").isEmpty());
        assertEquals("BEE", book.saveMixed());
    }

    @Test
    void bounded() {
        for (int i = 0; i <= 200; i++) see("PET" + i, Rarity.COMMON, 0);
        assertEquals(200, book.save().split(",").length);
        assertTrue(book.tier("PET200").isEmpty());
    }
}
