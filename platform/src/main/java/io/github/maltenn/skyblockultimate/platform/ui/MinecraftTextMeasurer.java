package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/**
 * Measures text with the game font, the way {@link MinecraftPainter} draws it. The font is looked
 * up on each call because it does not exist yet when the mod starts and changes on resource reload.
 * Only layout calls this (when a widget's content changes), never the per-frame replay.
 */
public final class MinecraftTextMeasurer implements TextMeasurer {
    /** Line height before the font is loaded: the vanilla font's. */
    private static final float DEFAULT_LINE_HEIGHT = 9;

    @Override
    public float width(String text, boolean bold) {
        Font font = Minecraft.getInstance().font;
        if (font == null || text.isEmpty()) {
            return text.length() * 6f;
        }
        return bold ? font.width(Component.literal(text).withStyle(ChatFormatting.BOLD)) : font.width(text);
    }

    @Override
    public float lineHeight() {
        Font font = Minecraft.getInstance().font;
        return font == null ? DEFAULT_LINE_HEIGHT : font.lineHeight;
    }
}
