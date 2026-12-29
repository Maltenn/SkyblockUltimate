package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/**
 * Measures text the way {@link MinecraftPainter} draws it: in Oxanium at the style's size,
 * rasterised for the current GUI scale, or in the game font at the style's scale when
 * {@link UiFonts} says so (design-language.md section 3.2). The font is looked up on each call
 * because it does not exist yet when the mod starts and changes on resource reload. Only layout
 * calls this (when a widget's content changes), never the per-frame replay.
 */
public final class MinecraftTextMeasurer implements TextMeasurer {
    /** Line height before the font is loaded: the vanilla font's. */
    private static final float DEFAULT_LINE_HEIGHT = 9;

    @Override
    public float width(String text, TextStyle style) {
        Font font = font();
        if (font == null || text.isEmpty()) {
            return text.length() * 6f * style.scale();
        }
        if (UiFonts.smooth(style)) {
            return UiFonts.width(font, text, style);
        }
        float width = UiFonts.gameBold(style) ? font.width(Component.literal(text).withStyle(ChatFormatting.BOLD))
                : font.width(text);
        return width * style.scale();
    }

    /** The game's font, or null while there is none: before the first resources, and in a test without the game. */
    private static Font font() {
        Minecraft client = Minecraft.getInstance();
        return client == null ? null : client.font;
    }

    @Override
    public float lineHeight() {
        Font font = font();
        return font == null ? DEFAULT_LINE_HEIGHT : font.lineHeight;
    }

    /**
     * The game stands every size of a font file on the same line; small print under the smallest size and the
     * scaled game font move with their size.
     */
    @Override
    public float baseline(TextStyle style) {
        if (UiFonts.smooth(style)) {
            return 7 * UiFonts.drawnSize(style) / UiFonts.SIZES[UiFonts.sizeIndex(style)];
        }
        return 7 * style.scale();
    }
}
