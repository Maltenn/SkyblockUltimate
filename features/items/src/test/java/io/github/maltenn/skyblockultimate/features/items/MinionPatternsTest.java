package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.api.skyblock.MinionChatPatterns.PICKED_UP;
import static io.github.maltenn.skyblockultimate.features.items.MinionPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MinionPatternsTest {
    @Test
    void examplesOnlyMatchTheirOwnPattern() {
        var patterns = List.of(NEED_MORE, ACTION_TIME, MAX_STORAGE, TIER, ENTRY,
                HELD_COINS, HOPPER_EMPTIED, PICKED_UP);
        for (var pattern : patterns) {
            for (var other : patterns) {
                for (String example : other.examples()) {
                    assertEquals(pattern == other, pattern.compiled().matcher(example).matches(), example);
                }
            }
            assertFalse(pattern.compiled().matcher("Tier III").matches());
        }
        assertFalse(ENTRY.compiled().matcher("Snow Minion IIII").matches());
        assertFalse(NEED_MORE.compiled().matcher("You need more stuff").matches());
    }
}
