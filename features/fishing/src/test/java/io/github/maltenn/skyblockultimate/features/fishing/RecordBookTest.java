package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.RecordBook.Record.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RecordBookTest {
    private final Instant now = Instant.EPOCH;
    private final HashMap<String, String> labels = new HashMap<>();
    private final RecordBook.Store store = new RecordBook.Store() {
        public String read(String key) { return labels.get(key); }
        public void write(String key, String text) { labels.put(key, text); }
        public void remove(String key) { labels.remove(key); }
    };
    private final RecordBook book = new RecordBook(store);

    @Test
    void firstImprovementSurvivesRestart() {
        labels.put("best.double_hook", "1");
        labels.put("best.double_hook.at", "0");
        assertTrue(book.seaCreature("squid", "water", 2, now).isEmpty());
        assertTrue(book.seaCreature("puddle_jumper", "water", 1, now).isEmpty());
        assertEquals(new RecordBook.NewBest(DOUBLE_HOOK, 2, 1, Optional.of(now)),
                book.seaCreature("squid", "water", 2, now.plusSeconds(5)).getFirst());
        var resumed = new RecordBook(store);
        assertEquals(2, resumed.best(DOUBLE_HOOK));
        assertEquals(2, resumed.current(DOUBLE_HOOK));
        assertTrue(resumed.seaCreature("squid", "water", 2, now.plusSeconds(7)).isEmpty());
        assertEquals(Optional.of(now.plusSeconds(7)), resumed.bestAt(DOUBLE_HOOK));
        assertEquals(new RecordBook.StreakEnded(DOUBLE_HOOK, 3, true, 1, Optional.of(now)),
                resumed.seaCreature("squid", "water", 1, now).getFirst());
        assertEquals(0, resumed.current(DOUBLE_HOOK));
        assertTrue(resumed.seaCreature("squid", "water", 1, now).isEmpty());
    }

    private void treasure(TreasureGrade grade) {
        book.caught(new CatchJoin.Catch(CatchJoin.Kind.TREASURE, grade, false), now);
    }

    @Test
    void gradeStreaksOnlyCompareTreasures() {
        treasure(TreasureGrade.GREAT);
        treasure(TreasureGrade.OUTSTANDING);
        var join = new CatchJoin();
        join.reel(now, false, true);
        join.poll(now.plusSeconds(2)).ifPresent(c -> book.caught(c, now));
        assertEquals(2, book.current(TREASURE));
        for (var kind : new CatchJoin.Kind[]{CatchJoin.Kind.SEA_CREATURE, CatchJoin.Kind.PLAIN, CatchJoin.Kind.TROPHY}) {
            book.caught(new CatchJoin.Catch(kind, null, false), now);
            assertEquals(0, book.current(TREASURE));
            assertEquals(2, book.current(GREAT));
            assertEquals(1, book.current(OUTSTANDING));
            treasure(TreasureGrade.GOOD);
            assertEquals(0, book.current(GREAT));
            assertEquals(0, book.current(OUTSTANDING));
            treasure(TreasureGrade.GREAT);
            treasure(TreasureGrade.OUTSTANDING);
        }
    }

    @Test
    void junkAndMusical() {
        var join = new CatchJoin();
        for (String grade : new String[]{"GOOD JUNK", "GREAT JUNK", "OUTSTANDING JUNK", "MUSICAL"}) {
            join.junk(grade, now);
            book.caught(join.poll(now.plusSeconds(2)).orElseThrow(), now);
        }
        assertEquals(4, book.current(TREASURE));
        assertEquals(2, book.best(GREAT));
        assertEquals(1, book.best(OUTSTANDING));
        assertEquals(0, book.current(GREAT));
        assertEquals(0, book.current(OUTSTANDING));
    }

    @Test
    void festivalTotalsAndDates() {
        book.seaCreature("nurse_shark", "festival", 2, now);
        Instant last = now.plusSeconds(10);
        book.seaCreature("great_white_shark", "festival", 2, last);
        assertEquals(4, book.current(FESTIVAL_SHARKS));
        assertEquals(2, book.festivalCounts().get("great_white_shark"));
        var end = (RecordBook.FestivalEnded) new RecordBook(store).festivalEnded(last, "chat").getFirst();
        assertTrue(end.newBest());
        assertTrue(end.whiteNewBest());
        assertEquals(4, book.best(FESTIVAL_SHARKS));
        assertEquals(2, book.best(FESTIVAL_GREAT_WHITES));
        assertEquals(Optional.of(last), book.bestAt(FESTIVAL_SHARKS));
        assertEquals(Optional.of(last), book.bestAt(FESTIVAL_GREAT_WHITES));
        assertTrue(book.festivalEnded(last, "chat").isEmpty());
        assertFalse(book.festivalOpen());
    }

    @Test
    void expirySeparatesRuns() {
        book.seaCreature("blue_shark", "festival", 2, now);
        assertTrue(book.expire(now.plusSeconds(3900)).isEmpty());
        Instant later = now.plusSeconds(4200);
        var events = book.seaCreature("tiger_shark", "festival", 2, later);
        var end = (RecordBook.FestivalEnded) events.getFirst();
        assertEquals("timeout", end.source());
        assertEquals(2, end.total());
        assertEquals(0, book.festivalCounts().get("blue_shark"));
        assertEquals(2, book.current(FESTIVAL_SHARKS));
        assertEquals(1, book.expire(later.plusSeconds(3901)).size());
    }

    @Test
    void malformedLabels() {
        labels.put("best.treasure", "-3");
        labels.put("best.treasure.at", "never");
        labels.put("streak.treasure", "no");
        labels.put("festival.opened", "-1");
        assertEquals(0, book.current(TREASURE));
        assertEquals(0, book.best(TREASURE));
        assertTrue(book.bestAt(TREASURE).isEmpty());
        assertFalse(book.festivalOpen());
    }
}
