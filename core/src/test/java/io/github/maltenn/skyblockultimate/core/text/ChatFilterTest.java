package io.github.maltenn.skyblockultimate.core.text;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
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
}
