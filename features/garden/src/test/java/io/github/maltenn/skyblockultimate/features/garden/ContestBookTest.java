package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.ContestRead.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season;
import java.time.Instant;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ContestBookTest {
    private final ContestBook book = new ContestBook();
    private final Instant now = Instant.parse("2026-12-21T12:00:00Z");

    static Entry entry(int year, String crop, Bracket bracket, long score) {
        return new Entry(new ContestRead.Date(year, Season.SPRING, 1), crop, OptionalLong.of(score),
                Optional.ofNullable(bracket), Map.of(Bracket.GOLD, 100L), true, 5);
    }

    @Test void menuWinsAndChatOnlyFillsGaps() {
        var e = entry(2, "Wheat", Bracket.SILVER, 42);
        book.merge(List.of(e), now);
        book.claimed("Other", 2, Season.SPRING, 1);
        assertEquals(0, book.unclaimed());
        assertEquals(e.claimed(), book.recent.firstEntry().getValue());
        book.merge(List.of(e), now);
        assertEquals(1, book.unclaimed());
        book.merge(List.of(e.claimed()), now);
        assertEquals(0, book.unclaimed());
        book.claimed("Wheat", 3, Season.SPRING, 1);
        assertTrue(book.recent.firstEntry().getValue().score().isEmpty());
        assertEquals(new ContestBook.Stats(2, 42, Map.of(Bracket.SILVER, 1L)), book.stats().get("Wheat"));
        book.merge(List.of(entry(3, "Wheat", Bracket.GOLD, 101)), now);
        assertEquals(2, book.stats().get("Wheat").count());
        assertEquals(101, book.stats().get("Wheat").score());
        assertEquals(Bracket.GOLD, book.stats().get("Wheat").best().orElseThrow());
    }

    @Test void pagesAndProfileStateRoundTrip() {
        book.merge(List.of(entry(1, "Potato", null, 300)), now, new Page(1, 2), Set.of(1));
        assertFalse(book.complete);
        book.merge(List.of(entry(2, "Wheat", Bracket.GOLD, 100)), now, new Page(2, 2), Set.of(1, 2));
        book.bests.put("Potato", new ContestBook.Best(300, 100, 1.5));
        book.likely = 1;
        book.lastGuess = 123;
        var copy = ContestBook.decode(book.encode());
        assertTrue(copy.complete);
        assertEquals(now, copy.seenAt);
        assertEquals(book.bests, copy.bests);
        assertEquals(123, copy.lastGuess);
        assertEquals(1, copy.likely);
        assertEquals(2, copy.unclaimed());
        copy.merge(List.of(), now, new Page(1, 2), Set.of(1));
        assertEquals(1, copy.unclaimed());
        assertEquals(0, copy.likely);
        copy.merge(List.of(), now);
        assertEquals(0, copy.unclaimed());
        assertEquals(2, copy.recent.size());
    }

    @Test void foldAndRevisitWithoutDoubleCounting() {
        var entries = IntStream.rangeClosed(1, 602).mapToObj(i ->
                entry(i, "Wheat", i == 1 ? Bracket.DIAMOND : Bracket.SILVER, 700 - i)).toList();
        book.merge(entries, now);
        var labels = book.encode();
        assertEquals(6, labels.keySet().stream().filter(k -> k.startsWith("contests.")).count());
        var copy = ContestBook.decode(labels);
        assertEquals(600, copy.recent.size());
        assertEquals(3, copy.recent.lastEntry().getValue().date().year());
        assertEquals(book.recent, copy.recent);
        copy.merge(entries, now);
        var stats = copy.stats().get("Wheat");
        assertEquals(602, stats.count());
        assertEquals(699, stats.score());
        assertEquals(Bracket.DIAMOND, stats.best().orElseThrow());
        assertEquals(601, stats.brackets().get(Bracket.SILVER));
        assertEquals(602, copy.unclaimed());
        labels.put("contests.0", "garbage#");
        labels.compute("contests.1", (k, v) -> v.substring(0, v.length() / 2));
        assertEquals(400, ContestBook.decode(labels).recent.size());
        assertTrue(ContestBook.decode(Map.of("state", "!", "folded", "?")).stats().isEmpty());
    }
}
