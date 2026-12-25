package io.github.maltenn.skyblockultimate.platform.ui;

import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;

/**
 * An outline is the same line four or eight times, each a little to the side. The game places the letters again for
 * every one of them. Between {@link #begin} and {@link #end} the next copy takes the letters of the last one: only the
 * pose differs, and that is not part of them. Nothing is kept after {@code end}, so a new font never meets old letters.
 */
public final class TextCopies {
    private static boolean on;
    private static Font font;
    private static FormattedCharSequence text;
    private static float x, y;
    private static int color, background;
    private static boolean shadow, includeEmpty;
    private static Font.PreparedText letters;

    private TextCopies() {
    }

    public static void begin() {
        on = true;
    }

    public static void end() {
        on = false;
        font = null;
        text = null;
        letters = null;
    }

    public static Font.PreparedText letters(Font font, FormattedCharSequence text, float x, float y, int color,
            boolean shadow, boolean includeEmpty, int background, Supplier<Font.PreparedText> place) {
        if (!on) return place.get();
        if (letters == null || TextCopies.font != font || TextCopies.text != text || TextCopies.x != x || TextCopies.y != y
                || TextCopies.color != color || TextCopies.shadow != shadow || TextCopies.includeEmpty != includeEmpty
                || TextCopies.background != background) {
            letters = place.get();
            TextCopies.font = font;
            TextCopies.text = text;
            TextCopies.x = x;
            TextCopies.y = y;
            TextCopies.color = color;
            TextCopies.shadow = shadow;
            TextCopies.includeEmpty = includeEmpty;
            TextCopies.background = background;
        }
        return letters;
    }

    /** Whether copies are being drawn, asked before anything is set up for {@link #letters}. */
    public static boolean on() {
        return on;
    }
}
