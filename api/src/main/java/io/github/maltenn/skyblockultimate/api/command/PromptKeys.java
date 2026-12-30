package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Lets the player answer a question in the server's chat with one key. The platform shows its choices
 * in the NPC dialogue box, each with its key. A feature
 * only says which line it is and which of its choices mean yes and no. It never sees or
 * supplies a command: the platform keeps the click commands of the server's own lines and runs the
 * chosen one once, on a key press. All calls are on the client thread.
 */
@Experimental
public interface PromptKeys {
    /** What the keys would do now. Absent while neither key could answer. */
    ValueKey<Ready> READY = ValueKey.of("chat_prompt.keys", Ready.class);

    /**
     * Opens this feature's place for a question. Hand it to {@code context.own(...)}.
     *
     * @param owner the feature, who asks
     * @param answered told after a key or a click in chat answered the question
     */
    Handle open(Id owner, Consumer<Answer> answered);

    @Experimental
    interface Handle extends Subscription {
        /** Replaces the question. Asking again about a line that was received again uses its newest commands. */
        void ask(Question question);

        void clear();
    }

    @Experimental
    enum Answer {
        YES, NO,
        /** A choice that is neither. */
        OTHER
    }

    /**
     * @param line the exact chat line, without formatting
     * @param speaker who asks, or empty
     * @param text what they ask, for the box when it does not show their words yet; may be empty
     * @param choices the labels between the brackets, in order
     * @param yes the one that accepts, or empty when none clearly does
     * @param no the one that declines, or empty
     * @param careful whether anything but no takes two presses, for coins, trades or an unknown question
     * @param numbers whether the number keys may pick a choice while the player talks to the speaker
     * @param lifetimeMillis how long the keys may answer it
     */
    @Experimental
    record Question(String line, String speaker, String text, List<String> choices, String yes, String no,
                    boolean careful, boolean numbers, long lifetimeMillis) {
        public Question {
            Objects.requireNonNull(line);
            Objects.requireNonNull(speaker);
            Objects.requireNonNull(text);
            choices = List.copyOf(choices);
            Objects.requireNonNull(yes);
            Objects.requireNonNull(no);
        }

        /** Only yes and no, from nobody in particular. */
        public Question(String line, String yes, String no, boolean careful, long lifetimeMillis) {
            this(line, "", "", Stream.of(yes, no).filter(label -> !label.isEmpty()).toList(), yes, no, careful, false,
                    lifetimeMillis);
        }
    }

    /**
     * @param yesKey name of the key that accepts, or empty when it would do nothing
     * @param noKey name of the key that declines, or empty
     * @param careful yes takes two presses
     * @param armed the first of two presses was made and the next one accepts
     */
    @Experimental
    record Ready(String yesKey, String noKey, boolean careful, boolean armed) {}
}
