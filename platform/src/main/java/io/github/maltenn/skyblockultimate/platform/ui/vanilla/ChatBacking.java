package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextEdge;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost;
import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;

/**
 * The chat's one continuous backing (design-language.md 9.7): instead of a black bar per line, a
 * single {@code hud_background} rect behind the visible lines, sized to the longest of them,
 * {@code radius} 3, with the surface lighting only (no highlight, edge or grain), at the player's
 * chat background opacity and fading with the lines. The game's per-line fills come before any
 * text, so they are collected (and not drawn) and our rect is drawn just before the first line of
 * text. Lines are laid out in Oxanium by {@link ChatStyle} when Smooth font is on (then the backing
 * keeps at least 62 % opacity, since the text has no shadow); named colours go through the server
 * colour table ({@code §8} as {@code text_secondary}). In the open chat {@link ChatSheet} draws the
 * sheet instead, and merge chips get their pill here.
 */
public final class ChatBacking {
    /** Left padding: the chat's text starts 4 gp from the screen edge, so 3 keeps the corner off it. */
    private static final int PAD_LEFT = 3;
    private static final int PAD_RIGHT = 4;
    private static final int PAD_Y = 2;
    private static boolean collecting;
    /**
     * Whether the line hook has run at least once. Until it has, the game's fills are left alone:
     * if the fill hook applied but the line hook did not, collecting them would leave no backing.
     */
    private static boolean textHookSeen;
    private static boolean textStarted;
    private static GuiGraphicsExtractor graphics;
    private static IntSupplier lineCount = () -> 0;
    private static IntUnaryOperator lineWidth = i -> 0;
    /** Lines the chat shows, or -1 until one is drawn: a chat that has faded away is not measured. */
    private static int lines = -1;
    private static int chatBottom;
    private static int entryHeight = 9;
    private static int top;
    private static int bottom;
    private static int alpha;
    private static int width;
    private static float lastX;
    private static float lastY;
    private static float lastW;
    private static float lastH;
    private static int lastAlpha = -1;
    /** The open chat's sheet was drawn this frame by {@link ChatSheet}: no backing of our own then. */
    private static boolean sheetDrawn;
    private static float backgroundOpacity = 0.5f;
    private static long chips;
    /** The closed chat's lines as last drawn, in GUI pixels, and when. */
    private static Rect shown;
    private static long linesAt;

    private ChatBacking() {
    }

    /** Whether the closed chat belongs to the docked HUD: a panel at the cards' margin with a card's edge. */
    private static boolean docked() {
        var host = VanillaStyle.host();
        return host != null && host.runtime().dock() != null && ChatStyle.on();
    }

    /**
     * How far right the closed chat is drawn, so that its panel stands where the cards do; 0 when it is not docked.
     * The game starts the text 4 of the chat's own pixels in, and the panel starts {@link #PAD_LEFT} before the text.
     */
    public static float inset() {
        return docked() ? Math.max(0, SidebarStyle.MARGIN - (4 - PAD_LEFT) * ChatStyle.scale()) : 0;
    }

    /**
     * The chat starts drawing: {@code widthOf} gives the text width of the line drawn at an index
     * from the bottom, below {@code count}; both are asked only for lines that draw. And the geometry is the game's ({@code chatBottom} and the height
     * of one entry, in the chat's own scaled coordinates).
     */
    public static void begin(IntSupplier count, IntUnaryOperator widthOf, int bottomOfChat, int heightOfEntry, float opacity) {
        collecting = textHookSeen && VanillaStyle.on(VanillaStyle.Area.CHAT);
        backgroundOpacity = opacity;
        textStarted = false;
        graphics = null;
        lineCount = count;
        lineWidth = widthOf;
        lines = -1;
        chatBottom = bottomOfChat;
        entryHeight = Math.max(1, heightOfEntry);
        top = Integer.MAX_VALUE;
        bottom = Integer.MIN_VALUE;
        alpha = 0;
        width = 0;
    }

    /** Whether this chat draw will collect a backing (so the line widths are worth measuring). */
    public static boolean wanted() {
        return textHookSeen && VanillaStyle.on(VanillaStyle.Area.CHAT);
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
        if (lines < 0) lines = lineCount.getAsInt();
        if ((chatBottom - lineBottom) % entryHeight == 0 && index >= 0 && index < lines) {
            width = Math.max(width, lineWidth.applyAsInt(index));
        } else {
            width = Math.max(width, Math.abs(x1 - x0) - 8); // the queue line or a restricted prompt
        }
        return true;
    }

    /** Called by {@link ChatSheet} when it drew the open chat's sheet for this frame. */
    static void sheetDrawn() {
        sheetDrawn = true;
    }

    private static void ensureBacking() {
        textHookSeen = true;
        if (collecting && !textStarted) {
            textStarted = true;
            if (!sheetDrawn) {
                drawBacking();
            }
        }
    }

    /**
     * A chat line is about to be drawn at {@code textTop} (chat coordinates): the backing goes
     * first, then a merge chip's pill behind its {@code ×N}.
     */
    public static void line(int textTop, float opacity, FormattedCharSequence message) {
        ensureBacking();
        if (graphics == null || !collecting) {
            return;
        }
        try {
            StyledText.edge(graphics, message, 0, textTop, Math.round(255 * opacity), VanillaStyle.edge());
            drawChip(textTop, opacity, message);
        } catch (RuntimeException e) {
            VanillaStyle.fail(VanillaStyle.Area.CHAT, e);
        }
    }

    /** A chat line is about to be drawn: our backing goes first, then the line with its colours restyled. */
    public static FormattedCharSequence text(FormattedCharSequence message) {
        ensureBacking();
        if (collecting && (ChatStyle.smooth() || VanillaStyle.edge() != TextEdge.SHADOW)) {
            message = StyledText.unshadowed(message);
        }
        if (!VanillaStyle.remapColors() || VanillaStyle.broken(VanillaStyle.Area.CHAT)) {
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
        sheetDrawn = false;
    }

    /** Where the closed chat's lines are now, in GUI pixels, or null while none show. */
    public static Rect lines() {
        return System.nanoTime() - linesAt < 100_000_000L ? shown : null;
    }

    /** Merge chips drawn since the game started, for the game test. */
    public static long chips() {
        return chips;
    }

    private static void drawChip(int textTop, float opacity, FormattedCharSequence message) {
        int[] start = {-1};
        int[] at = {0};
        message.accept((index, style, codepoint) -> {
            if (start[0] < 0 && style.getColor() != null && style.getColor().getValue() == ChatStyle.CHIP_RGB
                    && !Character.isWhitespace(codepoint)) {
                start[0] = at[0];
            }
            at[0]++;
            return true;
        });
        if (start[0] < 0) {
            return;
        }
        net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
        float x0 = font.width(StyledText.slice(message, 0, start[0]));
        float w = font.width(StyledText.slice(message, start[0], at[0]));
        Theme theme = VanillaStyle.theme();
        int fill = theme.color(ThemeTokens.SURFACE_RAISED);
        int alpha = Math.round((fill >>> 24) * Math.clamp(opacity, 0f, 1f));
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            painter.fillRect(x0 - 3, textTop - 1, w + 6, 10, Surfaces.round(theme, 3), Colors.withAlpha(fill, alpha));
            chips++;
        } finally {
            painter.end();
        }
    }

    /** The last backing drawn, for the game test report. */
    public static String last() {
        return lastAlpha < 0 ? "none"
                : "x " + lastX + " y " + lastY + " w " + lastW + " h " + lastH + " alpha " + lastAlpha;
    }

    /**
     * Whether a message tag's indicator is skipped: the plain "System" tag (every Hypixel line
     * carries it, so its grey bar tells the player nothing and cuts the backing's rounded edge).
     * The not-secure, modified and error indicators still draw.
     */
    public static boolean hideTag(net.minecraft.client.multiplayer.chat.GuiMessageTag tag) {
        return tag != null && tag.icon() == null
                && (tag.equals(net.minecraft.client.multiplayer.chat.GuiMessageTag.system())
                        || tag.equals(net.minecraft.client.multiplayer.chat.GuiMessageTag.systemSinglePlayer()))
                && VanillaStyle.on(VanillaStyle.Area.CHAT);
    }

    private static void drawBacking() {
        if (graphics == null || alpha == 0 || bottom <= top) {
            return;
        }
        float scale = ChatStyle.scale();
        // Text starts 4 in; the chat may stand higher, over the health bar or the dialogue box.
        shown = new Rect(inset(), (top - PAD_Y) * scale - NpcDialogueHost.closedChatLift(graphics.guiWidth()),
                (width + PAD_RIGHT + 4) * scale, (bottom - top + 2 * PAD_Y) * scale);
        linesAt = System.nanoTime();
        if (!ChatStyle.backed()) {
            VanillaStyle.drawn(VanillaStyle.Area.CHAT); // the lines carry their edge alone
            return;
        }
        try {
            Theme theme = VanillaStyle.theme();
            // The lines fade by scaling the game's own opacity: keep that fade on the player's opacity.
            int shown = Math.round(Math.min(1f, alpha / (backgroundOpacity * 255f)) * ChatStyle.panelOpacity() * 255f);
            // Text starts at 0 in the chat's own coordinates; the game's fills start 4 left of it.
            // Docked it is as wide as the chat, so it does not jump with every line; where that would reach the
            // bars in the middle, only as wide as its lines.
            boolean dock = docked();
            boolean whole = dock && !StatBars.chatMeetsBar(graphics.guiWidth());
            float w = (whole ? Math.max(width, net.minecraft.util.Mth.ceil(ChatStyle.width() / scale)) : width) + PAD_LEFT + PAD_RIGHT;
            float h = bottom - top + 2 * PAD_Y;
            MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
            try {
                panel(painter, theme, -PAD_LEFT, top - PAD_Y, w, h, shown);
                if (dock) {
                    float line = 1 / scale;
                    painter.strokeRect(-PAD_LEFT - line, top - PAD_Y - line, w + 2 * line, h + 2 * line, line, 0,
                            Colors.scaleAlpha(Surfaces.hudOutline(theme), Math.min(1, shown / 255f / 0.4f)));
                }
                VanillaStyle.drawn(VanillaStyle.Area.CHAT);
                lastX = -PAD_LEFT;
                lastY = top - PAD_Y;
                lastW = w;
                lastH = h;
                lastAlpha = shown;
            } finally {
                painter.end();
            }
        } catch (RuntimeException e) {
            VanillaStyle.fail(VanillaStyle.Area.CHAT, e);
        }
    }

    /** The panel itself; {@code alpha} is 0 to 255. */
    static void panel(MinecraftPainter painter, Theme theme, float x, float y, float w, float h, int alpha) {
        int flat = Colors.withAlpha(theme.color(ThemeTokens.HUD_BACKGROUND), alpha);
        painter.fillGradient(x, y, w, h, theme.number(ThemeTokens.RADIUS, 3),
                Colors.rgbWithAlphaOf(theme.color(ThemeTokens.SURFACE_TOP), flat), flat,
                theme.number(ThemeTokens.LIGHT_MID_STOP, 45) / 100f,
                Colors.rgbWithAlphaOf(theme.color(ThemeTokens.SURFACE_BOTTOM), flat));
    }
}
