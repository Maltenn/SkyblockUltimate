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

        /** Tab cycles through the returned suggestions in order. */
        default List<Suggestion> suggestions(List<String> signLines) {
            return suggest(signLines).map(List::of).orElse(List.of());
        }
    }

    /**
     * One to fifteen digits, optionally negative and with one decimal, and a short display label.
     *
     * @param last for a sign with a number above and one below its text: {@code text} then goes on the first line
     *             and this on the fourth, in one key press. Empty for the line being edited.
     */
    @Experimental
    record Suggestion(String text, String label, Optional<String> last) {
        public Suggestion {
            check(text);
            last.ifPresent(Suggestion::check);
            Objects.requireNonNull(label);
        }

        public Suggestion(String text, String label) {
            this(text, label, Optional.empty());
        }

        private static void check(String text) {
            if (!text.matches("-?[0-9]{1,15}(?:[.][0-9])?")) {
                throw new IllegalArgumentException("Expected 1 to 15 digits with at most one decimal place");
            }
        }
    }
}
