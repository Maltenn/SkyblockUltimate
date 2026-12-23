package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EvolvingItemsTest {
    static SkyblockItem item(String json, String... lore) {
        return ItemReader.read(ItemReader.parseJson(json), " Truffle ", List.of(lore), 1).orElseThrow();
    }

    static SkyblockItem timed(String id, String uuid, String field, long count) {
        return item("""
                {"id":"%s","uuid":"%s","%s":%s}
                """.formatted(id, uuid, field, count));
    }

    @Test
    void spansAndBest() {
        var truffle = timed("DARK_CACAO_TRUFFLE", "a", "seconds_held", 540000);
        var weights = timed("TRAINING_WEIGHTS", "b", "trainingWeightsHeldTime", 165000);
        var bottle = timed("NEW_BOTTLE_OF_JYRRE", "c", "bottle_of_jyrre_seconds", 27000);
        var p = EvolvingItems.read(truffle).orElseThrow();
        assertEquals(540000, p.left());
        assertEquals("Truffle", p.name());
        assertEquals(50, p.percent());
        assertEquals("50%", EvolvingItems.label(p.held(), p.span()));
        assertEquals(50, EvolvingItems.read(weights).orElseThrow().percent());
        var j = EvolvingItems.read(bottle).orElseThrow();
        assertEquals("2.5%", EvolvingItems.label(j.held(), j.span()));
        assertEquals(1, EvolvingItems.read(timed("DISCRITE", "d", "rift_discrite_seconds", 1)).orElseThrow().held());
        assertEquals(new EvolvingItems.Best(p, 3),
                EvolvingItems.best(Map.of(4, weights, 2, truffle, 0, bottle)).orElseThrow());
    }

    @Test
    void boundaries() {
        for (String id : List.of("MOBY_DUCK", "MOBY_DUCK_COLLECTOR_EDITION", "BOTTLE_OF_JYRRE"))
            assertTrue(EvolvingItems.read(timed(id, "a", "seconds_held", 3)).isEmpty());
        assertTrue(EvolvingItems.read(timed("OTHER", "a", "other", 4)).isEmpty());
        assertEquals(0, EvolvingItems.read(timed("NEW", "a", "seconds_held", -1)).orElseThrow().held());
        var ready = EvolvingItems.read(timed("NEW", "a", "seconds_held", 1080000)).orElseThrow();
        assertTrue(ready.ready());
        assertEquals("99%", EvolvingItems.label(1079999, ready.span()));
        assertEquals("MAX", EvolvingItems.label(1080000, ready.span()));
    }
}
