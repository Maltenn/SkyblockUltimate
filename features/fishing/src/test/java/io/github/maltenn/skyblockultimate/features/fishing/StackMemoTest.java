package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import org.junit.jupiter.api.Test;

class StackMemoTest {
    private int reads;
    private final StackMemo<String> memo = new StackMemo<>(item -> item.name() + ++reads);

    private static SkyblockItem stone() {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"STONE\"}"), "Stone", List.of(), 1).orElseThrow();
    }

    @Test
    void readsEachStackOnceUntilCleared() {
        var first = stone();
        var second = stone();
        assertEquals(first, second);
        assertEquals("Stone1", memo.get(first));
        assertEquals("Stone2", memo.get(second));
        assertEquals("Stone1", memo.get(first));
        memo.clear();
        assertEquals("Stone3", memo.get(first));
    }

    @Test
    void staysSmall() {
        for (int i = 0; i < 1_000; i++) {
            memo.get(stone());
            assertTrue(memo.size() <= StackMemo.LIMIT);
        }
    }
}
