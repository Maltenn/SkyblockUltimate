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
    /** When several features edit one tag, hiding wins, then the text of the first. */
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
            spans = checked(plain, spans);
        }
    }

    private static List<Span> checked(String plain, List<Span> spans) {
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
        return spans;
    }

    /** Real player's own nameplate, including its profile identity and original styled text. */
    @Experimental
    record PlayerTag(int entityId, String name, String uuid, String plain, List<Span> spans) {
        /** Require the spans to reproduce the original plain text. */
        public PlayerTag {
            spans = checked(plain, spans);
        }
    }

    /** Pure client-thread lookup while drawing a player nameplate. */
    @Experimental
    @FunctionalInterface
    interface PlayerRewriter {
        /** Empty keeps the original available to later rewriters. */
        Optional<Edit> rewrite(PlayerTag tag);
    }

    /**
     * Only these rewriters see real players' own nameplates, excluding NPCs and the local player.
     * {@link #add} sees only invisible armour stands. Use pure lookups on the client thread
     * while drawing. The entire edit must fit 16 spans and 64 characters.
     */
    @Experimental
    default Handle addPlayers(Id owner, PlayerRewriter rewriter) {
        return new Handle() {
            public void refresh() {}
            public void close() {}
        };
    }

    /** One short mark after a player's row in the tab list, up to 24 characters. Drawing only. */
    @Experimental
    @FunctionalInterface
    interface TabMarker {
        /** @param row the row as the game shows it, without colours. Asked often: answer from memory. */
        Optional<Span> mark(String row);
    }

    /** The first mark for a row wins. Facts, sorting and other features read the row without it. */
    @Experimental
    default Handle addTab(Id owner, TabMarker marker) {
        return new Handle() {
            public void refresh() {}
            public void close() {}
        };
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
