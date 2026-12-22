package io.github.maltenn.skyblockultimate.core.text;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.core.text.ChatFilterTest.insert;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Range;
import io.github.maltenn.skyblockultimate.core.text.ChatLayout.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatLayoutTest {
    private final List<String> runs = List.of("abcN", "ame: hi");

    @Test
    void identityAndMismatch() {
        assertEquals(List.of(new Slice(0, 0, 4, -1, -1), new Slice(1, 0, 7, -1, -1)),
                ChatLayout.plan(runs, List.of(), List.of(), 11));
        assertTrue(ChatLayout.plan(runs, List.of(), List.of(), 10).isEmpty());
    }

    @Test
    void iconsFollowTheirLeftCharacterAcrossRuns() {
        var zero = insert(0, "start");
        var icon = insert(7, "icon");
        var layout = List.of(Range.keep(3, 7), Range.keep(0, 1, " "), Range.keep(7, 11));
        assertEquals(List.of(new Slice(0, 3, 4, -1, -1), new Slice(1, 0, 3, -1, -1),
                new Addition(icon), new Text(" ", 0), new Addition(zero), new Slice(0, 0, 1, -1, -1),
                new Slice(1, 3, 7, -1, -1)),
                ChatLayout.plan(runs, layout, List.of(zero, insert(2, "lost"), icon), 11));
    }
}
