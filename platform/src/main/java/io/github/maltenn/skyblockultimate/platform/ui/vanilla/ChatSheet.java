package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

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
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.platform.chat.ChatPeekHook;
import io.github.maltenn.skyblockultimate.platform.chat.ChatSearch;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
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
 * Client thread only.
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

    private static final float[] TAB_X = new float[ChatStyle.Tab.values().length];
    private static final float[] TAB_W = new float[ChatStyle.Tab.values().length];
    private static final float[] HOVER = new float[ChatStyle.Tab.values().length];
    private static float tabsLeft;
    private static float tabsTop;
    private static boolean tabsShown;
    private static Mover slideX;
    private static Mover slideW;
    private static float pillX;
    private static float pillW;
    private static long lastNanos;
    private static final float SEARCH_GAP = 5;
    private static final double MARK_SECONDS = 4;
    private static boolean searchShown;
    private static float searchX;
    private static GuiMessage marked;
    private static long markedAt;
    private static int markFirst = -1;
    private static int markLast = -1;
    private static float markAlpha;
    private static long sheets;
    private static String lastSheet = "none";

    private ChatSheet() {
    }

    /**
     * Draws the sheet, tabs and input well in place of the game's input fill. Returns
     * {@code false} when the game should draw its own fill (our chat look is off).
     */
    public static boolean draw(GuiGraphicsExtractor graphics, int screenWidth, int screenHeight) {
        if (!VanillaStyle.on(VanillaStyle.Area.CHAT)) {
            tabsShown = false;
            return false;
        }
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            Theme theme = VanillaStyle.theme();
            Minecraft minecraft = Minecraft.getInstance();
            ChatComponent chat = minecraft.gui.hud.getChat();
            int lines = chat instanceof ChatStyle.View view ? view.sbu$visibleLines() : 0;
            findMark(chat, lines);
            paint(painter, theme, screenWidth, screenHeight, lines, graphics.mouseX(), graphics.mouseY());
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.CHAT, e);
            tabsShown = false;
            return false;
        } finally {
            painter.end();
        }
    }

    /** The sheet, tabs and input well for a screen of this size with {@code lines} chat lines showing. */
    static void paint(MinecraftPainter painter, Theme theme, int screenWidth, int screenHeight, int lines, int mouseX,
            int mouseY) {
        float scale = ChatStyle.scale();
        double spacing = ChatStyle.spacing(Minecraft.getInstance().options.chatLineSpacing().get());
        int entry = (int) (9 * (spacing + 1.0));
        int chatBottom = Mth.floor((screenHeight - 40) / scale);
        int maxWidth = Mth.ceil(ChatStyle.width() / scale);

        boolean tabs = ChatStyle.tabsOn();
        float sheetX = 2;
        float search = tabs && ChatSearch.on() ? SEARCH_GAP + TAB_HEIGHT : 0;
        // Round 9: the tabs share the chat's own width, so the row grows and shrinks with it.
        float tabsWidth = tabs ? layoutTabs((maxWidth + 8) * scale - sheetX - 8 - search) + search : 0;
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
            if (markLast >= 0) {
                int color = theme.color(ThemeTokens.ACCENT);
                float y = (chatBottom - (markLast + 1) * entry) * scale;
                float h = (markLast - markFirst + 1) * entry * scale;
                painter.fillRect(sheetX + 1, y, sheetRight - sheetX - 2, h, 0, Colors.withAlpha(color, Math.round(0x48 * markAlpha)));
                painter.fillRect(sheetX + 1, y, 2, h, 0, Colors.withAlpha(color, Math.round(0xFF * markAlpha)));
            }
            ChatBacking.sheetDrawn();
            sheets++;
            lastSheet = "x " + sheetX + " y " + top + " w " + (sheetRight - sheetX) + " h " + (bottom - top);
        }
        if (tabs) {
            tabsLeft = sheetX + 4;
            tabsTop = screenHeight - TABS_FROM_BOTTOM;
            drawTabs(painter, theme, mouseX, mouseY);
            if (search > 0) drawSearch(painter, theme, tabsLeft + tabsWidth - TAB_HEIGHT, mouseX, mouseY);
        }
        searchShown = search > 0;
        tabsShown = tabs;
        drawInput(painter, theme, screenWidth, screenHeight, radius);
    }

    /** Places the tabs across {@code width}, whole pixels each; narrower chats take the padding away first. */
    private static float layoutTabs(float width) {
        ChatStyle.Tab[] tabs = ChatStyle.Tab.values();
        float words = 0;
        for (ChatStyle.Tab tab : tabs) {
            words += Math.round(MEASURE.width(tab.label(), TextStyle.CHIP));
        }
        float spare = Math.max(tabs.length * 2 * TAB_PAD_LEAST, width - words - (tabs.length - 1) * TAB_GAP);
        float x = 0;
        float given = 0;
        for (ChatStyle.Tab tab : tabs) {
            int i = tab.ordinal();
            float share = (float) Math.floor(spare * (i + 1) / tabs.length) - given;
            given += share;
            TAB_X[i] = x;
            TAB_W[i] = Math.round(MEASURE.width(tab.label(), TextStyle.CHIP)) + share;
            x += TAB_W[i] + TAB_GAP;
        }
        return x - TAB_GAP;
    }

    private static void drawTabs(MinecraftPainter painter, Theme theme, int mouseX, int mouseY) {
        ChatStyle.Tab selected = ChatStyle.selected();
        float targetX = tabsLeft + TAB_X[selected.ordinal()];
        float targetW = TAB_W[selected.ordinal()];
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
            float end = tabsLeft + TAB_X[TAB_X.length - 1] + TAB_W[TAB_W.length - 1];
            pillW = Motion.px(slideW.value(), pixel);
            // It lands a little past its tab and comes back, but never past the strip's own ends.
            pillX = Math.max(tabsLeft, Math.min(end - pillW, Motion.px(slideX.value(), pixel)));
        }
        float pillRadius = Surfaces.round(theme, TAB_HEIGHT / 2f);
        // The track: one sunken well holding every tab, like a segmented control.
        float trackW = TAB_X[TAB_X.length - 1] + TAB_W[TAB_W.length - 1] + 2;
        int well = Colors.withAlpha(theme.color(ThemeTokens.SURFACE_SUNKEN), Math.round(255 * 0.9f));
        Surfaces.fill(painter, theme, Surfaces.Kind.SUNKEN, tabsLeft - 1, tabsTop - 1, trackW, TAB_HEIGHT + 2,
                pillRadius > 0 ? pillRadius + 1 : 0, well);
        painter.strokeRect(tabsLeft - 2, tabsTop - 2, trackW + 2, TAB_HEIGHT + 4, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        for (ChatStyle.Tab tab : ChatStyle.Tab.values()) {
            int i = tab.ordinal();
            float x = tabsLeft + TAB_X[i];
            boolean hover = tab != selected && hit(mouseX, mouseY, x, tabsTop, TAB_W[i], TAB_HEIGHT);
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
        for (ChatStyle.Tab tab : ChatStyle.Tab.values()) {
            int i = tab.ordinal();
            float x = tabsLeft + TAB_X[i];
            float w = TAB_W[i];
            // The label turns to the on-accent colour as the pill covers it, so the slide reads as one motion.
            float cover = Math.max(0, Math.min(pillX + pillW, x + w) - Math.max(pillX, x)) / w;
            int rest = Colors.mix(theme.color(ThemeTokens.TEXT_SECONDARY), theme.color(ThemeTokens.TEXT), HOVER[i]);
            int color = Colors.mix(rest, theme.color(ThemeTokens.TEXT_ON_ACCENT), cover);
            painter.text(tab.label(), Math.round(x + (w - MEASURE.width(tab.label(), TextStyle.CHIP)) / 2), tabsTop + 2,
                    TextStyle.CHIP, color, TextShadow.NONE);
            if (tab != selected && ChatStyle.unread(tab)) {
                // A crisp dot on whole pixels with a faint halo that breathes; the dot itself stays solid.
                int dot = theme.color(ThemeTokens.ACCENT_TEXT);
                float dx = Math.round(x + (w + MEASURE.width(tab.label(), TextStyle.CHIP)) / 2 + 2);
                float dy = Math.round(tabsTop + (TAB_HEIGHT - 3) / 2f);
                float breathe = motion ? 0.5f + 0.5f * (float) Math.sin(now / 1e9 * 2.4) : 0.5f;
                painter.radialLight(dx + 1.5f, dy + 1.5f, 4, 4, Colors.withAlpha(dot, Math.round(70 * breathe)));
                painter.fillRect(dx, dy, 3, 3, Surfaces.round(theme, 1.5f), Colors.withAlpha(dot, 0xFF));
            }
        }
    }

    /** The way into the chat search, a small button after the tabs. */
    private static void drawSearch(MinecraftPainter painter, Theme theme, float x, int mouseX, int mouseY) {
        searchX = x;
        boolean hover = hit(mouseX, mouseY, x, tabsTop, TAB_HEIGHT, TAB_HEIGHT);
        painter.strokeRect(x - 1, tabsTop - 1, TAB_HEIGHT + 2, TAB_HEIGHT + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        Surfaces.fill(painter, theme, Surfaces.Kind.RAISED, x, tabsTop, TAB_HEIGHT, TAB_HEIGHT, 0,
                theme.color(hover ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED));
        Marks.glass(painter, x + 2, tabsTop + 2, theme.color(hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY));
    }

    /** Whether a click at this place is on the search button. */
    public static boolean searchHit(double mouseX, double mouseY) {
        return tabsShown && searchShown && hit(mouseX, mouseY, searchX, tabsTop, TAB_HEIGHT, TAB_HEIGHT);
    }

    /** The centre of the search button, for the game test's real click; {@code null} while it is not there. */
    public static double[] searchCenter() {
        return tabsShown && searchShown ? new double[] {searchX + TAB_HEIGHT / 2.0, tabsTop + TAB_HEIGHT / 2.0} : null;
    }

    /** Marks this message in the open chat for a few seconds: the search went to it. */
    public static void mark(GuiMessage message) {
        marked = message;
        markedAt = System.nanoTime();
    }

    /** Where the marked message is among the rows in sight, counted from the bottom one. */
    private static void findMark(ChatComponent chat, int lines) {
        markFirst = markLast = -1;
        if (marked == null) return;
        double seconds = (System.nanoTime() - markedAt) / 1e9;
        if (seconds > MARK_SECONDS || !(chat instanceof ChatStyle.View view)
                || !(chat instanceof ChatPeekHook.ChatApplied scrolled)) {
            marked = null;
            return;
        }
        boolean motion = VanillaStyle.host() != null && !VanillaStyle.host().clock().reducedMotion();
        markAlpha = motion ? (float) Math.min(1, MARK_SECONDS - seconds) : 1;
        var all = view.sbu$lines();
        int scroll = scrolled.sbu$peekScroll();
        for (int row = 0; row < lines && scroll + row < all.size(); row++) {
            if (all.get(scroll + row).parent() != marked) continue;
            if (markFirst < 0) markFirst = row;
            markLast = row;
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

    private static boolean hit(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** A click in the open chat: selects a tab and returns {@code true} when it hit one. */
    public static boolean click(double mouseX, double mouseY) {
        if (!tabsShown || !ChatStyle.tabsOn()) {
            return false;
        }
        for (ChatStyle.Tab tab : ChatStyle.Tab.values()) {
            if (hit(mouseX, mouseY, tabsLeft + TAB_X[tab.ordinal()], tabsTop, TAB_W[tab.ordinal()], TAB_HEIGHT)) {
                ChatStyle.select(tab);
                return true;
            }
        }
        return false;
    }

    /** The centre of a tab on screen, for the game test's real click; {@code null} before the first draw. */
    public static double[] tabCenter(ChatStyle.Tab tab) {
        if (!tabsShown) {
            return null;
        }
        return new double[] {tabsLeft + TAB_X[tab.ordinal()] + TAB_W[tab.ordinal()] / 2, tabsTop + TAB_HEIGHT / 2.0};
    }

    /** Sheets drawn and the last one's geometry, for the game test report. */
    public static String report() {
        return sheets + " sheets, last " + lastSheet;
    }
}
