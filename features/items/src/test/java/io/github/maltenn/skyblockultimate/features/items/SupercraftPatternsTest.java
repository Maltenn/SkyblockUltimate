package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SupercraftPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class SupercraftPatternsTest {
    @Test
    void catalogue() {
        assertEquals(7, ALL.size());
        assertEquals(7, ALL.stream().map(TextPattern::key).distinct().count());
        for (var p : ALL) for (String example : p.examples()) {
            var m = p.compiled().matcher(example);
            assertTrue(m.matches());
            if (p == TITLE) assertEquals(example, m.group("item") + " Recipe");
            if (p == AMOUNT) assertEquals(example.split(" ")[1], m.group("count"));
            if (p == HAVE || p == SHORT) {
                String multiple = m.group("times") == null ? "" : "(" + m.group("times") + "x) ";
                assertEquals(example.substring(2), m.group("have") + "/" + m.group("need") + " " + multiple + m.group("item"));
                if (!example.contains("(")) assertNull(m.group("times"));
            }
        }
    }

    @Test
    void boundaries() {
        for (String title : List.of("Inferno Minion Recipes", "Recipe Book", "Recipe")) {
            assertFalse(TITLE.compiled().matcher(title).matches());
        }
        assertFalse(HAVE.compiled().matcher(SHORT.examples().getFirst()).matches());
        assertFalse(SHORT.compiled().matcher(HAVE.examples().getFirst()).matches());
        assertTrue(SHORT.compiled().matcher("  ✘ 0/32 Dust").matches());
    }
}
