package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class GreatSpookCardTest {
    @Test
    void quietAndMissing() {
        assertEquals(Element.EMPTY, new GreatSpookCard(false, -1, OptionalLong.empty(), 0, 0).content());
        String card = new GreatSpookCard(true, 360, OptionalLong.empty(), 1, 0).content().toString();
        assertTrue(card.contains("or sooner"));
        assertTrue(card.contains("6:00"));
        assertFalse(card.contains("Math"));
        String onlyMath = new GreatSpookCard(true, -1, OptionalLong.of(0), 0, 2).content().toString();
        assertFalse(onlyMath.contains("Fear"));
        assertFalse(onlyMath.contains("Next fear"));
        assertTrue(onlyMath.contains("Math"));
    }
}
