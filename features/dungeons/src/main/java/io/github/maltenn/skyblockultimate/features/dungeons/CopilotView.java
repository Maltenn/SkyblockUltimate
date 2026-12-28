package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * What the Next step draws, as plain facts: nothing is laid out again while they stay the same.
 *
 * @param turn the way to it, a picture of {@link Pointers}, -1 while unknown
 * @param meters how far, -1 while unknown
 * @param words the line under the crosshair says what to do, as after every new step
 * @param away the place is not on the screen
 */
record CopilotView(String style, CopilotStep step, String done, String coming, String role, int turn, long meters,
                   boolean words, boolean away) {
    static final String WAYPOINT = "waypoint", STRIP = "role_strip", BLOCK = "arrow_block", CARD = "card";
    private static final Pattern FAR = Pattern.compile(" \u00b7 (\\d+) m$");
    private static final ColorRef DARK = ColorRef.argb(0xC007061A);

    /** The step without its distance, which has a place of its own here. */
    static String words(String text) {
        return FAR.matcher(text).replaceFirst("");
    }

    /** The distance the words of a step end with, -1 without one. */
    static long meters(String text) {
        var m = FAR.matcher(text);
        return m.find() ? Long.parseLong(m.group(1)) : -1;
    }

    /** The same without what only stands under the crosshair. */
    CopilotView still() {
        return new CopilotView(style, step, done, coming, role, -1, meters, false, false);
    }

    /** At the top of the screen. */
    Element top() {
        return switch (style) {
            case STRIP -> strip();
            case BLOCK -> block();
            case CARD -> CopilotCard.render(step);
            default -> ladder();
        };
    }

    /** Under the crosshair, empty when there is nothing to say there. */
    Element aim() {
        if (!style.equals(WAYPOINT) || !words && !away) return Element.EMPTY;
        var lines = new ArrayList<Element>();
        if (words) lines.add(outlined(words(step.text()), ThemeTokens.TEXT));
        if (away) {
            var row = new ArrayList<Element>();
            row.add(pointer(9));
            if (meters >= 0) row.add(outlined(meters + " m", ThemeTokens.ACCENT_TEXT));
            lines.add(new Element.Flow(true, row, 3, Align.CENTER));
        }
        return Element.row(0, new Element.Flow(false, lines, 1, Align.CENTER));
    }

    private Element ladder() {
        var rows = new ArrayList<Element>();
        if (!done.isEmpty()) rows.add(rung(square(5, ThemeTokens.SUCCESS), done, ThemeTokens.TEXT_MUTED));
        var now = new ArrayList<Element>(List.of(square(8, ThemeTokens.ACCENT),
                new Element.Flex(flat(words(step.text()), ThemeTokens.TEXT), 1)));
        if (meters >= 0) now.add(flat(meters + " m", ThemeTokens.ACCENT_TEXT));
        rows.add(new Element.Flow(true, now, 5, Align.CENTER));
        if (!step.detail().isEmpty()) rows.add(rung(new Element.Spacer(8, 8), step.detail(), ThemeTokens.TEXT_SECONDARY));
        if (!coming.isEmpty()) {
            Element open = new Element.Box(new Element.Spacer(3, 3), BoxStyle.NONE.withBorder(ThemeTokens.TEXT_MUTED, 1));
            rows.add(rung(new Element.Stack(List.of(new Element.Spacer(8, 8), open), Anchor.CENTER), coming, ThemeTokens.TEXT_MUTED));
        }
        // One HUD row, so that no look folds the ladder.
        return new Element.Box(Element.row(0, new Element.Flow(false, rows, 1, Align.STRETCH)), BoxStyle.HUD_PANEL);
    }

    private static Element rung(Element mark, String text, ColorRef color) {
        return new Element.Flow(true, List.of(mark, flat(text, color)), 5, Align.CENTER);
    }

    private static Element square(int size, ColorRef color) {
        return new Element.Stack(List.of(new Element.Spacer(8, 8), new Element.Bar(1, size, size, color, color)), Anchor.CENTER);
    }

    private Element strip() {
        var parts = new ArrayList<Element>();
        parts.add(part(flat(role.isEmpty() ? "Next" : role, ThemeTokens.TEXT_ON_ACCENT), ThemeTokens.ACCENT));
        parts.add(part(flat(words(step.text()), ThemeTokens.TEXT), ThemeTokens.HUD_BACKGROUND));
        if (turn >= 0 || meters >= 0) {
            var end = new ArrayList<Element>();
            if (turn >= 0) end.add(Pointers.arrow(9, turn * 360.0 / Pointers.TURNS, ThemeTokens.ACCENT_TEXT));
            if (meters >= 0) end.add(flat(meters + " m", ThemeTokens.ACCENT_TEXT));
            parts.add(part(new Element.Flow(true, end, 3, Align.CENTER), ThemeTokens.SURFACE_SUNKEN));
        }
        Element strip = new Element.Flow(true, parts, 0, Align.STRETCH);
        return step.detail().isEmpty() ? strip : Element.row(0, new Element.Flow(false,
                List.of(strip, outlined(step.detail(), ThemeTokens.TEXT_SECONDARY)), 2, Align.CENTER));
    }

    private static Element part(Element what, ColorRef color) {
        return new Element.Box(what, BoxStyle.NONE.withBackground(color).withPadding(Insets.symmetric(7, 5)));
    }

    private Element block() {
        Element sign = turn < 0 ? new Element.ItemIcon("minecraft:compass", 16)
                : Pointers.arrow(17, turn * 360.0 / Pointers.TURNS, ThemeTokens.TEXT_ON_ACCENT);
        String under = role;
        if (!step.detail().isEmpty()) under = step.detail();
        else if (meters >= 0) under = role.isEmpty() ? meters + " m" : role + ", " + meters + " m";
        else if (role.isEmpty()) under = "Next step";
        return new Element.Box(new Element.Flow(true, List.of(
                new Element.Stack(List.of(new Element.Bar(1, 25, 25, ThemeTokens.ACCENT, ThemeTokens.ACCENT), sign), Anchor.CENTER),
                new Element.Flow(false, List.of(flat(words(step.text()), ThemeTokens.TEXT), flat(under, ThemeTokens.ACCENT_TEXT)),
                        2, Align.START)), 6, Align.CENTER), BoxStyle.HUD_PANEL.withPadding(new Insets(3, 3, 9, 3)));
    }

    /** An arrow over the world, with its shadow. */
    private Element pointer(int size) {
        double degrees = turn * 360.0 / Pointers.TURNS;
        return new Element.Stack(List.of(new Element.Box(Pointers.arrow(size, degrees, DARK), BoxStyle.NONE.withPadding(new Insets(1, 1, 0, 0))),
                Pointers.arrow(size, degrees, ThemeTokens.ACCENT_TEXT)), Anchor.TOP_LEFT);
    }

    private static Element flat(String text, ColorRef color) {
        return Ui.flat(Span.of(text, color));
    }

    private static Element outlined(String text, ColorRef color) {
        return Ui.flat(Span.of(text, color)).withShadow(TextShadow.OUTLINE);
    }
}
