package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.features.world.DianaGearRead.Piece;
import org.junit.jupiter.api.Test;

class DianaGearBookTest {
    @Test void sameTierDifferentItemsAndDamage() {
        var book = new DianaGearBook();
        for (String held : new String[]{"FOUR_EYED_FISH", "MINOS_RELIC"}) {
            var pet = new Piece("GRIFFIN;5", "Griffin", 9.2, null, -1, 0, -1, 92, held);
            book.read(pet.identity(), pet, 10);
        }
        var copy = DianaGearBook.decode(book.encode());
        assertEquals(2, copy.entries().size());
        assertTrue(copy.owns("FOUR_EYED_FISH"));
        assertTrue(DianaGearBook.decode(book.encode().substring(4)).entries().isEmpty());
        assertTrue(DianaGearBook.decode("broken!").entries().isEmpty());
    }
}
