package io.github.maltenn.skyblockultimate.core.text;

import static io.github.maltenn.skyblockultimate.core.text.ChatFilterTest.insert;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.text.ChatInserts.Addition;
import io.github.maltenn.skyblockultimate.core.text.ChatInserts.Slice;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatInsertsTest {
    @Test
    void slicesAtEveryKindOfBoundaryOrFailsOpen() {
        var parts = List.of("abc", "de");
        var a = insert(0, "a");
        var b = insert(2, "b");
        var c = insert(3, "c");
        var d = insert(5, "d");
        assertEquals(List.of(new Addition(a), new Slice(0, 0, 2), new Addition(b), new Slice(0, 2, 3),
                new Addition(c), new Slice(1, 0, 2), new Addition(d)), ChatInserts.plan(parts, List.of(a, b, c, d)));
        assertTrue(ChatInserts.plan(parts, List.of(a), 4).isEmpty());
        assertTrue(ChatInserts.plan(parts, List.of(insert(6, "x"))).isEmpty());
    }
}
