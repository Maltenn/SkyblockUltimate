package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.fishing.TreasureGrade.*;
import static io.github.maltenn.skyblockultimate.features.fishing.TreasureLog.Source.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TreasureLogTest {
    private final Instant now = Instant.EPOCH;
    private final Map<String, String> labels = new HashMap<>();
    private final Map<String, Long> counts = new HashMap<>();
    private final TreasureLog log = new TreasureLog(new TreasureLog.Store() {
        public void add(String key, long amount) { counts.merge(key, amount, Long::sum); }
        public long total(String key) { return counts.getOrDefault(key, 0L); }
        public String read(String key) { return labels.get(key); }
        public void write(String key, String value) { labels.put(key, value); }
    });

    @Test
    void latestReelWinsAndOnlyOneLineExtendsIt() {
        log.reel(now);
        log.reel(now.plusSeconds(1));
        var caught = log.treasure(GOOD, 10, now.plusSeconds(4));
        assertEquals(new TreasureLog.Catch(GOOD, 1, 1), caught);
        log.treasure(GOOD, 20, now.plusSeconds(4));
        assertEquals(1, log.streak());
        log.reel(now.plusSeconds(5));
        log.treasure(GREAT, 30, now.plusSeconds(9));
        assertEquals(0, log.streak());
        assertEquals(1, log.dryAny());
        assertEquals(3, log.dryGreat());
        assertEquals(60, counts.get("value"));
        assertEquals(1, counts.get("matched"));
    }

    @Test
    void separateDrySpellsAndRecords() {
        log.reel(now);
        log.expire(now.plusSeconds(4));
        assertEquals(1, log.dryAny());
        Instant later = now.plusSeconds(5);
        log.reel(later);
        log.treasure(GOOD, 0, later);
        assertEquals(0, log.dryAny());
        assertEquals(2, log.dryGreat());
        log.reel(later);
        log.treasure(GREAT, 1, later);
        assertEquals(0, log.dryGreat());
        assertEquals(3, log.dryOutstanding());
        log.reel(later);
        log.treasure(OUTSTANDING, 1, later);
        assertEquals(0, log.dryOutstanding());
        assertEquals(4, log.dryDye());
        assertEquals(3, log.streak());
        assertEquals(3, log.bestSession());
        log.reset();
        assertEquals(0, log.bestSession());
        assertEquals(0, log.streak());
        assertEquals(3, log.bestProfile());
        assertEquals(4, log.dryDye());
    }

    @Test
    void eitherSourceCountsOncePerWindow() {
        log.reel(now);
        log.treasure(GREAT, 1, now);
        assertEquals(new TreasureLog.Dye(1, 1), log.dye(now.plusSeconds(10), CHAT).orElseThrow());
        assertTrue(log.dye(now.plusSeconds(10), ITEM).isEmpty());
        assertEquals(0, log.dryDye());
        assertTrue(log.dye(now.plusSeconds(11), CHAT).isEmpty());
        assertTrue(log.dye(now.plusSeconds(11), ITEM).isEmpty());
        assertEquals(1, log.others());
        Instant later = now.plusSeconds(30);
        log.treasure(GOOD, 2, later);
        log.treasure(GOOD, 2, later);
        assertEquals(new TreasureLog.Dye(2, 0), log.dye(later, ITEM).orElseThrow());
        assertTrue(log.dye(later, CHAT).isEmpty());
        assertEquals(2, counts.get("dye"));
        log.reset();
        assertEquals(0, log.others());
    }

    @Test
    void dyeChanceAddsUpByGradeAndStartsAgainAfterADye() {
        for (int i = 0; i < 90; i++) log.treasure(GOOD, 1, now);
        for (int i = 0; i < 10; i++) log.treasure(OUTSTANDING, 1, now);
        assertEquals(new TreasureLog.Grades(90, 0, 10), log.sinceDye());
        assertEquals(0.10895, log.sinceDye().percent(), 1e-4);
        assertEquals(91743, log.dyeOneIn());
        log.dye(now, CHAT);
        assertEquals(new TreasureLog.Grades(0, 0, 0), log.sinceDye());
        assertEquals(0, log.sinceDye().percent());
        log.treasure(GREAT, 1, now);
        assertEquals(new TreasureLog.Grades(0, 1, 0), log.sinceDye());
    }

    @Test
    void olderProfilesStartFromWhatWasCounted() {
        counts.putAll(Map.of("good", 800L, "great", 150L, "outstanding", 50L));
        labels.put("treasures_since_dye", "100");
        assertEquals(new TreasureLog.Grades(800, 150, 50), log.sinceDye());
        counts.put("dye", 1L);
        assertEquals(new TreasureLog.Grades(80, 15, 5), log.sinceDye());
        log.treasure(OUTSTANDING, 1, now);
        assertEquals(new TreasureLog.Grades(80, 15, 6), log.sinceDye());
    }

    @Test
    void corruptLabelsAndOverflow() {
        labels.put("dry_any", "bad");
        labels.put("dry_great", "-3");
        labels.put("best_streak", "999999999999999999999");
        labels.put("dry_dye", Long.toString(Long.MAX_VALUE));
        assertEquals(0, log.dryAny());
        assertEquals(0, log.dryGreat());
        assertEquals(0, log.bestProfile());
        log.reel(now);
        assertEquals(Long.MAX_VALUE, log.dryDye());
    }
}
