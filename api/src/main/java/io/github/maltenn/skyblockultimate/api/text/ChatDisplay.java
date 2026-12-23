package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** Client-thread changes made only when wrapping chat. Never modify the stored message. */
@Experimental
public interface ChatDisplay {
    Subscription add(Id owner, Decorator decorator);
    void invalidate();

    /** Plain, unmasked text, offset of the first non-blank, non-separator row and arrival epoch. */
    record Line(String text, int start, long shownAtMillis, String beforeLayout) {
        public Line(String text, int start, long shownAtMillis) {
            this(text, start, shownAtMillis, text);
        }
    }

    @FunctionalInterface
    interface Decorator {
        /** Only inserts, inline styles and layouts are allowed. Called again whenever chat is laid out. */
        ChatFilter.Decision decorate(Line line);
    }
}
