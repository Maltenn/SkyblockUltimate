package io.github.maltenn.skyblockultimate.domain.command;

import io.github.maltenn.skyblockultimate.api.command.Completion;
import java.util.List;

public record CompletionResult(int start, List<Completion> suggestions) {
    public CompletionResult {
        suggestions = List.copyOf(suggestions);
    }
}
