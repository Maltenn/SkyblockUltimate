package io.github.maltenn.skyblockultimate.core.hud.editor;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.hud.PlacementResolver;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * The HUD editor's controls, drawn over the canvas (design-language.md section 9.13, the
 * hud-editor mock):
 * <ul>
 *   <li>one compact <b>strip</b>, 24 tall with a 2 px inset, centred at the top, in groups split
 *       by hairlines, each control an icon and a word (round 6): Undo, Redo | the scope chip ("Garden
 *       only", only while editing one island) | Keys, Done;</li>
 *   <li>a <b>selection bar</b> 4 px under the selected card after a drop (never while dragging):
 *       scale {@code - 100% +}, when shown, lock and hide, icons that name themselves in a small
 *       label on hover;</li>
 *   <li>the <b>widget drawer</b> (round 5): a full-height panel that slides in from the left edge,
 *       a toggle per card. Its tab stays on its right edge, so when the drawer is away the tab
 *       waits at the screen's left edge; a click on the tab (or Tab) slides it in or out;</li>
 *   <li>the shortcut sheet on demand ({@code ?} or F1) and a one-line notice.</li>
 * </ul>
 * No permanent legend and no hint line: every action is one click away and the words appear only
 * where they apply. The strip moves to the bottom before a drag that would cover it and stays put
 * during the drag. Pure layout and drawing in real GUI pixels; the screen routes clicks through
 * {@link #buttonAt}.
 */
public final class EditorChrome {
    /** What a click on the chrome asks for. The screen carries it out. */
    public enum Action {
        WIDGETS, UNDO, REDO, SCOPE, SHORTCUTS, DONE, SCALE_DOWN, SCALE_UP, SHOW, LOCK, HIDE,
        GROUP, SELECT_WIDGET, WIDGET
    }

    /**
     * A clickable control and where it was drawn.
     *
     * @param target the card to select or toggle, else {@code null}
     */
    public record Button(Action action, Rect rect, String label, boolean primary, boolean enabled, boolean active,
                         Id target) {
    }

    static final float STRIP_HEIGHT = 24;
    static final float INSET = 2;
    static final float CONTROL = 20;
    static final float PAD = 6;
    /** Air on each side of a group divider. */
    static final float DIVIDER_AIR = 2;
    static final float DIVIDER_HEIGHT = 10;
    /** Distance of the strip from the screen edge (hud_margin). */
    static final float EDGE = 8;
    /** Space under (or over) the selected card's ring for the selection bar. */
    static final float BAR_GAP = 4;
    static final float RING = 2;
    static final float LIST_WIDTH = 144;
    /** The drawer's tab: on the drawer's right edge, at the screen's left edge while it is away. */
    static final float TAB_WIDTH = 14;
    static final float TAB_HEIGHT = 40;
    private static final float TITLE_HEIGHT = 12;
    private static final float INDENT = 6;
    private static final float TOGGLE_ZONE = 24;
    /** Room for the "Auto" / "Pinned" mark before a row's switch (round 4). */
    private static final float MODE_SPACE = 28;
    private static final float NAME_SPACE = PAD + INDENT + TOGGLE_ZONE + 4 + MODE_SPACE;
    static final float ROW = 16;
    static final float NOTICE_HEIGHT = 17;
    /** Space kept free at the bottom for the hotbar and hearts when the strip moves down. */
    static final float BOTTOM_RESERVE = 44;

    /** English defaults for every label; the platform swaps in translations by key. */
    public static final Map<String, String> ENGLISH = Map.ofEntries(
            Map.entry("widgets", "Widgets"),
            Map.entry("widget_pinned", "Pinned"),
            Map.entry("widget_auto", "Auto"),
            Map.entry("area.everyday", "Everyday"),
            Map.entry("area.garden", "Garden"),
            Map.entry("area.mining", "Mining"),
            Map.entry("area.combat", "Combat"),
            Map.entry("area.fishing", "Fishing"),
            Map.entry("area.dungeons", "Dungeons"),
            Map.entry("area.items", "Items"),
            Map.entry("area.sbu", "Alerts"),
            Map.entry("undo", "Undo"),
            Map.entry("redo", "Redo"),
            Map.entry("shortcuts", "Shortcuts"),
            Map.entry("keys", "Keys"),
            Map.entry("scope_only", "%s only"),
            Map.entry("scope_hint", "Click: edit everywhere"),
            Map.entry("done", "Done"),
            Map.entry("scale_down", "Smaller"),
            Map.entry("scale_up", "Larger"),
            Map.entry("hide", "Hide"),
            Map.entry("show", "Show"),
            Map.entry("lock", "Lock"),
            Map.entry("show_always", "Always shown"),
            Map.entry("show_active", "Shown when active"),
            Map.entry("unlock", "Unlock"),
            Map.entry("everywhere", "Edit everywhere"),
            Map.entry("shortcuts.title", "Shortcuts"),
            Map.entry("shortcuts.list", String.join("\n",
                    "Drag|Move, snaps to edges",
                    "Alt+drag|Move freely",
                    "Corner|Scale",
                    "Arrows|Nudge (Shift: 4)",
                    "+ / -|Scale",
                    "H|Hide or show",
                    "L|Lock",
                    "R|Reset (Shift: all)",
                    "E|This island only",
                    "P|Preview other screens",
                    "Ctrl+Z / Y|Undo / redo",
                    "Ctrl+A|Select all",
                    "Ctrl+C / V|Copy / paste layout",
                    "Right-click|Settings",
                    "Tab|Widgets",
                    "F1|This sheet"))
    );

    private final TextMeasurer measurer;
    private Function<String, String> text = ENGLISH::get;
    private final List<Button> buttons = new ArrayList<>();
    private final List<Rect> surfaces = new ArrayList<>();
    /** For each button, the index of the surface it sits on. */
    private final List<Integer> owner = new ArrayList<>();
    private Rect strip = Rect.EMPTY;
    private Rect selectionBar = Rect.EMPTY;
    private boolean atBottom;
    private boolean widgetList;
    private final Map<String, Boolean> collapsed = new HashMap<>();
    /** First row of the widget list shown, when the list is taller than the screen. */
    private int listFirst;
    private Rect list = Rect.EMPTY;
    private int listRows;
    /** How far the drawer is in, 0 (away) to 1 (in), eased by the screen. */
    private float slide;
    /** 0..1: the tab's breathing glow while the first-open hint shows. */
    private float pulse;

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

    /** The strip at the top (or the bottom). */
    public Rect bar() {
        return strip;
    }

    /** The selection bar under the selected card, or {@link Rect#EMPTY} when none shows. */
    public Rect selectionBar() {
        return selectionBar;
    }

    public boolean atBottom() {
        return atBottom;
    }

    public boolean widgetListOpen() {
        return widgetList;
    }

    /** Opens or closes the drawer; the screen animates {@link #setSlide} towards it. */
    public void setWidgetListOpen(boolean value) {
        widgetList = value;
        slide = value ? 1 : 0;
    }

    /**
     * How far the drawer has slid in: 0 away, 1 in (already eased). {@link #setWidgetListOpen}
     * jumps it to its end; a screen that animates sets it before each paint.
     */
    public void setSlide(float value) {
        slide = Math.max(0, Math.min(1, value));
    }

    public float slide() {
        return slide;
    }

    /** Makes the drawer's tab glow, 0 (still) to 1 (brightest), to point a new player at it. */
    public void setTabPulse(float value) {
        pulse = Math.max(0, Math.min(1, value));
    }

    /**
     * Scrolls the widget list when the point (real GUI pixels) is over it.
     *
     * @param rows rows to move, positive towards the end
     * @return true when the list took the scroll (also at its ends), so nothing else does
     */
    public boolean scrollList(float x, float y, int rows, int total) {
        if (!widgetList || slide <= 0 || !list.contains(x, y)) {
            return false;
        }
        listFirst = Math.max(0, Math.min(total - listRows, listFirst + rows));
        return true;
    }

    /** The enabled control under a point (real GUI pixels), or null. */
    public Button buttonAt(float x, float y) {
        // Only the frontmost surface under the point takes the click: a row of the widget list
        // never reaches a button of the selection bar drawn under it.
        int front = -1;
        for (int i = surfaces.size() - 1; i >= 0; i--) {
            if (surfaces.get(i).contains(x, y)) {
                front = i;
                break;
            }
        }
        for (int i = buttons.size() - 1; i >= 0; i--) {
            Button b = buttons.get(i);
            if (b.enabled() && b.rect().contains(x, y) && (front < 0 || owner.get(i) == front)) {
                return b;
            }
        }
        return null;
    }

    /** The action under a point (real GUI pixels), if it is an enabled control. */
    public Action hit(float x, float y) {
        Button b = buttonAt(x, y);
        return b == null ? null : b.action();
    }

    /** True when the point is on any chrome surface, so the canvas must not take the click. */
    public boolean covers(float x, float y) {
        for (Rect r : surfaces) {
            if (r.contains(x, y)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Lays out and draws the chrome.
     *
     * @param width the screen width in GUI pixels
     * @param height the screen height in GUI pixels
     * @param pointerX the pointer in GUI pixels, for hover
     * @param showShortcuts whether the shortcut sheet is open
     * @param notice a short message to show, or empty
     * @param noticeOpacity 0..1, for fading the notice out
     */
    public void paint(HudEditor editor, Theme theme, DrawList out, float width, float height, float pointerX,
                      float pointerY, boolean showShortcuts, String notice, float noticeOpacity) {
        buttons.clear();
        owner.clear();
        surfaces.clear();
        selectionBar = Rect.EMPTY;
        Rect work = selectionBounds(editor);

        // ---- The strip (round 6, Marc: "unclear what the top buttons do"): every control says
        // what it does in a word next to its icon; the coordinates left it (the card's tag shows
        // them while dragging). Undo, Redo | the scope chip, only when editing one island | Keys, Done.
        String doneLabel = t("done");
        String scope = editor.scope() == null ? "" : t("scope_only").replace("%s", shortContext(editor.scope()));
        float undoW = labelledWidth(t("undo"));
        float redoW = labelledWidth(t("redo"));
        float keysW = labelledWidth(t("keys"));
        float doneW = Math.max(CONTROL + 16, measurer.width(doneLabel, TextStyle.MEDIUM) + 2 * PAD + 4);
        float chipW = scope.isEmpty() ? 0 : measurer.width(scope, TextStyle.CHIP) + 2 * PAD + 4;
        boolean third = chipW > 0;
        float divider = 2 * DIVIDER_AIR + 1;
        float stripW = 2 * INSET + undoW + redoW + (third ? divider + chipW : 0) + divider + keysW + doneW;
        float stripX = Math.round((width - stripW) / 2);
        Rect topZone = new Rect(stripX, EDGE, stripW, STRIP_HEIGHT + 2 * RING);
        float bottomY = height - BOTTOM_RESERVE - STRIP_HEIGHT - EDGE;
        Rect bottomZone = new Rect(stripX, bottomY - RING, stripW, STRIP_HEIGHT + 2 * RING);
        if (!editor.dragging()) {
            // Decided before a drag starts, then kept for the whole drag (section 9.13): never over
            // the selected card, and otherwise where it covers fewer cards (the top when tied).
            boolean room = height > STRIP_HEIGHT + BOTTOM_RESERVE + 2 * EDGE + 40;
            float top = covered(editor, topZone, work);
            float bottom = covered(editor, bottomZone, work);
            atBottom = room && bottom < top;
        }
        float stripY = atBottom ? bottomY : EDGE;
        strip = new Rect(stripX, stripY, stripW, STRIP_HEIGHT);
        surfaces.add(strip);
        float radiusHud = theme.number(ThemeTokens.RADIUS_HUD, theme.number(ThemeTokens.RADIUS, 0));
        Surfaces.floating(out, theme, Surfaces.Kind.RAISED, strip.x(), strip.y(), strip.width(), strip.height(),
                radiusHud, opaque(theme.color(ThemeTokens.SURFACE_RAISED)));

        float x = stripX + INSET;
        float cy = stripY + INSET;
        x = control(out, theme, new Button(Action.UNDO, new Rect(x, cy, undoW, CONTROL), t("undo"), false,
                editor.history().canUndo(), false, null), pointerX, pointerY, Icon.UNDO);
        x = control(out, theme, new Button(Action.REDO, new Rect(x, cy, redoW, CONTROL), t("redo"), false,
                editor.history().canRedo(), false, null), pointerX, pointerY, Icon.REDO);
        if (third) {
            x = divider(out, theme, x, stripY);
            x = chip(out, theme, new Button(Action.SCOPE, new Rect(x, cy, chipW, CONTROL), scope, false, true, true,
                    null), pointerX, pointerY);
        }
        x = divider(out, theme, x, stripY);
        x = control(out, theme, new Button(Action.SHORTCUTS, new Rect(x, cy, keysW, CONTROL), t("keys"), false,
                true, showShortcuts, null), pointerX, pointerY, Icon.HELP);
        control(out, theme, new Button(Action.DONE, new Rect(x, cy, doneW, CONTROL), doneLabel, true, true, false,
                null), pointerX, pointerY, Icon.NONE);

        // ---- The selection bar: after a drop, under the selected card.
        if (work != null && !editor.dragging()) {
            selectionBar(editor, theme, out, work, width, height, pointerX, pointerY);
        }

        // ---- The widget drawer and its tab, at the left edge.
        drawer(editor, theme, out, height, pointerX, pointerY);

        // ---- A one-line notice under the strip (over it when the strip is at the bottom).
        if (!notice.isEmpty() && noticeOpacity > 0) {
            float w = measurer.width(notice, TextStyle.BODY) + 2 * PAD;
            float nx = Math.round((width - w) / 2);
            float ny = atBottom ? stripY - 4 - NOTICE_HEIGHT : stripY + STRIP_HEIGHT + 4;
            float radius = theme.number(ThemeTokens.RADIUS, 0);
            DrawList notes = new DrawList();
            Surfaces.floating(notes, theme, Surfaces.Kind.RAISED, nx, ny, w, NOTICE_HEIGHT, radius,
                    opaque(theme.color(ThemeTokens.SURFACE_RAISED)));
            notes.text(notice, nx + PAD, textY(ny, NOTICE_HEIGHT, TextStyle.BODY), TextStyle.BODY,
                    theme.color(ThemeTokens.TEXT), TextShadow.NONE);
            out.append(faded(notes, noticeOpacity));
        }

        hoverLabel(theme, out, width, height, pointerX, pointerY);
        if (showShortcuts) {
            shortcuts(theme, out, width, height);
        }
    }

    /** The width of a strip control with an icon and a word: icon, 4 px, word, padding. */
    private float labelledWidth(String label) {
        return Math.round(PAD + Glyphs.SIZE + 4 + measurer.width(label, TextStyle.MEDIUM) + PAD);
    }

    /**
     * A one-word label under the hovered icon-only control (over it when there is no room below),
     * so every button says what it does without a permanent legend (round 6).
     */
    private void hoverLabel(Theme theme, DrawList out, float width, float height, float px, float py) {
        Button hot = null;
        for (int i = buttons.size() - 1; i >= 0; i--) {
            Button b = buttons.get(i);
            if (b.rect().contains(px, py) && ICON_ONLY.contains(b.action())) {
                hot = b;
                break;
            }
        }
        if (hot == null || hot.label() == null || hot.label().isEmpty()) {
            return;
        }
        Rect r = hot.rect();
        float w = measurer.width(hot.label(), TextStyle.CAPTION) + 2 * 5;
        float h = 13;
        float lx = Math.round(Math.max(EDGE, Math.min(width - EDGE - w, r.centerX() - w / 2)));
        float below = r.bottom() + 5;
        float ly = below + h <= height - EDGE && !new Rect(lx, below, w, h).intersects(strip) ? below : r.y() - 5 - h;
        float radius = theme.number(ThemeTokens.RADIUS_SMALL, 0);
        Surfaces.floating(out, theme, Surfaces.Kind.TOOLTIP, lx, Math.round(ly), w, h, radius,
                opaque(theme.color(ThemeTokens.TOOLTIP_BACKGROUND)));
        out.text(hot.label(), lx + 5, textY(Math.round(ly), h, TextStyle.CAPTION), TextStyle.CAPTION,
                theme.color(ThemeTokens.TEXT), TextShadow.NONE);
    }

    /** Controls drawn as an icon alone, which get a {@link #hoverLabel}. */
    private static final java.util.Set<Action> ICON_ONLY = java.util.EnumSet.of(Action.SCALE_DOWN, Action.SCALE_UP,
            Action.SHOW, Action.LOCK, Action.HIDE, Action.WIDGETS);

    private void selectionBar(HudEditor editor, Theme theme, DrawList out, Rect work, float width, float height,
                              float px, float py) {
        List<Id> selected = List.copyOf(editor.selection());
        boolean allLocked = selected.stream().allMatch(id -> editor.entry(id).locked());
        boolean allHidden = selected.stream().allMatch(id -> editor.entry(id).hidden());
        String pct = selected.size() == 1
                ? Math.round(editor.entry(selected.getFirst()).placement().scale() * 100) + "%" : "";
        float pctW = Math.max(measurer.width("100%", TextStyle.MEDIUM), measurer.width(pct, TextStyle.MEDIUM)) + 2 * 4;
        float divider = 2 * DIVIDER_AIR + 1;
        boolean allAlways = selected.stream().allMatch(id -> editor.show(id) == Show.ALWAYS);
        float w = CONTROL + pctW + CONTROL + divider + 3 * CONTROL;
        float h = CONTROL;
        float bx = Math.max(EDGE, Math.min(work.x(), width - w - EDGE));
        float below = work.bottom() + BAR_GAP;
        float above = work.y() - BAR_GAP - h;
        boolean belowFits = below + h <= height - EDGE;
        boolean aboveFits = above >= EDGE && !new Rect(bx, above, w, h).intersects(strip);
        // Below the card unless that covers another card and above is clear of cards (and room).
        float by = !belowFits || aboveFits
                && covered(editor, new Rect(bx, above, w, h), null) < covered(editor, new Rect(bx, below, w, h), null)
                ? above : below;
        Rect bar = new Rect(Math.round(bx), Math.round(by), w, h);
        if (bar.intersects(strip)) {
            return; // never on top of the strip; the keys still work
        }
        selectionBar = bar;
        surfaces.add(bar);
        float radiusHud = theme.number(ThemeTokens.RADIUS_HUD, theme.number(ThemeTokens.RADIUS, 0));
        Surfaces.floating(out, theme, Surfaces.Kind.RAISED, bar.x(), bar.y(), bar.width(), bar.height(), radiusHud,
                opaque(theme.color(ThemeTokens.SURFACE_RAISED)));
        float x = bar.x();
        x = control(out, theme, new Button(Action.SCALE_DOWN, new Rect(x, bar.y(), CONTROL, CONTROL),
                t("scale_down"), false, !allLocked, false, null), px, py, Icon.MINUS);
        if (!pct.isEmpty()) {
            float tw = measurer.width(pct, TextStyle.MEDIUM);
            out.text(pct, x + (pctW - tw) / 2, textY(bar.y(), CONTROL, TextStyle.MEDIUM), TextStyle.MEDIUM,
                    theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        }
        x += pctW;
        x = control(out, theme, new Button(Action.SCALE_UP, new Rect(x, bar.y(), CONTROL, CONTROL),
                t("scale_up"), false, !allLocked, false, null), px, py, Icon.PLUS);
        x = divider(out, theme, x, bar.y() - INSET);
        x = control(out, theme, new Button(Action.SHOW, new Rect(x, bar.y(), CONTROL, CONTROL),
                t(allAlways ? "show_always" : "show_active"), false, true, allAlways, null), px, py, Icon.SHOW);
        x = control(out, theme, new Button(Action.LOCK, new Rect(x, bar.y(), CONTROL, CONTROL),
                t(allLocked ? "unlock" : "lock"), false, true, allLocked, null), px, py, Icon.LOCK);
        control(out, theme, new Button(Action.HIDE, new Rect(x, bar.y(), CONTROL, CONTROL),
                t(allHidden ? "show" : "hide"), false, true, allHidden, null), px, py, Icon.EYE);
    }

    public void toggleGroup(String area) {
        collapsed.put(area, !groupCollapsed(area));
    }

    public boolean groupCollapsed(String area) {
        return collapsed.getOrDefault(area, true);
    }

    private record Group(String area, List<Id> ids, boolean live, boolean folded, int shown) {
        int rows() {
            return folded ? 1 : 1 + ids.size();
        }
    }

    private List<Group> groups(HudEditor editor) {
        Map<String, List<Id>> areas = new LinkedHashMap<>();
        for (Id id : editor.widgets()) {
            String value = id.value();
            int dot = value.indexOf('.');
            String area = dot < 0 ? value : value.substring(0, dot);
            areas.computeIfAbsent(area, key -> new ArrayList<>()).add(id);
        }
        List<Group> groups = new ArrayList<>();
        areas.forEach((area, ids) -> {
            boolean live = ids.stream().anyMatch(editor.catalog()::live);
            Boolean folded = collapsed.get(area);
            if (folded == null) {
                folded = !live && ids.stream().noneMatch(editor.selection()::contains);
                if (widgetList) {
                    collapsed.put(area, folded);
                }
            }
            int shown = (int) ids.stream().filter(id -> !editor.entry(id).hidden()).count();
            groups.add(new Group(area, ids, live, folded, shown));
        });
        // Stable sort preserves the first catalog occurrence even if a later card is the live one.
        groups.sort(Comparator.comparing(Group::live).reversed());
        return groups;
    }

    /** All scrollable rows, including headers and excluding folded cards and the fixed title. */
    public int listRowCount(HudEditor editor) {
        return groups(editor).stream().mapToInt(Group::rows).sum();
    }

    /**
     * The drawer (round 5, Marc: "the bar on the left slides onto the screen"): full height at the
     * left edge, slid in by {@link #slide}, with its tab on its right edge. While it is away only
     * the tab shows, at the screen's left edge, vertically centred so it clears the top-left cards.
     */
    private void drawer(HudEditor editor, Theme theme, DrawList out, float height, float px, float py) {
        List<Group> groups = groups(editor);
        List<Id> ids = editor.widgets();
        boolean wide = ids.stream().anyMatch(id ->
                measurer.width(editor.catalog().name(id), TextStyle.BODY) > LIST_WIDTH - NAME_SPACE);
        float w = wide ? 160 : LIST_WIDTH;
        // Under the strip only where the strip would overlap it.
        boolean meetsStrip = strip.x() < EDGE + w + TAB_WIDTH + 4;
        float top = meetsStrip && !atBottom ? strip.bottom() + 4 : EDGE;
        float bottom = meetsStrip && atBottom ? strip.y() - 4 : height - EDGE;
        float eased = slide;
        float x = Math.round(EDGE - (w + EDGE) * (1 - eased));
        // Round 7: the drawer ends a pad under its last whole row, no strip of empty panel below.
        float head = 4 + TITLE_HEIGHT + 4;
        int fit = Math.max(1, (int) Math.floor((bottom - top - head - 4) / ROW));
        list = new Rect(x, top, w, Math.max(40, Math.min(bottom - top, head + fit * ROW + 4)));

        // The tab first: the drawer's own shadow falls over its root.
        float tabX = eased <= 0 ? 0 : list.right();
        float tabY = Math.round(list.centerY() - TAB_HEIGHT / 2);
        tab(out, theme, tabX, tabY, px, py);

        if (eased <= 0) {
            return;
        }
        float pad = 4;
        // Round 7: the "Widgets" title and the shown / total count are back (round 6 went too far:
        // the drawer needs to say what it lists).
        float start = top + pad + TITLE_HEIGHT + 4;
        int total = groups.stream().mapToInt(Group::rows).sum();
        int shown = groups.stream().mapToInt(Group::shown).sum();
        listRows = Math.min(total, Math.max(1, (int) Math.floor((list.bottom() - start - pad) / ROW)));
        listFirst = Math.max(0, Math.min(total - listRows, listFirst));
        surfaces.add(list);
        float radius = theme.number(ThemeTokens.RADIUS_LARGE, 0);
        Surfaces.floating(out, theme, Surfaces.Kind.SURFACE, list.x(), top, list.width(), list.height(),
                radius, opaque(theme.color(ThemeTokens.SURFACE)));
        Surfaces.signatureHighlight(out, theme, list.x(), top, list.width(), radius);
        Rect title = new Rect(list.x(), top + pad, list.width(), TITLE_HEIGHT);
        float right = count(out, theme, title, shown, ids.size());
        out.text(fit(t("widgets"), right - title.x() - 2 * PAD, TextStyle.MEDIUM), title.x() + PAD,
                textY(title.y(), TITLE_HEIGHT, TextStyle.MEDIUM), TextStyle.MEDIUM,
                theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        // A hairline under the title, so the list reads as the drawer's body.
        out.fillRect(list.x() + PAD, title.bottom() + 1, list.width() - 2 * PAD, 1, 0,
                theme.color(ThemeTokens.STRIP_DIVIDER));
        boolean live = widgetList && eased >= 1;

        int index = -listFirst;
        for (Group group : groups) {
            if (index >= listRows) {
                break;
            }
            if (index >= 0) {
                Rect row = new Rect(list.x(), start + index * ROW, list.width(), ROW);
                groupHeader(out, theme, row, group, live && row.contains(px, py), live);
            }
            index++;
            if (!group.folded()) {
                for (Id id : group.ids()) {
                    if (index >= 0 && index < listRows) {
                        Rect row = new Rect(list.x(), start + index * ROW, list.width(), ROW);
                        widgetRow(out, theme, row, editor, id, live && row.contains(px, py), live);
                    }
                    index++;
                }
            }
        }
        if (listRows < total) {
            float trackH = listRows * ROW;
            float thumbH = Math.max(8, trackH * listRows / total);
            float thumbY = start + (trackH - thumbH) * listFirst / (total - listRows);
            out.fillRect(list.right() - 3, thumbY, 2, thumbH, 1, theme.color(ThemeTokens.TEXT_DISABLED));
        }
    }

    /**
     * The drawer's tab: a raised lip 14 x 40 with rounded outer corners, a list glyph and a chevron
     * that points where the drawer will go. Hover lights it like any control.
     */
    private void tab(DrawList out, Theme theme, float x, float y, float px, float py) {
        Rect hit = new Rect(x, y, TAB_WIDTH, TAB_HEIGHT);
        boolean hover = hit.contains(px, py);
        float radius = theme.number(ThemeTokens.RADIUS_LARGE, theme.number(ThemeTokens.RADIUS, 0));
        // Drawn from under the drawer (or past the screen edge), so only the outer corners round.
        Rect lip = new Rect(x - radius - 2, y, TAB_WIDTH + radius + 2, TAB_HEIGHT);
        if (hover) {
            glow(out, theme, lip, radius);
        }
        if (pulse > 0) {
            out.shadow(lip.x(), lip.y(), lip.width(), lip.height(), radius, 8,
                    0, withAlpha(theme.color(ThemeTokens.ACCENT), 0.2f + 0.5f * pulse));
        }
        Surfaces.floating(out, theme, Surfaces.Kind.RAISED, lip.x(), lip.y(), lip.width(), lip.height(), radius,
                opaque(theme.color(hover ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED)));
        int accent = theme.color(ThemeTokens.ACCENT);
        // The accent edge on the outer side: the tab belongs to the drawer's family.
        out.fillRect(x + TAB_WIDTH - 2, y + 6, 1, TAB_HEIGHT - 12, 0, withAlpha(accent, hover ? 0.9f : 0.55f));
        int fg = theme.color(widgetList || hover ? ThemeTokens.ACCENT_TEXT : ThemeTokens.TEXT_SECONDARY);
        float cx = x + (TAB_WIDTH - 2) / 2f;
        // Three stacked cards (the widgets), 7 wide.
        for (int i = 0; i < 3; i++) {
            out.fillRect(Math.round(cx - 3.5f), y + 9 + i * 3, 7, 2, 0.5f, i == 0 ? fg : withAlpha(fg, 0.6f));
        }
        // The chevron: right while away (slide in), left while in.
        float cy = y + TAB_HEIGHT - 13;
        for (int i = -3; i <= 3; i++) {
            float dx = widgetList ? Math.abs(i) - 1.5f : 1.5f - Math.abs(i);
            out.fillRect(Math.round(cx + dx - 0.5f), cy + i, 1, 1, 0, fg);
        }
        surfaces.add(hit);
        add(new Button(Action.WIDGETS, hit, t("widgets"), false, true, widgetList, null));
    }

    private float count(DrawList out, Theme theme, Rect row, int shown, int total) {
        String value = shown + "/" + total;
        float x = row.right() - PAD - measurer.width(value, TextStyle.BODY);
        out.text(value, x, textY(row.y(), row.height(), TextStyle.BODY), TextStyle.BODY,
                theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        return x;
    }

    private void groupHeader(DrawList out, Theme theme, Rect row, Group group, boolean hover, boolean clickable) {
        rowFill(out, theme, row, hover, false);
        int color = theme.color(ThemeTokens.TEXT_SECONDARY);
        float right = group.folded() ? count(out, theme, row, group.shown(), group.ids().size()) - 4
                : row.right() - PAD;
        // Two one-pixel diagonals meeting at the tip.
        for (int i = -2; i <= 2; i++) {
            float x = group.folded() ? right - 1 - Math.abs(i) : right - 3 + i;
            float y = group.folded() ? row.centerY() + i : row.centerY() + 1 - Math.abs(i);
            out.fillRect(x, y, 1, 1, 0, color);
        }
        String key = "area." + group.area();
        String label = t(key);
        if (label.equals(key)) {
            label = capitalized(group.area());
        }
        out.text(fit(label, right - 9 - row.x() - PAD, TextStyle.MEDIUM), row.x() + PAD,
                textY(row.y(), ROW, TextStyle.MEDIUM), TextStyle.MEDIUM, color, TextShadow.NONE);
        if (clickable) {
            add(new Button(Action.GROUP, row, group.area(), false, true, !group.folded(), null));
        }
    }

    private void widgetRow(DrawList out, Theme theme, Rect row, HudEditor editor, Id id, boolean hover,
                           boolean clickable) {
        boolean selected = editor.selection().contains(id);
        boolean shown = !editor.entry(id).hidden();
        rowFill(out, theme, row, hover, selected);
        // Round 4: the dot says whether the card is on the HUD right now (green) or waiting for
        // its activity (a dim dot); the mark says when it shows: Pinned (always) or Auto (when active).
        if (shown && editor.catalog().onScreen(id)) {
            out.fillRect(row.x() + PAD, row.centerY() - 2, 4, 4, 2, theme.color(ThemeTokens.SUCCESS));
        } else if (shown) {
            out.fillRect(row.x() + PAD + 1, row.centerY() - 1, 2, 2, 1, theme.color(ThemeTokens.TEXT_DISABLED));
        }
        String name = editor.catalog().name(id);
        out.text(fit(name, row.width() - NAME_SPACE, TextStyle.BODY), row.x() + PAD + INDENT,
                textY(row.y(), ROW, TextStyle.BODY), TextStyle.BODY,
                theme.color(hover || selected ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        if (shown) {
            boolean pinned = editor.show(id) == Show.ALWAYS;
            String mode = t(pinned ? "widget_pinned" : "widget_auto");
            float mx = row.right() - TOGGLE_ZONE - 2 - measurer.width(mode, TextStyle.CAPTION);
            out.text(mode, mx, textY(row.y(), ROW, TextStyle.CAPTION), TextStyle.CAPTION,
                    theme.color(pinned ? ThemeTokens.ACCENT_TEXT : ThemeTokens.TEXT_DISABLED), TextShadow.NONE);
        }
        toggle(out, theme, row.right() - PAD - 18, row.centerY() - 5, shown);
        Rect label = new Rect(row.x(), row.y(), row.width() - TOGGLE_ZONE, ROW);
        Rect toggle = new Rect(label.right(), row.y(), TOGGLE_ZONE, ROW);
        if (clickable) {
            add(new Button(Action.SELECT_WIDGET, label, name, false, true, selected, id));
            add(new Button(Action.WIDGET, toggle, name, false, true, shown, id));
        }
    }

    private static void rowFill(DrawList out, Theme theme, Rect row, boolean hover, boolean selected) {
        float radius = theme.number(ThemeTokens.RADIUS, 0);
        if (selected) {
            Surfaces.fill(out, theme, Surfaces.Kind.SELECTED, row.x(), row.y(), row.width(), ROW, radius,
                    theme.color(ThemeTokens.SURFACE_SELECTED));
            out.fillRect(row.x(), row.y(), 2, ROW, 1, theme.color(ThemeTokens.ACCENT));
        } else if (hover) {
            Surfaces.fill(out, theme, Surfaces.Kind.ROW_HOVER, row.x(), row.y(), row.width(), ROW, radius,
                    theme.color(ThemeTokens.SURFACE_HOVER));
        }
    }

    /**
     * How much of a zone the visible cards cover, in GUI pixels squared; the selection counts as
     * covering all of it, so the strip never sits on the card being worked on.
     */
    private static float covered(HudEditor editor, Rect zone, Rect work) {
        if (work != null && work.intersects(zone)) {
            return Float.MAX_VALUE;
        }
        float view = editor.viewScale() * editor.space().factor();
        float sum = 0;
        for (Map.Entry<Id, Rect> e : editor.rects().entrySet()) {
            if (!editor.onCanvas(e.getKey())) {
                continue;
            }
            Rect c = PlacementResolver.clamp(e.getValue(), editor.screen());
            float x0 = Math.max(zone.x(), editor.viewOffsetX() + c.x() * view);
            float y0 = Math.max(zone.y(), editor.viewOffsetY() + c.y() * view);
            float x1 = Math.min(zone.right(), editor.viewOffsetX() + c.right() * view);
            float y1 = Math.min(zone.bottom(), editor.viewOffsetY() + c.bottom() * view);
            if (x1 > x0 && y1 > y0) {
                sum += (x1 - x0) * (y1 - y0);
            }
        }
        return sum;
    }

    /** The 18 x 10 pill switch of section 6.2: accent track and white knob when on. */
    private static void toggle(DrawList out, Theme theme, float x, float y, boolean on) {
        float r = theme.number(ThemeTokens.RADIUS_TOGGLE, 0);
        if (on) {
            Surfaces.fill(out, theme, Surfaces.Kind.ACCENT, x, y, 18, 10, r, theme.color(ThemeTokens.ACCENT));
            out.fillRect(x + 18 - 8, y + 2, 6, 6, r > 0 ? 3 : 0, theme.color(ThemeTokens.KNOB_ON));
        } else {
            Surfaces.fill(out, theme, Surfaces.Kind.SELECTED, x, y, 18, 10, r, theme.color(ThemeTokens.SURFACE_SELECTED));
            out.fillRect(x + 2, y + 2, 6, 6, r > 0 ? 3 : 0, theme.color(ThemeTokens.TEXT_MUTED));
        }
    }

    private enum Icon { NONE, UNDO, REDO, HELP, MINUS, PLUS, SHOW, LOCK, EYE }

    /** Draws one control (section 6.2 and the 7.1 hover) and returns the x after it. */
    private float control(DrawList out, Theme theme, Button b, float px, float py, Icon icon) {
        Rect r = b.rect();
        boolean hover = b.enabled() && r.contains(px, py);
        float radius = theme.number(ThemeTokens.RADIUS_SMALL, 0);
        int fg;
        if (b.primary()) {
            Surfaces.fill(out, theme, Surfaces.Kind.ACCENT, r.x(), r.y(), r.width(), r.height(), radius,
                    theme.color(hover ? ThemeTokens.ACCENT_HOVER : ThemeTokens.ACCENT));
            fg = theme.color(ThemeTokens.TEXT_ON_ACCENT);
        } else {
            if (hover) {
                Surfaces.fill(out, theme, Surfaces.Kind.HOVER, r.x(), r.y(), r.width(), r.height(), radius,
                        theme.color(ThemeTokens.SURFACE_HOVER));
            } else if (b.active()) {
                Surfaces.fill(out, theme, Surfaces.Kind.SELECTED, r.x(), r.y(), r.width(), r.height(), radius,
                        theme.color(ThemeTokens.SURFACE_SELECTED));
            }
            fg = !b.enabled() ? theme.color(ThemeTokens.TEXT_DISABLED)
                    : b.active() ? theme.color(ThemeTokens.ACCENT_TEXT)
                    : theme.color(hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
        }
        boolean labelled = icon != Icon.NONE && r.width() > CONTROL + 4;
        float gx = labelled ? r.x() + PAD : r.x() + (r.width() - Glyphs.SIZE) / 2;
        float gy = r.y() + (r.height() - Glyphs.SIZE) / 2;
        if (labelled) {
            out.text(b.label(), gx + Glyphs.SIZE + 4, textY(r.y(), r.height(), TextStyle.MEDIUM), TextStyle.MEDIUM, fg,
                    TextShadow.NONE);
        }
        switch (icon) {
            case UNDO -> Glyphs.undo(out, gx, gy, fg, false);
            case REDO -> Glyphs.undo(out, gx, gy, fg, true);
            case HELP -> Glyphs.help(out, gx, gy, fg, measurer);
            case MINUS -> Glyphs.minus(out, gx, gy, fg);
            case PLUS -> Glyphs.plus(out, gx, gy, fg);
            case SHOW -> Glyphs.show(out, gx, gy, fg, b.active());
            case LOCK -> Glyphs.lock(out, gx, gy, fg, b.active());
            case EYE -> Glyphs.eye(out, gx, gy, fg, b.active());
            case NONE -> {
                float tw = measurer.width(b.label(), TextStyle.MEDIUM);
                out.text(b.label(), r.x() + (r.width() - tw) / 2, textY(r.y(), r.height(), TextStyle.MEDIUM),
                        TextStyle.MEDIUM, fg, TextShadow.NONE);
            }
        }
        add(b);
        return r.right();
    }

    private void add(Button b) {
        buttons.add(b);
        owner.add(surfaces.size() - 1);
    }

    /** The scope chip: a quiet tint (white 6 %), never a well and never a warning. */
    private float chip(DrawList out, Theme theme, Button b, float px, float py) {
        Rect r = b.rect();
        boolean hover = r.contains(px, py);
        float h = 14;
        float y = r.y() + (r.height() - h) / 2;
        float inset = 2;
        out.fillRect(r.x() + inset, y, r.width() - 2 * inset, h, theme.number(ThemeTokens.RADIUS_SMALL, 0),
                theme.color(hover ? ThemeTokens.SURFACE_HOVER : ThemeTokens.CHIP_QUIET));
        float tw = measurer.width(b.label(), TextStyle.CHIP);
        out.text(b.label(), r.x() + (r.width() - tw) / 2, textY(y, h, TextStyle.CHIP), TextStyle.CHIP,
                theme.color(hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        add(b);
        return r.right();
    }

    /** The accent glow outside a hovered button (section 7.1): glow colour, 3 px falloff. */
    private static void glow(DrawList out, Theme theme, Rect r, float radius) {
        int glow = theme.color(ThemeTokens.GLOW);
        float falloff = theme.number(ThemeTokens.GLOW_FALLOFF, 0);
        if (glow >>> 24 != 0 && falloff > 0) {
            out.shadow(r.x(), r.y(), r.width(), r.height(), radius, falloff, 0, glow);
        }
    }

    /** A 1 px hairline group divider (white 7 %, 10 tall) with 2 px of air each side. */
    private static float divider(DrawList out, Theme theme, float x, float stripY) {
        out.fillRect(x + DIVIDER_AIR, stripY + (STRIP_HEIGHT - DIVIDER_HEIGHT) / 2, 1, DIVIDER_HEIGHT, 0,
                theme.color(ThemeTokens.STRIP_DIVIDER));
        return x + 2 * DIVIDER_AIR + 1;
    }

    private void shortcuts(Theme theme, DrawList out, float width, float height) {
        String[] rows = t("shortcuts.list").split("\n");
        float keyWidth = 0;
        float actionWidth = 0;
        for (String row : rows) {
            String[] parts = row.split("\\|", 2);
            keyWidth = Math.max(keyWidth, measurer.width(parts[0], TextStyle.CHIP));
            actionWidth = Math.max(actionWidth, measurer.width(parts.length > 1 ? parts[1] : "", TextStyle.BODY));
        }
        float rowHeight = 14;
        float pad = 8;
        float keyCol = keyWidth + 6;
        float w = pad * 2 + keyCol + 8 + actionWidth;
        float h = pad * 2 + 9 + 6 + rows.length * rowHeight;
        float x = Math.round((width - w) / 2);
        float y = Math.round(Math.max(strip.bottom() + 6, (height - h) / 2));
        Rect card = new Rect(x, y, w, h);
        float radius = theme.number(ThemeTokens.RADIUS_LARGE, 0);
        Surfaces.floating(out, theme, Surfaces.Kind.SURFACE, x, y, w, h, radius, opaque(theme.color(ThemeTokens.SURFACE)));
        out.text(t("shortcuts.title"), x + pad, y + pad, TextStyle.MEDIUM, theme.color(ThemeTokens.ACCENT_TEXT),
                TextShadow.NONE);
        float ry = y + pad + 9 + 6;
        for (String row : rows) {
            String[] parts = row.split("\\|", 2);
            float kw = measurer.width(parts[0], TextStyle.CHIP);
            float kx = x + pad + keyCol - kw - 3;
            Surfaces.fill(out, theme, Surfaces.Kind.RAISED, kx - 3, ry, kw + 6, 11, theme.number(ThemeTokens.RADIUS_SMALL, 0),
                    theme.color(ThemeTokens.SURFACE_RAISED));
            out.text(parts[0], kx, textY(ry, 11, TextStyle.CHIP), TextStyle.CHIP, theme.color(ThemeTokens.TEXT_SECONDARY),
                    TextShadow.NONE);
            out.text(parts.length > 1 ? parts[1] : "", x + pad + keyCol + 8, textY(ry, 11, TextStyle.BODY), TextStyle.BODY,
                    theme.color(ThemeTokens.TEXT), TextShadow.NONE);
            ry += rowHeight;
        }
        surfaces.add(card);
    }

    /** The top of a line of text centred in a box of height {@code h}. */
    private float textY(float y, float h, TextStyle style) {
        return y + Math.round((h - measurer.lineHeight(style)) / 2);
    }

    /** The text cut with an ellipsis to fit a width. */
    private String fit(String s, float max, TextStyle style) {
        if (measurer.width(s, style) <= max) {
            return s;
        }
        String cut = s;
        while (cut.length() > 1 && measurer.width(cut + "…", style) > max) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "…";
    }

    /** Chrome never shows the world through it: controls must read the same everywhere. */
    private static int opaque(int argb) {
        return argb | 0xFF000000;
    }

    private static int withAlpha(int argb, float alpha) {
        return Math.round(255 * alpha) << 24 | argb & 0x00FFFFFF;
    }

    private static DrawList faded(DrawList list, float opacity) {
        if (opacity >= 1) {
            return list;
        }
        DrawList out = new DrawList();
        list.replay(new AlphaPainter().wrap(out, opacity));
        return out;
    }

    /** The union of the selected widgets in GUI pixels, ring included, or null. */
    private static Rect selectionBounds(HudEditor editor) {
        Rect union = null;
        Map<Id, Rect> rects = editor.rects();
        float view = editor.viewScale() * editor.space().factor();
        for (Id id : editor.selection()) {
            Rect r = rects.get(id);
            if (r == null) {
                continue;
            }
            Rect clamped = PlacementResolver.clamp(r, editor.screen());
            Rect gui = new Rect(editor.viewOffsetX() + clamped.x() * view - RING,
                    editor.viewOffsetY() + clamped.y() * view - RING,
                    clamped.width() * view + 2 * RING, clamped.height() * view + 2 * RING);
            union = union == null ? gui : union.union(gui);
        }
        return union;
    }

    /** "island.garden" shows as "Garden". */
    public static String shortContext(Id context) {
        String v = context.value();
        int dot = v.lastIndexOf('.');
        String last = dot >= 0 ? v.substring(dot + 1) : v;
        return last.isEmpty() ? v : capitalized(last);
    }

    private static String capitalized(String area) {
        String spaced = area.replace('_', ' ');
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private String t(String key) {
        String value = text.apply(key);
        return value != null ? value : key;
    }
}
