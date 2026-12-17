package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ArrowBoardTest.grid;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class ArrowMemoryTest {
    @Test
    void roundTripOverridesAmbiguityAndSkipsDamage() {
        var board = grid("E5E", ".S.");
        var memory = new ArrowMemory("");
        assertFalse(memory.solve(board).exact());
        assertTrue(memory.remember(board));
        assertFalse(memory.remember(board));
        var loaded = new ArrowMemory("garbage;" + memory.text() + ";" + memory.text().replace('5', '9'));
        assertEquals(memory.text(), loaded.text());
        var result = loaded.solve(grid("E0E", ".S."));
        assertTrue(result.exact());
        assertEquals(Set.of(5), result.targets().get(1));
    }

    @Test
    void retainsLast32() {
        var memory = new ArrowMemory("");
        for (int i = 0; i < 33; i++) {
            String bits = Integer.toBinaryString(64 + i).substring(1).replace('0', '.').replace('1', 'E');
            memory.remember(grid("S1E", bits.substring(0, 3), bits.substring(3)));
        }
        assertEquals(32, memory.text().split(";").length);
        assertFalse(memory.text().contains(grid("S1E").layout()));
        assertEquals(memory.text(), new ArrowMemory(memory.text()).text());
    }
}
