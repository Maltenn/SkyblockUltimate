package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class MenuButtonRegistryTest {
    @Test void orderedLimitedAndIsolated() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Throwable>();
        var registry = new MenuButtonRegistry(thread, (id, what, e) -> errors.add(e));
        var owner = Id.of("test");
        var first = new MenuButton("a1", "First", "A", "a", State.NORMAL, false);
        var sub = registry.add(owner, m -> List.of(first));
        registry.add(owner, m -> { throw new IllegalStateException(); });
        registry.add(owner, m -> IntStream.range(0, 20).mapToObj(i ->
                new MenuButton("a" + i, "Next", "A", "a", State.NORMAL, false)).toList());
        var result = registry.buttons(Optional.empty());
        assertEquals(16, result.size());
        assertSame(first, result.getFirst());
        assertEquals("a15", result.getLast().id());
        sub.close();
        assertEquals("a0", registry.buttons(Optional.empty()).getFirst().id());
        assertEquals(1, errors.size());
    }
}
