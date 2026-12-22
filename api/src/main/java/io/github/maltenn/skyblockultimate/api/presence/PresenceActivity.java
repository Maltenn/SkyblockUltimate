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
 */
@Experimental
public record PresenceActivity(String details, String state, String largeText, String smallText,
                               long startEpochSecond, Set<String> hiddenValues) {
    /** Checks the widget length limit and takes a defensive copy of the privacy rules. */
    public PresenceActivity {
        for (String line : List.of(details, state, largeText, smallText)) {
            if (line.length() > 500) throw new IllegalArgumentException("Template exceeds 500 characters");
        }
        if (startEpochSecond < 0) throw new IllegalArgumentException("Negative start time");
        hiddenValues = Set.copyOf(hiddenValues);
    }
}
