package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import java.util.List;

/** What {@link Reveal} draws, measured once when the card is recorded: the words that fit, their size and the stone. */
record RevealPlan(Element.Reveal.Scene scene, String item, String title, TextStyle titleStyle, float titleWidth,
        float titleBase, String line, TextStyle lineStyle, float lineWidth, float lineBase, int rgb, long millis, Stone stone,
        String key, List<Element.Reveal.Slot> slots, int at) {
    /** Side air of the words. */
    private static final float MARGIN = 6;
    private static final float[] SMOOTH = {20, 18, 16, 14, 12, 10, 9};
    /** The game's font in steps that stay whole pixels at most GUI scales. */
    private static final float[] PIXELS = {18, 13.5f, 9};

    /** The look's own stone. {@code grain} is 0 to 1. */
    record Stone(int face, int light, int dark, int joint, int metal, int outline, boolean shaded, boolean pixel, float grain) {
        static Stone of(Theme theme) {
            if (!Surfaces.hudBlocky(theme)) {
                return new Stone(0xFF77777A, 0x50FFFFFF, 0x60000000, 0xFF343437, 0xFF4C4C52, 0xFF101012, false, true, 0);
            }
            if (Surfaces.pixel(theme)) {
                return new Stone(0xFF525A86, 0x46FFFFFF, 0x5A000000, 0xFF20233C, 0xFF343A5E, 0xFF0B0C1D, false, true, 0);
            }
            return new Stone(0xFF565C93, 0x55DDE0FF, 0x66000018, 0xFF191B36, 0xFF343968, 0xFF05061A, true, false,
                    theme.number(ThemeTokens.GRAIN_RAISED, 0) / 1000f);
        }
    }

    static RevealPlan of(Element.Reveal reveal, Theme theme, TextMeasurer measure, boolean gameFont) {
        boolean door = reveal.scene() == Element.Reveal.Scene.DOOR;
        Stone stone = Stone.of(theme);
        float room = door ? 2 * (Reveal.HALF - Reveal.REST) - 2 * MARGIN : Element.Reveal.WIDTH - 2 * MARGIN;
        float largest = !door ? 20 : stone.pixel() ? 9 : 14;
        TextStyle title = null;
        for (float size : stone.pixel() ? PIXELS : SMOOTH) {
            if (size > largest) {
                continue;
            }
            title = new TextStyle(TextStyle.Weight.SEMIBOLD, size, gameFont);
            if (measure.width(reveal.title(), title) <= room) {
                break;
            }
        }
        String words = fitted(reveal.title(), title, room, measure);
        TextStyle small = gameFont ? TextStyle.BODY.inGameFont() : TextStyle.BODY;
        String line = fitted(reveal.line(), small, room, measure);
        float titleBase = door ? 53 : 55;
        float lineBase = door ? 65 : 69;
        return new RevealPlan(reveal.scene(), reveal.itemId(), words, title, measure.width(words, title),
                titleBase - measure.baseline(title), line, small, measure.width(line, small),
                lineBase - measure.baseline(small), 0xFF000000 | reveal.rgb(), reveal.millis(), stone,
                reveal.scene() + reveal.itemId() + reveal.title() + reveal.line(), reveal.slots(), reveal.at());
    }

    private static String fitted(String text, TextStyle style, float room, TextMeasurer measure) {
        if (measure.width(text, style) <= room) {
            return text;
        }
        int end = text.length();
        while (end > 0 && measure.width(text.substring(0, end).stripTrailing() + "\u2026", style) > room) {
            end = text.offsetByCodePoints(end, -1);
        }
        return text.substring(0, end).stripTrailing() + "\u2026";
    }

    /** How long it moves: the item flies into its slot at the end, and a door shuts. */
    double length() {
        return millis > 0 ? millis : Reveal.LONGEST;
    }
}
