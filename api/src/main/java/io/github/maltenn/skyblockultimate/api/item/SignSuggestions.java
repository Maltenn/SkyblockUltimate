package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Local sign edits on request only. Nothing is sent. The player confirms the sign themselves. */
@Experimental
public interface SignSuggestions {
    Subscription add(Id owner, Provider provider);

    @Experimental
    @FunctionalInterface
    interface Provider {
        Optional<Suggestion> suggest(List<String> signLines);
    }

    /** Up to fifteen digits for the line and a short display label. */
    @Experimental
    record Suggestion(String text, String label) {
        public Suggestion {
            if (!text.matches("[0-9]{1,15}")) {
                throw new IllegalArgumentException("Expected 1 to 15 digits");
            }
            Objects.requireNonNull(label);
        }
    }
}
