package io.github.maltenn.skyblockultimate.core.render;

import static io.github.maltenn.skyblockultimate.core.render.TreeDebrisShape.classify;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.core.render.TreeDebrisShape.Kind;
import org.junit.jupiter.api.Test;

class TreeDebrisShapeTest {
    @Test
    void levelUniformBreaksOnly() {
        assertEquals(Kind.BREAK, classify(0, .4f, .4f, .4f));
        assertEquals(Kind.BREAK, classify(0, 1, 1, 1));
        assertEquals(Kind.BREAK, classify(-1e-6f, .5f, .50009f, .5f));
        assertEquals(Kind.RUNE, classify(0, .39f, .39f, .39f));
        assertEquals(Kind.RUNE, classify(0, 1.01f, 1.01f, 1.01f));
        assertEquals(Kind.RUNE, classify(0, .5f, .50009f, .49991f));
        assertEquals(Kind.RUNE, classify(2e-6f, 1, 1, 1));
        assertEquals(Kind.UNKNOWN, classify(Float.NaN, 1, 1, 1));
        assertEquals(Kind.UNKNOWN, classify(0, 1, Float.NaN, 1));
        assertEquals(Kind.UNKNOWN, classify(0, 1, 1, Float.POSITIVE_INFINITY));
    }
}
