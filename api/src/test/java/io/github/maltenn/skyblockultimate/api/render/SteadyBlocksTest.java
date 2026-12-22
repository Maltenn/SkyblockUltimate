package io.github.maltenn.skyblockultimate.api.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.SteadyBlocks.Rule;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SteadyBlocksTest {
    @Test
    void normalizesCopiesAndFreezesBothSets() {
        var ids = new HashSet<>(Set.of(" SunFlower ", "minecraft:sunflower", " Mod:Plant "));
        var rule = new Rule(ids, ids);
        ids.clear();
        assertEquals(Set.of("minecraft:sunflower", "mod:plant"), rule.centered());
        assertEquals(rule.centered(), rule.steady());
        assertThrows(UnsupportedOperationException.class, () -> rule.steady().clear());
        assertTrue(rule.active());
        assertFalse(Rule.NONE.active());
    }

    @Test
    void rejectsBlanks() {
        assertThrows(IllegalArgumentException.class, () -> new Rule(Set.of(" "), Set.of()));
        assertThrows(IllegalArgumentException.class, () -> new Rule(Set.of(), Set.of("")));
    }
}
