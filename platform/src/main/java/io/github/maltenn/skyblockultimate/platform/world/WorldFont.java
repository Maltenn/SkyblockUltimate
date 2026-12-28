package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.GizmoFeatureRenderer;
import net.minecraft.util.FormattedCharSequence;

/**
 * Our own font on the names we draw in the world, in the Overhaul look. The game's marker text takes a plain string and
 * knows only its own font, so such a string begins with a sign no text has, and the hook where the game places the
 * letters puts the same words in our font instead. Without the hook every name stays in the game's font. Names of
 * players and mobs are the game's own and never come through here.
 */
public final class WorldFont {
    /** The hook is in place. */
    public interface Applied {}

    /** A code point that Unicode promises to give to no letter. */
    private static final char SIGN = '\uFDD0';
    /** As tall as the game's letters: capitals of 7 pixels on the same line. */
    private static final TextStyle STYLE = TextStyle.MEDIUM.withSize(10);
    private static final boolean APPLIED = Applied.class.isAssignableFrom(GizmoFeatureRenderer.class);

    private WorldFont() {
    }

    /** Whether our names are in our font now. */
    static boolean on() {
        return APPLIED && UiFonts.smooth() && !UiFonts.pixelShadow();
    }

    static String mark(String text, int pixels) {
        return SIGN + String.valueOf((char) Math.clamp(pixels, 1, 8)) + text;
    }

    /** In letter pixels, {@code pixels} of the screen each. */
    static double width(String text, int pixels) {
        var font = Minecraft.getInstance().font;
        return on() ? font.width(line(text, pixels)) : font.width(text);
    }

    private static FormattedCharSequence line(String text, int pixels) {
        return UiFonts.component(text, UiFonts.font(STYLE, pixels)).getVisualOrderText();
    }

    /** The letters of a marked text, or null for any other. */
    public static Font.PreparedText letters(Font font, String text, float x, float y, int color) {
        if (text.length() < 2 || text.charAt(0) != SIGN) return null;
        var line = line(text.substring(2), text.charAt(1));
        return UnseenWork.keepsLetters()
                ? UnseenWork.letters(font, line, x, y, color, false, 0, () -> font.prepareText(line, x, y, color, false, false, 0))
                : font.prepareText(line, x, y, color, false, false, 0);
    }

    public static String status() {
        return !APPLIED ? "game font, hook missing" : on() ? "our font" : "game font";
    }
}
