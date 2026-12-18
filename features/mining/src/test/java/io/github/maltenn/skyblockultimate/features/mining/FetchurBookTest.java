package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class FetchurBookTest {
    @Test
    void uniqueRequestsAndNormalizedClues() {
        assertEquals(13, FetchurBook.all().size());
        var keys = new HashSet<String>();
        var clues = new HashSet<String>();
        for (var request : FetchurBook.all()) {
            assertTrue(keys.add(request.key()));
            String riddle = request.riddle();
            String clue = riddle.substring(riddle.indexOf(' ') + 1);
            assertTrue(clues.add(clue));
            assertEquals(request, FetchurBook.lookup(riddle).orElseThrow());
            String swapped = (riddle.startsWith("its ") ? "they're  " : "it's  ") + clue;
            assertEquals(request, FetchurBook.lookup(swapped.toUpperCase(Locale.ROOT) + "!").orElseThrow());
        }
        assertTrue(FetchurBook.lookup("its a hint").isEmpty());
        assertEquals("Mithril Powder and 10 Bits", FetchurBook.reward());
    }

    @Test
    void seedRepeatsWithinEachMonthAndLeavesPearlsUnscheduled() {
        var keys = List.of("yellow_glass", "compass", "mithril", "firework", "coffee", "door",
                "rabbit_foot", "superboom", "pumpkin", "flint_and_steel", "emerald", "red_wool");
        assertEquals(12, new HashSet<>(keys).size());
        for (int day = 1; day <= 31; day++) {
            assertEquals(keys.get((day - 1) % 12), FetchurBook.seeded(LocalDate.of(2026, 12, day)).key());
        }
        assertEquals("ender_pearl", FetchurBook.lookup("theyre round and green, or purple").orElseThrow().key());
    }
}
