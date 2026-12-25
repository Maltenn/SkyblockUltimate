package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ParkQuestChainTest {
    @Test
    void aliasesAndWood() {
        var all = ParkQuestChain.ALL;
        assertEquals(List.of("LOG", "LOG:2", "LOG:1", "LOG_2:1", "LOG_2", "LOG:3"),
                all.stream().map(ParkQuestChain::woodId).toList());
        for (var q : all) {
            assertSame(q, ParkQuestChain.lookup(q.name()).orElseThrow());
            assertFalse(Woods.byId(q.woodId()).orElseThrow().enchanted());
            assertEquals(all.indexOf(q) + 1, q.index());
            assertEquals(q.index() == 6 ? 12 : q.index(), q.level());
        }
        assertEquals(4, ParkQuestChain.lookup(" Trial OF Fire ").orElseThrow().index());
        assertEquals(4, ParkQuestChain.lookup("Trials of Fire").orElseThrow().index());
        assertEquals(5, ParkQuestChain.lookup("the rebuild").orElseThrow().index());
        assertTrue(all.get(4).givers().containsAll(List.of("Worker Xavier", "Xavier", "Melody")));
        assertEquals(List.of(20L, 64L, 128L, 256L, 512L, 512L), all.stream().map(q -> q.asks().orElseThrow()).toList());
        assertTrue(ParkQuestChain.lookup("Slayer Quest").isEmpty());
    }
}
