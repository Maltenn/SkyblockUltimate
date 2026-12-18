package io.github.maltenn.skyblockultimate.core.text;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChatFilterTest {
    @Test
    void styledRetainsPlainReplacementAndSnapshotsSpans() {
        var spans = new ArrayList<>(List.of(new Span("two ", 0, true), new Span("fish", 1, false)));
        var decision = Decision.styled(spans, " ");
        spans.clear();
        assertEquals(2, decision.spans().size());
        assertEquals(Optional.of("two fish"), decision.replacement());
        assertFalse(decision.keeps());
        assertTrue(decision.hover().isEmpty());
        assertEquals(Decision.KEEP, new Decision(false, Optional.empty()));
    }

    @Test
    void mergesStablyUntilAnOverrideAndReportsInvalidInsertsOnce() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var filters = new ChatFilterRegistry(thread, (owner, where, error) -> errors.add(owner));
        var a = Id.of("a");
        var b = Id.of("b");
        var first = insert(2, "first");
        var second = insert(2, "second");
        var early = insert(0, "early");
        filters.add(a, line -> Decision.insert(List.of(insert(-1, "!"), insert(4, "!"), insert(1, "x".repeat(33)))));
        assertEquals(Decision.KEEP, filters.decide("abc"));
        filters.add(a, line -> Decision.insert(List.of(first)));
        filters.add(b, line -> Decision.insert(List.of(second, early)));
        assertEquals(List.of(early, first, second), filters.decide("abc").inserts());
        assertTrue(filters.status().endsWith(", 1 decorated"));
        filters.add(b, line -> Decision.HIDE);
        assertEquals(Decision.HIDE, filters.decide("abc"));
        assertEquals(List.of(a), errors);
    }

    static Insert insert(int at, String text) {
        return new Insert(at, List.of(new Span(text, 1, false)), Optional.empty());
    }
}
