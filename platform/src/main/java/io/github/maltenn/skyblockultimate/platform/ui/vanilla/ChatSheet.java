package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.platform.chat.ChatSearchBar;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.Mth;

/**
 * The open chat (design-language.md 9.7, issue #174): one surface sheet behind the history with
 * the channel tabs along its bottom, and a clean input well below it. Drawn in place of the game's
 * input bar fill, so it sits under the chat lines; the game's text field, caret, suggestions and
 * scroll bar draw over it unchanged. The selected tab's pill slides to a new tab instead of
 * jumping; a tab with lines the player has not seen carries an accent dot that breathes slowly.
 * While the player searches, the same row picks whose chat to search. Client thread only.
 */
public final class ChatSheet {
    /** Tab pills: height, inner padding and gap, in GUI pixels. */
    static final int TAB_HEIGHT = 11;
    static final int TAB_PAD_LEAST = 5;
    static final int TAB_GAP = 2;
    /** From the screen's bottom: the tab row's top, the sheet's bottom and the input well. */
    static final int TABS_FROM_BOTTOM = 34;
    static final int SHEET_BOTTOM_FROM_BOTTOM = 19;
    static final int INPUT_TOP_FROM_BOTTOM = 15;
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private static final List<String> TABS = Arrays.stream(ChatStyle.Tab.values()).map(ChatStyle.Tab::label).toList();
    /** What the row holds now: the tabs, or the chats of a search. */
    private static List<String> labels = TABS;
    private static final int MOST = Math.max(TABS.size(), ChatSearchBar.CHATS.size());
    private static final float[] TAB_X = new float[MOST];
    private static final float[] TAB_W = new float[MOST];
    private static final float[] HOVER = new float[MOST];
    private static int markFirst = -1;
    private static int markLast = -1;
    private static float tabsLeft;
    private static float tabsTop;
    private static boolean tabsShown;
    private static float sheetEnd;
    private static Mover slideX;
    private static Mover slideW;
    private static float pillX;
    private static float pillW;
    private static long lastNanos;
    private static long sheets;
    private static String lastSheet = "none";
    private static Rect drawnRect;

    private ChatSheet() {
    }

    /**
     * Draws the sheet, tabs and input well in place of the game's input fill. Returns
     * {@code false} when the game should draw its own fill (our chat look is off).
     *
     * @param command whether a command is being typed: the game writes how it goes on where the tabs are
     */
    public static boolean draw(GuiGraphicsExtractor graphics, int screenWidth, int screenHeight, boolean command) {
        if (!VanillaStyle.on(VanillaStyle.Area.CHAT)) {
            tabsShown = false;
            gameMark(graphics, screenHeight);
            return false;
        }
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            Theme theme = VanillaStyle.theme();
            Minecraft minecraft = Minecraft.getInstance();
            ChatComponent chat = minecraft.gui.hud.getChat();
            int lines = chat instanceof ChatStyle.View view ? view.sbu$visibleLines() : 0;
            findMark();
            paint(painter, theme, screenWidth, screenHeight, lines, command, graphics.mouseX(), graphics.mouseY());
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.CHAT, e);
            tabsShown = false;
            return false;
        } finally {
            markFirst = markLast = -1;
            painter.end();
        }
    }

    /** Where the message the search went to stands among the rows in sight, counted from the bottom one. */
    private static void findMark() {
        markFirst = markLast = -1;
        GuiMessage marked = ChatSearchBar.markedMessage();
        if (marked == null || !(Minecraft.getInstance().gui.hud.getChat() instanceof ChatStyle.View view)) return;
        int scroll = ChatSearchBar.scroll(view);
        for (int row = 0; row < view.sbu$visibleLines(); row++) {
            if (view.sbu$lines().get(scroll + row).parent() != marked) continue;
            if (markFirst < 0) markFirst = row;
            markLast = row;
        }
    }

    /** The mark on the game's own open chat. */
    private static void gameMark(GuiGraphicsExtractor graphics, int screenHeight) {
        findMark();
        if (markFirst < 0) return;
        int accent = VanillaStyle.theme().color(ThemeTokens.ACCENT);
        int top = Math.round(rowsBottom(screenHeight) - (markLast + 1) * rowHeight());
        int bottom = Math.round(rowsBottom(screenHeight) - markFirst * rowHeight());
        graphics.fill(0, top, Math.round(rowsRight()), bottom, Colors.withAlpha(accent, Math.round(0x60 * ChatSearchBar.markStrength())));
        markFirst = markLast = -1;
    }

    private static float rowsBottom(int screenHeight) {
        float scale = ChatStyle.scale();
        return Mth.floor((screenHeight - 40) / scale) * scale;
    }

    private static float rowHeight() {
        return (int) (9 * (ChatStyle.spacing(Minecraft.getInstance().options.chatLineSpacing().get()) + 1.0)) * ChatStyle.scale();
    }

    private static float rowsRight() {
        float scale = ChatStyle.scale();
        return (Mth.ceil(ChatStyle.width() / scale) + 8) * scale;
    }

    /** The row of the open chat at this place, counted from the bottom one in sight, or -1. */
    public static int rowAt(double x, double y) {
        double up = rowsBottom(Minecraft.getInstance().getWindow().getGuiScaledHeight()) - y;
        return x < 0 || x > rowsRight() || up <= 0 ? -1 : (int) (up / rowHeight());
    }

    /** The sheet, tabs and input well for a screen of this size with {@code lines} chat lines showing. */
    static void paint(MinecraftPainter painter, Theme theme, int screenWidth, int screenHeight, int lines, boolean command, int mouseX,
            int mouseY) {
        float scale = ChatStyle.scale();
        double spacing = ChatStyle.spacing(Minecraft.getInstance().options.chatLineSpacing().get());
        int entry = (int) (9 * (spacing + 1.0));
        int chatBottom = Mth.floor((screenHeight - 40) / scale);
        int maxWidth = Mth.ceil(ChatStyle.width() / scale);

        boolean tabs = ChatStyle.tabsOn();
        float sheetX = 2;
        // Round 9: the tabs share the chat's own width, so the row grows and shrinks with it.
        float tabsWidth = tabs ? layoutTabs((maxWidth + 8) * scale - sheetX - 8) : 0;
        float sheetRight = Math.max((maxWidth + 8) * scale, sheetX + tabsWidth + 8);
        float bottom = tabs ? screenHeight - SHEET_BOTTOM_FROM_BOTTOM : chatBottom * scale + 3;
        float top = lines > 0 ? (chatBottom - lines * entry) * scale - 3
                : (tabs ? screenHeight - TABS_FROM_BOTTOM - 4 : bottom);
        float radius = theme.number(ThemeTokens.RADIUS, 3);
        if (bottom - top > 2) {
            // The border fades with the panel (round 10).
            Painter seen = new AlphaPainter().wrap(painter, ChatStyle.sheetOpacity());
            int flat = theme.color(ThemeTokens.SURFACE) | 0xFF000000;
            Surfaces.floating(seen, theme, Surfaces.Kind.SURFACE, sheetX, top, sheetRight - sheetX, bottom - top,
                    radius, flat);
            seen.grain(sheetX, top, sheetRight - sheetX, bottom - top, radius, 0.03f);
            Surfaces.signatureHighlight(seen, theme, sheetX, top, sheetRight - sheetX, radius);
            if (markFirst >= 0) {
                int accent = theme.color(ThemeTokens.ACCENT);
                float y = (chatBottom - (markLast + 1) * entry) * scale, h = (markLast - markFirst + 1) * entry * scale;
                float seenNow = ChatSearchBar.markStrength();
                painter.fillRect(sheetX + 1, y, sheetRight - sheetX - 2, h, 0, Colors.withAlpha(accent, Math.round(0x48 * seenNow)));
                painter.fillRect(sheetX + 1, y, 2, h, 0, Colors.withAlpha(accent, Math.round(0xFF * seenNow)));
            }
            ChatBacking.sheetDrawn();
            sheets++;
            lastSheet = "x " + sheetX + " y " + top + " w " + (sheetRight - sheetX) + " h " + (bottom - top);
        }
        drawnRect = new Rect(sheetX, Math.min(top, bottom), sheetRight - sheetX, Math.max(0, bottom - top));
        tabs &= !command;
        if (tabs) {
            tabsLeft = sheetX + 4;
            tabsTop = screenHeight - TABS_FROM_BOTTOM;
            drawTabs(painter, theme, mouseX, mouseY);
        }
        tabsShown = tabs;
        sheetEnd = sheetRight;
        drawInput(painter, theme, screenWidth, screenHeight, radius);
    }

    /** Places the tabs across {@code width}, whole pixels each; narrower chats take the padding away first. */
    private static float layoutTabs(float width) {
        labels = ChatSearchBar.searching() ? ChatSearchBar.CHATS : TABS;
        float words = 0;
        for (String label : labels) {
            words += Math.round(MEASURE.width(label, TextStyle.CHIP));
        }
        int count = labels.size();
        float spare = Math.max(count * 2 * TAB_PAD_LEAST, width - words - (count - 1) * TAB_GAP);
        float x = 0;
        float given = 0;
        for (int i = 0; i < count; i++) {
            float share = (float) Math.floor(spare * (i + 1) / count) - given;
            given += share;
            TAB_X[i] = x;
            TAB_W[i] = Math.round(MEASURE.width(labels.get(i), TextStyle.CHIP)) + share;
            x += TAB_W[i] + TAB_GAP;
        }
        return x - TAB_GAP;
    }

    private static void drawTabs(MinecraftPainter painter, Theme theme, int mouseX, int mouseY) {
        boolean searching = labels != TABS;
        int selected = searching ? ChatSearchBar.chosen() : ChatStyle.selected().ordinal();
        int end = labels.size() - 1;
        float targetX = tabsLeft + TAB_X[selected];
        float targetW = TAB_W[selected];
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 1 : Math.min(0.1f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        boolean motion = VanillaStyle.host() != null && !VanillaStyle.host().clock().reducedMotion();
        if (VanillaStyle.host() != null && slideX == null) {
            slideX = new Mover(VanillaStyle.host().clock(), targetX);
            slideW = new Mover(VanillaStyle.host().clock(), targetW);
        }
        if (slideX == null) {
            pillX = targetX;
            pillW = targetW;
        } else {
            slideX.to(targetX, Motion.SWITCH_MS, Motion.SNAP / 2);
            slideW.to(targetW, Motion.SWITCH_MS, 0);
            boolean pixel = Surfaces.pixel(theme);
            pillW = Motion.px(slideW.value(), pixel);
            // It lands a little past its tab and comes back, but never past the strip's own ends.
            pillX = Math.max(tabsLeft, Math.min(tabsLeft + TAB_X[end] + TAB_W[end] - pillW, Motion.px(slideX.value(), pixel)));
        }
        float pillRadius = Surfaces.round(theme, TAB_HEIGHT / 2f);
        // The track: one sunken well holding every tab, like a segmented control.
        float trackW = TAB_X[end] + TAB_W[end] + 2;
        int well = Colors.withAlpha(theme.color(ThemeTokens.SURFACE_SUNKEN), Math.round(255 * 0.9f));
        Surfaces.fill(painter, theme, Surfaces.Kind.SUNKEN, tabsLeft - 1, tabsTop - 1, trackW, TAB_HEIGHT + 2,
                pillRadius > 0 ? pillRadius + 1 : 0, well);
        painter.strokeRect(tabsLeft - 2, tabsTop - 2, trackW + 2, TAB_HEIGHT + 4, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        for (int i = 0; i <= end; i++) {
            float x = tabsLeft + TAB_X[i];
            boolean hover = i != selected && hit(mouseX, mouseY, x, tabsTop, TAB_W[i], TAB_HEIGHT);
            HOVER[i] = motion ? HOVER[i] + ((hover ? 1 : 0) - HOVER[i]) * (1 - (float) Math.exp(-dt * 20))
                    : (hover ? 1 : 0);
            if (HOVER[i] > 0.02f) {
                int fill = theme.color(ThemeTokens.SURFACE_HOVER);
                painter.fillRect(x, tabsTop, TAB_W[i], TAB_HEIGHT, pillRadius,
                        Colors.withAlpha(fill, Math.round((fill >>> 24) * HOVER[i])));
            }
        }
        // The selected pill: a soft accent glow under it, the lit accent fill, sliding between tabs.
        int accent = theme.color(ThemeTokens.ACCENT);
        painter.shadow(pillX, tabsTop, pillW, TAB_HEIGHT, pillRadius, 3, 0.5f, Colors.withAlpha(accent, 0x50));
        Surfaces.fill(painter, theme, Surfaces.Kind.ACCENT, pillX, tabsTop, pillW, TAB_HEIGHT, pillRadius, accent);
        for (int i = 0; i <= end; i++) {
            String label = labels.get(i);
            float x = tabsLeft + TAB_X[i];
            float w = TAB_W[i];
            // The label turns to the on-accent colour as the pill covers it, so the slide reads as one motion.
            float cover = Math.max(0, Math.min(pillX + pillW, x + w) - Math.max(pillX, x)) / w;
            int rest = Colors.mix(theme.color(ThemeTokens.TEXT_SECONDARY), theme.color(ThemeTokens.TEXT), HOVER[i]);
            int color = Colors.mix(rest, theme.color(ThemeTokens.TEXT_ON_ACCENT), cover);
            painter.text(label, Math.round(x + (w - MEASURE.width(label, TextStyle.CHIP)) / 2), tabsTop + 2,
                    TextStyle.CHIP, color, TextShadow.NONE);
            if (!searching && i != selected && ChatStyle.unread(ChatStyle.Tab.values()[i])) {
                // A crisp dot on whole pixels with a faint halo that breathes; the dot itself stays solid.
                int dot = theme.color(ThemeTokens.ACCENT_TEXT);
                float dx = Math.round(x + (w + MEASURE.width(label, TextStyle.CHIP)) / 2 + 2);
                float dy = Math.round(tabsTop + (TAB_HEIGHT - 3) / 2f);
                float breathe = motion ? 0.5f + 0.5f * (float) Math.sin(now / 1e9 * 2.4) : 0.5f;
                painter.radialLight(dx + 1.5f, dy + 1.5f, 4, 4, Colors.withAlpha(dot, Math.round(70 * breathe)));
                painter.fillRect(dx, dy, 3, 3, Surfaces.round(theme, 1.5f), Colors.withAlpha(dot, 0xFF));
            }
        }
    }

    private static void drawInput(MinecraftPainter painter, Theme theme, int screenWidth, int screenHeight,
            float radius) {
        float x = 2;
        float y = screenHeight - INPUT_TOP_FROM_BOTTOM;
        float w = screenWidth - 4;
        float h = 14;
        int well = Colors.withAlpha(theme.color(ThemeTokens.SURFACE_SUNKEN), Math.round(255 * 0.94f));
        Surfaces.floating(painter, theme, Surfaces.Kind.SUNKEN, x, y, w, h, radius, well);
        // Focused: a 1 gp accent line along the bottom, brightest at the left where the caret starts.
        int accent = theme.color(ThemeTokens.ACCENT);
        painter.fillHorizontalGradient(x + radius, y + h - 1, w - 2 * radius, 1, 0, accent,
                Colors.withAlpha(accent, 0x80), 0.5f, Colors.withAlpha(accent, 0x10));
    }

    /**
     * How far the game's line about a command's arguments moves, right and down: it would lie on the tabs.
     * It stands beside the chat where the screen has room for it, else just over the tabs.
     */
    public static int[] usageShift(int x, int width, int screenWidth) {
        return tabsShown && ChatStyle.tabsOn() ? usageShift(x, width, screenWidth, Mth.ceil(sheetEnd)) : new int[2];
    }

    static int[] usageShift(int x, int width, int screenWidth, int sheetEnd) {
        int beside = sheetEnd + 4;
        if (x - 1 >= sheetEnd) return new int[2];
        if (beside + width + 2 <= screenWidth) return new int[] {beside - x + 1, 0};
        // The game's line begins 27 above the screen's bottom and is 12 high.
        return new int[] {0, 27 - 12 - TABS_FROM_BOTTOM - 1};
    }

    private static boolean hit(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** A click in the open chat: selects a tab, or a chat of the search, and returns {@code true} when it hit one. */
    public static boolean click(double mouseX, double mouseY) {
        if (!tabsShown || !ChatStyle.tabsOn()) {
            return false;
        }
        for (int i = 0; i < labels.size(); i++) {
            if (hit(mouseX, mouseY, tabsLeft + TAB_X[i], tabsTop, TAB_W[i], TAB_HEIGHT)) {
                if (labels == TABS) ChatStyle.select(ChatStyle.Tab.values()[i]);
                else ChatSearchBar.choose(i);
                return true;
            }
        }
        return false;
    }

    /** The centre of a tab on screen, for the game test's real click; {@code null} before the first draw. */
    public static double[] tabCenter(ChatStyle.Tab tab) {
        return tabCenter(tab.label());
    }

    /** The same for a tab or a chat of the search by its label; {@code null} when the row does not hold it. */
    public static double[] tabCenter(String label) {
        int i = labels.indexOf(label);
        return !tabsShown || i < 0 ? null
                : new double[] {tabsLeft + TAB_X[i] + TAB_W[i] / 2, tabsTop + TAB_HEIGHT / 2.0};
    }

    /** Whether the open chat shows the row of tabs. */
    public static boolean tabsShown() {
        return tabsShown;
    }

    /**
     * What the open chat lies on, in GUI pixels: the sheet as last drawn, and the input along the bottom.
     * Empty while our chat look is off.
     */
    public static List<Rect> places(int screenWidth, int screenHeight) {
        if (!VanillaStyle.on(VanillaStyle.Area.CHAT)) {
            return List.of();
        }
        Rect input = new Rect(2, screenHeight - INPUT_TOP_FROM_BOTTOM, screenWidth - 4, 14);
        return drawnRect == null ? List.of(input) : List.of(drawnRect, input);
    }

    /** Sheets drawn and the last one's geometry, for the game test report. */
    public static String report() {
        return sheets + " sheets, last " + lastSheet;
    }
}
