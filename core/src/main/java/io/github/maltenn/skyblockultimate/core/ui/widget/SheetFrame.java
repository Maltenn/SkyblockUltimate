package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.ArrayList;
import java.util.List;

/**
 * The one frame of every full screen of ours (round 17, design-language.md 6.3): a bar with the title, how
 * many, the search and the cross at the right; tabs in a row under it; what can be done along the bottom,
 * the usual things left, Delete right of the gap and the main thing last, in the accent.
 *
 * <p>The page owns the controls and gives them here to be placed; the frame draws the sheet, its bands,
 * the title and the count, never the controls.
 */
public final class SheetFrame {
    public static final float BAR = 26;
    public static final float TABS = 20;
    public static final float FOOT = 26;
    /** From the sheet's sides to what is in it. */
    public static final float PAD = 8;
    /** Controls in the bar and the foot are this tall. */
    public static final float CONTROL = 16;
    private static final float GAP = 5;
    private static final float SEARCH = 120;
    private static final float LEAST_SEARCH = 60;
    /** The actions at the right are at least this wide, so Delete stays under the pointer when it asks "Sure?". */
    private static final float MAIN = 48;

    private final CloseButton close;
    private Rect sheet = Rect.EMPTY;
    private boolean tabs;
    private boolean foot;
    private String title = "";
    private String count = "";
    /** Where the title and the count have to end. */
    private float room;
    private Rect between = Rect.EMPTY;

    public SheetFrame(CloseButton close) {
        this.close = close;
    }

    /** The sheet in the middle of the window, no larger than this. */
    public static Rect centred(Rect window, float width, float height) {
        float w = Math.max(0, Math.round(Math.min(width, window.width() - 16)));
        float h = Math.max(0, Math.round(Math.min(height, window.height() - 12)));
        return new Rect(Math.round(window.x() + (window.width() - w) / 2), Math.round(window.y() + (window.height() - h) / 2), w, h);
    }

    /**
     * Lays out the bar and says which bands there are.
     *
     * @param tabRow the tabs, or null
     * @param foot whether there is a row of actions
     */
    public void place(Rect sheet, TabRow tabRow, boolean foot, UiContext ctx) {
        this.sheet = sheet;
        this.tabs = tabRow != null;
        this.foot = foot;
        if (tabs) {
            tabRow.setBounds(new Rect(sheet.x() + PAD, sheet.y() + BAR, Math.max(0, sheet.width() - 2 * PAD), TABS), ctx);
        }
        room = close.place(sheet, sheet.y() + BAR / 2, ctx) - 3;
    }

    /**
     * The title, its count, and what stands in the bar before the cross. The count goes first where there is
     * no room, then the search shrinks, then the title is cut.
     *
     * @param search the search field, or null
     * @param tools other controls of the bar, left of the search, as wide as they ask to be
     */
    public void bar(String title, String count, TextField search, List<? extends Component> tools, UiContext ctx) {
        this.title = title;
        this.count = count;
        float y = sheet.y() + (BAR - CONTROL) / 2;
        float right = room;
        float wide = 0;
        for (Component tool : tools) {
            wide += tool.measure(ctx, Constraints.UNBOUNDED).width() + GAP;
        }
        float name = sheet.x() + PAD + ctx.measurer().width(title, TextStyle.TITLE) + PAD;
        if (search != null) {
            float full = name + (count.isEmpty() ? 0 : ctx.measurer().width(count, TextStyle.CAPTION) + PAD);
            float free = right - wide - full;
            // Better a short field beside the count than a long one without it.
            float w = Math.round(Math.clamp(free >= LEAST_SEARCH + 20 ? free : right - wide - name, LEAST_SEARCH, SEARCH));
            search.setBounds(new Rect(right - w, y, w, CONTROL), ctx);
            right -= w + GAP;
        }
        for (Component tool : tools.reversed()) {
            float w = tool.measure(ctx, Constraints.UNBOUNDED).width();
            if (tool instanceof Dropdown) {
                // The one that can shrink gives way to the title.
                w = Math.round(Math.max(50, Math.min(w, right - (wide - w - GAP) - name)));
            }
            tool.setBounds(new Rect(right - w, y, w, CONTROL), ctx);
            right -= w + GAP;
            wide -= w + GAP;
        }
        room = right - 2;
    }

    /**
     * The row of actions.
     *
     * @param usual at the left, in reading order
     * @param delete right of the gap, or null
     * @param main last, or null; {@link Button#primary() in the accent}
     */
    public void foot(List<? extends Component> usual, Component delete, Component main, UiContext ctx) {
        float y = foot().y() + (FOOT - CONTROL) / 2;
        var right = new ArrayList<Component>();
        if (main != null) {
            right.add(main);
        }
        if (delete != null) {
            right.add(delete);
        }
        float need = 0;
        for (Component c : usual) {
            need += width(c, ctx) + GAP;
        }
        for (Component c : right) {
            need += Math.max(MAIN, width(c, ctx)) + GAP;
        }
        // Too many for the sheet: each gives up some of the room beside its name.
        int n = usual.size() + right.size();
        float less = n == 0 ? 0 : Math.max(0, Math.min(8, (float) Math.ceil((need - GAP - (sheet.width() - 2 * PAD)) / n)));
        float x = sheet.x() + PAD;
        for (Component c : usual) {
            float w = width(c, ctx) - less;
            c.setBounds(new Rect(x, y, w, CONTROL), ctx);
            x += w + GAP;
        }
        float from = usual.isEmpty() ? x : x + 4;
        x = sheet.right() - PAD;
        for (Component c : right) {
            float w = Math.max(MAIN, width(c, ctx)) - less;
            c.setBounds(new Rect(x - w, y, w, CONTROL), ctx);
            x -= w + GAP;
        }
        from = Math.max(sheet.x(), Math.min(from, x));
        between = new Rect(from, y, Math.max(0, x - from), CONTROL);
    }

    /** The free place between the actions, for a line that says what was done. */
    public Rect between() {
        return between;
    }

    /** What a control takes up in the foot, with the gap after it. */
    public static float footWidth(Component c, UiContext ctx) {
        return width(c, ctx) + GAP;
    }

    private static float width(Component c, UiContext ctx) {
        return Math.max(34, (float) Math.ceil(c.measure(ctx, Constraints.UNBOUNDED).width()) + 2);
    }

    public Rect sheet() {
        return sheet;
    }

    /** The row of actions, empty without one. */
    public Rect foot() {
        return foot ? new Rect(sheet.x(), sheet.bottom() - FOOT, sheet.width(), FOOT) : new Rect(sheet.x(), sheet.bottom(), sheet.width(), 0);
    }

    /** What is left for the page itself, inside its padding. */
    public Rect body() {
        float top = sheet.y() + BAR + (tabs ? TABS : 0) + 7;
        float bottom = foot ? sheet.bottom() - FOOT - 7 : sheet.bottom() - PAD;
        return new Rect(sheet.x() + PAD, top, Math.max(0, sheet.width() - 2 * PAD), Math.max(0, bottom - top));
    }

    public void paint(DrawList out, UiContext ctx) {
        paint(out, ctx.theme(), ctx.measurer(), sheet, tabs, foot, ctx.theme().color(ThemeTokens.SURFACE), title, count, room);
    }

    /** Only what lies on the sheet, for a page that draws the sheet itself. */
    public void paintBands(DrawList out, UiContext ctx) {
        bands(out, ctx.theme(), sheet, tabs, foot);
        title(out, ctx.theme(), ctx.measurer(), sheet, title, count, room);
    }

    /** The same frame for a screen that draws without components. {@code room}: where title and count have to end. */
    public static void paint(Painter out, Theme theme, TextMeasurer measure, Rect sheet, boolean tabs, boolean foot, int surface,
            String title, String count, float room) {
        Surfaces.spotlit(out, theme, sheet, surface);
        bands(out, theme, sheet, tabs, foot);
        title(out, theme, measure, sheet, title, count, room);
    }

    /** The lighter bar, the line under the tabs and the darker foot. */
    public static void bands(Painter out, Theme theme, Rect sheet, boolean tabs, boolean foot) {
        float x = sheet.x() + 1, w = sheet.width() - 2;
        if (w <= 0) {
            return;
        }
        int dark = theme.color(ThemeTokens.PIXEL_OUTLINE), line = 0x10FFFFFF;
        if (Surfaces.pixel(theme)) {
            out.fillRect(x, sheet.y() + 1, w, BAR - 2, 0, 0x0AFFFFFF);
        } else {
            out.fillGradient(x, sheet.y() + 1, w, BAR - 2, 0, 0x0EFFFFFF, 0x09FFFFFF, 0.5f, 0x05FFFFFF);
        }
        out.fillRect(x, sheet.y() + BAR - 1, w, 1, 0, dark);
        out.fillRect(x, sheet.y() + BAR, w, 1, 0, line);
        if (tabs) {
            out.fillRect(x, sheet.y() + BAR + TABS, w, 1, 0, line);
        }
        if (foot) {
            out.fillRect(x, sheet.bottom() - FOOT, w, FOOT - 1, 0, 0x2E000000);
            out.fillRect(x, sheet.bottom() - FOOT, w, 1, 0, dark);
        }
    }

    private static void title(Painter out, Theme theme, TextMeasurer measure, Rect sheet, String title, String count, float room) {
        float x = sheet.x() + PAD;
        // Its capitals stand in the middle of the bar, level with the search and the cross.
        float y = Math.round(sheet.y() + BAR / 2 - measure.baseline(TextStyle.TITLE) + TextStyle.TITLE.size() * 0.35f);
        String shown = title;
        while (shown.length() > 1 && measure.width(shown.length() < title.length() ? shown + "…" : shown, TextStyle.TITLE) > room - x) {
            shown = shown.substring(0, shown.length() - 1);
        }
        if (shown.length() < title.length()) {
            shown = shown.stripTrailing() + "…";
        }
        out.text(shown, x, y, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        float after = x + measure.width(shown, TextStyle.TITLE) + PAD;
        // As many of the parts between the dots as have room: a number cut in half says nothing.
        String kept = count;
        while (!kept.isEmpty() && after + measure.width(kept, TextStyle.CAPTION) > room) {
            kept = kept.substring(0, Math.max(0, kept.lastIndexOf(" · ")));
        }
        if (!kept.isEmpty()) {
            out.text(kept, after, y + measure.baseline(TextStyle.TITLE) - measure.baseline(TextStyle.CAPTION), TextStyle.CAPTION,
                    theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
        }
    }
}
