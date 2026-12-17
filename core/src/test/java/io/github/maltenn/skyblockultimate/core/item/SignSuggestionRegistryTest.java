package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SignSuggestionRegistryTest {
    @Test
    void skipsFailuresAndStopsAtFirstAnswerUntilRemoved() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Throwable>();
        var registry = new SignSuggestionRegistry(thread, (id, during, error) -> errors.add(error));
        Id owner = Id.of("test.sign");
        var failure = new IllegalStateException();
        registry.add(owner, lines -> Optional.empty());
        registry.add(owner, lines -> { throw failure; });
        var first = new Suggestion("12", "First");
        var second = new Suggestion("34", "Second");
        var subscription = registry.add(owner, lines -> Optional.of(first));
        registry.add(owner, lines -> Optional.of(second));
        assertEquals(first, registry.suggest(List.of()).orElseThrow());
        assertEquals(List.of(failure), errors);
        subscription.close();
        assertEquals(second, registry.suggest(List.of()).orElseThrow());
    }

    @Test
    void onlyShortNumbers() {
        assertThrows(IllegalArgumentException.class, () -> new Suggestion("1M", "Price"));
        assertThrows(IllegalArgumentException.class, () -> new Suggestion("1234567890123456", "Price"));
    }
}
