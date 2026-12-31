package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * A description of what to show: an immutable tree that features build and the toolkit lays out
 * and draws. Features never draw (docs/architecture.md section 8.4); they describe, and the
 * platform paints the result through one cached draw list.
 *
 * <p>Layout follows box constraints: a parent hands each child the largest size it may take, the
 * child answers with its size, and the parent places it. Elements are cheap records; a HUD widget
 * builds a new tree only when a value it reads changes.
 */
@Experimental
public sealed interface Element {
    /** Nothing: takes no space and draws nothing. */
    record Empty() implements Element {
    }

    /** One line of text. */
    record Text(List<Span> spans, ColorRef color, TextShadow shadow, float scale) implements Element {
        public Text {
            spans = List.copyOf(spans);
            Objects.requireNonNull(color);
            Objects.requireNonNull(shadow);
            if (!(scale > 0)) {
                throw new IllegalArgumentException("scale must be positive");
            }
        }

        public Text withColor(ColorRef value) {
            return new Text(spans, value, shadow, scale);
        }

        public Text withShadow(TextShadow value) {
            return new Text(spans, color, value, scale);
        }

        public Text withScale(float value) {
            return new Text(spans, color, shadow, value);
        }
    }

    /** A child inside padding, with an optional background and border. */
    record Box(Element child, BoxStyle style) implements Element {
        public Box {
            Objects.requireNonNull(child);
            Objects.requireNonNull(style);
        }
    }

    /**
     * Children side by side ({@code horizontal}) or stacked. {@code cross} places them across that
     * axis; {@link Align#STRETCH} gives every child the full cross size.
     */
    record Flow(boolean horizontal, List<Element> children, float gap, Align cross) implements Element {
        public Flow {
            children = List.copyOf(children);
            Objects.requireNonNull(cross);
        }
    }

    /** Inside a {@link Flow}: shares the leftover main-axis space with other flexible children by weight. */
    record Flex(Element child, float weight) implements Element {
        public Flex {
            Objects.requireNonNull(child);
            if (!(weight > 0)) {
                throw new IllegalArgumentException("weight must be positive");
            }
        }
    }

    /**
     * A row of a table: what it is about on the left, up to four facts on the right. The facts of all such rows of one
     * card stand in columns; a row with fewer facts than its neighbours fills the last ones. Where the columns do not
     * fit, the facts stand behind each other with dots, as in any other row. Made with {@link Ui#columns}.
     *
     * @param names whether this row only names the columns below it
     */
    record Columns(Element label, List<Text> cells, boolean names) implements Element {
        public static final int MOST = 4;

        public Columns {
            Objects.requireNonNull(label);
            cells = List.copyOf(cells);
            if (cells.isEmpty() || cells.size() > MOST) {
                throw new IllegalArgumentException("a row has 1 to " + MOST + " columns, not " + cells.size());
            }
        }
    }

    /** Children on top of each other, the first at the back, each aligned to {@code alignment}. */
    record Stack(List<Element> children, Anchor alignment) implements Element {
        public Stack {
            children = List.copyOf(children);
            Objects.requireNonNull(alignment);
        }
    }

    /** A progress bar. {@code progress} is clamped to 0..1. */
    record Bar(float progress, float width, float height, ColorRef fill, ColorRef track) implements Element {
        public Bar {
            Objects.requireNonNull(fill);
            Objects.requireNonNull(track);
            progress = Float.isNaN(progress) ? 0 : Math.max(0, Math.min(1, progress));
        }
    }

    /**
     * A blocky progress ring {@code size} wide, filled clockwise from the top. {@code progress} is
     * clamped to 0..1. Put it under an icon in a {@link Stack}.
     */
    record Ring(float progress, float size, ColorRef fill, ColorRef track) implements Element {
        public Ring {
            Objects.requireNonNull(fill);
            Objects.requireNonNull(track);
            progress = Float.isNaN(progress) ? 0 : Math.max(0, Math.min(1, progress));
        }
    }

    /**
     * An item's icon, for example {@code minecraft:diamond} or a SkyBlock item id. {@code player:Name} is the face of
     * that player and draws nothing until their skin is known, so put something under it in a {@link Stack}.
     *
     * @param opacity how solid it is drawn, 0 to 1
     */
    record ItemIcon(String itemId, float size, float opacity) implements Element {
        /** Put before an id, the icon shimmers like an enchanted item. */
        public static final String GLINT = "glint:";
        /**
         * {@code slot:9|DIAMOND} is the stack in that slot of the player's own inventory (hotbar 0 to 8, storage 9 to
         * 35, boots to helmet 36 to 39) as the game shows it, with its durability and cooldown but without its count.
         * While the slot is empty it is the item after the bar.
         */
        public static final String SLOT = "slot:";
        /** {@code dye:1f0030:FAIRY_BOOTS}: a leather piece in a color of its own ({@link #dyed}). */
        public static final String DYE = "dye:";
        private static final String LANDING = "land:";

        /** The id that draws this leather piece in {@code rgb} instead of its usual color. */
        public static String dyed(String itemId, int rgb) {
            return String.format(java.util.Locale.ROOT, "%s%06x:%s", DYE, rgb & 0xFFFFFF, itemId);
        }

        /**
         * An item that has just come into its slot. On the HUD it falls in from above the first time the card shows it,
         * the slot lights up in {@code color} and a few bits fly off; after that, and with reduced motion, it lies in the
         * lit slot. The slot reaches one pixel past the icon on each side.
         */
        public static ItemIcon landing(String itemId, float size, int rgb) {
            return new ItemIcon(String.format(java.util.Locale.ROOT, "%s%06x:%s", LANDING, rgb & 0xFFFFFF, itemId), size);
        }

        /** Whether this was made by {@link #landing}. */
        public boolean lands() {
            return itemId.startsWith(LANDING) && itemId.length() > LANDING.length() + 7;
        }

        /** The colour given to {@link #landing}. */
        public int landingColor() {
            return Integer.parseInt(itemId.substring(LANDING.length(), LANDING.length() + 6), 16);
        }

        /** The item given to {@link #landing}. */
        public String landingItem() {
            return itemId.substring(LANDING.length() + 7);
        }

        public ItemIcon(String itemId, float size) {
            this(itemId, size, 1);
        }

        public ItemIcon {
            Objects.requireNonNull(itemId);
            opacity = Float.isNaN(opacity) ? 1 : Math.clamp(opacity, 0f, 1f);
        }
    }

    /**
     * A set of armor on the player's own model: helmet, chestplate, leggings and boots. Each one
     * on screen costs an entity draw a frame, so show a dozen at most. Where the model cannot be drawn, the icons show.
     */
    record WornSet(List<WornPiece> pieces, float width, float height) implements Element {
        public WornSet {
            pieces = List.copyOf(pieces);
            if (pieces.size() != 4) {
                throw new IllegalArgumentException("a set has four pieces");
            }
        }
    }

    /** A small picture of whole pixels, such as an arrow or the player on a map. It has no text. */
    record Pixels(int width, int height, List<Run> runs) implements Element {
        /** One piece of it, from the top left corner. */
        public record Run(int x, int y, int width, int height, ColorRef color) {
            public Run {
                Objects.requireNonNull(color);
            }
        }

        public Pixels {
            runs = List.copyOf(runs);
        }
    }

    /**
     * A drop that is shown off for a moment, in place of a card: always {@value #WIDTH} by {@value #HEIGHT}. On the HUD it
     * plays from the first time the card shows it; with reduced motion it stands still with everything in
     * its place.
     *
     * @param title the item's name, shortened when it does not fit
     * @param line what stands under it, or empty
     * @param rgb the colour of its rarity
     * @param millis how long it stays, for the way out at the end; 0 when it does not leave by itself
     * @param slots the slots of the collection the item belongs to, at most {@value #MOST}: at the end it flies into its own. Empty
     *     when it has none
     * @param at which of {@code slots} is its own
     */
    record Reveal(Scene scene, String itemId, String title, String line, int rgb, long millis, List<Slot> slots, int at)
            implements Element {
        public static final float WIDTH = 232;
        public static final float HEIGHT = 80;

        /** How it is shown. */
        public enum Scene {
            /** A large name over a dark band. */
            PARTY,
            /** Two stone doors slide apart and the item stands in the light behind them. */
            DOOR
        }

        /** The most slots side by side. */
        public static final int MOST = 9;

        /** One slot of a collection. */
        public record Slot(String itemId, boolean filled) {
            public Slot {
                Objects.requireNonNull(itemId);
            }
        }

        public Reveal(Scene scene, String itemId, String title, String line, int rgb, long millis) {
            this(scene, itemId, title, line, rgb, millis, List.of(), 0);
        }

        public Reveal {
            slots = List.copyOf(slots);
            if (slots.size() > MOST || !slots.isEmpty() && (at < 0 || at >= slots.size())) {
                throw new IllegalArgumentException("slot " + at + " of " + slots.size());
            }
            Objects.requireNonNull(scene);
            Objects.requireNonNull(itemId);
            Objects.requireNonNull(title);
            Objects.requireNonNull(line);
        }
    }

    /** Fixed empty space. */
    record Spacer(float width, float height) implements Element {
    }

    // Shorthands, so feature code reads like a description.

    Element EMPTY = new Empty();

    static Text text(String text) {
        return new Text(List.of(Span.of(text)), ThemeTokens.TEXT, TextShadow.SHADOW, 1f);
    }

    static Text text(Span... spans) {
        return new Text(Arrays.asList(spans), ThemeTokens.TEXT, TextShadow.SHADOW, 1f);
    }

    static Flow row(float gap, Element... children) {
        return new Flow(true, Arrays.asList(children), gap, Align.CENTER);
    }

    static Flow column(float gap, Element... children) {
        return new Flow(false, Arrays.asList(children), gap, Align.START);
    }

    static Flow column(float gap, List<Element> children) {
        return new Flow(false, children, gap, Align.START);
    }

    static Box panel(Element child) {
        return new Box(child, BoxStyle.HUD_PANEL);
    }

    static Flex flex(Element child) {
        return new Flex(child, 1f);
    }

    static Bar bar(float progress, float width, float height) {
        return new Bar(progress, width, height, ThemeTokens.ACCENT, ThemeTokens.BAR_TRACK);
    }
}
