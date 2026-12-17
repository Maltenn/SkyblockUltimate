package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import java.util.List;
import org.junit.jupiter.api.Test;

class LassoBarTest {
    static Tag bar(int id, int left) {
        return new Tag(id, " ".repeat(20), List.of(new Span(" ".repeat(left), 1, false),
                new Span(" ".repeat(20 - left), 2, false)));
    }

    @Test void readsRuns() {
        assertEquals(new LassoBar(5, 17, 20), LassoBar.read(bar(5, 17)).orElseThrow());
        assertEquals(new LassoBar(5, 20, 20), LassoBar.read(bar(5, 20)).orElseThrow());
        var tag = new Tag(2, " ".repeat(8), List.of(new Span("  ", 1, true), new Span("", 2, false),
                new Span("   ", 1, false), new Span("   ", 2, true)));
        assertEquals(new LassoBar(2, 5, 8), LassoBar.read(tag).orElseThrow());
    }

    @Test void rejectsOtherTags() {
        for (String text : List.of("", "    ", " ".repeat(80), "       a", "       \t")) {
            assertTrue(LassoBar.read(new Tag(1, text, List.of(new Span(text, 1, false)))).isEmpty());
        }
        assertTrue(LassoBar.read(new Tag(1, " ".repeat(9), List.of(new Span("   ", 1, true),
                new Span("   ", 2, true), new Span("   ", 1, true)))).isEmpty());
    }
}
