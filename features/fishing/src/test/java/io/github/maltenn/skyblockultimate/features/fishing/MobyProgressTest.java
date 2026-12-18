package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.MobyProgress.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MobyProgressTest {
    static SkyblockItem item(String id, Long held) {
        String data = "{\"id\":\"" + id + "\"" + (held == null ? "" : ",\"seconds_held\":" + held) + "}";
        return ItemReader.read(ItemReader.parseJson(data), "Renamed", List.of(), 1).orElseThrow();
    }

    @Test
    void onlyBaseDuckCounts() {
        assertTrue(seconds(item(EVOLVED, 100L)).isEmpty());
        assertTrue(seconds(item("OTHER", 100L)).isEmpty());
        assertEquals(0, seconds(item(ID, null)).orElseThrow());
        assertEquals(0, seconds(item(ID, -50L)).orElseThrow());
        assertEquals(540000, seconds(item(ID, 540000L)).orElseThrow());
    }

    @Test
    void compactFloor() {
        assertEquals("0.0%", label(0));
        assertEquals("0.0%", label(1));
        assertEquals("4.2%", label(46439));
        assertEquals("9.9%", label(SPAN / 10 - 1));
        assertEquals("10%", label(SPAN / 10));
        assertEquals("42%", label(460000));
        assertEquals("99%", label(SPAN - 1));
        assertEquals("MAX", label(SPAN));
        assertEquals("MAX", label(SPAN + 1));
    }

    @Test
    void heldTime() {
        assertEquals(50, percent(540000));
        assertEquals(100, percent(SPAN + 1));
        assertEquals(540000, left(540000));
        assertEquals(0, left(SPAN + 1));
        assertEquals("212h 14m", duration(212 * 3600 + 14 * 60));
        assertEquals("45m", duration(2700));
        assertEquals("0m", duration(0));
    }

    @Test
    void bestStack() {
        assertTrue(best(Map.of()).isEmpty());
        assertEquals(new Best(400, 2), best(Map.of(0, item(ID, 400L), 35, item(ID, null),
                9, item(EVOLVED, 600L))).orElseThrow());
    }
}
