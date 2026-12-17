package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/** Canonical command, zero-based argument and text up to the cursor. */
@Experimental
public record CompletionQuery(String command, int argIndex, String prefix, List<String> previousArgs) {
    public CompletionQuery {
        previousArgs = List.copyOf(previousArgs);
    }
}
