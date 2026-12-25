package io.github.maltenn.skyblockultimate.api.text;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Effect;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Inline;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Range;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChatFilterDecisionTest {
    private static final Insert INSERT = new Insert(0, List.of(new Span("x", 1, false)), Optional.empty());

    @Test void aDecorationNeitherKeepsNorHidesTheLine() {
        for (var decision : List.of(Decision.insert(List.of(INSERT)), Decision.layout(List.of(Range.keep(0, 1))),
                Decision.inline(List.of(new Inline(0, 5, 2, Effect.BOLD))))) {
            assertTrue(decision.decorates());
            assertFalse(decision.keeps() || decision.hide());
        }
        for (var decision : List.of(Decision.HIDE, Decision.replace(""), Decision.styled(List.of(), ""))) {
            assertFalse(decision.keeps() || decision.decorates());
        }
        assertTrue(Decision.KEEP.keeps());
        assertTrue(Decision.insert(List.of()).keeps(), "nothing to insert leaves the line alone");
    }

    @Test void aStyledLineHasItsPlainTextForOtherPlatforms() {
        var decision = Decision.styled(List.of(new Span("+5 ", 1, true), new Span("Coal", 2, false)), "more");
        assertEquals(Optional.of("+5 Coal"), decision.replacement());
        assertEquals(Optional.of("more"), decision.hover());
        assertEquals(Optional.empty(), Decision.styled(decision.spans(), " ").hover());
    }

    @Test void aBlockHasTwoLinesAndALimit() {
        assertEquals(8, Decision.compact(Collections.nCopies(8, "a"), "sum").block().size());
        assertThrows(IllegalArgumentException.class, () -> Decision.compact(List.of("a"), "sum"));
        assertThrows(IllegalArgumentException.class, () -> Decision.compact(List.of("a", "b"), " "));
        assertThrows(IllegalArgumentException.class, () -> Decision.compact(Collections.nCopies(9, "a"), "sum"));
        assertEquals(24, Decision.compact(Collections.nCopies(24, "a"), "sum", () -> { }).block().size());
        assertThrows(IllegalArgumentException.class, () -> Decision.compact(Collections.nCopies(25, "a"), "sum", () -> { }));
        assertThrows(IllegalArgumentException.class, () -> Decision.compact(List.of("a"), "sum", () -> { }));
    }

    @Test void placesOutsideTheTextAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Insert(0, List.of(), Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> Range.keep(-1, 2));
        assertThrows(IllegalArgumentException.class, () -> Range.keep(2, 2));
        assertThrows(IllegalArgumentException.class, () -> Range.keep(0, 1, "x"));
        assertThrows(IllegalArgumentException.class, () -> Range.keep(0, 1, "   "));
        assertThrows(IllegalArgumentException.class, () -> new Range(0, 1, "", 0x1000000, -1));
        assertThrows(IllegalArgumentException.class, () -> new Range(0, 1, "", -1, -2));
        new Inline(0, 5, 2, Effect.BOLD);
        assertThrows(IllegalArgumentException.class, () -> new Inline(0, 4, 2, Effect.BOLD), "only delimiters, no text");
        assertThrows(IllegalArgumentException.class, () -> new Inline(3, 3, 0, Effect.REMOVE));
    }
}
