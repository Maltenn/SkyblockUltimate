package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;

class DragonLedgerTest implements DragonLedger.Store {
    private final Map<String, Long> counters = new HashMap<>();
    private final Map<String, String> labels = new HashMap<>();
    private final DragonLedger ledger = new DragonLedger(this);
    public long session(String key) { return total(key); }
    public long total(String key) { return counters.getOrDefault(key, 0L); }
    public void add(String key, long amount) { counters.merge(key, amount, Long::sum); }
    public Optional<String> label(String key) { return Optional.ofNullable(labels.get(key)); }
    public void setLabel(String key, String value) { labels.put(key, value); }

    private DragonFight fight(long eyes) {
        var f = new DragonFight(DragonKind.OLD, eyes, false, Instant.EPOCH, OptionalDouble.of(100));
        f.down = f.start.plusSeconds(60);
        f.place = 2;
        f.damage = 50;
        f.top = 100;
        f.add("OLD_FRAGMENT", "Old Dragon Fragment", 2, OptionalDouble.of(20), "pickup");
        return f;
    }

    @Test void splitsAndRecords() {
        assertTrue(ledger.recent().isEmpty());
        assertEquals(0, ledger.stats(true).rate());
        var paid = fight(2);
        var result = ledger.book(paid, true);
        assertNull(ledger.book(paid, true));
        assertEquals(result, ledger.recent().getFirst());
        assertEquals(-160, ledger.best("best_profit", 0));
        ledger.book(fight(0), false);
        assertEquals(2, total("fights"));
        assertEquals(1, total("fights_eyes"));
        assertEquals(-160, total("profit"));
        assertEquals(-160, total("profit_eyes"));
        assertEquals(-160, ledger.stats(false).average());
        assertEquals(-9600, ledger.stats(true).rate());
        var free = fight(0);
        free.place = 1;
        free.damage = 100;
        ledger.book(free, true);
        assertEquals(-120, total("kind.old.profit"));
        assertEquals(3, total("kind.old"));
        assertEquals(6, total("item.OLD_FRAGMENT"));
        assertEquals(40, ledger.best("best_profit", 0));
        assertEquals(500, ledger.best("best_weight", 0));
        assertEquals(1, ledger.best("best_place", 0));
    }

    @Test void brokenHistory() {
        for (int i = 0; i < 14; i++) ledger.book(fight(1), true);
        var recent = ledger.recent();
        assertEquals(10, recent.size());
        setLabel("recent", "garbage;1,OLD,2,NaN,10,0,0,0,000;1,BAD,1,1,1,1,1,1,000;" + labels.get("recent"));
        assertEquals(recent, ledger.recent());
    }
}
