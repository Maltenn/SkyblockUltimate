package io.github.maltenn.skyblockultimate.core.hud.editor;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * The HUD editor's controls, drawn over the canvas (docs/design-system.md, "Editor"): one floating
 * bar with the global actions, a contextual line under it that changes with what you are doing,
 * a shortcuts card on demand, and a short status toast. They replace the old two lines of help
 * text: every action is one click away and the words appear only where they apply.
 *
 * <p>The bar sits at the top and moves to the bottom when the widget you are working on is under
 * it. Pure layout and drawing in real GUI pixels; the screen routes clicks through {@link #hit}.
 */
public final class EditorChrome {
    /** What a click on the chrome asks for. The screen carries it out. */
    public enum Action { SCOPE, PREVIEW, UNDO, REDO, SHORTCUTS, DONE, HIDE, LOCK, RESET }

    /** A clickable control and where it was drawn. */
    public record Button(Action action, Rect rect, String label, boolean primary, boolean enabled, boolean active) {
    }

    static final float BAR_HEIGHT = 18;
    static final float BUTTON_HEIGHT = 14;
    static final float BUTTON_PAD = 6;
    static final float EDGE = 6;
    static final float GAP = 3;
    static final float LINE_HEIGHT = 14;
    /** Space kept free at the bottom for the hotbar and hearts when the bar moves down. */
    static final float BOTTOM_RESERVE = 44;

    /** English defaults for every label; the platform swaps in translations by key. */
    public static final Map<String, String> ENGLISH = Map.ofEntries(
            Map.entry("scope.everywhere", "Everywhere"),
            Map.entry("scope.context", "Only %s"),
            Map.entry("screen.native", "This screen"),
            Map.entry("undo", "Undo"),
            Map.entry("redo", "Redo"),
            Map.entry("shortcuts", "?"),
            Map.entry("done", "Done"),
            Map.entry("hide", "Hide"),
            Map.entry("show", "Show"),
            Map.entry("lock", "Lock"),
            Map.entry("unlock", "Unlock"),
            Map.entry("reset", "Reset"),
            Map.entry("idle", "Drag to move  \u00B7  Right-click for settings"),
            Map.entry("selected_many", "%s selected"),
            Map.entry("free_move", "Alt: no snapping"),
            Map.entry("shortcuts.title", "Shortcuts"),
            Map.entry("shortcuts.list", String.join("\n",
                    "Drag|Move, snaps to edges",
                    "Alt+drag|Move freely",
                    "Corner|Scale",
                    "Arrows|Nudge (Shift: 10)",
                    "+ / -|Scale",
                    "H|Hide or show",
                    "L|Lock",
                    "R|Reset (Shift: all)",
                    "E|This island only",
                    "P|Preview other screens",
                    "Ctrl+Z / Y|Undo / redo",
                    "Ctrl+A|Select all",
                    "Ctrl+C / V|Copy / paste layout",
                    "Right-click|Settings"))
    );

    private final TextMeasurer measurer;
    private Function<String, String> text = ENGLISH::get;
    private final List<Button> buttons = new ArrayList<>();
    private Rect bar = Rect.EMPTY;
    private Rect line = Rect.EMPTY;
    private boolean atBottom;

    public EditorChrome(TextMeasurer measurer) {
        this.measurer = Objects.requireNonNull(measurer);
    }

    /** Sets where labels come from: a key ({@link #ENGLISH} lists them) to its text, or null. */
    public void setText(Function<String, String> value) {
        text = key -> {
            String t = value.apply(key);
            return t != null ? t : ENGLISH.get(key);
        };
    }

    public List<Button> buttons() {
        return List.copyOf(buttons);
    }

    public Rect bar() {
        return bar;
    }

    public boolean atBottom() {
        return atBottom;
    }

    /** The action under a point (real GUI pixels), if it is an enabled button. */
    public Action hit(float x, float y) {
        for (Button b : buttons) {
            if (b.enabled() && b.rect().contains(x, y)) {
                return b.action();
            }
        }
        return null;
    }

    /** True when the point is on any chrome, so the canvas must not take the click. */
    public boolean covers(float x, float y) {
        return bar.contains(x, y) || line.contains(x, y);
    }

    /**
     * Lays out and draws the chrome.
     *
     * @param width the screen width in GUI pixels
     * @param height the screen height in GUI pixels
     * @param pointerX the pointer in GUI pixels, for hover
     * @param showShortcuts whether the shortcuts card is open
     * @param toast a short message to show, or empty
     * @param toastOpacity 0..1, for fading the toast out
     */
    public void paint(HudEditor editor, Theme theme, DrawList out, float width, float height, float pointerX,
                      float pointerY, boolean showShortcuts, String toast, float toastOpacity) {
        buttons.clear();
        String scope = editor.scope() == null ? t("scope.everywhere")
                : String.format(Locale.ROOT, t("scope.context"), shortContext(editor.scope()));
        String screen = editor.preview() == null ? t("screen.native") : editor.preview().name();
        List<Button> top = List.of(
                button(Action.SCOPE, scope, false, true, editor.editingElsewhere()),
                button(Action.PREVIEW, screen, false, true, editor.preview() != null),
                button(Action.UNDO, t("undo"), false, editor.history().canUndo(), false),
                button(Action.REDO, t("redo"), false, editor.history().canRedo(), false),
                button(Action.SHORTCUTS, t("shortcuts"), false, true, showShortcuts),
                button(Action.DONE, t("done"), true, true, false));
        float barWidth = BUTTON_PAD / 2 * 2;
        for (Button b : top) {
            barWidth += b.rect().width() + GAP;
        }
        barWidth += 2 * GAP; // dividers
        float barX = Math.round((width - barWidth) / 2);

        // Contextual line content.
        List<Button> context = new ArrayList<>();
        String message;
        boolean muted;
        if (editor.dragging()) {
            Rect r = selectionBounds(editor);
            message = r == null ? "" : String.format(Locale.ROOT, "X %d   Y %d", Math.round(r.x()), Math.round(r.y()));
            muted = false;
        } else if (editor.selection().isEmpty()) {
            message = t("idle");
            muted = true;
        } else {
            if (editor.selection().size() == 1) {
                Id only = editor.selection().iterator().next();
                message = editor.catalog().name(only) + "  "
                        + Math.round(editor.entry(only).placement().scale() * 100) + "%";
            } else {
                message = String.format(Locale.ROOT, t("selected_many"), editor.selection().size());
            }
            muted = false;
            boolean allHidden = editor.selection().stream().allMatch(id -> editor.entry(id).hidden());
            boolean allLocked = editor.selection().stream().allMatch(id -> editor.entry(id).locked());
            context.add(button(Action.HIDE, t(allHidden ? "show" : "hide"), false, true, allHidden));
            context.add(button(Action.LOCK, t(allLocked ? "unlock" : "lock"), false, true, allLocked));
            context.add(button(Action.RESET, t("reset"), false, true, false));
        }
        String hint = editor.dragging() ? t("free_move") : "";
        float lineWidth = measurer.width(message, false) + 2 * BUTTON_PAD;
        if (!hint.isEmpty()) {
            lineWidth += 8 + measurer.width(hint, false);
        }
        for (Button b : context) {
            lineWidth += GAP + b.rect().width();
        }
        float lineX = Math.round((width - lineWidth) / 2);

        // Top, unless the widget being worked on is under the chrome.
        float total = BAR_HEIGHT + 4 + LINE_HEIGHT;
        Rect topZone = new Rect(Math.min(barX, lineX), EDGE, Math.max(barWidth, lineWidth), total);
        Rect work = selectionBounds(editor);
        atBottom = work != null && work.intersects(topZone) && height > total + BOTTOM_RESERVE + 2 * EDGE + 40;
        float barY = atBottom ? height - BOTTOM_RESERVE - total - EDGE : EDGE;
        float lineY = atBottom ? barY + BAR_HEIGHT + 4 : barY + BAR_HEIGHT + 4;

        // The bar.
        bar = new Rect(barX, barY, barWidth, BAR_HEIGHT);
        panel(bar, theme, out);
        float x = barX + BUTTON_PAD / 2;
        float by = barY + (BAR_HEIGHT - BUTTON_HEIGHT) / 2;
        for (int i = 0; i < top.size(); i++) {
            Button b = top.get(i);
            if (b.action() == Action.UNDO || b.action() == Action.SHORTCUTS) {
                out.fillRect(x, barY + 4, 1, BAR_HEIGHT - 8, 0, theme.color(ThemeTokens.BORDER));
                x += 1 + GAP;
            }
            Button placed = place(b, x, by);
            drawButton(placed, theme, out, pointerX, pointerY);
            buttons.add(placed);
            x += b.rect().width() + GAP;
        }

        // The contextual line.
        line = new Rect(lineX, lineY, lineWidth, LINE_HEIGHT);
        panel(line, theme, out);
        float tx = lineX + BUTTON_PAD;
        float ty = lineY + (LINE_HEIGHT - measurer.lineHeight()) / 2 + 1;
        out.text(message, tx, ty, 1, theme.color(muted ? ThemeTokens.TEXT_MUTED : ThemeTokens.TEXT), false,
                TextShadow.NONE);
        tx += measurer.width(message, false);
        if (!hint.isEmpty()) {
            tx += 8;
            out.text(hint, tx, ty, 1, theme.color(ThemeTokens.TEXT_MUTED), false, TextShadow.NONE);
            tx += measurer.width(hint, false);
        }
        tx += BUTTON_PAD - GAP;
        for (Button b : context) {
            Button placed = place(b, tx + GAP, lineY + 1);
            Button small = new Button(placed.action(), new Rect(placed.rect().x(), lineY + 1,
                    placed.rect().width(), LINE_HEIGHT - 2), placed.label(), false, true, placed.active());
            drawButton(small, theme, out, pointerX, pointerY);
            buttons.add(small);
            tx += GAP + b.rect().width();
        }

        if (!toast.isEmpty() && toastOpacity > 0) {
            float w = measurer.width(toast, false) + 2 * BUTTON_PAD;
            float y = atBottom ? lineY - LINE_HEIGHT - 4 - BAR_HEIGHT - 4 : lineY + LINE_HEIGHT + 4;
            int bg = fade(theme.color(ThemeTokens.SUCCESS_SOFT), toastOpacity);
            float tox = Math.round((width - w) / 2);
            out.fillRect(tox, y, w, LINE_HEIGHT, theme.number(ThemeTokens.RADIUS, 0), bg);
            out.text(toast, tox + BUTTON_PAD, y + (LINE_HEIGHT - measurer.lineHeight()) / 2 + 1, 1,
                    fade(theme.color(ThemeTokens.SUCCESS), toastOpacity), false, TextShadow.NONE);
        }

        if (showShortcuts) {
            shortcuts(theme, out, width, height);
        }
    }

    private void shortcuts(Theme theme, DrawList out, float width, float height) {
        String[] rows = t("shortcuts.list").split("\n");
        float keyWidth = 0;
        float actionWidth = 0;
        for (String row : rows) {
            String[] parts = row.split("\\|", 2);
            keyWidth = Math.max(keyWidth, measurer.width(parts[0], false));
            actionWidth = Math.max(actionWidth, measurer.width(parts.length > 1 ? parts[1] : "", false));
        }
        float rowHeight = measurer.lineHeight() + 4;
        float pad = 10;
        float w = pad * 2 + keyWidth + 8 + 12 + actionWidth;
        float h = pad * 2 + measurer.lineHeight() + 8 + rows.length * rowHeight;
        float x = Math.round((width - w) / 2);
        float y = Math.round(Math.max(EDGE + BAR_HEIGHT + 6, (height - h) / 2));
        Rect card = new Rect(x, y, w, h);
        float radius = theme.number(ThemeTokens.RADIUS_LARGE, 0);
        ElementLayout.shadow(x, y, w, h, radius, theme.color(ThemeTokens.SHADOW), out);
        out.fillRect(x, y, w, h, radius, opaque(theme.color(ThemeTokens.SURFACE)));
        out.strokeRect(x, y, w, h, 1, radius, theme.color(ThemeTokens.BORDER));
        out.text(t("shortcuts.title"), x + pad, y + pad, 1, theme.color(ThemeTokens.ACCENT_TEXT), false, TextShadow.NONE);
        float ry = y + pad + measurer.lineHeight() + 8;
        for (String row : rows) {
            String[] parts = row.split("\\|", 2);
            float kw = measurer.width(parts[0], false);
            float kx = x + pad + keyWidth + 8 - kw;
            out.fillRect(kx - 4, ry - 2, kw + 8, measurer.lineHeight() + 2, theme.number(ThemeTokens.RADIUS_SMALL, 0),
                    theme.color(ThemeTokens.SURFACE_RAISED));
            out.text(parts[0], kx, ry, 1, theme.color(ThemeTokens.TEXT), false, TextShadow.NONE);
            out.text(parts.length > 1 ? parts[1] : "", x + pad + keyWidth + 8 + 12, ry, 1,
                    theme.color(ThemeTokens.TEXT_SECONDARY), false, TextShadow.NONE);
            ry += rowHeight;
        }
        line = line.union(card);
    }

    private Button button(Action action, String label, boolean primary, boolean enabled, boolean active) {
        float w = measurer.width(label, false) + 2 * BUTTON_PAD;
        return new Button(action, new Rect(0, 0, Math.max(w, BUTTON_HEIGHT), BUTTON_HEIGHT), label, primary, enabled, active);
    }

    private static Button place(Button b, float x, float y) {
        return new Button(b.action(), new Rect(x, y, b.rect().width(), b.rect().height()), b.label(), b.primary(),
                b.enabled(), b.active());
    }

    private void drawButton(Button b, Theme theme, DrawList out, float px, float py) {
        Rect r = b.rect();
        boolean hover = b.enabled() && r.contains(px, py);
        float radius = theme.number(ThemeTokens.RADIUS_SMALL, 0) + 1;
        int fg;
        if (b.primary()) {
            out.fillRect(r.x(), r.y(), r.width(), r.height(), radius,
                    hover ? theme.color(ThemeTokens.ACCENT_HOVER) : theme.color(ThemeTokens.ACCENT));
            fg = theme.color(ThemeTokens.TEXT_ON_ACCENT);
        } else {
            boolean warn = b.active() && b.action() == Action.SCOPE;
            if (b.active()) {
                out.fillRect(r.x(), r.y(), r.width(), r.height(), radius,
                        theme.color(warn ? ThemeTokens.WARNING_SOFT : ThemeTokens.ACCENT_SOFT));
            } else if (hover) {
                out.fillRect(r.x(), r.y(), r.width(), r.height(), radius, theme.color(ThemeTokens.SURFACE_HOVER));
            }
            fg = !b.enabled() ? fade(theme.color(ThemeTokens.TEXT_MUTED), 0.5f)
                    : b.active() ? theme.color(warn ? ThemeTokens.WARNING : ThemeTokens.ACCENT_TEXT)
                    : theme.color(hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
        }
        float tw = measurer.width(b.label(), false);
        out.text(b.label(), r.x() + (r.width() - tw) / 2, r.y() + (r.height() - measurer.lineHeight()) / 2 + 1, 1, fg,
                false, TextShadow.NONE);
    }

    private static void panel(Rect r, Theme theme, DrawList out) {
        float radius = theme.number(ThemeTokens.RADIUS_LARGE, 0);
        ElementLayout.shadow(r.x(), r.y(), r.width(), r.height(), radius, theme.color(ThemeTokens.SHADOW), out);
        out.fillRect(r.x(), r.y(), r.width(), r.height(), radius, opaque(theme.color(ThemeTokens.SURFACE)));
        out.strokeRect(r.x(), r.y(), r.width(), r.height(), 1, radius, theme.color(ThemeTokens.BORDER));
    }

    /** Chrome never shows the world through it: controls must read the same everywhere. */
    private static int opaque(int argb) {
        return argb | 0xFF000000;
    }

    private static int fade(int argb, float opacity) {
        return Math.round((argb >>> 24) * Math.max(0, Math.min(1, opacity))) << 24 | argb & 0x00FFFFFF;
    }

    /** The union of the selected widgets in GUI pixels, or null. */
    private static Rect selectionBounds(HudEditor editor) {
        Rect union = null;
        Map<Id, Rect> rects = editor.rects();
        float view = editor.viewScale() * editor.space().factor();
        for (Id id : editor.selection()) {
            Rect r = rects.get(id);
            if (r == null) {
                continue;
            }
            Rect gui = new Rect(editor.viewOffsetX() + r.x() * view, editor.viewOffsetY() + r.y() * view,
                    r.width() * view, r.height() * view);
            union = union == null ? gui : union.union(gui);
        }
        return union;
    }

    /** "island.garden" shows as "Garden". */
    public static String shortContext(Id context) {
        String v = context.value();
        int dot = v.lastIndexOf('.');
        String last = dot >= 0 ? v.substring(dot + 1) : v;
        String spaced = last.replace('_', ' ');
        return spaced.isEmpty() ? v : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private String t(String key) {
        String value = text.apply(key);
        return value != null ? value : key;
    }
}
