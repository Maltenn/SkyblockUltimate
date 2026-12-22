package io.github.maltenn.skyblockultimate.core.text;

import static io.github.maltenn.skyblockultimate.core.text.ChatFilterTest.insert;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.ChatDisplay.*;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatDisplayRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final List<Id> errors = new ArrayList<>();
    private final ChatDisplayRegistry display = new ChatDisplayRegistry(thread, (id, where, error) -> errors.add(id));
    private final Line line = new Line("abc", 0, 100);

    @Test
    void orderedInsertsAtOmittedPrefixAndRefresh() {
        thread.bindToCurrentThread();
        int[] refresh = {0};
        display.onRefresh(() -> refresh[0]++);
        var a = insert(0, "time");
        var b = insert(0, "icon");
        var c = insert(3, "end");
        var first = display.add(Id.of("a"), l -> Decision.insert(List.of(c, a)));
        display.add(Id.of("b"), l -> Decision.insert(List.of(b)));
        display.add(Id.of("layout"), l -> Decision.layout(List.of(Range.keep(2, 3))));
        var result = display.decorate(line);
        assertEquals(List.of(a, b, c), result.inserts());
        assertEquals(List.of(new ChatLayout.Addition(a), new ChatLayout.Addition(b),
                new ChatLayout.Slice(0, 2, 3, -1, -1), new ChatLayout.Addition(c)),
                ChatLayout.plan(List.of(line.text()), result.layout(), result.inserts(), 3));
        first.close();
        display.invalidate();
        assertEquals(5, refresh[0]);
        assertTrue(errors.isEmpty());
    }

    @Test
    void anyErrorCancelsTheWholeEditAndReportsOnce() {
        thread.bindToCurrentThread();
        display.add(Id.of("good"), l -> Decision.insert(List.of(insert(0, "ok"))));
        var bad = Id.of("bad");
        for (Decorator op : List.<Decorator>of(l -> Decision.insert(List.of(insert(4, "x"))),
                l -> Decision.layout(List.of(Range.keep(0, 4))), l -> Decision.HIDE,
                l -> Decision.replace("x"), l -> { throw new IllegalStateException(); })) {
            var sub = display.add(bad, op);
            assertSame(Decision.KEEP, display.decorate(line));
            sub.close();
        }
        assertEquals(List.of(bad), errors);
    }
}
