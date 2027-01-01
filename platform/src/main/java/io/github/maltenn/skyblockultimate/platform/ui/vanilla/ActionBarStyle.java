package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.hud.VanillaMoves;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaMover;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * The action bar on a small indigo backing in Oxanium (issue #174, design-language.md 9.10 as
 * changed by Marc's round 3 notes): the message keeps its server colours through the colour table,
 * Hypixel's wide five-space gaps between segments shrink to a calmer gap, and the backing fades
 * with the message. Drawn at the game's own position (centred, 68 above the bottom). Any error
 * hands the action bar back to the game for the session. Client thread only.
 */
public final class ActionBarStyle {
    private static final int PAD_X = 6;
    private static final int HEIGHT = 13;
    /** The game draws the text around this height over the screen's bottom. */
    private static final int FROM_BOTTOM = 68;
    private static final int CHAT_GAP = 4;
    private static Mover aside;
    /** Runs of at least this many spaces between segments become {@link #GAP}. */
    private static final int WIDE = 3;
    private static final String GAP = "   ";

    private static Component lastIn;
    private static FormattedCharSequence lastOut;
    private static int lastRevision = -1;
    private static int lastOversample;
    private static long frames;
    private static String lastText = "";

    private ActionBarStyle() {
    }

    /**
     * Draws the action bar centred on the current pose's origin (the game has translated there)
     * and returns {@code true}, or {@code false} for the game to draw it.
     */
    public static boolean draw(GuiGraphicsExtractor graphics, Component message, int color) {
        if (message == null || !ChatStyle.actionBarOn() || !UiFonts.smooth() || ServerArt.in(message)) {
            return false;
        }
        int alpha = color >>> 24;
        if (alpha <= 4) {
            return true; // faded out: nothing to draw, and nothing for the game either
        }
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        boolean squeezed = false;
        try {
            Theme theme = VanillaStyle.theme();
            FormattedCharSequence text = text(message, theme);
            Font font = Minecraft.getInstance().font;
            int width = font.width(text);
            if (width <= 0) {
                return true;
            }
            float shift = shift(graphics.guiWidth(), graphics.guiHeight(), width);
            float fit = fit(graphics.guiWidth(), graphics.guiHeight(), width);
            if (fit < 1) {
                graphics.pose().pushMatrix().scale(fit, fit);
                squeezed = true;
            }
            float x = shift - width / 2f - PAD_X;
            float y = -HEIGHT / 2f - 0.5f;
            float w = width + 2 * PAD_X;
            float fade = alpha / 255f;
            int background = theme.color(ThemeTokens.HUD_BACKGROUND);
            background = Colors.withAlpha(background, Math.round((background >>> 24) * 0.9f * fade));
            float radius = HEIGHT / 2f;
            Surfaces.fill(painter, theme, Surfaces.Kind.HUD, x, y, w, HEIGHT, radius, background);
            int edge = theme.color(ThemeTokens.HUD_BORDER);
            Surfaces.hudEdge(painter, theme, x, y, w, HEIGHT, radius,
                    Colors.withAlpha(edge, Math.round((edge >>> 24) * fade)));
            graphics.text(font, text, Math.round(shift - width / 2f), Math.round(y + 2), (alpha << 24) | 0xFFFFFF, false);
            frames++;
            lastText = StyledText.plain(text);
            VanillaStyle.drawn(VanillaStyle.Area.ACTION_BAR);
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.ACTION_BAR, e);
            return false;
        } finally {
            if (squeezed) {
                graphics.pose().popMatrix();
            }
            painter.end();
        }
    }

    private static final float LEAST_FIT = 0.7f;

    /** How much smaller a long line is drawn so that it stays in the middle and off the chat beside the hotbar. */
    private static float fit(int screenWidth, int screenHeight, int textWidth) {
        VanillaMoves.Move move = VanillaMover.drawing();
        Rect chat = ChatStyle.beside(screenWidth) ? ChatBacking.lines() : null;
        if (chat == null || chat.y() >= screenHeight - FROM_BOTTOM + HEIGHT / 2f || move != null && !move.inPlace()) {
            return 1;
        }
        float room = 2 * (screenWidth / 2f - chat.right() - CHAT_GAP);
        return Math.clamp(room / (textWidth + 2 * PAD_X) / (move == null ? 1 : move.scale()), LEAST_FIT, 1f);
    }

    /** How wide {@code message} is on the screen: without the stats that have their own bars, with our backing. */
    public static int drawnWidth(Component message) {
        Font font = Minecraft.getInstance().font;
        try {
            Component rest = StatBars.actionBar(message);
            if (rest == null) {
                return 0;
            }
            if (!ChatStyle.actionBarOn() || !UiFonts.smooth() || ServerArt.in(rest)) {
                return font.width(rest);
            }
            int width = font.width(text(rest, VanillaStyle.theme()));
            return width <= 0 ? 0 : width + 2 * PAD_X;
        } catch (RuntimeException | LinkageError e) {
            return font.width(message);
        }
    }

    /** How far right of the middle the text stands so the chat's lines, drawn over it, do not hide its start. */
    private static float shift(int screenWidth, int screenHeight, int textWidth) {
        if (ChatStyle.beside(screenWidth)) {
            return 0; // always in the middle: the chat has its own place
        }
        float want = room(ChatBacking.lines(), screenWidth, screenHeight, textWidth, VanillaMover.drawing());
        if (VanillaStyle.host() == null) {
            return want;
        }
        if (aside == null) {
            aside = new Mover(VanillaStyle.host().clock(), want);
        }
        aside.to(want, 200, 0);
        return Math.round(aside.value());
    }

    /**
     * @param chat the chat's lines on the screen, or null
     * @param move where the player moved the action bar, or null
     */
    static float room(Rect chat, int screenWidth, int screenHeight, int textWidth, VanillaMoves.Move move) {
        float wide = textWidth + 2 * PAD_X;
        Rect text = new Rect(screenWidth / 2f - wide / 2, screenHeight - FROM_BOTTOM - HEIGHT / 2f, wide, HEIGHT);
        if (move != null) {
            text = move.apply(text);
        }
        if (chat == null || chat.y() >= text.bottom() || chat.bottom() <= text.y()) {
            return 0;
        }
        float most = Math.max(0, screenWidth - CHAT_GAP - text.right());
        float room = Math.clamp(chat.right() + CHAT_GAP - text.x(), 0, most);
        return move == null ? room : room / move.scale(); // drawn through the move's scale
    }

    private static FormattedCharSequence text(Component message, Theme theme) {
        int oversample = UiFonts.guiScale();
        if (message == lastIn && theme.revision() == lastRevision && oversample == lastOversample) {
            return lastOut;
        }
        StyledText.Look look = new StyledText.Look(ServerColors.Where.CHAT, TextStyle.MEDIUM,
                theme.color(ThemeTokens.TEXT) & 0xFFFFFF, true);
        lastOut = StyledText.restyle(calmGaps(message.getVisualOrderText()), look);
        lastIn = message;
        lastRevision = theme.revision();
        lastOversample = oversample;
        return lastOut;
    }

    /** {@code text} with runs of {@value #WIDE} or more spaces (Hypixel's segment gaps) shortened, trimmed. */
    static FormattedCharSequence calmGaps(FormattedCharSequence text) {
        StringBuilder chars = new StringBuilder();
        java.util.List<Style> styles = new java.util.ArrayList<>();
        text.accept((index, style, codepoint) -> {
            chars.appendCodePoint(codepoint);
            for (int i = 0; i < Character.charCount(codepoint); i++) {
                styles.add(style);
            }
            return true;
        });
        String plain = chars.toString();
        int start = 0;
        int end = plain.length();
        while (start < end && plain.charAt(start) == ' ') {
            start++;
        }
        while (end > start && plain.charAt(end - 1) == ' ') {
            end--;
        }
        StringBuilder outChars = new StringBuilder();
        java.util.List<Style> outStyles = new java.util.ArrayList<>();
        int i = start;
        while (i < end) {
            if (plain.charAt(i) == ' ') {
                int j = i;
                while (j < end && plain.charAt(j) == ' ') {
                    j++;
                }
                String gap = j - i >= WIDE ? GAP : plain.substring(i, j);
                for (int k = 0; k < gap.length(); k++) {
                    outChars.append(' ');
                    outStyles.add(styles.get(i));
                }
                i = j;
            } else {
                outChars.append(plain.charAt(i));
                outStyles.add(styles.get(i));
                i++;
            }
        }
        String out = outChars.toString();
        return sink -> {
            int index = 0;
            for (int k = 0; k < out.length(); ) {
                int codepoint = out.codePointAt(k);
                if (!sink.accept(index++, outStyles.get(k), codepoint)) {
                    return false;
                }
                k += Character.charCount(codepoint);
            }
            return true;
        };
    }

    /** The line as last drawn, for the game test. */
    public static String lastText() {
        return lastText;
    }

    /** Frames drawn and the last text, for the game test report. */
    public static String report() {
        return frames + " frames, last \"" + lastText + "\"";
    }
}
