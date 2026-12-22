package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Live hints and player-requested local edits for open text fields. */
@Experimental
public interface TextInputs {
    /** Client thread. Providers are asked in order. The first present hint wins. */
    Subscription add(Id owner, Provider provider);

    /** The editor containing the input. */
    @Experimental
    enum Kind { CHAT, SIGN }

    /** Whole chat text (empty lines, index -1) or focused sign text with four lines and zero-based index. */
    @Experimental
    record Input(Kind kind, String text, List<String> lines, int line) {
        public Input {
            Objects.requireNonNull(kind);
            Objects.requireNonNull(text);
            lines = List.copyOf(lines);
        }
    }

    /** Called when the input changes. */
    @Experimental
    @FunctionalInterface
    interface Provider {
        Optional<Hint> hint(Input input);

        /**
         * Up to 12 rows beside an open sign that the player can click. Asked when the input changes and
         * once a second. The first provider with rows wins. Not asked for chat.
         */
        @Experimental
        default List<Choice> choices(Input input) {
            return List.of();
        }
    }

    /**
     * One clickable row. A click writes the lines from the top of the sign and nothing else: the
     * player still confirms the sign.
     *
     * @param detail the value on the right, may be empty
     * @param lines one to four plain lines, an empty one clears its line
     */
    @Experimental
    record Choice(String label, String detail, Tone tone, List<String> lines) {
        public Choice {
            Hint.check(label, 80);
            if (!detail.isEmpty()) Hint.check(detail, 40);
            Objects.requireNonNull(tone);
            lines = List.copyOf(lines);
            if (lines.isEmpty() || lines.size() > 4) throw new IllegalArgumentException("Expected 1 to 4 lines");
            for (String line : lines) if (!line.isEmpty()) Hint.check(line, 256);
        }
    }

    /** One plain line (1 to 80 chars). Enter applies the optional local edit without sending it. */
    @Experimental
    record Hint(String label, Tone tone, Optional<String> replacement) {
        public Hint {
            check(label, 80);
            Objects.requireNonNull(tone);
            replacement.ifPresent(text -> check(text, 256));
        }

        private static void check(String text, int limit) {
            if (text.isEmpty() || text.length() > limit || text.indexOf('§') >= 0
                    || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
                throw new IllegalArgumentException("Expected a single plain line of 1 to " + limit + " characters");
            }
        }
    }
}
