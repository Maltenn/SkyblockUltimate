package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.time.Instant;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ContestRead.Bracket.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ContestMedalBookTest {
    private final ContestMedalBook book = new ContestMedalBook();

    private MenuItem item(int year, int percent, int amount) {
        return new MenuItem(10, "minecraft:paper", Optional.empty(), 1, "Spring 31st, Year " + year,
                List.of("Melon Slice Contest", "Your score: 1,240,000", "You placed in the SILVER bracket!",
                        "GOLD (Top " + percent + "%): " + amount + ",000", "SILVER (Top 30%): 12,000"));
    }

    @Test void regimesAndRevisits() {
        assertTrue(book.estimate("Melon", GOLD, Optional.empty(), 10).isEmpty());
        assertFalse(book.read(new MenuItem(1, "paper", Optional.empty(), 1, "Spring 31st, Year 473",
                List.of("Wheat Contest"))));
        assertEquals(Map.of(GOLD, 10, SILVER, 30), ContestRead.percents(item(470, 10, 123)));
        for (int i = 1; i <= 5; i++) assertTrue(book.read(item(470 + i, i > 3 ? 20 : 10, i)));
        assertFalse(book.read(item(475, 20, 5)));
        var normal = book.estimate("Melon", GOLD, Optional.of(false), 10).orElseThrow();
        assertEquals(2000, normal.score());
        assertEquals(3000, normal.safe());
        assertEquals(473, normal.newest().year());
        assertFalse(normal.mixed());
        var mixed = book.estimate("Melon", GOLD, Optional.empty(), 10).orElseThrow();
        assertTrue(mixed.mixed());
        assertEquals(5, mixed.count());
        book.read(item(476, 20, 500));
        assertEquals(5000, book.estimate("Melon", GOLD, Optional.empty(), 10).orElseThrow().score());
        assertTrue(book.estimate("Melon", DIAMOND, Optional.empty(), 10).isEmpty());
    }

    @Test void fortuneStaysWithThePaceItWasMeasuredWith() {
        assertTrue(book.savePace("Wheat", 5000, 400, Instant.EPOCH));
        assertTrue(book.savePace("Carrot", 5000, Instant.EPOCH));
        var labels = book.encode();
        assertEquals("1,5000,0,400", labels.get("medals.0"));
        assertEquals("1,5000,0", labels.get("medals.1"), "a save from before stays readable");
        var loaded = ContestMedalBook.decode(labels);
        assertEquals(400, loaded.fortune("Wheat"));
        assertEquals(0, loaded.fortune("Carrot"));
        assertEquals(515, ContestPace.fortune(123000, 5000, 400));
        assertEquals(400, ContestPace.fortune(100000, 5000, 400));
        assertEquals(1, ContestPace.fortune(10, 5000, 400));
        assertEquals(0, ContestPace.fortune(100000, 5000, 0));
        assertEquals(0, ContestPace.fortune(100000, 0, 400));
    }

    @Test void capAndIndependentChunks() {
        for (int i = 30; i > 0; i--) book.read(item(460 + i, 10, i));
        assertTrue(book.savePace("Wheat", 10, Instant.EPOCH));
        assertFalse(book.savePace("Wheat", 40, Instant.EPOCH.plusSeconds(59)));
        assertTrue(book.savePace("Wheat", 30, Instant.EPOCH.plusSeconds(60)));
        assertFalse(book.savePace("Melon", 0, Instant.EPOCH));
        var labels = book.encode();
        var loaded = ContestMedalBook.decode(labels);
        assertEquals(labels, loaded.encode());
        assertEquals(20, loaded.estimate("Melon", GOLD, Optional.empty(), 20).orElseThrow().count());
        assertEquals(29000, loaded.estimate("Melon", GOLD, Optional.empty(), 3).orElseThrow().score());
        labels.merge("medals.4", "|broken", String::concat);
        var recovered = ContestMedalBook.decode(labels);
        assertTrue(recovered.estimates("Melon", Optional.empty(), 10).isEmpty());
        assertEquals(30, recovered.pace("Wheat"));
    }
}
