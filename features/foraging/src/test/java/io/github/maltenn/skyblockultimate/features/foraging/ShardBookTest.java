package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.ShardBook.Sort.*;
import static io.github.maltenn.skyblockultimate.features.foraging.ShardLines.Source.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.foraging.ShardLines.Gain;
import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class ShardBookTest {
    private final ShardBook book = new ShardBook();
    private final Gain hunt = new Gain("Birries", 2, HUNT);

    @Test void twoLinesOrTwoCatches() {
        var capture = new Gain("Birries", 2, CAPTURE);
        assertTrue(book.add(hunt, 100));
        assertTrue(book.add(hunt, 200));
        assertTrue(book.add(new Gain("Birries", 2, SENT), 300));
        assertFalse(book.add(capture, 900));
        assertTrue(book.add(capture, 1300));
        assertTrue(book.add(new Gain("Birries", 2, FUSION), 1400));
        assertTrue(book.add(hunt, 1500));
        assertEquals(6, book.count(HUNT));
        assertEquals(2, book.count(CAPTURE));
        assertEquals(2, book.count(SENT));
        assertEquals(10, book.entries().iterator().next().count());
    }

    @Test void gapAndCatchYield() {
        assertTrue(book.perCatch().isEmpty());
        book.add(hunt, 0);
        assertTrue(book.averageGapSeconds("SHARD_BIRRIES").isEmpty());
        book.add(new Gain("Birries", 1, CAPTURE), 3000);
        book.add(new Gain("Birries", 5, LOOT_SHARE), 8000);
        assertEquals(4, book.averageGapSeconds("SHARD_BIRRIES").orElseThrow());
        assertEquals(1.5, book.perCatch().orElseThrow());
        book.clear();
        assertTrue(book.entries().isEmpty());
        assertTrue(book.perCatch().isEmpty());
        assertNull(book.last());
        assertEquals(0, book.count(HUNT));
    }

    @Test void ranking() {
        book.add(hunt, 10);
        book.add(new Gain("Beetle", 8, CHARM), 20);
        book.add(new Gain("Water Snake", 1, FISHING), 30);
        var ranked = book.top(3, VALUE, id -> switch (id) {
            case "SHARD_BIRRIES" -> OptionalDouble.of(20);
            case "SHARD_WATER_SNAKE" -> OptionalDouble.of(30);
            default -> OptionalDouble.empty();
        });
        assertEquals(List.of("Birries", "Water Snake", "Beetle"), ranked.stream().map(ShardBook.Entry::name).toList());
        assertEquals("Beetle", book.top(1, COUNT, id -> OptionalDouble.empty()).getFirst().name());
        assertEquals("Water Snake", book.top(1, RECENT, id -> OptionalDouble.empty()).getFirst().name());
    }
}
