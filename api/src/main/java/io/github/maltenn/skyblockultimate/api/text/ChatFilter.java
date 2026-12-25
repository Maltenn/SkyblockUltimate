package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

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

    /**
     * Told each line the chat shows as it came, after every filter has let it through. Not told of a
     * hidden, replaced or folded line. For what the player should hear about, such as a sound.
     */
    @Experimental
    default Subscription onShown(Id owner, Consumer<String> listener) {
        return () -> {};
    }

    /**
     * Takes a block that was shown earlier out of the chat again, such as a question that has been answered. Other
     * lines may have come in between and stay. Nothing goes when a line of the block is missing, changed or signed
     * by a player. The player finds the block under the hidden lines.
     *
     * @param lines the block's lines as they came, oldest first; blank ones go where they stand beside the others
     * @return whether it is gone
     */
    @Experimental
    default boolean takeBack(Id owner, List<String> lines, Kind kind) {
        return false;
    }

    /** Asked after every other filter, for a line that others still read before it goes, such as the edge of a block. */
    default Subscription addLast(Id owner, Filter filter) {
        return add(owner, filter);
    }

    /** Inspect consecutive game messages before single-line filtering. Never buffer their display. */
    default Subscription addFold(Id owner, Folder folder) {
        return () -> {};
    }

    @FunctionalInterface
    interface Folder {
        void fold(String line, FoldSink sink);
    }

    @FunctionalInterface
    interface Filter {
        /** @param line the line without colour codes */
        Decision decide(String line);

        /** Allows a replacement to fail open when this particular line lacks detail. */
        default Decision decide(String line, List<String> hover) {
            return decide(line);
        }

        /** What the line that {@link #decide} has just hidden is, so the player can have it back. Asked once per hidden line. */
        @Experimental
        default Optional<Kind> kind(String line) {
            return Optional.empty();
        }

        /** {@code filter}, for a filter that hides one kind of line. */
        @Experimental
        static Filter named(Kind kind, Filter filter) {
            var known = Optional.of(kind);
            return new Filter() {
                @Override
                public Decision decide(String line) {
                    return filter.decide(line);
                }

                @Override
                public Decision decide(String line, List<String> hover) {
                    return filter.decide(line, hover);
                }

                @Override
                public Optional<Kind> kind(String line) {
                    return known;
                }
            };
        }
    }

    /**
     * A kind of line that a filter hides.
     *
     * @param name what the player knows it as, such as "Lobby joins"
     * @param showAgain changes the settings so that this kind, and nothing else, is shown from now on.
     *     May run long after the feature stopped, so it must use nothing but settings
     */
    @Experimental
    record Kind(String name, Runnable showAgain) {
        public Kind {
            Objects.requireNonNull(name);
            Objects.requireNonNull(showAgain);
        }

        /** One switch hides this kind. */
        public static Kind of(String name, Settings settings, Setting<Boolean> hides) {
            return new Kind(name, () -> settings.set(hides, false));
        }
    }

    /**
     * Collapse up to four preceding lines and this line, only if the originals still match.
     * The click must cover the specified text on the last preceding line (or this line for a
     * single-line fold). Empty label hides the group. Returns false if nothing changed.
     */
    @FunctionalInterface
    interface FoldSink {
        boolean apply(List<String> preceding, String clickable, String label);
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

    /**
     * Display-only slice of original plain offsets [start, end), preserving events and styles.
     * Blank before text inherits the first character's style. A colour at colourOf takes
     * precedence over rgb, then the original colour. Use -1 to omit either override.
     */
    @Experimental
    record Range(int start, int end, String before, int rgb, int colourOf) {
        /** Rejects empty slices, non-spacing prefixes and invalid colour requests. */
        public Range {
            if (start < 0 || end <= start || before == null || before.length() > 2 || !before.isBlank()
                    || rgb < -1 || rgb > 0xFFFFFF || colourOf < -1) {
                throw new IllegalArgumentException("Invalid chat range");
            }
        }

        /** Keep the original styling. */
        public static Range keep(int start, int end) {
            return keep(start, end, "");
        }

        /** Keep the original styling with leading spacing. */
        public static Range keep(int start, int end, String before) {
            return new Range(start, end, before, -1, -1);
        }
    }

    enum Effect { BOLD, ITALIC, UNDERLINE, STRIKE, SPOILER, REMOVE, COLOR }

    /** Display-only [start,end) in original offsets. Trim both delimiters and style the interior.
     * REMOVE drops the whole range. Nested runs combine. Clickable delimiters stay literal.
     * COLOR draws the range in {@code rgb}, which the other effects do not use. */
    record Inline(int start, int end, int trim, Effect effect, int rgb) {
        public Inline(int start, int end, int trim, Effect effect) {
            this(start, end, trim, effect, -1);
        }

        @Experimental
        public static Inline color(int start, int end, int rgb) {
            return new Inline(start, end, 0, Effect.COLOR, rgb);
        }

        public Inline {
            Objects.requireNonNull(effect);
            if (start < 0 || trim < 0 || end <= start || trim > (end - start - 1) / 2
                    || rgb < -1 || rgb > 0xFFFFFF || (effect == Effect.COLOR) != (rgb >= 0))
                throw new IllegalArgumentException("Invalid inline range");
        }
    }

    /** An empty layout leaves original order and visibility intact. */
    record Decision(boolean hide, Optional<String> replacement, List<Span> spans, Optional<String> hover,
                    List<Insert> inserts, List<Range> layout, List<Inline> inline, List<String> block,
                    Optional<Runnable> onHoverCompact) {
        public static final int MAX_HOVER_LINES = 24;

        public Decision(boolean hide, Optional<String> replacement, List<Span> spans, Optional<String> hover,
                        List<Insert> inserts, List<Range> layout, List<Inline> inline, List<String> block) {
            this(hide, replacement, spans, hover, inserts, layout, inline, block, Optional.empty());
        }

        /** Opt into longer blocks and carrying ShowText details into the summary hover.
         * The client calls displayed only after successfully replacing the original rows. */
        public static Decision compact(List<String> lines, String summary, Runnable displayed) {
            if (lines.size() < 2 || lines.size() > MAX_HOVER_LINES || summary.isBlank())
                throw new IllegalArgumentException();
            return new Decision(false, Optional.of(summary), List.of(), Optional.empty(),
                    List.of(), List.of(), List.of(), lines, Optional.of(displayed));
        }

        public Decision(boolean hide, Optional<String> replacement, List<Span> spans, Optional<String> hover,
                        List<Insert> inserts, List<Range> layout, List<Inline> inline) {
            this(hide, replacement, spans, hover, inserts, layout, inline, List.of());
        }

        /** Replace only after the exact unsigned lines (oldest first, including this one) are displayed.
         * Platforms without block support must leave all lines alone. */
        public static Decision compact(List<String> lines, String summary) {
            if (lines.size() < 2 || lines.size() > 8 || summary.isBlank()) throw new IllegalArgumentException();
            return new Decision(false, Optional.of(summary), List.of(), Optional.empty(),
                    List.of(), List.of(), List.of(), lines);
        }

        public Decision(boolean hide, Optional<String> replacement, List<Span> spans, Optional<String> hover,
                        List<Insert> inserts, List<Range> layout) {
            this(hide, replacement, spans, hover, inserts, layout, List.of());
        }

        public static Decision inline(List<Inline> runs) {
            return new Decision(false, Optional.empty(), List.of(), Optional.empty(), List.of(), List.of(), runs);
        }

        /** Original decision with no layout. */
        public Decision(boolean hide, Optional<String> replacement, List<Span> spans, Optional<String> hover,
                        List<Insert> inserts) {
            this(hide, replacement, spans, hover, inserts, List.of());
        }

        public static final Decision KEEP = new Decision(false, Optional.empty());
        public static final Decision HIDE = new Decision(true, Optional.empty());

        public Decision(boolean hide, Optional<String> replacement, List<Span> spans, Optional<String> hover) {
            this(hide, replacement, spans, hover, List.of());
        }

        public Decision {
            block = List.copyOf(block);
            inline = List.copyOf(inline);
            layout = List.copyOf(layout);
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

        /**
         * Display only. Non-overlapping ranges may appear in any order, omitting uncovered text.
         * Inserts travel with the preceding character (at zero, the range starting at zero or the front if omitted)
         * and disappear if it is omitted. Unsupported platforms show the original line.
         */
        public static Decision layout(List<Range> ranges) {
            return new Decision(false, Optional.empty(), List.of(), Optional.empty(), List.of(), ranges);
        }

        public boolean decorates() {
            return !hide && replacement.isEmpty() && (!inserts.isEmpty() || !layout.isEmpty() || !inline.isEmpty());
        }

        public boolean keeps() {
            return !hide && replacement.isEmpty() && inserts.isEmpty() && layout.isEmpty() && inline.isEmpty();
        }
    }
}
