package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CarnivalBookTest {
    @Test void canonicalAndDaily() {
        var b = new CarnivalBook();
        b.goals.year(500);
        b.goals.read = true;
        b.goals.done.add(CarnivalGoals.Goal.FRUIT_SCORE);
        b.finish(CarnivalGame.FISH, 2000);
        long day = CarnivalBook.day(86399999);
        assertTrue(b.remind(day));
        b.claimed = day;
        var restored = CarnivalBook.decode(b.encode());
        assertEquals(b.encode(),restored.encode());
        assertFalse(restored.remind(day));
        assertTrue(new CarnivalBook().remind(day));
        assertTrue(restored.remind(CarnivalBook.day(86400000)));
        assertEquals(2000L,restored.best.get(CarnivalGame.FISH));
    }
}
