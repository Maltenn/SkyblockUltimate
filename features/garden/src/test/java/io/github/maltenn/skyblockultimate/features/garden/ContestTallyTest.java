package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.garden.ContestBookTest.entry;
import static io.github.maltenn.skyblockultimate.features.garden.ContestRead.Bracket.*;
import io.github.maltenn.skyblockultimate.features.garden.ContestTally.Medals;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class ContestTallyTest {
    private final ContestBook book = new ContestBook();
    private final Instant now = Instant.EPOCH;

    private ContestTally tally(long seconds) {
        var totals = Map.of("jacob_tickets", 412L, "medals_gold", 2L, "medals_silver", 3L,
                "medals_bronze", 4L, "bits", 9200L);
        return ContestTally.from(book, true, now.plusSeconds(seconds), totals::get);
    }

    @Test void medalsByBracket() {
        var expected = List.of(new Medals(1, 1, 0), new Medals(1, 0, 1), new Medals(1, 0, 0),
                new Medals(0, 1, 0), new Medals(0, 0, 1), new Medals(0, 0, 0));
        int index = 0;
        for (var b : Arrays.asList(DIAMOND, PLATINUM, GOLD, SILVER, BRONZE, null)) {
            book.merge(List.of(entry(1, "Wheat", b, 1)), now);
            assertEquals(expected.get(index++), tally(0).medals());
        }
    }

    @Test void recentCropFirstThenFrequencyAndSeparateEstimate() {
        book.merge(List.of(entry(1, "Carrot", SILVER, 10), entry(2, "Potato", GOLD, 20),
                entry(3, "Potato", null, 30), entry(4, "Wheat", GOLD, 1240000)), now);
        book.likely = 1;
        var t = tally(21600);
        assertEquals("2 Gold, 1 Silver, 1 without a medal", t.brackets());
        assertEquals(new Medals(2, 1, 0), t.medals());
        assertEquals(List.of("Wheat", "Potato", "Carrot"), t.rows().stream().map(ContestTally.Row::crop).toList());
        assertEquals("Wheat · Gold · 1.24M crops", t.last());
        assertEquals("4 contests · +1 likely", t.card().claim());
        assertEquals(412, t.tickets());
        assertEquals(9, t.claimedMedals());
        assertEquals(9200, t.bits());
        assertEquals("", t.seen());
        assertEquals("6h ago", tally(21601).seen());
        assertEquals("2d ago", tally(172800).seen());
    }
}
