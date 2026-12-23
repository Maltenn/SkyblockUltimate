package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class DianaArchiveTest {
    private final Map<String, String> labels = new HashMap<>();
    private final Map<String, Long> totals = new HashMap<>();
    static final Instant NOW = election(421);

    private static Instant election(int year) {
        return SkyblockCalendar.startOf(year, new SkyblockDate(SkyblockDate.Season.LATE_SPRING, 27));
    }

    private DianaArchive.Reader reader(boolean crown) {
        return new DianaArchive.Reader(k -> Optional.ofNullable(labels.get(k)), k -> totals.getOrDefault(k, 0L),
                id -> OptionalDouble.of(10), crown);
    }

    @Test
    void gapsOldCountersAndBrokenLabels() {
        labels.put("t420.loot", "v1,3,10,0,600000");
        labels.put("t420.worth", "v1,50,market");
        labels.put("t417.loot", "v1,3,10,0,600000,ITEM");
        labels.put("t416.loot", "v1,2,1,x,3");
        labels.put("t416.worth", "v1,20,market,0");
        totals.put("t416.all", 9L);
        totals.put("t416.king_minos", 1L);
        totals.put("t416.siamese_lynx", 2L);
        totals.put("t416.siamese_lynxes", 1L);
        totals.put("t410.all", 3L);
        var archive = reader(false).read(NOW, false, 0);
        assertEquals(List.of(420, 416, 410), archive.events().stream().map(DianaEvent::year).toList());
        assertTrue(archive.events().getFirst().then().isEmpty());
        var old = archive.events().get(1);
        assertEquals(9, old.creatures());
        assertEquals(1, old.kings());
        assertTrue(old.then().isEmpty());
        assertTrue(old.perBurrow().isEmpty());
        assertTrue(archive.value(old, "creatures").isEmpty());
        assertEquals(10, archive.average("profit").orElseThrow());
        assertEquals(3, reader(false).count("t416.", "siamese_lynxes"));
    }

    @Test
    void timeAndRanking() {
        labels.put("t421.loot", "v1,2,999,0,600000");
        labels.put("t420.loot", "v1,2,70,0,60000");
        labels.put("t419.loot", "v1,2,80,0,59999");
        labels.put("t418.loot", "v1,2,50,0,600000");
        var archive = reader(false).read(NOW, false, 1);
        var events = archive.events();
        assertTrue(events.getFirst().running());
        assertTrue(events.get(2).perHour().isEmpty());
        assertEquals(4200, events.get(1).perHour().orElseThrow());
        assertEquals(35, events.get(1).perBurrow().orElseThrow());
        assertEquals(420, archive.best("profit").orElseThrow().year());
        assertEquals(60, archive.average("profit").orElseThrow());
        assertEquals(2250, archive.average("rate").orElseThrow());
        assertTrue(archive.rank(events.getFirst(), "profit").isEmpty());
        assertTrue(archive.rank(events.get(2), "profit").isEmpty());
        assertEquals(2, archive.rank(events.getLast(), "profit").orElseThrow());
        assertEquals(50, reader(false).read(NOW, true, 10).average("profit").orElseThrow());
    }

    @Test
    void crownAndValuation() {
        labels.put("t420.loot", "v1,4,100,40,600000,+ANCIENT_CLAW,2");
        labels.put("t420.worth", "v1,80,npc,1");
        var event = reader(false).read(NOW, false, 10).events().getFirst();
        assertEquals(120, event.today().orElseThrow());
        assertEquals(new DianaEvent.Worth(80, Valuation.NPC, 1), event.then().orElseThrow());
        var archive = reader(true).read(NOW, true, 10);
        assertEquals(160, archive.events().getFirst().today().orElseThrow());
        assertEquals(120, archive.average("profit").orElseThrow());
        for (String invalid : List.of("v1,no,npc,1", "v1,12,abc,1", "v1,12,market,", "v1,-1,npc,0")) {
            labels.put("t420.worth", invalid);
            assertTrue(reader(false).read(NOW, true, 10).events().getFirst().then().isEmpty());
        }
    }

    @Test
    void boundedYears() {
        var keys = new ArrayList<String>();
        var reader = new DianaArchive.Reader(k -> { keys.add(k); return Optional.empty(); },
                k -> 0, id -> OptionalDouble.empty(), false);
        reader.read(election(1), false, 0);
        assertEquals(List.of("t1.loot"), keys);
        keys.clear();
        reader.read(NOW, false, 0);
        assertEquals("t221.loot", keys.getLast());
    }

    @Test
    void aNewTermMovesTheWindow() {
        labels.put("t421.loot", "v1,2,999,0,600000");
        labels.put("t221.loot", "v1,2,70,0,600000");
        assertEquals(List.of(421, 221), reader(false).read(NOW, false, 0).events().stream().map(DianaEvent::year).toList());
        var next = reader(false).read(election(422), false, 0);
        assertEquals(List.of(421), next.events().stream().map(DianaEvent::year).toList());
        assertFalse(next.events().getFirst().running());
        assertEquals(2, reader(false).read(NOW, false, 0).events().size());
    }
}
