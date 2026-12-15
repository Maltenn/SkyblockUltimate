package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;

/**
 * The chat's one continuous backing (design-language.md 9.7): instead of a black bar per line, a
 * single {@code hud_background} rect behind the visible lines, sized to the longest of them,
 * {@code radius} 3, with the surface lighting only (no highlight, edge or grain), at the player's
 * chat background opacity and fading with the lines. The game's per-line fills come before any
 * text, so they are collected (and not drawn) and our rect is drawn just before the first line of
 * text. Chat text stays in the game font; its named colours go through the server colour table
 * ({@code §8} as {@code text_secondary}).
 */
public final class ChatBacking {
    private static final int PAD_X = 3;
    private static boolean collecting;
    private static boolean textStarted;
    private static GuiGraphicsExtractor graphics;
    private static int[] widths = new int[0];
    private static int chatBottom;
    private static int entryHeight = 9;
    private static int top;
    private static int bottom;
    private static int alpha;
    private static int width;
    private static String last = "none";

    private ChatBacking() {
    }

    /**
     * The chat starts drawing: {@code lineWidths[i]} is the text width of the line drawn at index
     * {@code i} from the bottom, and the geometry is the game's ({@code chatBottom} and the height
     * of one entry, in the chat's own scaled coordinates).
     */
    public static void begin(int[] lineWidths, int bottomOfChat, int heightOfEntry) {
        collecting = VanillaStyle.on(VanillaStyle.Area.CHAT);
        textStarted = false;
        graphics = null;
        widths = lineWidths;
        chatBottom = bottomOfChat;
        entryHeight = Math.max(1, heightOfEntry);
        top = Integer.MAX_VALUE;
        bottom = Integer.MIN_VALUE;
        alpha = 0;
        width = 0;
    }

    /**
     * A background fill of the chat. Returns {@code true} when it is collected into our backing
     * (the game must not draw it); fills after the text (the open chat's scroll bar) pass through.
     */
    public static boolean fill(GuiGraphicsExtractor target, int x0, int y0, int x1, int y1, int color) {
        if (!collecting || textStarted) {
            return false;
        }
        graphics = target;
        int lineBottom = Math.max(y0, y1);
        top = Math.min(top, Math.min(y0, y1));
        bottom = Math.max(bottom, lineBottom);
        alpha = Math.max(alpha, color >>> 24);
        int index = (chatBottom - lineBottom) / entryHeight;
        if ((chatBottom - lineBottom) % entryHeight == 0 && index >= 0 && index < widths.length) {
            width = Math.max(width, widths[index]);
        } else {
            width = Math.max(width, Math.abs(x1 - x0) - 8); // the queue line or a restricted prompt
        }
        return true;
    }

    /** A chat line is about to be drawn: our backing goes first, then the line with its colours restyled. */
    public static FormattedCharSequence text(FormattedCharSequence message) {
        if (collecting && !textStarted) {
            textStarted = true;
            drawBacking();
        }
        if (!VanillaStyle.remapColors()) {
            return message;
        }
        try {
            return StyledText.restyle(message, StyledText.Look.colors(ServerColors.Where.CHAT));
        } catch (RuntimeException e) {
            VanillaStyle.fail(VanillaStyle.Area.CHAT, e);
            return message;
        }
    }

    /** The chat finished drawing. */
    public static void end() {
        collecting = false;
        graphics = null;
    }

    /** The last backing drawn, for the game test report. */
    public static String last() {
        return last;
    }

    private static void drawBacking() {
        if (graphics == null || alpha == 0 || bottom <= top) {
            return;
        }
        try {
            Theme theme = VanillaStyle.theme();
            int flat = Colors.withAlpha(theme.color(ThemeTokens.HUD_BACKGROUND), alpha);
            int topStop = Colors.rgbWithAlphaOf(theme.color(ThemeTokens.SURFACE_TOP), flat);
            int bottomStop = Colors.rgbWithAlphaOf(theme.color(ThemeTokens.SURFACE_BOTTOM), flat);
            // Text starts at 0 in the chat's own coordinates; the game's fills start 4 left of it.
            float w = width + 2 * PAD_X;
            float h = bottom - top + 2;
            MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
            try {
                painter.fillGradient(-PAD_X, top - 1, w, h, theme.number(ThemeTokens.RADIUS, 3), topStop, flat,
                        theme.number(ThemeTokens.LIGHT_MID_STOP, 45) / 100f, bottomStop);
                VanillaStyle.drawn(VanillaStyle.Area.CHAT);
                last = "x " + (-PAD_X) + " y " + (top - 1) + " w " + w + " h " + h + " alpha " + alpha;
            } finally {
                painter.end();
            }
        } catch (RuntimeException e) {
            VanillaStyle.fail(VanillaStyle.Area.CHAT, e);
        }
    }
}
