package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Rendering only. The entity, its name and everything reading it are unchanged.
 * Nothing reaches the server. Called on the client thread while drawing, so
 * rewriters must be fast, pure lookups.
 */
@Experimental
public interface NameTagText {
    Handle add(Id owner, Rewriter rewriter);

    @Experimental
    interface Handle extends Subscription {
        /** Drop cached results after settings or decisions change. */
        void refresh();
    }

    @Experimental
    @FunctionalInterface
    interface Rewriter {
        Optional<Edit> rewrite(Tag tag);
    }

    /** Colour is 0xRRGGBB. */
    @Experimental
    record Span(String text, int rgb, boolean bold) {
        public Span {
            Objects.requireNonNull(text);
        }
    }

    @Experimental
    record Tag(int entityId, String plain, List<Span> spans) {
        public Tag {
            spans = List.copyOf(spans);
            int offset = 0;
            for (Span span : spans) {
                if (!plain.startsWith(span.text(), offset)) {
                    throw new IllegalArgumentException("Span text differs from tag");
                }
                offset += span.text().length();
            }
            if (offset != plain.length()) {
                throw new IllegalArgumentException("Incomplete tag");
            }
        }
    }

    @Experimental
    record Edit(boolean hidden, List<Span> spans) {
        public Edit {
            spans = List.copyOf(spans);
            if (hidden != spans.isEmpty() || spans.size() > 16
                    || spans.stream().mapToLong(s -> s.text().length()).sum() > 64) {
                throw new IllegalArgumentException("Expected hide or at most 16 spans and 64 characters");
            }
        }

        public static Edit hide() {
            return new Edit(true, List.of());
        }

        public static Edit text(List<Span> spans) {
            return new Edit(false, spans);
        }
    }
}
