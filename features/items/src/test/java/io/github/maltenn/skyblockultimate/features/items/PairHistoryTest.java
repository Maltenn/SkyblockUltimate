package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PairHistoryTest {
    @Test void perTier() {
        var data = new HashMap<String, String>();
        var history = new PairHistory(new PairHistory.Store() {
            public long total(String k) { return Long.parseLong(data.getOrDefault(k, "0")); }
            public void add(String k, long n) { data.put(k, Long.toString(total(k) + n)); }
            public Optional<String> label(String k) { return Optional.ofNullable(data.get(k)); }
            public void setLabel(String k, String v) { data.put(k, v); }
        });
        var high = SuperpairsTier.HIGH;
        assertEquals(0, history.average(high));
        history.finish(high, 4, 10, 0);
        history.finish(high, 1, 5, 2);
        history.finish(SuperpairsTier.GRAND, 5, 11, 1);
        assertEquals(2, history.games(high));
        assertEquals(4, history.best(high));
        assertEquals(2.5, history.average(high));
        assertEquals(5, history.best(SuperpairsTier.GRAND));
    }
}
