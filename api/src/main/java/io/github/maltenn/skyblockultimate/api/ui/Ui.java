package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The design system's HUD components (docs/design-system.md). Build widgets from these rather than
 * from raw boxes and colours: every widget then shares one anatomy (a card with a header, label and
 * value rows, meters and chips), one rhythm and one set of meanings, and a theme restyles them all.
 *
 * <pre>{@code
 * Ui.card(Ui.header("Garden", Ui.chip("4", Tone.WARNING)),
 *         Ui.row("Copper", "12,480"),
 *         Ui.row("Pests", "4", Tone.WARNING),
 *         Ui.meter(0.72f))
 * }</pre>
 *
 * Writing rule: labels are one or two words ("Pests", not "Pests alive:"), no colons, units after
 * the number ("1.2k/h").
 */
@Experimental
public final class Ui {
    /** Space between rows inside a card. */
    public static final float ROW_GAP = 2;
    /** Space between the header and the first row. */
    public static final float HEADER_GAP = 5;
    /** Smallest space between a label and its value. */
    public static final float LABEL_GAP = 10;
    public static final float METER_HEIGHT = 3;
    public static final float ICON_SIZE = 12;

    private Ui() {
    }

    /** A HUD card without a title: the theme's panel with its rows stacked and stretched to one width. */
    public static Element card(Element... rows) {
        return card(Element.EMPTY, Arrays.asList(rows));
    }

    /** A card with a plain title. */
    public static Element card(String title, Element... rows) {
        return card(header(title), Arrays.asList(rows));
    }

    /**
     * A card with a header (from {@link #header}) and rows. Empty rows are skipped; a card with no
     * rows and no header is {@link Element#EMPTY}, so the widget hides itself.
     */
    public static Element card(Element header, List<Element> rows) {
        List<Element> body = new ArrayList<>(rows.size() + 2);
        for (Element row : rows) {
            if (!(row instanceof Element.Empty)) {
                body.add(row);
            }
        }
        boolean titled = !(header instanceof Element.Empty);
        if (body.isEmpty() && !titled) {
            return Element.EMPTY;
        }
        if (titled) {
            if (!body.isEmpty()) {
                // The header gets more air below it than the rows get between them.
                body.addFirst(new Element.Spacer(0, HEADER_GAP - 2 * ROW_GAP));
            }
            body.addFirst(header);
        }
        return new Element.Box(new Element.Flow(false, body, ROW_GAP, Align.STRETCH), BoxStyle.HUD_PANEL);
    }

    /** A card's title in the accent colour. */
    public static Element header(String title) {
        return header(null, title, Element.EMPTY);
    }

    /** A card's title with something on the right, usually a {@link #chip}. */
    public static Element header(String title, Element trailing) {
        return header(null, title, trailing);
    }

    /**
     * A card's title with an item icon before it and something on the right.
     *
     * @param itemId an item id for the icon, or {@code null} for none
     */
    public static Element header(String itemId, String title, Element trailing) {
        List<Element> parts = new ArrayList<>(4);
        if (itemId != null) {
            parts.add(new Element.ItemIcon(itemId, ICON_SIZE));
        }
        parts.add(flat(Span.of(title, ThemeTokens.ACCENT_TEXT)));
        if (!(trailing instanceof Element.Empty)) {
            parts.add(new Element.Flex(new Element.Spacer(LABEL_GAP, 0), 1));
            parts.add(trailing);
        }
        return new Element.Flow(true, parts, 4, Align.CENTER);
    }

    /** A label on the left and its value on the right. */
    public static Element row(String label, String value) {
        return row(label, Span.of(value, ThemeTokens.TEXT));
    }

    /** A label and a value in a tone's colour (for example a warning when something is low). */
    public static Element row(String label, String value, Tone tone) {
        return row(label, Span.of(value, tone.text()));
    }

    /** A label and a value made of several spans (for example "1.2k" plus a muted "/h"). */
    public static Element row(String label, Span... value) {
        return new Element.Flow(true, List.of(
                flat(Span.of(label, ThemeTokens.HUD_LABEL)),
                new Element.Flex(new Element.Spacer(LABEL_GAP, 0), 1),
                flat(value)), 0, Align.CENTER);
    }

    /** A row led by a small item icon: an item and what it is worth, how many, and so on. */
    public static Element itemRow(String itemId, String label, String value) {
        return new Element.Flow(true, List.of(
                new Element.ItemIcon(itemId, 9),
                new Element.Spacer(3, 0),
                flat(Span.of(label, ThemeTokens.HUD_LABEL)),
                new Element.Flex(new Element.Spacer(LABEL_GAP, 0), 1),
                flat(Span.of(value, ThemeTokens.TEXT))), 0, Align.CENTER);
    }

    /** One line of plain text inside a card, for a sentence that is not a label and value. */
    public static Element line(String text) {
        return flat(Span.of(text, ThemeTokens.TEXT));
    }

    /** One line of quiet text: a hint, a source, a "+3 more". In hud_label: text_muted never goes on the HUD. */
    public static Element hint(String text) {
        return flat(Span.of(text, ThemeTokens.HUD_LABEL));
    }

    /** A thin progress meter across the card's width. {@code progress} is clamped to 0..1. */
    public static Element meter(float progress) {
        return meter(progress, Tone.ACCENT);
    }

    public static Element meter(float progress, Tone tone) {
        return new Element.Bar(progress, 0, METER_HEIGHT, tone.color(), ThemeTokens.BAR_TRACK);
    }

    /** A small rounded badge with one or two words: a count, a state, a short tag. */
    public static Element chip(String text, Tone tone) {
        return new Element.Box(flat(Span.of(text, tone.text())),
                new BoxStyle(tone.soft(), null, 0, BoxStyle.RADIUS_THEME_SMALL, new Insets(3, 1, 3, 1), 0, 0, 0));
    }

    /**
     * Card text: flat on a filled card when the theme keeps surface text flat (modern), with the
     * game's shadow when the card has no fill (the "Text only" look) or the theme wants it (vanilla).
     */
    public static Element.Text flat(Span... spans) {
        return new Element.Text(Arrays.asList(spans), ThemeTokens.TEXT, TextShadow.SHADOW, 1f);
    }

}
