package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.PowerStoneReading.read;
import static io.github.maltenn.skyblockultimate.features.items.PowerStoneReadingTest.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class PowerStoneBookTest {
    @Test void persistencePagesAndTransitions() {
        var book = new PowerStoneBook();
        book.apply(read(powers()).orElseThrow(), 419);
        assertEquals(1263, book.powers.get("strong").mp());
        var first = read(guide("", entry(1, "A", "Stone", false))).orElseThrow();
        var second = read(guide("", entry(1, "B", "Rock", true))).orElseThrow();
        assertTrue(book.apply(first, 0).isEmpty());
        assertTrue(book.apply(second, 0).isEmpty());
        var copy = PowerStoneBook.decode(book.encode());
        assertEquals(book.guide, copy.guide);
        assertEquals(book.powers, copy.powers);
        var changed = read(guide("", entry(2, "A", "Stone", true))).orElseThrow();
        assertEquals(List.of("A"), copy.apply(changed, 0));
        assertTrue(copy.apply(changed, 0).isEmpty());
        assertEquals(2, copy.guide.size());
        assertTrue(PowerStoneBook.decode("!?").powers.isEmpty());
        assertTrue(PowerStoneBook.decode(book.encode().substring(0, 40)).powers.isEmpty());
    }
}
