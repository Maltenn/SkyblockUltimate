package io.github.maltenn.skyblockultimate.api.presence;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Set;

/**
 * Four optional widget templates and an elapsed timer.
 * @param details first line
 * @param state second line
 * @param largeText large image caption
 * @param smallText small image caption
 * @param startEpochSecond zero to omit the timer
 * @param hiddenValues names or dot-terminated prefixes that suppress an entire line
 * @param buttons at most two links that others see below the activity. Discord hides them from the player
 */
@Experimental
public record PresenceActivity(String details, String state, String largeText, String smallText,
                               long startEpochSecond, Set<String> hiddenValues, List<Button> buttons) {
    /** Discord shows no more. */
    public static final int MAX_BUTTONS = 2;

    /**
     * A link anybody who sees the activity can open.
     * @param label 1 to 32 characters
     * @param url an https address of at most 512 characters
     */
    @Experimental
    public record Button(String label, String url) {
        public Button {
            if (label.isBlank() || label.length() > 32) throw new IllegalArgumentException("A button label has 1 to 32 characters");
            if (!url.startsWith("https://") || url.length() > 512) throw new IllegalArgumentException("A button needs a short https link");
        }
    }

    /** Without buttons. */
    public PresenceActivity(String details, String state, String largeText, String smallText,
            long startEpochSecond, Set<String> hiddenValues) {
        this(details, state, largeText, smallText, startEpochSecond, hiddenValues, List.of());
    }

    /** The same activity with these buttons. */
    public PresenceActivity with(List<Button> next) {
        return new PresenceActivity(details, state, largeText, smallText, startEpochSecond, hiddenValues, next);
    }

    /** Checks the widget length limit and takes a defensive copy of the privacy rules. */
    public PresenceActivity {
        for (String line : List.of(details, state, largeText, smallText)) {
            if (line.length() > 500) throw new IllegalArgumentException("Template exceeds 500 characters");
        }
        if (startEpochSecond < 0) throw new IllegalArgumentException("Negative start time");
        hiddenValues = Set.copyOf(hiddenValues);
        buttons = List.copyOf(buttons);
        if (buttons.size() > MAX_BUTTONS) throw new IllegalArgumentException("Discord shows two buttons at most");
    }
}
