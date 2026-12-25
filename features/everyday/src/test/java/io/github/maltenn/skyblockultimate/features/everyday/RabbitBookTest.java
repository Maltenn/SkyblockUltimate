package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Outcome;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Source;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RabbitBookTest {
    @Test
    void replacementsAndCap() {
        var book = new RabbitBook();
        var menu = new RabbitMenuRead(new RabbitMenuRead.Summary(1, 2, 50, null, null),
                List.of(new RabbitMenuRead.Head("Test", null, true, 9L, null)), 0, 0);
        book.read(menu, 1);
        book.apply(new RabbitFind("Test", Rarity.RARE, Source.FACTORY, Outcome.DUPLICATE, 5, 0, Instant.EPOCH));
        assertEquals(1, book.capped(10));
        var copy = RabbitBook.decode(book.encode());
        assertEquals(book.encode(), copy.encode());
        copy.read(menu, 2);
        assertEquals(0, copy.capped(10));
        assertEquals(Rarity.RARE, copy.rabbits.get("Test").rarity());
        assertEquals(1, book.capped(10));
        var fresh = new RabbitFind("Other", Rarity.COMMON, Source.OTHER, Outcome.NEW, 0, 0, Instant.EPOCH);
        assertTrue(copy.apply(fresh));
        assertEquals(2, copy.found());
        copy.read(menu, 3);
        assertFalse(copy.apply(fresh));
        assertTrue(RabbitBook.decode("").rabbits.isEmpty());
    }
}
