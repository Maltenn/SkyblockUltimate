package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class SignSuggestionRegistry implements SignSuggestions {
    private record Entry(Id owner, Provider provider) {}

    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> providers = new ArrayList<>();

    public SignSuggestionRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = thread;
        this.errors = errors;
    }

    @Override
    public Subscription add(Id owner, Provider provider) {
        thread.check("SignSuggestions.add");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        providers.add(entry);
        return () -> providers.remove(entry);
    }

    public Optional<Suggestion> suggest(List<String> lines) {
        return suggestAll(lines).stream().findFirst();
    }

    public List<Suggestion> suggestAll(List<String> lines) {
        List<String> snapshot = List.copyOf(lines);
        for (Entry entry : List.copyOf(providers)) {
            try {
                List<Suggestion> result = entry.provider().suggestions(snapshot);
                if (!result.isEmpty()) {
                    return List.copyOf(result.subList(0, Math.min(6, result.size())));
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "sign suggestion", e);
            }
        }
        return List.of();
    }
}
