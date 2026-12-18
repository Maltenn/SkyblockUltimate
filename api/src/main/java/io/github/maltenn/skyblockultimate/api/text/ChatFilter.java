package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Decides, as a chat line arrives, whether it is shown as it is, hidden, or shown as other text.
 * Hidden lines still reach every feature and rule ({@code ChatPatterns}, triggers): only what the
 * player sees changes. Filters run on the client thread for every line, in the order they were
 * added; inserts accumulate until the first hide or replacement wins. Keep them fast. Hand the subscription to
 * {@code context.own(...)}.
 */
@Experimental
public interface ChatFilter {
    Subscription add(Id owner, Filter filter);

    @FunctionalInterface
    interface Filter {
        /** @param line the line without colour codes */
        Decision decide(String line);

        /** Allows a replacement to fail open when this particular line lacks detail. */
        default Decision decide(String line, List<String> hover) {
            return decide(line);
        }
    }

    /** A run of text with an RGB colour (0xRRGGBB, no alpha). */
    record Span(String text, int rgb, boolean bold) {
        public Span {
            Objects.requireNonNull(text, "text");
        }
    }

    /**
     * Display only. At a char offset into the plain line, the platform splits the original
     * text, preserving every style, hover and click. Unsupported platforms show it unchanged.
     */
    record Insert(int at, List<Span> spans, Optional<String> hover) {
        public Insert {
            spans = List.copyOf(spans);
            if (spans.isEmpty()) throw new IllegalArgumentException("Empty insert");
            Objects.requireNonNull(hover, "hover");
        }
    }

    record Decision(boolean hide, Optional<String> replacement, List<Span> spans, Optional<String> hover,
                    List<Insert> inserts) {
        public static final Decision KEEP = new Decision(false, Optional.empty());
        public static final Decision HIDE = new Decision(true, Optional.empty());

        public Decision(boolean hide, Optional<String> replacement, List<Span> spans, Optional<String> hover) {
            this(hide, replacement, spans, hover, List.of());
        }

        public Decision {
            inserts = List.copyOf(inserts);
            Objects.requireNonNull(replacement, "replacement");
            spans = List.copyOf(spans);
            Objects.requireNonNull(hover, "hover");
        }

        public Decision(boolean hide, Optional<String> replacement) {
            this(hide, replacement, List.of(), Optional.empty());
        }

        /** Display only; a platform that cannot style falls back to the plain replacement. */
        public static Decision styled(List<Span> spans, String hover) {
            StringBuilder plain = new StringBuilder();
            for (Span span : spans) plain.append(span.text());
            return new Decision(false, Optional.of(plain.toString()), spans,
                    hover.isBlank() ? Optional.empty() : Optional.of(hover));
        }

        public static Decision replace(String text) {
            return new Decision(false, Optional.of(text));
        }

        public static Decision insert(List<Insert> inserts) {
            return new Decision(false, Optional.empty(), List.of(), Optional.empty(), inserts);
        }

        public boolean decorates() {
            return !hide && replacement.isEmpty() && !inserts.isEmpty();
        }

        public boolean keeps() {
            return !hide && replacement.isEmpty() && inserts.isEmpty();
        }
    }
}
