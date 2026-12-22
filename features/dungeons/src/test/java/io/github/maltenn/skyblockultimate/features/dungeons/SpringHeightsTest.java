package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import org.junit.jupiter.api.Test;

class SpringHeightsTest {
    @Test
    void sparseRecordsSurviveReload() {
        var store = new SpringHeights.Store() {
            private final HashMap<String, Long> data = new HashMap<>();
            public long read(String key) { return data.getOrDefault(key, 0L); }
            public void write(String key, long value) { data.put(key, value); }
        };
        var heights = new SpringHeights(store);
        assertTrue(heights.record(42, 210));
        assertTrue(heights.record(3, 180));
        assertTrue(heights.record(3, 185));
        assertFalse(heights.record(3, 184));
        assertFalse(heights.record(3, 185));
        heights = new SpringHeights(store);
        assertEquals(18.5, heights.blocks(3));
        assertNull(heights.blocks(4));
        assertEquals(3, heights.mark(5, 18));
        assertEquals(42, heights.mark(5, 21));
        assertEquals(5, heights.mark(5, 22));
        assertEquals(5, heights.mark(5, 0));
        heights.forget();
        assertNull(heights.blocks(3));
        assertNull(new SpringHeights(store).blocks(42));
        assertEquals(0, store.read("height_3"));
    }
}
