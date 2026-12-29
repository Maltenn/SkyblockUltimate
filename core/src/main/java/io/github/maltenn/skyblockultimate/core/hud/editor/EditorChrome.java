package io.github.maltenn.skyblockultimate.core.hud.editor;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.hud.HeldLayer;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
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
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The HUD editor's controls, drawn over the canvas (design-language.md section 9.13, the
 * hud-editor mock):
 * <ul>
 *   <li>one slim <b>strip</b>, each control an icon and a word: Undo, Redo | the scope chip ("Garden
 *       only", only while editing one island) | Keys, Done. It sits where it covers the fewest cards
 *       and vanilla elements (round 8), the top centre when that is free;</li>
 *   <li>a <b>selection bar</b> beside the selected card after a drop (never while dragging): the
 *       card's name, scale {@code - 100% +} (the percent can be typed), the lock (round 9: closed, the
 *       card shows only while its task is going on) and the eye (hides it, the feature stays on). It takes the side (below,
 *       above, right, left) that covers the least;</li>
 *   <li>the <b>widget drawer</b>: a panel that slides in from the left edge, a switch per card. It is
 *       as tall as what it lists and comes in at the height where it covers the fewest cards, never
 *       the selected one while there is room. Its tab stays on its right edge; when the drawer is away
 *       the tab waits at the screen's left edge with the word "Widgets", at a height where it covers
 *       no card; a click on it (or Tab) slides the drawer. A double
 *       click on a card turns it to that card's page ({@link #openCard}). It is grouped by activity
 *       (round 11): opening one shows its cards on the canvas. The activities can also be a row of
 *       tabs under the strip ({@link #setTabs});</li>
 *   <li>the shortcut sheet on demand ({@code ?} or F1) and a one-line notice.</li>
 * </ul>
 * No permanent legend and no hint line. While a card is dragged the controls step back
 * ({@link #setPresence}) and stay where they are. Pure layout and drawing in real GUI pixels; the
 * screen routes clicks through {@link #buttonAt}.
 */
public final class EditorChrome {
    /** What a click on the chrome asks for. The screen carries it out. */
    public enum Action {
        WIDGETS, UNDO, REDO, SCOPE, SHORTCUTS, DONE, SCALE_DOWN, SCALE_UP,
        /** The percent itself: a click makes it a text field. */
        SCALE,
        /** The lock: closed, the card shows only while its task is going on; open, always (round 9). */
        LOCK,
        HIDE, GROUP, SELECT_WIDGET, WIDGET,
        /** A tab of the row under the strip: the activity whose cards the canvas shows. */
        TAB,
        /** The card page of the drawer: back to the list, the feature's switch, its place, all its settings. */
        BACK, FEATURE, POSITION, MORE,
        /** Everything the player changed about the card goes back, its own size too. */
        RESET,
        /** One size for all cards, on top of the list; the percent goes back to 100. */
        ALL_DOWN, ALL_UP, ALL_RESET
    }

    /**
     * A clickable control and where it was drawn.
     *
     * @param target the card to select or toggle, else {@code null}
     */
    public record Button(Action action, Rect rect, String label, boolean primary, boolean enabled, boolean active,
                         Id target) {
    }

    static final float STRIP_HEIGHT = 20;
    static final float INSET = 2;
    static final float CONTROL = 16;
    static final float PAD = 5;
    /** Air on each side of a group divider. */
    static final float DIVIDER_AIR = 2;
    static final float DIVIDER_HEIGHT = 10;
    /** Distance of the strip and the drawer from the screen edge. */
    static final float EDGE = 4;
    /** Space between the selected card's outline and its bar. */
    static final float BAR_GAP = 3;
    static final float RING = 2;
    /** The card's name in the selection bar is cut at this width. */
    static final float NAME_WIDTH = 112;
    static final float LIST_WIDTH = 152;
    /** The drawer's tab: on the drawer's right edge, at the screen's left edge while it is away. */
    static final float TAB_WIDTH = 10;
    static final float TAB_HEIGHT = 34;
    /** The tab while the drawer is away: a chevron and the word "Widgets". */
    static final float AWAY_TAB_HEIGHT = 20;
    /** Card rows of an open activity the drawer keeps room for under the activities. */
    private static final int ROOM_ROWS = 4;
    /** How present the controls stay while a card is dragged. */
    private static final float STEPPED_BACK = 0.3f;
    private static final float TITLE_HEIGHT = 12;
    private static final float INDENT = 8;
    private static final float TOGGLE_ZONE = 24;
    /** Room right of the switches for the scrollbar, so it never touches them (round 8). */
    private static final float GUTTER = 5;
    static final float ROW = 16;
    static final float NOTICE_HEIGHT = 17;
    /** Space kept free at the bottom for the hotbar, hearts and the action bar line. */
    static final float BOTTOM_RESERVE = 66;

    /** English defaults for every label; the platform swaps in translations by key. */
    public static final Map<String, String> ENGLISH = Map.ofEntries(
            Map.entry("widgets", "Cards"),
            Map.entry("widget_pinned", "Always"),
            Map.entry("area.now", "On now"),
            Map.entry("area.always", "Always on"),
            Map.entry("area.game", "Game HUD"),
            Map.entry("area.farming", "Farming"),
            Map.entry("area.foraging", "Foraging"),
            Map.entry("area.mining", "Mining"),
            Map.entry("area.fishing", "Fishing"),
            Map.entry("area.combat", "Combat"),
            Map.entry("area.kuudra", "Kuudra"),
            Map.entry("area.dungeons", "Dungeons"),
            Map.entry("area.diana", "Diana"),
            Map.entry("area.rift", "Rift"),
            Map.entry("cards_selected", "%s cards"),
            Map.entry("back", "Cards"),
            Map.entry("card.feature", "Feature"),
            Map.entry("card.feature_off", "Off. Turn it on to see the card."),
            Map.entry("card.visible", "On screen"),
            Map.entry("card.moved", "Move this part"),
            Map.entry("card.active", "Only while active"),
            Map.entry("card.size", "Size"),
            Map.entry("card.position", "Locked in place"),
            Map.entry("card.more", "All settings"),
            Map.entry("card.reset", "Reset"),
            Map.entry("all.size", "Size of all"),
            Map.entry("all.down", "All cards smaller"),
            Map.entry("all.up", "All cards larger"),
            Map.entry("all.reset", "All cards at 100%"),
            Map.entry("scale", "Type a size"),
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
            Map.entry("show_always", "Always shown"),
            Map.entry("show_active", "Only while active"),
            Map.entry("everywhere", "Edit everywhere"),
            Map.entry("shortcuts.title", "Shortcuts"),
            Map.entry("shortcuts.list", String.join("\n",
                    "Drag|Move, snaps to edges",
                    "Alt+drag|Move freely",
                    "Corner|Scale",
                    "Arrows|Nudge (Shift: 4)",
                    "+ / -|Scale",
                    "H|Hide or show",
                    "Double-click|Edit the card",
                    "L|Lock in place",
                    "R|Reset (Shift: all)",
                    "E|This island only",
                    "W|Same on every island",
                    "G|Held layer",
                    "P|Preview other screens",
                    "Ctrl+Z / Y|Undo / redo",
                    "Ctrl+A|Select all",
                    "Game HUD|Switch a part on, drag it",
                    "Ctrl+C / V|Copy / paste cards",
                    "Right-click|Settings",
                    "Tab|List of cards",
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
    /** 1 at rest; towards 0 while a card is dragged. */
    private float presence = 1;
    private float tabY = -1;
    /** Where the drawer's top edge stands; chosen when it comes in or turns to a page, below 0 until then. */
    private float drawerTop = -1;
    private float drawerHeight;
    /** The activity just opened, whose rows the list scrolls into view. */
    private String reveal;
    private Set<VanillaElement> keepClear = Set.of(VanillaElement.SIDEBAR, VanillaElement.HOTBAR);
    private boolean widgetList;
    private boolean tabs;
    private Rect tabRow = Rect.EMPTY;
    private final Map<String, Boolean> collapsed = new HashMap<>();
    /** First row of the widget list shown, when the list is taller than the screen. */
    private int listFirst;
    private Rect list = Rect.EMPTY;
    private int listRows;
    /** How far the drawer is in, 0 (away) to 1 (in), eased by the screen. */
    private float slide;
    /** The card whose page the drawer shows, or {@code null} for the list. */
    private Id card;
    private String cardName = "";
    private Predicate<Id> featureOn = id -> true;
    /** The percent being typed, or {@code null}; {@link #scaleFresh}: the next digit replaces it. */
    private String scaleText;
    private boolean scaleFresh;
    private boolean scaleInDrawer;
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

    /** Sets how to tell whether a card's feature is switched on (the platform reads the setting). */
    public void setFeatureOn(Predicate<Id> value) {
        featureOn = Objects.requireNonNull(value);
    }

    /** Turns the drawer to one card's page (a double click on the card or its row). */
    public void openCard(Id id, String name) {
        if (!id.equals(card)) {
            drawerTop = -1;
        }
        card = Objects.requireNonNull(id);
        cardName = name;
        stopScale();
    }

    /** Back to the list of widgets. */
    public void closeCard() {
        if (card != null) {
            drawerTop = -1;
        }
        card = null;
        if (scaleInDrawer) {
            stopScale();
        }
    }

    /** The card whose page shows, or {@code null}. */
    public Id card() {
        return card;
    }

    // ---- The typed percent ----------------------------------------------------------------------

    /** Makes the percent a text field; {@code button} is the one clicked. */
    public void editScale(Button button) {
        scaleText = button.label();
        scaleFresh = true;
        scaleInDrawer = list.contains(button.rect().centerX(), button.rect().centerY());
    }

    public boolean editingScale() {
        return scaleText != null;
    }

    /** A typed character: digits only, three at most. */
    public void typeScale(int codepoint) {
        if (scaleText == null || codepoint < '0' || codepoint > '9') {
            return;
        }
        String before = scaleFresh ? "" : scaleText;
        scaleFresh = false;
        if (before.length() < 3) {
            scaleText = before + (char) codepoint;
        }
    }

    public void eraseScale() {
        if (scaleText != null) {
            scaleText = scaleFresh || scaleText.isEmpty() ? "" : scaleText.substring(0, scaleText.length() - 1);
            scaleFresh = false;
        }
    }

    /** Leaves the field without applying it. */
    public void stopScale() {
        scaleText = null;
    }

    /** Leaves the field and sets the selection to the typed percent; the model keeps it in its range. */
    public void applyScale(HudEditor editor) {
        String typed = scaleText;
        boolean changed = !scaleFresh;
        scaleText = null;
        if (typed != null && changed && !typed.isEmpty() && Integer.parseInt(typed) > 0) {
            editor.setScale(Integer.parseInt(typed) / 100f);
        }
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

    /** The game's own elements on screen now, which the strip keeps off. */
    public void setKeepClear(Set<VanillaElement> value) {
        keepClear = Set.copyOf(value);
    }

    /** How present the controls are: 1 at rest, 0 while a card is dragged (they fade back, not out). */
    public void setPresence(float value) {
        presence = Math.max(0, Math.min(1, value));
    }

    /** Opens or closes the drawer; the screen animates {@link #setSlide} towards it. */
    public void setWidgetListOpen(boolean value) {
        if (value && !widgetList) {
            drawerTop = -1;
        }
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

        DrawList screenOut = out;
        DrawList controls = new DrawList();
        out = controls;

        // ---- The strip: every control says what it does in a word next to its icon. Undo, Redo |
        // the scope chip, only when editing one island | Keys, Done.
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
        if (!editor.dragging() || strip.width() <= 0) {
            strip = stripPlace(editor, stripW, work, width, height);
        } else {
            strip = new Rect(strip.x(), strip.y(), stripW, STRIP_HEIGHT);
        }
        atBottom = strip.centerY() > height / 2;
        float stripX = strip.x();
        float stripY = strip.y();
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

        tabRow = Rect.EMPTY;
        if (tabs) {
            tabs(editor, theme, out, width, pointerX, pointerY);
        }

        // ---- The selection bar: after a drop, under the selected card.
        // Not beside the card's own page, which has the same controls.
        boolean page = widgetList && card != null
                && editor.selection().equals(Set.of(editor.widgets().contains(card) ? editor.catalog().place(card) : card));
        if (work != null && !editor.dragging() && !page) {
            selectionBar(editor, theme, out, work, width, height, pointerX, pointerY);
        }

        // ---- The widget drawer and its tab, at the left edge.
        drawer(editor, theme, out, work, height, pointerX, pointerY);
        screenOut.append(faded(controls, STEPPED_BACK + (1 - STEPPED_BACK) * presence));
        out = screenOut;

        // ---- A one-line notice under the strip (over it when the strip is at the bottom).
        if (!notice.isEmpty() && noticeOpacity > 0) {
            float w = measurer.width(notice, TextStyle.BODY) + 2 * PAD;
            float nx = Math.round(Math.max(EDGE, Math.min(width - EDGE - w, strip.centerX() - w / 2)));
            float below = tabs ? STRIP_HEIGHT + 3 : 0;
            float ny = atBottom ? stripY - 4 - NOTICE_HEIGHT - below : stripY + STRIP_HEIGHT + 4 + below;
            float clear = list.right() + TAB_WIDTH + 4;
            if (slide > 0 && new Rect(nx, ny, w, NOTICE_HEIGHT).intersects(drawerZone()) && clear + w <= width - EDGE) {
                nx = Math.round(clear); // beside the drawer, never on its title
            }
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

    /**
     * Where the strip covers the fewest cards and vanilla elements, never the selected card: the top
     * centre when that is free, else sideways along the top, else above the hotbar. It keeps its place
     * until that place gets worse than another, so it does not hop around while cards move.
     */
    private Rect stripPlace(HudEditor editor, float w, Rect work, float width, float height) {
        float centre = Math.round((width - w) / 2);
        List<Rect> places = new ArrayList<>();
        places.add(new Rect(centre, EDGE, w, STRIP_HEIGHT));
        for (float dx = 16; centre - dx >= EDGE; dx += 16) {
            places.add(new Rect(centre + dx, EDGE, w, STRIP_HEIGHT));
            places.add(new Rect(centre - dx, EDGE, w, STRIP_HEIGHT));
        }
        for (float y = EDGE + STRIP_HEIGHT; y <= height / 4; y += STRIP_HEIGHT) {
            places.add(new Rect(centre, y, w, STRIP_HEIGHT));
            for (float dx = 16; centre - dx >= EDGE; dx += 16) {
                places.add(new Rect(centre + dx, y, w, STRIP_HEIGHT));
                places.add(new Rect(centre - dx, y, w, STRIP_HEIGHT));
            }
        }
        if (height > 2 * (BOTTOM_RESERVE + STRIP_HEIGHT)) {
            places.add(new Rect(centre, height - BOTTOM_RESERVE - STRIP_HEIGHT, w, STRIP_HEIGHT));
        }
        Rect best = null;
        float least = Float.MAX_VALUE;
        for (Rect place : places) {
            float cover = stripCover(editor, place, work);
            if (best == null || cover < least) {
                best = place;
                least = cover;
            }
        }
        boolean home = best.equals(places.getFirst());
        if (!home && strip.width() == w && strip.right() <= width && strip.bottom() <= height
                && stripCover(editor, strip, work) <= least) {
            return strip;
        }
        return best;
    }

    private float stripCover(HudEditor editor, Rect place, Rect work) {
        Rect zone = grow(place, 3);
        float sum = covered(editor, zone, work);
        if (sum == Float.MAX_VALUE) {
            return sum;
        }
        for (Map.Entry<VanillaElement, Rect> e : editor.vanillaLayout().entrySet()) {
            if (keepClear.contains(e.getKey())) {
                sum += overlap(zone, toGui(editor, e.getValue()));
            }
        }
        return sum;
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
            Action.LOCK, Action.HIDE);

    private void selectionBar(HudEditor editor, Theme theme, DrawList out, Rect work, float width, float height,
                              float px, float py) {
        List<Id> selected = List.copyOf(editor.selection());
        boolean one = selected.size() == 1;
        Id first = selected.getFirst();
        boolean allLocked = selected.stream().allMatch(id -> editor.entry(id).locked());
        boolean allHidden = selected.stream().allMatch(editor::off);
        String name = fit(one ? editor.catalog().name(editor.face(first))
                : t("cards_selected").replace("%s", Integer.toString(selected.size())), NAME_WIDTH, TextStyle.MEDIUM);
        float nameW = Math.round(measurer.width(name, TextStyle.MEDIUM)) + 2 * PAD;
        float pctW = scaleWidth();
        float divider = 2 * DIVIDER_AIR + 1;
        boolean allAlways = selected.stream().allMatch(id -> editor.show(editor.face(id)) == Show.ALWAYS);
        float w = nameW + divider + CONTROL + pctW + CONTROL + divider + 2 * CONTROL + 2 * INSET;
        float h = STRIP_HEIGHT;
        Rect bar = barPlace(editor, work, w, h, width, height);
        if (bar == null) {
            return; // never on top of the strip; the keys still work
        }
        if (widgetList && slide > 0) {
            // Beside the open drawer, not half under it.
            float clear = list.right() + TAB_WIDTH + 4;
            if (bar.intersects(drawerZone()) && clear + w <= width - EDGE) {
                bar = new Rect(Math.round(clear), bar.y(), w, h);
                Rect over = tabRow.width() > 0 ? strip.union(tabRow) : strip;
                if (grow(bar, 2).intersects(over)) {
                    bar = bar.withPosition(bar.x(), atBottom ? over.y() - 3 - h : over.bottom() + 3);
                }
            }
        }
        selectionBar = bar;
        surfaces.add(bar);
        float radiusHud = theme.number(ThemeTokens.RADIUS_HUD, theme.number(ThemeTokens.RADIUS, 0));
        Surfaces.floating(out, theme, Surfaces.Kind.RAISED, bar.x(), bar.y(), bar.width(), bar.height(), radiusHud,
                opaque(theme.color(ThemeTokens.SURFACE_RAISED)));
        out.text(name, bar.x() + INSET + PAD, textY(bar.y(), h, TextStyle.MEDIUM), TextStyle.MEDIUM,
                theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        float x = divider(out, theme, bar.x() + INSET + nameW, bar.y());
        float cy = bar.y() + INSET;
        x = control(out, theme, new Button(Action.SCALE_DOWN, new Rect(x, cy, CONTROL, CONTROL),
                t("scale_down"), false, !allLocked, false, null), px, py, Icon.MINUS);
        scaleField(out, theme, new Rect(x, cy, pctW, CONTROL), editor, !allLocked, false, px, py);
        x += pctW;
        x = control(out, theme, new Button(Action.SCALE_UP, new Rect(x, cy, CONTROL, CONTROL),
                t("scale_up"), false, !allLocked, false, null), px, py, Icon.PLUS);
        x = divider(out, theme, x, bar.y());
        x = control(out, theme, new Button(Action.LOCK, new Rect(x, cy, CONTROL, CONTROL),
                t(allAlways ? "show_always" : "show_active"), false, true, !allAlways, null), px, py, Icon.LOCK);
        control(out, theme, new Button(Action.HIDE, new Rect(x, cy, CONTROL, CONTROL),
                t(allHidden ? "show" : "hide"), false, true, allHidden, null), px, py, Icon.EYE);
    }

    private float scaleWidth() {
        return Math.round(measurer.width("100%", TextStyle.BODY)) + 8;
    }

    /**
     * The percent of the selection as a small field: click, type, Enter. While typing it is lit, with
     * the whole value marked until the first digit replaces it.
     */
    private void scaleField(DrawList out, Theme theme, Rect r, HudEditor editor, boolean enabled, boolean drawer,
                            float px, float py) {
        List<Id> selected = List.copyOf(editor.selection());
        int value = Math.round(editor.entry(selected.getFirst()).placement().scale() * 100);
        boolean same = selected.stream().allMatch(id -> Math.round(editor.entry(id).placement().scale() * 100) == value);
        boolean typing = scaleText != null && scaleInDrawer == drawer;
        float y = r.y() + 1;
        float h = r.height() - 2;
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, r.x(), y, r.width(), h, theme.number(ThemeTokens.RADIUS_SMALL, 0),
                opaque(theme.color(ThemeTokens.SURFACE_SUNKEN)));
        if (typing || enabled && r.contains(px, py)) {
            out.strokeRect(r.x(), y, r.width(), h, 1, 0, theme.color(typing ? ThemeTokens.ACCENT : ThemeTokens.STRIP_DIVIDER));
        }
        String shown = (typing ? scaleText : same ? Integer.toString(value) : "-") + "%";
        float tw = measurer.width(shown, TextStyle.BODY);
        float tx = Math.round(r.x() + (r.width() - tw) / 2);
        if (typing) {
            float digits = measurer.width(scaleText, TextStyle.BODY);
            if (scaleFresh) {
                out.fillRect(tx - 1, y + 2, digits + 2, h - 4, 0, withAlpha(theme.color(ThemeTokens.ACCENT), 0.6f));
            } else {
                out.fillRect(tx + digits, y + 3, 1, h - 6, 0, theme.color(ThemeTokens.TEXT));
            }
        }
        out.text(shown, tx, textY(r.y(), r.height(), TextStyle.BODY), TextStyle.BODY,
                theme.color(!enabled ? ThemeTokens.TEXT_DISABLED : typing ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY),
                TextShadow.NONE);
        add(new Button(Action.SCALE, r, Integer.toString(value), false, enabled, typing, null));
    }

    /** Below, above, right or left of the card: the first that covers the least, or null without room. */
    private Rect barPlace(HudEditor editor, Rect work, float w, float h, float width, float height) {
        float x = Math.round(Math.max(EDGE, Math.min(work.x(), width - w - EDGE)));
        float y = Math.round(Math.max(EDGE, Math.min(work.y(), height - h - EDGE)));
        List<Rect> places = List.of(
                new Rect(x, Math.round(work.bottom() + BAR_GAP), w, h),
                new Rect(x, Math.round(work.y() - BAR_GAP - h), w, h),
                new Rect(Math.round(work.right() + BAR_GAP), y, w, h),
                new Rect(Math.round(work.x() - BAR_GAP - w), y, w, h));
        Rect best = null;
        float least = Float.MAX_VALUE;
        for (Rect place : places) {
            if (place.x() < EDGE || place.right() > width - EDGE || place.y() < EDGE || place.bottom() > height - EDGE
                    || grow(place, 2).intersects(strip) || grow(place, 2).intersects(tabRow)) {
                continue;
            }
            float cover = covered(editor, place, null);
            if (widgetList && slide > 0) {
                cover += 4 * overlap(place, drawerZone());
            }
            if (cover < least) {
                best = place;
                least = cover;
            }
        }
        return best;
    }

    public void toggleGroup(String area) {
        collapsed.put(area, !groupCollapsed(area));
    }

    /** Opens one activity's cards in the list and folds the others; folds every one for {@code null}. */
    public void openGroup(String area) {
        Activities.ALL.forEach(other -> collapsed.put(other, true));
        if (area != null) {
            collapsed.put(area, false);
        }
        reveal = area;
        listFirst = 0;
    }

    /** Whether the activities also show as tabs under the strip (the player's choice; the list is the default). */
    public void setTabs(boolean value) {
        tabs = value;
    }

    /** The activities as tabs, in the middle under the strip: "On now" first. */
    private void tabs(HudEditor editor, Theme theme, DrawList out, float width, float px, float py) {
        List<String> areas = new ArrayList<>();
        areas.add("now");
        for (String area : Activities.ALL) {
            if (editor.widgets().stream().anyMatch(id -> Activities.of(id).equals(area))) {
                areas.add(area);
            }
        }
        List<Float> widths = new ArrayList<>();
        float total = 2 * INSET;
        for (String area : areas) {
            float w = Math.round(measurer.width(t("area." + area), TextStyle.CAPTION)) + 2 * PAD;
            widths.add(w);
            total += w;
        }
        float squeeze = Math.min(1, (width - 2 * EDGE - 2 * INSET) / (total - 2 * INSET));
        total = (total - 2 * INSET) * squeeze + 2 * INSET;
        float y = atBottom ? strip.y() - 3 - STRIP_HEIGHT : strip.bottom() + 3;
        Rect row = new Rect(Math.round((width - total) / 2), y, total, STRIP_HEIGHT);
        tabRow = row;
        surfaces.add(row);
        Surfaces.floating(out, theme, Surfaces.Kind.RAISED, row.x(), row.y(), row.width(), row.height(),
                theme.number(ThemeTokens.RADIUS_HUD, 0), opaque(theme.color(ThemeTokens.SURFACE_RAISED)));
        float x = row.x() + INSET;
        for (int i = 0; i < areas.size(); i++) {
            String area = areas.get(i);
            float w = widths.get(i) * squeeze;
            Rect r = new Rect(x, y + INSET, w, CONTROL);
            boolean on = area.equals(editor.activity() == null ? "now" : editor.activity());
            boolean hover = r.contains(px, py);
            if (on || hover) {
                Surfaces.fill(out, theme, on ? Surfaces.Kind.SELECTED : Surfaces.Kind.HOVER, r.x(), r.y(), w, CONTROL,
                        theme.number(ThemeTokens.RADIUS_SMALL, 0),
                        theme.color(on ? ThemeTokens.SURFACE_SELECTED : ThemeTokens.SURFACE_HOVER));
            }
            if (on) {
                out.fillRect(r.x(), r.bottom() - 1, w, 1, 0, theme.color(ThemeTokens.ACCENT));
            }
            String label = fit(t("area." + area), w - 2, TextStyle.CAPTION);
            out.text(label, r.x() + (w - measurer.width(label, TextStyle.CAPTION)) / 2,
                    textY(r.y(), CONTROL, TextStyle.CAPTION), TextStyle.CAPTION,
                    theme.color(on ? ThemeTokens.ACCENT_TEXT : hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY),
                    TextShadow.NONE);
            add(new Button(Action.TAB, r, area, false, true, on, null));
            x += w;
        }
    }

    public boolean groupCollapsed(String area) {
        return collapsed.getOrDefault(area, true);
    }

    private record Group(String area, List<Id> ids, boolean folded) {
        int rows() {
            return folded ? 1 : 1 + ids.size();
        }
    }

    private List<Group> groups(HudEditor editor) {
        Map<String, List<Id>> areas = new LinkedHashMap<>();
        Map<Id, List<Id>> together = new LinkedHashMap<>();
        // By id: a card whose feature was switched off and on again keeps its row.
        for (Id id : editor.widgets().stream().sorted(Comparator.comparing(Id::toString)).toList()) {
            if (!editor.catalog().turns(editor.catalog().place(id)).contains(id)) {
                continue; // a place that is no card itself
            }
            // Cards that take turns stand together, the one the place is named after first.
            together.computeIfAbsent(editor.catalog().group(id), key -> new ArrayList<>()).add(id);
        }
        together.forEach((group, cards) -> {
            List<Id> rows = areas.computeIfAbsent(Activities.of(group), key -> new ArrayList<>());
            if (cards.contains(group)) {
                rows.add(group);
            }
            List<Id> turns = editor.catalog().turns(editor.catalog().place(cards.getFirst()));
            cards.stream().filter(card -> !card.equals(group)).sorted(Comparator.comparing(turns::indexOf)).forEach(rows::add);
        });
        List<Group> groups = new ArrayList<>();
        areas.forEach((area, ids) -> {
            // The game's own parts are always there: their group opens once one of them is switched on.
            boolean live = ids.stream().anyMatch(id -> editor.catalog().live(id)
                    && (editor.catalog().moves(id) == null || !editor.entry(id).hidden()));
            Boolean folded = collapsed.get(area);
            if (folded == null) {
                folded = !live && ids.stream().noneMatch(editor::picked);
                if (widgetList) {
                    collapsed.put(area, folded);
                }
            }
            groups.add(new Group(area, ids, folded));
        });
        // The same order as the tabs, always: an activity never moves in the list.
        groups.sort(Comparator.comparing(group -> Activities.ALL.indexOf(group.area())));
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
    private void drawer(HudEditor editor, Theme theme, DrawList out, Rect work, float height, float px, float py) {
        List<Group> groups = groups(editor);
        List<Id> ids = editor.widgets();
        boolean wide = ids.stream().anyMatch(id ->
                measurer.width(editor.catalog().name(id), TextStyle.BODY) > LIST_WIDTH - 2 * PAD - INDENT - TOGGLE_ZONE);
        float w = wide ? 176 : LIST_WIDTH;
        int total = groups.stream().mapToInt(Group::rows).sum();
        // Round 7: the drawer ends a pad under its last whole row, no strip of empty panel below.
        float head = 4 + TITLE_HEIGHT + 4 + (card == null ? ALL_ROW : 0);
        float page = head + (!editor.widgets().contains(card) ? 2
                : editor.catalog().moves(card) != null ? CARD_ROWS - 1 : CARD_ROWS) * CARD_ROW + 6;
        Rect over = tabRow.width() > 0 ? strip.union(tabRow) : strip;
        boolean pageMeetsStrip = card != null && drawerTop >= 0
                && overlap(new Rect(EDGE, drawerTop, w + TAB_WIDTH, page), over) > 0;
        if (drawerTop < 0 || drawerHeight != height || pageMeetsStrip) {
            float room = card != null ? page : head + (groups.size() + ROOM_ROWS) * ROW + 4;
            drawerTop = drawerPlace(editor, over, work, w, room, height);
            drawerHeight = height;
        }
        // Clear of the strip where the strip would overlap it.
        boolean meetsStrip = over.x() < EDGE + w + TAB_WIDTH + 4;
        boolean stripAbove = over.centerY() < drawerTop + head + 2 * ROW;
        float top = meetsStrip && stripAbove ? Math.max(drawerTop, over.bottom() + 4) : drawerTop;
        float bottom = meetsStrip && !stripAbove ? over.y() - 4 : height - EDGE;
        if (card == null && meetsStrip && bottom - top < head + Math.min(total, ROOM_ROWS) * ROW + 4) {
            // Between the strip and the edge only a row or two is left: the list takes the roomier side.
            float above = over.y() - 4 - EDGE, below = height - EDGE - over.bottom() - 4;
            top = above > below ? EDGE : over.bottom() + 4;
            bottom = above > below ? over.y() - 4 : height - EDGE;
        }
        float eased = slide;
        float x = Math.round(EDGE - (w + EDGE) * (1 - eased));
        if (card != null) {
            // A page does not scroll, so it is never cut: drawerPlace keeps it clear of the strip.
            top = drawerTop;
            bottom = top + page;
        }
        int fit = Math.min(total, Math.max(1, (int) Math.floor((bottom - top - head - 4) / ROW)));
        list = new Rect(x, top, w, Math.max(40, card != null ? bottom - top
                : Math.min(bottom - top, head + fit * ROW + 4)));

        // The tab first: the drawer's own shadow falls over its root.
        float tabX = eased <= 0 ? 0 : list.right();
        if (!editor.dragging() || tabY < 0) {
            tabY = tabPlace(editor, tabX, height);
        }
        tab(out, theme, tabX, tabY, px, py);

        if (eased <= 0) {
            return;
        }
        float pad = 4;
        // Round 7: the "Widgets" title is back (round 6 went too far: the drawer needs to say what it
        // lists). Round 9: no "5 of 97 on" counts.
        float start = top + head;
        listRows = Math.min(total, Math.max(1, (int) Math.floor((list.bottom() - start - pad) / ROW)));
        if (reveal != null) {
            // As many of the opened activity's cards as fit, its name always among them.
            int row = 0;
            for (Group group : groups) {
                if (group.area().equals(reveal)) {
                    listFirst = Math.max(listFirst, Math.min(row, row + group.rows() - listRows));
                }
                row += group.rows();
            }
            reveal = null;
        }
        listFirst = Math.max(0, Math.min(total - listRows, listFirst));
        surfaces.add(list);
        float radius = theme.number(ThemeTokens.RADIUS_LARGE, 0);
        Surfaces.floating(out, theme, Surfaces.Kind.SURFACE, list.x(), top, list.width(), list.height(),
                radius, opaque(theme.color(ThemeTokens.SURFACE)));
        Surfaces.signatureHighlight(out, theme, list.x(), top, list.width(), radius);
        Rect title = new Rect(list.x(), top + pad, list.width(), TITLE_HEIGHT);
        if (card != null) {
            cardPage(editor, theme, out, title, start, widgetList && eased >= 1, px, py);
            return;
        }
        out.text(fit(t("widgets"), list.width() - 2 * PAD, TextStyle.MEDIUM), title.x() + PAD,
                textY(title.y(), TITLE_HEIGHT, TextStyle.MEDIUM), TextStyle.MEDIUM,
                theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        // A hairline under the title, so the list reads as the drawer's body.
        out.fillRect(list.x() + PAD, title.bottom() + 1, list.width() - 2 * PAD, 1, 0,
                theme.color(ThemeTokens.STRIP_DIVIDER));
        boolean live = widgetList && eased >= 1;
        allCards(editor, theme, out, start - ALL_ROW, live, px, py);
        boolean scrolls = listRows < total;
        float rowW = list.width() - (scrolls ? GUTTER : 0);

        int index = -listFirst;
        for (Group group : groups) {
            if (index >= listRows) {
                break;
            }
            if (index >= 0) {
                Rect row = new Rect(list.x(), start + index * ROW, rowW, ROW);
                groupHeader(out, theme, row, group, live && row.contains(px, py), live);
            }
            index++;
            if (!group.folded()) {
                for (Id id : group.ids()) {
                    if (index >= 0 && index < listRows) {
                        Rect row = new Rect(list.x(), start + index * ROW, rowW, ROW);
                        widgetRow(out, theme, row, editor, id, live && row.contains(px, py), live);
                    }
                    index++;
                }
            }
        }
        if (scrolls) {
            float trackH = listRows * ROW;
            float thumbH = Math.max(8, trackH * listRows / total);
            float thumbY = start + (trackH - thumbH) * listFirst / (total - listRows);
            out.fillRect(list.right() - GUTTER + 1, start, 2, trackH, 0, theme.color(ThemeTokens.STRIP_DIVIDER));
            out.fillRect(list.right() - GUTTER + 1, thumbY, 2, thumbH, 0, theme.color(ThemeTokens.TEXT_MUTED));
        }
    }

    /** The drawer and its tab, with a little air. */
    private Rect drawerZone() {
        return grow(new Rect(list.x(), list.y(), list.width() + TAB_WIDTH, list.height()), 2);
    }

    /**
     * The height at which a drawer of {@code h} covers the fewest cards, the topmost of them. The
     * selected card counts most: a card stays in view while its own page is open. Only the strip
     * goes before it there, since a page cannot be cut short above or below the strip.
     */
    private float drawerPlace(HudEditor editor, Rect over, Rect work, float w, float h, float height) {
        float best = EDGE;
        float least = Float.MAX_VALUE;
        for (float y = EDGE; y == EDGE || y + h <= height - EDGE; y += 4) {
            Rect zone = new Rect(EDGE, y, w + TAB_WIDTH, h);
            float cover = covered(editor, zone, null) + (card != null ? 1000 : 4) * overlap(grow(zone, 2), over)
                    + (work == null ? 0 : 8 * overlap(grow(zone, 2), work));
            if (cover < least) {
                best = y;
                least = cover;
            }
        }
        return best;
    }

    /** The width of the drawer's tab: with its word while the drawer is away. */
    private float tabWidth(float x) {
        return x > 0 ? TAB_WIDTH : Math.round(TAB_WIDTH + 2 + measurer.width(t("widgets"), TextStyle.MEDIUM) + PAD);
    }

    /** The height nearest the middle of the left edge (or the drawer's) where the tab covers no card. */
    private float tabPlace(HudEditor editor, float x, float height) {
        float tabWidth = tabWidth(x);
        float tabHeight = x > 0 ? TAB_HEIGHT : AWAY_TAB_HEIGHT;
        float middle = Math.round((x > 0 ? list.centerY() : height / 2) - tabHeight / 2);
        float best = middle;
        float least = Float.MAX_VALUE;
        for (float d = 0; d < height / 2; d += 4) {
            for (float y : new float[] {middle - d, middle + d}) {
                Rect place = new Rect(x, y, tabWidth, tabHeight);
                if (y < EDGE || place.bottom() > height - EDGE || x > 0 && (y < list.y() || place.bottom() > list.bottom())) {
                    continue;
                }
                float cover = covered(editor, grow(place, 3), null) + overlap(grow(place, 3), strip)
                        + overlap(grow(place, 3), selectionBar);
                if (cover < least) {
                    best = y;
                    least = cover;
                }
            }
            if (least == 0) {
                break;
            }
        }
        return best;
    }

    /**
     * The drawer's tab: a slim raised lip with a chevron that points where the drawer will go, and
     * the word for what is behind it while the drawer is away. Hover lights it like any control.
     */
    private void tab(DrawList out, Theme theme, float x, float y, float px, float py) {
        float tabWidth = tabWidth(x);
        float tabHeight = x > 0 ? TAB_HEIGHT : AWAY_TAB_HEIGHT;
        Rect hit = new Rect(x, y, tabWidth, tabHeight);
        boolean hover = hit.contains(px, py);
        float radius = theme.number(ThemeTokens.RADIUS_LARGE, theme.number(ThemeTokens.RADIUS, 0));
        // Drawn from under the drawer (or past the screen edge), so only its outer side shows.
        Rect lip = new Rect(x - radius - 2, y, tabWidth + radius + 2, tabHeight);
        if (hover) {
            glow(out, theme, lip, radius);
        }
        if (pulse > 0) {
            out.shadow(lip.x(), lip.y(), lip.width(), lip.height(), radius, 8,
                    0, withAlpha(theme.color(ThemeTokens.ACCENT), 0.2f + 0.5f * pulse));
        }
        Surfaces.floating(out, theme, Surfaces.Kind.RAISED, lip.x(), lip.y(), lip.width(), lip.height(), radius,
                opaque(theme.color(hover ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED)));
        int fg = theme.color(hover || pulse > 0 ? ThemeTokens.ACCENT_TEXT : ThemeTokens.TEXT_SECONDARY);
        // The chevron, 4 x 7 and 2 thick: right while away (slide in), left while in.
        float cx = x + (TAB_WIDTH - 4) / 2 - (x > 0 ? 0 : 1);
        float cy = y + Math.round(tabHeight / 2) - 4;
        for (int i = 0; i < 7; i++) {
            int d = 3 - Math.abs(i - 3);
            out.fillRect(Math.round(cx) + (widgetList ? 3 - d : d), cy + i, 2, 1, 0, fg);
        }
        if (x <= 0) {
            out.text(t("widgets"), TAB_WIDTH + 2, textY(y, tabHeight, TextStyle.MEDIUM), TextStyle.MEDIUM, fg,
                    TextShadow.NONE);
        }
        surfaces.add(hit);
        add(new Button(Action.WIDGETS, hit, t("widgets"), false, true, widgetList, null));
    }

    /** One size for all cards (round 17): a step of 10 % a click, the percent itself goes back to 100. */
    private void allCards(HudEditor editor, Theme theme, DrawList out, float y, boolean clickable, float px, float py) {
        float size = editor.cardScale();
        float field = scaleWidth();
        float x = list.right() - PAD - 2 * CONTROL - field;
        float cy = y + (ALL_ROW - CONTROL) / 2;
        out.text(fit(t("all.size"), x - list.x() - 2 * PAD, TextStyle.BODY), list.x() + PAD, textY(y, ALL_ROW, TextStyle.BODY),
                TextStyle.BODY, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        Rect percent = new Rect(x + CONTROL, cy, field, CONTROL);
        boolean changed = size != 1;
        String shown = Math.round(size * 100) + "%";
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, percent.x(), cy + 1, field, CONTROL - 2,
                theme.number(ThemeTokens.RADIUS_SMALL, 0), opaque(theme.color(ThemeTokens.SURFACE_SUNKEN)));
        if (clickable && changed && percent.contains(px, py)) {
            out.strokeRect(percent.x(), cy + 1, field, CONTROL - 2, 1, 0, theme.color(ThemeTokens.STRIP_DIVIDER));
        }
        out.text(shown, Math.round(percent.x() + (field - measurer.width(shown, TextStyle.BODY)) / 2),
                textY(cy, CONTROL, TextStyle.BODY), TextStyle.BODY,
                theme.color(changed ? ThemeTokens.ACCENT_TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        if (clickable) {
            control(out, theme, new Button(Action.ALL_DOWN, new Rect(x, cy, CONTROL, CONTROL), t("all.down"), false,
                    size > HudLayout.MIN_CARDS, false, null), px, py, Icon.MINUS);
            if (changed) {
                add(new Button(Action.ALL_RESET, percent, t("all.reset"), false, true, true, null));
            }
            control(out, theme, new Button(Action.ALL_UP, new Rect(percent.right(), cy, CONTROL, CONTROL), t("all.up"), false,
                    size < HudLayout.MAX_CARDS, false, null), px, py, Icon.PLUS);
        }
    }

    private static final float ALL_ROW = 20;
    private static final int CARD_ROWS = 6;
    private static final float CARD_ROW = 20;

    /**
     * One card's page (round 9, Marc: a double click "should pull it up on that sidebar so they can
     * easily turn it on or off as well as customize it"): the feature's switch, whether it shows on
     * screen, only while active, its size, its place, and all its settings.
     */
    private void cardPage(HudEditor editor, Theme theme, DrawList out, Rect title, float start, boolean clickable,
                          float px, float py) {
        Rect back = new Rect(title.x(), title.y() - 2, title.width(), title.height() + 4);
        boolean hot = clickable && back.contains(px, py);
        int color = theme.color(hot ? ThemeTokens.TEXT : ThemeTokens.ACCENT_TEXT);
        for (int i = 0; i < 5; i++) {
            out.fillRect(back.x() + PAD + Math.abs(i - 2), back.y() + 6 + i, 2, 1, 0, color);
        }
        out.text(fit(cardName, back.width() - 2 * PAD - INDENT, TextStyle.MEDIUM), back.x() + PAD + INDENT,
                textY(title.y(), TITLE_HEIGHT, TextStyle.MEDIUM), TextStyle.MEDIUM, color, TextShadow.NONE);
        out.fillRect(list.x() + PAD, title.bottom() + 1, list.width() - 2 * PAD, 1, 0,
                theme.color(ThemeTokens.STRIP_DIVIDER));
        if (clickable) {
            add(new Button(Action.BACK, back, t("back"), false, true, false, null));
        }
        boolean on = featureOn.test(card);
        boolean there = editor.widgets().contains(card);
        float y = start;
        y = cardSwitch(out, theme, y, "card.feature", Action.FEATURE, on, true, clickable, px, py);
        if (!there) {
            out.text(fit(t("card.feature_off"), list.width() - 2 * PAD, TextStyle.CAPTION), list.x() + PAD,
                    textY(y, CARD_ROW, TextStyle.CAPTION), TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED),
                    TextShadow.NONE);
            return;
        }
        boolean locked = editor.entry(editor.catalog().place(card)).locked();
        // A part of the game's HUD is moved or not; it has no "only while active".
        boolean part = editor.catalog().moves(card) != null;
        y = cardSwitch(out, theme, y, part ? "card.moved" : "card.visible", Action.HIDE, !editor.entry(card).hidden(), on,
                clickable, px, py);
        if (!part) {
            y = cardSwitch(out, theme, y, "card.active", Action.LOCK, editor.show(card) != Show.ALWAYS, on, clickable, px, py);
        }
        out.text(t("card.size"), list.x() + PAD, textY(y, CARD_ROW, TextStyle.BODY), TextStyle.BODY,
                theme.color(locked ? ThemeTokens.TEXT_DISABLED : ThemeTokens.TEXT), TextShadow.NONE);
        if (clickable && editor.selection().equals(Set.of(editor.catalog().place(card)))) {
            float cy = y + (CARD_ROW - CONTROL) / 2;
            float x = list.right() - PAD - 2 * CONTROL - scaleWidth();
            x = control(out, theme, new Button(Action.SCALE_DOWN, new Rect(x, cy, CONTROL, CONTROL), t("scale_down"),
                    false, !locked, false, null), px, py, Icon.MINUS);
            scaleField(out, theme, new Rect(x, cy, scaleWidth(), CONTROL), editor, !locked, true, px, py);
            control(out, theme, new Button(Action.SCALE_UP, new Rect(x + scaleWidth(), cy, CONTROL, CONTROL),
                    t("scale_up"), false, !locked, false, null), px, py, Icon.PLUS);
        }
        y += CARD_ROW;
        y = cardSwitch(out, theme, y, "card.position", Action.POSITION, locked, true, clickable, px, py);
        float w = list.width() - 2 * PAD;
        float reset = Math.round(measurer.width(t("card.reset"), TextStyle.BODY)) + 2 * PAD;
        pageButton(out, theme, new Button(Action.RESET, new Rect(list.x() + PAD, y + 1, reset, CARD_ROW - 2), t("card.reset"),
                false, !locked && editor.changed(card), false, card), clickable, px, py);
        pageButton(out, theme, new Button(Action.MORE, new Rect(list.x() + PAD + reset + 2, y + 1, w - reset - 2, CARD_ROW - 2),
                t("card.more"), false, true, false, card), clickable, px, py);
    }

    private void pageButton(DrawList out, Theme theme, Button button, boolean clickable, float px, float py) {
        Rect r = button.rect();
        Surfaces.fill(out, theme, Surfaces.Kind.RAISED, r.x(), r.y(), r.width(), r.height(),
                theme.number(ThemeTokens.RADIUS_SMALL, 0), opaque(theme.color(ThemeTokens.SURFACE_RAISED)));
        if (clickable) {
            control(out, theme, button, px, py, Icon.NONE);
        }
    }

    private float cardSwitch(DrawList out, Theme theme, float y, String key, Action action, boolean on, boolean enabled,
                             boolean clickable, float px, float py) {
        Rect row = new Rect(list.x(), y, list.width(), CARD_ROW);
        boolean hover = clickable && enabled && row.contains(px, py);
        if (hover) {
            Surfaces.fill(out, theme, Surfaces.Kind.ROW_HOVER, row.x(), row.y(), row.width(), CARD_ROW,
                    theme.number(ThemeTokens.RADIUS, 0), theme.color(ThemeTokens.SURFACE_HOVER));
        }
        String label = t(key);
        out.text(fit(label, row.width() - 2 * PAD - TOGGLE_ZONE, TextStyle.BODY), row.x() + PAD,
                textY(y, CARD_ROW, TextStyle.BODY), TextStyle.BODY, theme.color(!enabled ? ThemeTokens.TEXT_DISABLED
                        : on || hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        toggle(out, theme, row.right() - PAD - 18, row.centerY() - 5, on);
        if (clickable) {
            add(new Button(action, row, label, false, enabled, on, card));
        }
        return y + CARD_ROW;
    }

    /** An area: a raised band with a chevron and its name. */
    private void groupHeader(DrawList out, Theme theme, Rect row, Group group, boolean hover, boolean clickable) {
        int band = theme.color(hover ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED);
        out.fillRect(row.x() + 1, row.y(), row.width() - 1, ROW - 1, 0, band);
        int color = theme.color(hover || !group.folded() ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
        // The chevron in front of the name: right when folded, down when open.
        float cx = row.x() + PAD;
        float cy = row.y() + 5;
        for (int i = 0; i < 5; i++) {
            int d = 2 - Math.abs(i - 2);
            if (group.folded()) {
                out.fillRect(cx + 1, cy + i, d + 1, 1, 0, color);
            } else {
                out.fillRect(cx + i, cy + 1, 1, d + 1, 0, color);
            }
        }
        float right = row.right() - PAD;
        String key = "area." + group.area();
        String label = t(key);
        if (label.equals(key)) {
            label = capitalized(group.area());
        }
        float lx = row.x() + PAD + INDENT;
        out.text(fit(label, right - 4 - lx, TextStyle.MEDIUM), lx, textY(row.y(), ROW - 1, TextStyle.MEDIUM),
                TextStyle.MEDIUM, color, TextShadow.NONE);
        if (clickable) {
            add(new Button(Action.GROUP, row, group.area(), false, true, !group.folded(), null));
        }
    }

    private void widgetRow(DrawList out, Theme theme, Rect row, HudEditor editor, Id id, boolean hover,
                           boolean clickable) {
        boolean selected = editor.picked(id);
        boolean shown = !editor.entry(id).hidden();
        rowFill(out, theme, row, hover, selected);
        // A green dot: the card is on the HUD right now. "Pinned" only on the cards that always show:
        // the others appear on their own when they have something to say (round 8: no "Auto" on every row).
        if (shown && editor.catalog().onScreen(id)) {
            out.fillRect(row.x() + PAD + 1, row.centerY() - 1, 3, 3, 0, theme.color(ThemeTokens.SUCCESS));
        }
        float right = row.right() - TOGGLE_ZONE - 2;
        if (shown && editor.show(id) == Show.ALWAYS) {
            String mode = t("widget_pinned");
            right -= measurer.width(mode, TextStyle.CAPTION);
            out.text(mode, right, textY(row.y(), ROW, TextStyle.CAPTION), TextStyle.CAPTION,
                    theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            right -= 4;
        }
        String name = editor.catalog().name(id);
        // A card that takes turns hangs under the one whose place it shares.
        boolean turn = !editor.catalog().group(id).equals(id);
        float lx = row.x() + PAD + INDENT + (turn ? INDENT : 0);
        if (turn) {
            int line = theme.color(ThemeTokens.STRIP_DIVIDER);
            out.fillRect(lx - INDENT + 2, row.y(), 1, ROW / 2, 0, line);
            out.fillRect(lx - INDENT + 2, row.y() + (int) (ROW / 2), 5, 1, 0, line);
        }
        out.text(fit(name, right - lx, TextStyle.BODY), lx, textY(row.y(), ROW, TextStyle.BODY), TextStyle.BODY,
                theme.color(!shown ? ThemeTokens.TEXT_MUTED : hover || selected ? ThemeTokens.TEXT
                        : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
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
        float sum = 0;
        for (Map.Entry<Id, Rect> e : editor.rects().entrySet()) {
            if (editor.onCanvas(e.getKey())) {
                sum += overlap(zone, toGui(editor, PlacementResolver.clamp(e.getValue(), editor.screen())));
            }
        }
        return sum;
    }

    /** A rectangle of the edited screen in real GUI pixels. */
    private static Rect toGui(HudEditor editor, Rect r) {
        float view = editor.viewScale() * editor.space().factor();
        return new Rect(editor.viewOffsetX() + r.x() * view, editor.viewOffsetY() + r.y() * view, r.width() * view,
                r.height() * view);
    }

    private static float overlap(Rect a, Rect b) {
        float w = Math.min(a.right(), b.right()) - Math.max(a.x(), b.x());
        float h = Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y());
        return w > 0 && h > 0 ? w * h : 0;
    }

    private static Rect grow(Rect r, float by) {
        return new Rect(r.x() - by, r.y() - by, r.width() + 2 * by, r.height() + 2 * by);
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

    private enum Icon { NONE, UNDO, REDO, HELP, MINUS, PLUS, LOCK, EYE }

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

    /** The keys sheet: one column, or two where one would be taller than the screen. */
    private void shortcuts(Theme theme, DrawList out, float width, float height) {
        List<String[]> rows = t("shortcuts.list").lines().map(row -> row.split("\\|", 2)).toList();
        float rowHeight = 14;
        float pad = 8;
        float head = pad + 9 + 6;
        boolean tall = head + rows.size() * rowHeight + pad > height - 2 * EDGE;
        int each = tall ? (rows.size() + 1) / 2 : rows.size();
        List<List<String[]>> columns = tall ? List.of(rows.subList(0, each), rows.subList(each, rows.size())) : List.of(rows);
        float gap = 12;
        float w = 2 * pad - gap;
        for (List<String[]> column : columns) {
            w += keyColumn(column) + 8 + actionColumn(column) + gap;
        }
        float h = head + each * rowHeight + pad;
        float x = Math.round((width - w) / 2);
        float y = Math.round(Math.max(EDGE, Math.min(height - EDGE - h, Math.max(strip.bottom() + 6, (height - h) / 2))));
        Rect card = new Rect(x, y, w, h);
        float radius = theme.number(ThemeTokens.RADIUS_LARGE, 0);
        Surfaces.floating(out, theme, Surfaces.Kind.SURFACE, x, y, w, h, radius, opaque(theme.color(ThemeTokens.SURFACE)));
        out.text(t("shortcuts.title"), x + pad, y + pad, TextStyle.MEDIUM, theme.color(ThemeTokens.ACCENT_TEXT),
                TextShadow.NONE);
        float left = x + pad;
        for (List<String[]> column : columns) {
            float keys = keyColumn(column);
            float ry = y + head;
            for (String[] parts : column) {
                float kw = measurer.width(parts[0], TextStyle.CHIP);
                float kx = left + keys - kw - 3;
                Surfaces.fill(out, theme, Surfaces.Kind.RAISED, kx - 3, ry, kw + 6, 11,
                        theme.number(ThemeTokens.RADIUS_SMALL, 0), theme.color(ThemeTokens.SURFACE_RAISED));
                out.text(parts[0], kx, textY(ry, 11, TextStyle.CHIP), TextStyle.CHIP,
                        theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
                out.text(parts.length > 1 ? parts[1] : "", left + keys + 8, textY(ry, 11, TextStyle.BODY), TextStyle.BODY,
                        theme.color(ThemeTokens.TEXT), TextShadow.NONE);
                ry += rowHeight;
            }
            left += keys + 8 + actionColumn(column) + gap;
        }
        surfaces.add(card);
    }

    private float keyColumn(List<String[]> rows) {
        return (float) rows.stream().mapToDouble(parts -> measurer.width(parts[0], TextStyle.CHIP)).max().orElse(0) + 6;
    }

    private float actionColumn(List<String[]> rows) {
        return (float) rows.stream().mapToDouble(parts -> parts.length > 1 ? measurer.width(parts[1], TextStyle.BODY) : 0)
                .max().orElse(0);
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
        if (HeldLayer.GLOBAL.equals(context)) return "Held";
        if (HeldLayer.is(context)) return shortContext(HeldLayer.parent(context)) + " held";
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
