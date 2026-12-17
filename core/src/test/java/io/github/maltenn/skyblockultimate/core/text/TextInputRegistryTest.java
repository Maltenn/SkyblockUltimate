package io.github.maltenn.skyblockultimate.core.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Hint;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Input;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Kind;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;

class TextInputRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final List<Id> failures = new ArrayList<>();
    private final TextInputRegistry registry = new TextInputRegistry(thread, (id, when, error) -> failures.add(id));
    private final Id owner = Id.of("test.input");

    @Test
    void firstAnswerWinsUntilRemovedAndErrorsBelongToTheirProvider() {
        thread.bindToCurrentThread();
        var input = new Input(Kind.CHAT, "=2", List.of(), -1);
        var first = new Hint("First", Tone.SUCCESS, Optional.of("2"));
        var second = new Hint("Second", Tone.WARNING, Optional.empty());
        registry.add(owner, ignored -> Optional.empty());
        registry.add(Id.of("test.broken"), ignored -> { throw new AssertionError(); });
        var handle = registry.add(owner, ignored -> Optional.of(first));
        registry.add(owner, ignored -> Optional.of(second));
        registry.add(owner, ignored -> { throw new AssertionError(); });
        assertEquals(first, registry.hint(input).orElseThrow());
        handle.close();
        assertEquals(second, registry.hint(input).orElseThrow());
        assertEquals(List.of(Id.of("test.broken"), Id.of("test.broken")), failures);
    }

    @Test
    void requiresClientThread() throws Exception {
        thread.bindToCurrentThread();
        var check = new FutureTask<>(() -> assertThrows(IllegalStateException.class,
                () -> registry.add(owner, ignored -> Optional.empty())));
        Thread.startVirtualThread(check);
        check.get();
    }

    @Test
    void plainSingleLinesOnly() {
        for (String invalid : List.of("", "§a", "a\nb", "a\rb", "1".repeat(257))) {
            assertThrows(IllegalArgumentException.class, () -> new Hint("ok", Tone.INFO, Optional.of(invalid)));
            assertThrows(IllegalArgumentException.class, () -> new Hint(invalid, Tone.INFO, Optional.empty()));
        }
        assertThrows(IllegalArgumentException.class, () -> new Hint("a".repeat(81), Tone.INFO, Optional.empty()));
    }
}
