package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class TextInputRegistry implements TextInputs {
    private record Entry(Id owner, Provider provider) {}

    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> providers = new ArrayList<>();

    public TextInputRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = thread;
        this.errors = errors;
    }

    @Override
    public Subscription add(Id owner, Provider provider) {
        thread.check("TextInputs.add");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        providers.add(entry);
        return () -> {
            thread.check("TextInputs.remove");
            providers.removeIf(candidate -> candidate == entry);
        };
    }

    /** Rows for an open sign, at most 12. */
    public List<Choice> choices(Input input) {
        thread.check("TextInputs.choices");
        for (Entry entry : List.copyOf(providers)) {
            try {
                List<Choice> result = entry.provider().choices(input);
                if (!result.isEmpty()) return List.copyOf(result.subList(0, Math.min(12, result.size())));
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "sign choices", e);
            }
        }
        return List.of();
    }

    public Optional<Hint> hint(Input input) {
        thread.check("TextInputs.hint");
        for (Entry entry : List.copyOf(providers)) {
            try {
                Optional<Hint> result = entry.provider().hint(input);
                if (result.isPresent()) {
                    return result;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "text input", e);
            }
        }
        return Optional.empty();
    }
}
