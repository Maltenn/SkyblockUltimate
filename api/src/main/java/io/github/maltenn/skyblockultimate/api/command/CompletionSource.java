package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

@Experimental
@FunctionalInterface
public interface CompletionSource {
    List<Completion> candidates(CompletionQuery query);
}
