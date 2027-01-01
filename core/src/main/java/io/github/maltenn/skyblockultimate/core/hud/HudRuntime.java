package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.alert.NewsRoll;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.DropShadow;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.ElementText;
import io.github.maltenn.skyblockultimate.core.ui.Entrance;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.Landing;
import io.github.maltenn.skyblockultimate.core.ui.ListChange;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.SizePainter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardCards;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardLook;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.Tween;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

/**
 * The live HUD: implements the {@link Hud} service and the editor's {@link WidgetCatalog}.
 *
 * <p>Cost model (docs/architecture.md section 18.1): a widget's content function runs only when a
 * value it read last time changed. Its element tree is then laid out and recorded into a draw
 * list once. Placements are resolved only when a widget's size, the layout, the screen or the
 * context changed. A frame with nothing changed replays the cached draw lists and allocates
 * nothing.
 *
 * <p>Motion (design-language.md section 7): with a clock, a widget that appears fades in over
 * {@code duration} (120 ms) while it slides the last {@link Motion#SLIDE_CARD} pixels in from the side
 * of the screen it stands on, one that disappears fades out that way over {@code duration_exit} (80 ms),
 * and a widget whose place or size changes (a stack closing a gap, a line more) glides there over
 * {@code duration_slow} (160 ms). A value that stood for a while rises into its place when it changes, and
 * a meter eases ({@link ListChange}). All of it replays the same cached draw lists through an
 * {@link AlphaPainter} and a {@link SizePainter}; nothing is recorded again. Without a clock, or with
 * reduced motion, everything is instant.
 *
 * <p>Density first (design-language.md, 9.11): a card shows its first {@link HudWidget#rows()}
 * lines (one or two); while {@link #setExpanded details} are on (the HUD details key is held) it shows up to
 * {@link Ui#MAX_ROWS} and every card shows. A card that shows {@link Show#WHEN_ACTIVE} fades out
 * over {@code duration_slow} after {@link HudWidget#IDLE_SECONDS} without a change of its activity
 * values and fades back in when one changes; a card with a {@code warning} value always shows, and
 * so does a card whose {@link HudWidget#happening} signal is true (round 4: a card shows only
 * while its subject is happening, so an idle player sees an empty HUD; for such a card appearing
 * alone is not a change). Idle timing needs the clock; without one every card shows.
 *
 * <p>A widget whose content function throws is reported to the error sink by the widget's id and
 * shown as empty until one of its values changes again; it never takes down the HUD.
 */
public final class HudRuntime implements Hud, WidgetCatalog {
    private final Values values;
    private final HudLayout layout;
    /** The HUD's layouts by line count: each card folded to its first one or two lines (density first). */
    private final ElementLayout[] compactLayouts;
    /** While the details key is held: up to four lines and "+n more". */
    private final ElementLayout detailLayout;
    /** The same in the game's font, for cards under a scoreboard that is set in it. */
    private final ElementLayout[] compactGame;
    private final ElementLayout detailGame;
    private boolean held;
    private boolean replaceHeld;
    private boolean expanded;
    /**
     * Focus (the guided playtest): only these cards show, in this order, opened fully and stacked in
     * one column at the top left; {@code null} when off.
     */
    private List<Id> focus;
    private boolean everyCard;
    private static final float COLUMN_MARGIN = 4;
    private static final float COLUMN_GAP = 4;
    /** Focused and system cards: every line, never folded. */
    private final ElementLayout fullLayout;
    /** The card under the pointer in the open chat (round 5), or {@code null}. */
    private Id hovered;
    private boolean chatOpen;
    /** Widgets drawn from their preview values over the live ones (game-test showcase). */
    private Set<Id> previewing = Set.of();
    /** The editor's layout: every card line shown, none folded (design-language.md 9.11). */
    private final ElementLayout previewLayout;
    private final ErrorSink errors;
    private final TextMeasurer measurer;
    private final ClientThread clientThread;
    private final Map<Id, Slot> slots = new LinkedHashMap<>();
    private final List<Slot> order = new ArrayList<>();
    /** The cards that share a place, by that place; only places with a card that takes turns. */
    private final Map<Id, List<Slot>> places = new HashMap<>();
    private boolean placesDirty;
    /** The card that has its turn at each shared place. */
    private final Map<Id, Slot> fronts = new HashMap<>();
    private Theme theme;
    private CardLook cardLook = CardLook.PLAIN;
    /** How cards that hang under our scoreboard are drawn, or null while the game draws its own. */
    private BoardCards boardCards;
    private boolean boardGoesOn;
    /** The holiday the card edges wear, or null: then none of this costs anything. */
    private Season season;
    private final SeasonEdge edges = new SeasonEdge();
    /** The panels drawn this frame, in GUI pixels, while a season is on. */
    private final List<Edge> panels = new ArrayList<>();

    /** @param pixel one of the card's pixels, in GUI pixels */
    private record Edge(float x, float y, float width, float height, float pixel, float alpha, boolean badge, boolean edged, int variant) {
    }

    /** The seats of one resolve, in drawing order. Empty between them. */
    private final List<Seat> seats = new ArrayList<>();
    private boolean placementsDirty = true;
    private Set<VanillaElement> keepClear = Set.of();
    private List<Rect> reserved = List.of();
    private List<Rect> covers = List.of();
    private int layoutRevision = -1;
    private HudSpace lastSpace;
    private Id lastContext;
    private Map<VanillaElement, Rect> lastVanilla = Map.of();
    private long builds;
    private final AnimationClock clock;
    /**
     * Features start again on every island change, and their cards with them. For this long a card that was
     * here before does not wake by itself: its values are the old session's, not news (playtest, 2026-12-21).
     */
    static final int SETTLE_SECONDS = 5;
    /** Every card added since the start of the game, to tell a returning one from a new one. */
    private final Set<Id> added = new HashSet<>();
    /** What is known of every card added this session, also while its feature sleeps on another island. */
    private final Map<Id, Known> known = new LinkedHashMap<>();
    private final AlphaPainter fader = new AlphaPainter();
    private final SizePainter sizer = new SizePainter();
    /**
     * Stacks drawn as one card (round 3, "merge related cards"): HUD cards stacked straight on
     * each other share one panel, with a hairline between them, instead of each drawing its own.
     * Each group is in top-to-bottom order. The runs of the docked columns ({@link Dock}) are here too.
     */
    private final List<Panel> joined = new ArrayList<>();
    /** The docked columns' widths, or null while cards stand on their own; and the cards in them since the last resolve. */
    private Dock.Widths dock;
    private int dropShadow;
    private Map<Id, Dock.Side> docked = Map.of();
    private Map<Dock.Side, Float> dockWidths = Map.of();
    /** Our own scoreboard at its own place, in GUI pixels, or null. */
    private Rect board;
    private float dockRight;
    private float boardFoot = Float.POSITIVE_INFINITY;
    /** Whether the cards that belong under the scoreboard stand at the left, and how much room brings them back. */
    private boolean leftOfBoard;
    private static final float BACK_AGAIN = 12;
    /** The widest gap between two cards of one joined panel; further apart they are separate cards. */
    private static final float JOIN_REACH = 40;

    /** Enter: ease-out (CSS cubic-bezier(.2, .8, .2, 1)). */
    public static final Easing ENTER = Easing.cubicBezier(.2f, .8f, .2f, 1);
    /** Exit: accelerates away (cubic-bezier(.4, 0, 1, 1)). */
    public static final Easing EXIT = Easing.cubicBezier(.4f, 0, 1, 1);
    /** Moving to a new place: the same ease-out as entering. */
    public static final Easing GLIDE = ENTER;
    /** How soon a card is solid that does not come out of thin air. */
    private static final double SOLID_MS = 60;
    private final Entrance entrance = new Entrance();

    public HudRuntime(Values values, HudLayout layout, TextMeasurer measurer, Theme theme, ErrorSink errors,
                      ClientThread clientThread) {
        this(values, layout, measurer, theme, errors, clientThread, null);
    }

    /**
     * @param clock UI time for the HUD's motion, advanced by the caller once per frame before
     *     {@link #frame}; {@code null} for no motion
     */
    public HudRuntime(Values values, HudLayout layout, TextMeasurer measurer, Theme theme, ErrorSink errors,
                      ClientThread clientThread, AnimationClock clock) {
        this.clock = clock;
        this.values = Objects.requireNonNull(values);
        this.measurer = Objects.requireNonNull(measurer);
        this.layout = Objects.requireNonNull(layout);
        this.compactLayouts = new ElementLayout[Ui.DEFAULT_ROWS + 1];
        for (int rows = 1; rows <= Ui.DEFAULT_ROWS; rows++) {
            compactLayouts[rows] = new ElementLayout(measurer, rows, false);
        }
        this.detailLayout = new ElementLayout(measurer, Ui.MAX_ROWS, true);
        this.compactGame = new ElementLayout[compactLayouts.length];
        for (int rows = 1; rows < compactGame.length; rows++) {
            compactGame[rows] = compactLayouts[rows].inGameFont();
        }
        this.detailGame = detailLayout.inGameFont();
        this.previewLayout = new ElementLayout(measurer);
        this.fullLayout = new ElementLayout(measurer);
        this.theme = Objects.requireNonNull(theme);
        this.errors = Objects.requireNonNull(errors);
        this.clientThread = Objects.requireNonNull(clientThread);
    }

    @Override
    public Subscription add(HudWidget widget) {
        return add(widget, null);
    }

    @Override
    public void invalidate(Id widget) {
        Slot slot = slots.get(widget);
        if (slot != null) {
            slot.redo();
            slot.previewDirty = true;
        }
    }

    @Override
    public boolean switchedOn(Id widget) {
        Slot slot = slots.get(widget);
        return slot == null || !slot.off;
    }

    /** Every card builds its content again. A card may read settings, and those are not reactive values. */
    public void invalidateAll() {
        for (Slot slot : slots.values()) {
            slot.redo();
            slot.previewDirty = true;
        }
    }

    @Override
    public Subscription add(HudWidget widget, java.util.function.Consumer<Boolean> visibility) {
        clientThread.check("Hud.add");
        if (slots.containsKey(widget.id())) {
            throw new IllegalStateException("HUD widget " + widget.id() + " is already shown");
        }
        Slot slot = new Slot(widget, !added.add(widget.id()));
        slot.visibility = visibility;
        slots.put(widget.id(), slot);
        if (!widget.system()) {
            known.put(widget.id(), new Known(widget.id(), widget.place(), widget.settings(), widget.shownByDefault(),
                    defaultLayout(widget)));
        }
        order.add(slot);
        placesDirty = true;
        placementsDirty = true;
        return () -> {
            clientThread.check("Hud widget close");
            if (slots.remove(widget.id(), slot)) {
                order.remove(slot);
                placesDirty = true;
                slot.dropDependencies();
                placementsDirty = true;
            }
        };
    }

    /**
     * The cards that take turns by their place, the one that goes first at the front. Grouped when somebody asks:
     * an island change adds a hundred cards at once.
     */
    private Map<Id, List<Slot>> places() {
        if (!placesDirty) {
            return places;
        }
        placesDirty = false;
        places.clear();
        Set<Id> shared = new HashSet<>();
        for (Slot slot : order) {
            if (!slot.place().equals(slot.widget.id())) {
                shared.add(slot.place());
            }
        }
        for (Slot slot : order) {
            if (shared.contains(slot.place())) {
                places.computeIfAbsent(slot.place(), id -> new ArrayList<>()).add(slot);
            }
        }
        places.values().forEach(list -> list.sort(java.util.Comparator.comparingInt(Slot::turn).reversed()));
        fronts.keySet().retainAll(places.keySet());
        fronts.values().removeIf(slot -> !order.contains(slot));
        return places;
    }

    /** Where absent cards that others are placed against would be, since the last resolve. */
    private Map<Id, Placement> standIns = Map.of();

    /** What is placed under this id: a card, or whose turn it is there. Null when it is no place of its own. */
    private Seat seat(Id id) {
        Slot slot = focus == null && places().containsKey(id) ? fronts.get(id) : slots.get(id);
        return slot == null || !id.equals(slot.seat.id) ? null : slot.seat;
    }

    /** Where a card or shared place is placed, also one that shows nothing. Null when it is not there at all. */
    private Placement placementOf(Id id) {
        Seat seat = seat(id);
        if (seat != null) {
            return seat.entry.placement();
        }
        Placement away = standIns.get(id);
        if (away != null) {
            return away;
        }
        Slot slot = slots.get(id);
        return slot == null ? null : slot.entry.placement();
    }

    /** Whose turn it is: the first that has something to show, else the last one, which then fades out. */
    private Slot front(Id place) {
        List<Slot> cards = places().get(place);
        Slot last = fronts.get(place);
        Slot next = cards.stream().filter(s -> !s.gone && s.placedAwake).findFirst()
                .orElse(last != null && cards.contains(last) ? last : cards.getLast());
        fronts.put(place, next);
        return next;
    }

    /** Changes the theme; every widget records its draw list again. */
    public void setTheme(Theme value) {
        theme = Objects.requireNonNull(value);
        for (Slot slot : order) {
            slot.redo();
            slot.previewDirty = true;
        }
    }

    public Theme theme() {
        return theme;
    }

    /** Changes how plain cards are arranged (round 10); every widget records its draw list again. */
    public void setCardLook(CardLook value) {
        if (value != cardLook) {
            cardLook = value;
            setTheme(theme);
        }
    }

    /** How dark the drop shadow of cards without a panel is, 0 to 100. */
    public void setDropShadow(int percent) {
        if (percent != dropShadow) {
            dropShadow = percent;
            if (cardLook == CardLook.BARE) {
                setTheme(theme);
            }
        }
    }

    /** What a card without a panel casts; paint it before the card. */
    private void cast(LayoutNode node, ElementLayout cards, DrawList out) {
        if (cardLook == CardLook.BARE) {
            DropShadow.cast(cards, node, 0, 0, theme, out, dropShadow);
        }
    }

    /** Draws the cards that hang under our scoreboard as more lines of it; null for the look of every other card. */
    public void setBoardCards(BoardCards value) {
        if (!Objects.equals(value, boardCards)) {
            boardCards = value;
            for (Slot slot : order) {
                slot.previewDirty = true;
                if (slot.onBoard) {
                    slot.onBoard = false; // found again as places are resolved, and recorded again with that
                    slot.restretch();
                }
            }
            placementsDirty = true;
        }
    }

    /**
     * Docks the cards at the top left and right in one column a side, those that touch in one panel; null lets
     * every card stand on its own.
     */
    public void setDock(Dock.Widths widths) {
        if (!Objects.equals(widths, dock)) {
            dock = widths;
            dockRight = 0;
            for (Slot slot : order) {
                slot.previewDirty = true;
            }
            placementsDirty = true;
        }
    }

    /** Where our own scoreboard shows, in GUI pixels, for the right column to hang under; null when it does not. */
    public void setBoard(Rect place) {
        if (!Objects.equals(place, board)) {
            board = place;
            placementsDirty = true;
        }
    }

    /**
     * How low our scoreboard may reach, in GUI pixels, so that the cards that belong under it have room there; infinite
     * when it may stand where it wants.
     */
    public float boardFoot() {
        return dock == null || board == null || focus != null ? Float.POSITIVE_INFINITY : boardFoot;
    }

    /** How wide the docked cards make the right side, in GUI pixels, for the scoreboard to match; 0 without a dock. */
    public float dockRight() {
        return dock == null ? 0 : Math.max(dockRight, dock.right() * layout.cardScale()
                * (lastSpace == null ? 1 : lastSpace.factor()));
    }

    /** Whether cards that are off until the player adds them start on too (the replay tests). */
    public void setEveryCard(boolean value) {
        everyCard = value;
        order.forEach(slot -> slot.entry = null);
        placementsDirty = true;
    }

    public HudLayout layout() {
        return layout;
    }

    /** Dresses the top edge of every card for a holiday; null takes it off again. */
    public void setSeason(Season value) {
        season = value;
    }

    public Season season() {
        return season;
    }

    /** The edge of a panel that is no card (our scoreboard), its top left corner at the origin. */
    public void seasonEdge(Painter painter, float width, float room) {
        if (season != null) {
            edges.paint(painter, season, width, room, false, false, 1);
        }
    }

    /** Over every card, so that no card lies on a neighbour's edge. What stands above a card limits how far up it goes. */
    private void dress(Painter painter) {
        for (int i = 0; i < panels.size(); i++) {
            Edge p = panels.get(i);
            if (!p.edged) {
                continue;
            }
            float room = p.y;
            for (int j = 0; j < panels.size(); j++) {
                Edge other = panels.get(j);
                room = other == p ? room : under(room, p, other.x, other.y, other.width, other.height);
            }
            for (int j = 0; j < reserved.size(); j++) {
                Rect r = reserved.get(j);
                room = under(room, p, r.x(), r.y(), r.width(), r.height());
            }
            Painter target = p.alpha >= 1 ? painter : fader.wrap(painter, p.alpha);
            target.pushTransform(p.x, p.y, p.pixel);
            edges.paint(target, season, p.width / p.pixel, room / p.pixel, p.badge, true, p.variant);
            target.popTransform();
        }
    }

    private static float under(float room, Edge p, float x, float y, float width, float height) {
        boolean above = y < p.y && x < p.x + p.width && x + width > p.x;
        return above ? Math.min(room, Math.max(0, p.y - y - height)) : room;
    }

    /** Notes the panel of a card drawn at this place on its own. */
    private void note(Slot slot, float x, float y, float width, float height, float pixel, float alpha) {
        if (season == null || slot.bare) {
            return;
        }
        float out = slot.hangs ? CardLook.BADGE_OUT * pixel : 0;
        panels.add(new Edge(x + out, y + out, Math.max(0, width * pixel - out), Math.max(0, height * pixel - out), pixel, alpha, slot.hangs,
                slot.edged && !slot.widget.system() && theme.color(ThemeTokens.HUD_BACKGROUND) >>> 24 != 0, panels.size()));
    }

    /**
     * Shows every card with up to {@link Ui#MAX_ROWS} lines (true while the HUD details key is held),
     * or the density-first HUD (false).
     */
    public void setExpanded(boolean value) {
        if (value == expanded) {
            return;
        }
        expanded = value;
        for (Slot slot : order) {
            if (slot.readsExpanded) slot.redo();
            slot.restretch();
        }
        placementsDirty = true;
    }

    public void setHeld(boolean shown, boolean replace) {
        if (held == shown && replaceHeld == replace) return;
        held = shown;
        replaceHeld = replace;
        placementsDirty = true;
    }

    public boolean held() { return held; }

    @Override
    public boolean heldReplaces() { return replaceHeld; }

    public float presence(Id widget) {
        Slot slot = slots.get(widget);
        return slot == null ? 0 : presence(slot);
    }

    public boolean expanded() {
        return expanded;
    }

    /** Game elements showing right now that cards at their default spot move out of the way of. */
    public void setKeepClear(Set<VanillaElement> elements) {
        if (!keepClear.equals(elements)) {
            keepClear = Set.copyOf(elements);
            placementsDirty = true;
        }
    }

    /**
     * Places on the screen, in GUI pixels, that cards at their default spot keep out of: the scoreboard, the
     * bars at the bottom, the chat's newest lines. Cards docked to the bars stay where they are.
     */
    public void setReserved(List<Rect> places) {
        if (!reserved.equals(places)) {
            reserved = List.copyOf(places);
            placementsDirty = true;
        }
    }

    /**
     * What lies over the HUD now, in GUI pixels (the open chat, the dialogue box): a card it would cover, even
     * in part, fades out until it is gone. The card keeps its place and counts as shown.
     */
    public void setCovers(List<Rect> places) {
        covers = List.copyOf(places);
    }

    private boolean covered(Slot slot, HudSpace space) {
        if (covers.isEmpty() || focus != null || alert(slot)) {
            return false;
        }
        Rect card = new Rect(space.toGui(slot.drawX), space.toGui(slot.drawY),
                space.toGui(slot.size.width() * slot.scale), space.toGui(slot.size.height() * slot.scale));
        for (int i = 0; i < covers.size(); i++) {
            if (card.intersects(covers.get(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Focus mode for the guided playtest: with a list, only those cards show (whether or not they are
     * active), every line of them, stacked in list order in one column at the top left, so nothing
     * overlaps; every other card is hidden. {@code null} ends it and the HUD is as before.
     */
    public void setFocus(List<Id> ids) {
        List<Id> next = ids == null ? null : List.copyOf(new java.util.LinkedHashSet<>(ids));
        if (Objects.equals(next, focus)) {
            return;
        }
        focus = next;
        for (Slot slot : order) {
            slot.redo();
        }
        placementsDirty = true;
    }

    public List<Id> focus() {
        return focus;
    }

    private boolean focused(Slot slot) {
        return focus != null && focus.contains(slot.widget.id());
    }

    /** The pop-ups at the top right. */
    private static final Id NEWS = Id.of("sbu.alert.toast");
    private final NewsRoll newsRoll = new NewsRoll();
    private BooleanSupplier newsUnrolls = () -> false;

    /** Whether small notices unroll from the edge instead of standing as cards. */
    public void setNewsUnrolls(BooleanSupplier unrolls) {
        newsUnrolls = Objects.requireNonNull(unrolls);
    }

    /**
     * Alert banners, lines and toasts stay where they are in focus mode: a playtest step often
     * checks an alert, and hiding them made working features look broken (playtest, 2026-12-17).
     */
    private static boolean alert(Slot slot) {
        return slot.widget.id().value().startsWith("sbu.alert");
    }

    /**
     * The card under the pointer while the chat is open (round 5), or {@code null}: it opens like
     * the details key (up to four lines), its content reads {@link HudWidget#HOVERED} as true, and a handle
     * under it says it opens further (a click cycles its choice).
     */
    public void setHovered(Id widget) {
        if (Objects.equals(widget, hovered)) {
            return;
        }
        Slot before = hovered == null ? null : slots.get(hovered);
        hovered = widget;
        Slot after = widget == null ? null : slots.get(widget);
        for (Slot slot : new Slot[] {before, after}) {
            if (slot != null) {
                slot.redo();
                slot.activeAt = now(); // leaving the pointer keeps it a moment, like any change
            }
        }
        placementsDirty = true;
    }

    public Id hovered() {
        return hovered;
    }

    /** Refresh only cards that consulted the optional screen signal, without waking idle cards. */
    public void setChatOpen(boolean open) {
        if (chatOpen == open) return;
        chatOpen = open;
        for (Slot slot : order) {
            if (slot.readsChatOpen) slot.redo();
        }
    }

    /**
     * The card at a point in layout units, the last drawn on top; empty where there is none (or a
     * card is fading out).
     */
    public Optional<Id> cardAt(float x, float y) {
        Id found = null;
        for (Slot slot : order) {
            if (presence(slot) < 1 || !slot.visible || slot.drawList.isEmpty()) {
                continue;
            }
            float w = slot.size.width() * slot.scale;
            float h = slot.size.height() * slot.scale;
            if (x >= slot.drawX && x < slot.drawX + w && y >= slot.drawY && y < slot.drawY + h) {
                found = slot.widget.id();
            }
        }
        return Optional.ofNullable(found);
    }

    /** Runs the card's click action (round 5); false when it has none. Client thread. */
    public boolean click(Id widget) {
        Slot slot = slots.get(widget);
        if (slot == null || slot.widget.click() == null) {
            return false;
        }
        try {
            slot.widget.click().run();
        } catch (RuntimeException | LinkageError | AssertionError e) {
            errors.report(widget, "handling a click on a HUD widget", e);
        }
        slot.redo();
        slot.activeAt = now();
        return true;
    }

    /** Wakes every When-active card as if its values had just changed. */
    public void wake() {
        double now = now();
        for (Slot slot : order) {
            slot.activeAt = now;
        }
    }

    /** Wakes these When-active cards as if their activity values had just changed. */
    public void wake(Set<Id> widgets) {
        double now = now();
        for (Slot slot : order) {
            if (widgets.contains(slot.widget.id())) {
                slot.activeAt = now;
            }
        }
    }

    /**
     * Draws the given widgets from their preview values (laid over the live ones) instead of only
     * live values, so a showcase shows real cards with sample data. Empty set: live values only.
     */
    public void preview(Set<Id> widgets) {
        previewing = Set.copyOf(widgets);
        for (Slot slot : order) {
            slot.redo();
        }
        wake(previewing); // the showcased cards, as if their values had just changed
    }

    /**
     * Where each card is drawn this frame, in layout units after its own scale, for every card
     * that is on screen (fully or fading). For the density budget (under 8 % of the screen).
     */
    public Map<Id, Rect> drawnRects() {
        Map<Id, Rect> out = new LinkedHashMap<>();
        for (Slot slot : order) {
            boolean on = clock == null ? slot.visible && !slot.drawList.isEmpty()
                    : presence(slot) > 0;
            if (on) {
                out.put(slot.widget.id(), new Rect(slot.drawX, slot.drawY, slot.size.width() * slot.scale,
                        slot.size.height() * slot.scale));
            }
        }
        return out;
    }

    /** Where one card is drawn, in layout space, or null while it is not on screen. */
    public Rect drawn(Id widget) {
        Slot slot = slots.get(widget);
        return slot == null || presence(slot) <= 0 || slot.size.width() <= 0 ? null : new Rect(slot.drawX, slot.drawY,
                slot.size.width() * slot.scale, slot.size.height() * slot.scale);
    }

    /**
     * How many card surfaces are on screen: a joined stack counts once (round 3, density first:
     * the default Garden visit shows 2).
     */
    public int panels() {
        Set<Id> cards = drawnRects().keySet();
        int count = 0;
        Set<Slot> counted = new HashSet<>();
        for (Panel panel : joined) {
            boolean any = false;
            for (Slot s : panel.members) {
                counted.add(s);
                any |= cards.contains(s.widget.id());
            }
            if (any) {
                count++;
            }
        }
        for (Slot slot : order) {
            if (!counted.contains(slot) && cards.contains(slot.widget.id())) {
                count++;
            }
        }
        return count;
    }

    /**
     * The share of the screen the cards on screen cover, 0 to 1 (density first: the default
     * layout stays under 0.08). Zero before the first frame.
     */
    public float coverage() {
        if (lastSpace == null) {
            return 0;
        }
        Rect screen = lastSpace.screen();
        float area = 0;
        for (Rect r : drawnRects().values()) {
            area += r.width() * r.height();
        }
        return screen.width() * screen.height() <= 0 ? 0 : area / (screen.width() * screen.height());
    }

    private double now() {
        return clock != null ? clock.now() : 0;
    }

    /**
     * The card under the pointer opens where it is: larger, it may have no room there any more, but it never jumps
     * away from the pointer that opened it.
     */
    private static Rect stay(Slot slot, Rect wants, Rect screen) {
        Rect was = new Rect(slot.drawX, slot.drawY, slot.placedWidth, slot.placedHeight);
        if (!slot.visible || was.width() <= 0 || was.height() <= 0 || wants.intersects(was)) {
            return wants;
        }
        float x = was.centerX() > screen.centerX() ? was.right() - wants.width() : was.x();
        return PlacementResolver.clamp(wants.withPosition(x, was.y()), screen);
    }

    /** True while a When-active card has had a change within the idle time, or must show anyway. */
    private boolean awake(Slot slot) {
        if (focus != null && !alert(slot)) {
            return focused(slot);
        }
        return slot.show == Show.ALWAYS || expanded || (held && slot.fromHeld) || slot.alert || slot.happening || clock == null
                || slot.widget.id().equals(hovered)
                || now() - slot.activeAt < HudWidget.IDLE_SECONDS * 1000.0;
    }

    /** How many times content functions have run, for tests and the profiler. */
    public long builds() {
        return builds;
    }

    /**
     * Draws the HUD. Call once per frame from the platform's HUD layer.
     *
     * @param space the screen and scale, from {@link HudSpace#of}
     * @param vanillaGui where the vanilla HUD elements are this frame, in GUI pixels
     * @param context the current layout context (island and so on), or {@code null}
     */
    public void frame(Painter painter, HudSpace space, Map<VanillaElement, Rect> vanillaGui, Id context) {
        panels.clear();
        boardGoesOn = false;
        for (int i = 0; i < order.size(); i++) {
            Slot slot = order.get(i);
            if (slot.resting()) {
                continue; // no space, no turn and nothing to draw, whatever its values do
            }
            if (slot.dirty) {
                slot.rebuild();
            }
            // A card going idle or waking frees or takes its place, so a stack closes the gap.
            boolean awake = awake(slot);
            if (awake != slot.placedAwake) {
                slot.placedAwake = awake;
                if (slot.size.width() != 0 && slot.size.height() != 0) { // an empty card never takes a place
                    placementsDirty = true;
                }
            }
        }
        if (placementsDirty || layoutRevision != layout.revision() || !space.equals(lastSpace)
                || !Objects.equals(context, lastContext) || !vanillaGui.equals(lastVanilla)) {
            resolve(space, vanillaGui, context);
        }
        if (clock != null) {
            for (int i = 0; i < order.size(); i++) {
                Slot slot = order.get(i);
                boolean covered = covered(slot, space);
                if (covered != slot.covered) {
                    slot.covered = covered;
                    if (slot.uncovered == null) {
                        slot.uncovered = new Tween(clock, 1);
                    }
                    slot.uncovered.animateTo(covered ? 0 : 1, theme.number(ThemeTokens.DURATION_EXIT, 0), covered ? EXIT : ENTER);
                }
            }
        }
        for (int i = 0; i < joined.size(); i++) {
            paintJoined(joined.get(i), painter, space);
        }
        for (int i = 0; i < order.size(); i++) {
            Slot slot = order.get(i);
            if (clock == null) {
                if (!slot.visible || slot.drawList.isEmpty()) {
                    continue;
                }
                painter.pushTransform(space.toGui(slot.drawX), space.toGui(slot.drawY), space.factor() * slot.scale);
                slot.drawList.replay(painter);
                handle(slot, painter);
                painter.popTransform();
                note(slot, space.toGui(slot.drawX), space.toGui(slot.drawY), slot.size.width(), slot.size.height(),
                        space.factor() * slot.scale, 1);
            } else {
                animated(slot, painter, space);
            }
        }
        if (season != null) {
            dress(painter);
        }
    }

    /** Draws one widget with its enter, exit and glide motion. */
    private void animated(Slot slot, Painter painter, HudSpace space) {
        if (slot.off && slot.presence == null) {
            return; // it has not been on screen
        }
        boolean present = slot.visible && !slot.drawList.isEmpty();
        boolean want = present && awake(slot);
        if (slot.presence == null) {
            slot.presence = new Tween(clock, 0);
            slot.glideX = new Tween(clock, slot.drawX);
            slot.glideY = new Tween(clock, slot.drawY);
            slot.shownWidth = new Tween(clock, slot.size.width());
            slot.shownHeight = new Tween(clock, slot.size.height());
            slot.away = new Tween(clock, 1);
        }
        if (want != slot.shown) {
            slot.report(want);
            if (want && slot.presence.value() <= 0) {
                // Appearing from nothing: start where it belongs, no glide from an old place.
                slot.glideX.set(slot.drawX);
                slot.glideY.set(slot.drawY);
                slot.shownWidth.set(slot.size.width());
                slot.shownHeight.set(slot.size.height());
                slot.away.set(swapping(slot) ? 0 : 1);
                slot.change.reset();
                slot.landsAt = clock.now();
            }
            // Going idle fades slowly (duration_slow); disappearing for good fades fast (duration_exit).
            String leave = present ? ThemeTokens.DURATION_SLOW : ThemeTokens.DURATION_EXIT;
            double fade = theme.number(want ? ThemeTokens.DURATION : leave, 0);
            MotionStyle style = clock.style();
            // Only the calm slide comes out of thin air; the others are solid almost at once.
            slot.presence.animateTo(want ? 1 : 0, want && style != MotionStyle.SLIDE ? Math.min(fade, SOLID_MS) : fade,
                    want ? ENTER : EXIT);
            slot.away.animateTo(want || swapping(slot) ? 0 : 1, want && fade > 0 ? style.ms(Motion.CARD_MS) : fade,
                    want ? style.curve(ENTER) : EXIT);
        }
        float p = presence(slot);
        if (p <= 0) {
            return;
        }
        if (want) {
            double glide = theme.number(ThemeTokens.DURATION_SLOW, 0);
            slot.glideX.animateTo(slot.drawX, glide, GLIDE);
            slot.glideY.animateTo(slot.drawY, glide, GLIDE);
            slot.shownWidth.animateTo(slot.size.width(), glide, GLIDE);
            slot.shownHeight.animateTo(slot.size.height(), glide, GLIDE);
        }
        if (slot.widget.id().equals(NEWS) && newsUnrolls.getAsBoolean() && (!want || newsRoll.paint(painter, slot.drawList,
                values, measurer, theme, clock, space.toGui(slot.drawX), space.toGui(slot.drawY), space.factor() * slot.scale,
                slot.size.width(), space.guiWidth()))) {
            return; // the blocks have their own way in and out
        }
        boolean ghost = slot.drawList.isEmpty();
        DrawList list = ghost ? slot.ghostList : slot.drawList;
        if (list.isEmpty()) {
            return;
        }
        // A card in a joined stack moves with the stack's panel.
        float away = slot.bare ? slot.groupAway : slot.away.value();
        float x = space.toGui(settling(slot.glideX)) + away(slot, away, true);
        float y = space.toGui(settling(slot.glideY)) + away(slot, away, false);
        Painter target = p >= 1 ? painter : fader.wrap(painter, p);
        target.pushTransform(x, y, space.factor() * slot.scale);
        boolean uncovered = uncovering(away);
        if (uncovered) {
            entrance.uncover(target, 1 - away, side(slot), new Rect(0, 0, slot.size.width(), slot.size.height()), 2,
                    Surfaces.pixel(theme));
        }
        double now = clock.now();
        ListChange change = !ghost && !clock.reducedMotion() && slot.change.moving(now) ? slot.change : null;
        if (ghost || slot.shownWidth.isDone() && slot.shownHeight.isDone()) {
            list.replay(target, change, now, landed(slot, list, now));
        } else {
            Painter sized = sizer.begin(target, slot.size.width(), slot.size.height(), settling(slot.shownWidth),
                    settling(slot.shownHeight));
            list.replay(sized, change, now, landed(slot, list, now));
            sizer.end();
        }
        handle(slot, target);
        if (uncovered) {
            entrance.end(target, theme);
        }
        target.popTransform();
        if (!ghost) {
            note(slot, x, y, settling(slot.shownWidth), settling(slot.shownHeight), space.factor() * slot.scale,
                    uncovered ? p * (1 - away) : p);
        }
    }

    /**
     * How long ago the item of a card began to fall into its slot, or to be shown off. It goes on counting after the end
     * and while the card fades: a door that closed stays closed.
     */
    private double landed(Slot slot, DrawList list, double now) {
        return list.landing() == null || clock.reducedMotion() ? Landing.DONE : now - slot.landsAt;
    }

    private boolean landing(Slot slot, double now) {
        return slot.drawList.landing() != null && !clock.reducedMotion() && now - slot.landsAt < slot.drawList.landingMs();
    }

    /** Where a gliding edge is, in the steps the look moves in; its exact place once it rests. */
    private float settling(Tween glide) {
        return glide.isDone() ? glide.target()
                : glide.target() + Motion.px(glide.value() - glide.target(), Surfaces.pixel(theme));
    }

    /**
     * How far a card that is {@code away} (1 to 0, a little less while it swings back) still has to go, in GUI
     * pixels, as the player's {@link MotionStyle} moves it.
     */
    private float away(Slot slot, float away, boolean sideways) {
        if (away == 0 || lastSpace == null) {
            return 0;
        }
        MotionStyle style = clock.style();
        return Motion.px(sideways ? style.cardX(away, side(slot)) : style.cardY(away, side(slot), !slot.shown),
                Surfaces.pixel(theme));
    }

    /** The side of the screen a card stands on: -1 the left, 1 the right, 0 the middle, where neither is its own. */
    private int side(Slot slot) {
        if (lastSpace == null) {
            return 0;
        }
        Rect screen = lastSpace.screen();
        float middle = (slot.drawX + slot.size.width() * slot.scale / 2 - screen.x()) / Math.max(1, screen.width());
        return middle < 0.4f ? -1 : middle > 0.6f ? 1 : 0;
    }

    /** Whether another card of its place is on screen: they take turns in place, like pages of one card. */
    private boolean swapping(Slot slot) {
        List<Slot> cards = focus == null ? places().get(slot.place()) : null;
        if (cards == null) {
            return false;
        }
        for (int i = 0; i < cards.size(); i++) {
            Slot other = cards.get(i);
            if (other != slot && (presence(other) > 0 || other.visible && !other.drawList.isEmpty() && awake(other))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The hover handle (round 5, "some UI showing it is expandable"): a hairline in the accent
     * around the hovered card and a small tab under its foot with a chevron, drawn in the card's
     * own units. Cards with a click action only show the tab; every hovered card gets the outline.
     */
    private void handle(Slot slot, Painter painter) {
        if (!slot.widget.id().equals(hovered) || slot.size.width() <= 0) {
            return;
        }
        float w = slot.size.width();
        float h = slot.size.height();
        float radius = Surfaces.hudRadius(theme);
        int accent = theme.color(ThemeTokens.ACCENT);
        painter.strokeRect(0, 0, w, h, 1, radius, (accent & 0xFFFFFF) | 0x99 << 24);
        if (slot.widget.click() == null) {
            return;
        }
        float tabW = 16;
        float tabH = 6;
        float tx = Math.round((w - tabW) / 2);
        float ty = h - 1;
        int fill = theme.color(ThemeTokens.HUD_BACKGROUND) | 0xFF000000;
        painter.fillRect(tx, ty, tabW, tabH, Math.min(3, radius), fill);
        painter.strokeRect(tx, ty, tabW, tabH, 1, Math.min(3, radius), (accent & 0xFFFFFF) | 0x99 << 24);
        // A chevron pointing down: two strokes of small squares, 6 wide and 3 tall.
        int ink = theme.color(ThemeTokens.ACCENT_TEXT);
        float cx = tx + tabW / 2;
        float cy = ty + 1.5f;
        for (float d = 0; d <= 2.5f; d += 0.5f) {
            painter.fillRect(cx - 3 + d, cy + d * 0.8f, 1, 1, 0, ink);
            painter.fillRect(cx + 2 - d, cy + d * 0.8f, 1, 1, 0, ink);
        }
    }

    /** How much of a card shows this frame: its fade, or 1 or 0 without motion. */
    private float presence(Slot slot) {
        if (clock == null || slot.presence == null) {
            return clock == null && slot.visible && !slot.drawList.isEmpty() ? 1 : 0;
        }
        return slot.uncovered == null ? slot.presence.value() : slot.presence.value() * slot.uncovered.value();
    }

    /** Whether the cards right under our scoreboard were drawn as one piece with it in the last frame. */
    public boolean boardGoesOn() {
        return boardGoesOn;
    }

    /** Whether this place is right under our scoreboard. */
    private boolean underBoard(float left, float right, float top) {
        return board != null && Math.abs(top - board.bottom()) < 3 && left < board.right() && right > board.x();
    }

    /**
     * The shared panel of a joined stack: one HUD card surface around every member that shows,
     * its foot gliding up as a fading member leaves, and a hairline divider where two members
     * meet. The members draw their content over it without their own panel.
     */
    private void paintJoined(Panel panel, Painter painter, HudSpace space) {
        List<Slot> group = panel.members;
        int fill = theme.color(ThemeTokens.HUD_BACKGROUND);
        if (fill >>> 24 == 0 && !panel.onBoard()) {
            return;
        }
        float left = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float top = Float.NaN;
        float bottom = Float.NaN;
        float alpha = 0;
        float k = 1;
        // The panel comes in from the side only as a whole: a card joining one that stands just fades in.
        float away = 1;
        for (int i = 0; i < group.size(); i++) {
            Slot s = group.get(i);
            float p = presence(s);
            if (p <= 0 || width(s) <= 0) {
                continue;
            }
            float own = s.away != null ? s.away.value() : 0;
            away = Math.abs(own) < Math.abs(away) ? own : away;
            k = space.factor() * s.scale;
            float x = space.toGui(s.glideX != null ? settling(s.glideX) : s.drawX);
            float y = space.toGui(s.glideY != null ? settling(s.glideY) : s.drawY);
            float foot = y + height(s) * k;
            left = Math.min(left, x);
            right = Math.max(right, x + width(s) * k);
            if (Float.isNaN(top)) {
                top = y;
                bottom = foot;
            } else {
                top = Math.min(top, y);
                bottom = foot > bottom ? bottom + (foot - bottom) * Math.min(1, p) : bottom;
            }
            alpha = Math.max(alpha, p);
        }
        for (int i = 0; i < group.size(); i++) {
            group.get(i).groupAway = away;
        }
        if (Float.isNaN(top) || alpha <= 0) {
            return;
        }
        left += away(group.getFirst(), away, true);
        right += away(group.getFirst(), away, true);
        top += away(group.getFirst(), away, false);
        bottom += away(group.getFirst(), away, false);
        if (season != null) {
            // Right under our scoreboard it is the same block: the holiday lies on the top of that, not on the seam.
            boolean seam = panel.dock && underBoard(left, right, top);
            boolean edged = panel.onBoard() || cardLook != CardLook.BARE;
            panels.add(new Edge(left, top, right - left, bottom - top, k, uncovering(away) ? alpha * (1 - away) : alpha,
                    false, edged && !seam, panels.size()));
        }
        boolean uncovered = uncovering(away);
        if (uncovered) {
            entrance.uncover(painter, 1 - away, side(group.getFirst()), new Rect(left, top, right - left, bottom - top), 2,
                    Surfaces.pixel(theme));
        }
        paintPiece(panel, painter, space, left, right, top, bottom, alpha, k, fill);
        if (uncovered) {
            entrance.end(painter, theme);
        }
    }

    /** Whether a panel that is {@code away} is being uncovered, instead of moving to its place. */
    private boolean uncovering(float away) {
        return away > 0 && clock.style() == MotionStyle.PAGE;
    }

    private void paintPiece(Panel panel, Painter painter, HudSpace space, float left, float right, float top, float bottom,
                            float alpha, float k, int fill) {
        if (!panel.dock) {
            paintPanel(panel, painter, space, left, right, top, bottom, alpha, k, fill);
            return;
        }
        boolean seam = panel.onBoard() && underBoard(left, right, top);
        boardGoesOn |= seam && boardCards.look() != BoardLook.TILES;
        // A docked panel stands for minutes: once nothing moves it is recorded and only replayed.
        if (panel.stands(theme, left, right, top, bottom, alpha, k, space.factor(), seam ? 1 : 0)) {
            if (panel.list.isEmpty()) {
                paintPanel(panel, panel.list, space, left, right, top, bottom, alpha, k, fill);
            }
            panel.list.replay(painter);
        } else {
            panel.list.clear();
            paintPanel(panel, painter, space, left, right, top, bottom, alpha, k, fill);
        }
    }

    private void paintPanel(Panel panel, Painter painter, HudSpace space, float left, float right, float top, float bottom,
                            float alpha, float k, int fill) {
        List<Slot> group = panel.members;
        float away = group.getFirst().groupAway;
        Painter target = alpha >= 1 ? painter : fader.wrap(painter, alpha);
        float r = Surfaces.hudRadius(theme) * k;
        float w = right - left;
        float h = bottom - top;
        boolean lines = panel.onBoard();
        if (lines) {
            // Right under the scoreboard it goes on from there, over the seam between the two.
            float seam = underBoard(left, right, top) ? Dock.LINE * space.factor() : 0;
            boardCards.surface(target, theme, left, top, w, h, seam, k);
            if (seam > 0) {
                boardCards.divider(target, theme, left, top - seam, w, k);
            }
        } else if (panel.dock && !cardLook.panel()) {
            return; // one column, and nothing behind it
        } else {
            Surfaces.fill(target, theme, Surfaces.Kind.HUD, left, top, w, h, r, fill);
            Surfaces.hudEdge(target, theme, left, top, w, h, r, theme.color(ThemeTokens.HUD_BORDER));
        }
        // Hairlines between members, centred in the gap, inset by the card padding.
        int divider = theme.color(ThemeTokens.HUD_BORDER);
        float inset = theme.number(ThemeTokens.HUD_PADDING, 6) * k;
        float scale = Math.max(1, space.guiScale());
        float previousFoot = Float.NaN;
        float before = 0; // how much of a card above shows
        for (int i = 0; i < group.size(); i++) {
            Slot s = group.get(i);
            float p = presence(s);
            if (p <= 0 || width(s) <= 0) {
                continue;
            }
            float y = space.toGui(s.glideY != null ? settling(s.glideY) : s.drawY) + away(group.getFirst(), away, false);
            if (panel.dock) {
                float shows = Math.min(alpha, Math.min(p, before));
                if (shows > 0 && y > top) {
                    float line = Dock.LINE * space.factor();
                    if (lines) {
                        boardCards.divider(shows >= 1 ? painter : fader.wrap(painter, shows), theme, left, y - line, w, k);
                        before = Math.max(before, p);
                        continue;
                    }
                    (shows >= 1 ? painter : fader.wrap(painter, shows)).fillRect(left, y - line, w, line, 0,
                            Surfaces.hudDivider(theme));
                }
                before = Math.max(before, p);
                continue;
            }
            if (!Float.isNaN(previousFoot) && y >= previousFoot) {
                float line = Math.round((previousFoot + y) / 2 * scale) / scale;
                Painter faded = p >= 1 ? target : fader.wrap(painter, Math.min(alpha, p));
                Surfaces.line(faded, theme, left + inset, line, w - 2 * inset, 0, divider);
            }
            previousFoot = y + height(s) * k;
        }
    }

    /** A card's width this frame; one that became empty keeps its last while it fades. */
    private float width(Slot slot) {
        return slot.shownWidth != null ? settling(slot.shownWidth) : slot.size.width();
    }

    /** Cards that share one panel, from top to bottom. */
    private final class Panel {
        final List<Slot> members;
        /** A run of a docked column, which is a panel also with one card. */
        final boolean dock;
        final DrawList list = new DrawList();
        private float[] last = new float[0];
        private Theme lastTheme;

        Panel(List<Slot> members, boolean dock) {
            this.members = members;
            this.dock = dock;
        }

        /** Whether its cards are lines of our scoreboard. */
        boolean onBoard() {
            return dock && boardCards != null && members.getFirst().onBoard;
        }

        /** Whether it is drawn exactly as in the frame before. */
        boolean stands(Theme theme, float... frame) {
            int size = frame.length + 2 * members.size();
            boolean same = last.length == size && lastTheme == theme;
            if (last.length != size) {
                last = new float[size];
            }
            lastTheme = theme;
            int at = 0;
            for (float value : frame) {
                same &= last[at] == value;
                last[at++] = value;
            }
            for (int i = 0; i < members.size(); i++) {
                Slot s = members.get(i);
                float y = s.glideY != null ? settling(s.glideY) : s.drawY;
                float p = width(s) <= 0 ? 0 : presence(s);
                same &= last[at] == y && last[at + 1] == p;
                last[at++] = y;
                last[at++] = p;
            }
            return same;
        }
    }

    /** A card's height this frame, on its way while a line comes or goes. */
    private float height(Slot slot) {
        return slot.shownHeight != null ? settling(slot.shownHeight) : slot.size.height();
    }

    /** True while any widget is still moving or fading, so a caller can keep drawing. */
    public boolean animating() {
        if (clock == null) {
            return false;
        }
        for (Slot slot : order) {
            if (slot.presence != null && (!slot.presence.isDone() || slot.uncovered != null && !slot.uncovered.isDone()
                    || !slot.glideX.isDone() || !slot.glideY.isDone()
                    || !slot.shownWidth.isDone() || !slot.shownHeight.isDone() || !slot.away.isDone()
                    || slot.change.moving(clock.now()) || landing(slot, clock.now()))) {
                return true;
            }
        }
        return false;
    }

    private void resolve(HudSpace space, Map<VanillaElement, Rect> vanillaGui, Id context) {
        layoutRevision = layout.revision();
        lastSpace = space;
        lastContext = context;
        lastVanilla = vanillaGui.isEmpty() ? Map.of() : Map.copyOf(vanillaGui);
        placementsDirty = false;
        for (int i = 0; i < order.size(); i++) {
            Slot slot = order.get(i);
            slot.fromHeld = held && HeldLayer.fromHeld(layout, slot.widget.id(), context);
            if (held && slot.dirty) {
                slot.returning = slot.off;
                slot.rebuild(); // its warning decides which entry counts
                slot.returning = false;
            }
            WidgetLayout entry = slot.entry(context);
            boolean apart = !slot.widget.place().equals(slot.widget.id())
                    && !CardFlow.untouched(entry.placement(), defaultPlacement(slot.widget.id()));
            boolean active = !apart && focus == null && !expanded && !(held && slot.fromHeld) && slot.widget.shownByDefault()
                    && CardPlaces.active(slot.widget.place()) && unmoved(slot.widget.place(), context);
            if (apart != slot.apart || active != slot.active) {
                slot.apart = apart;
                slot.active = active;
                placesDirty = true;
            }
            if (!entry.style().equals(slot.style)) {
                slot.style = entry.style();
                slot.redo();
            }
            // The held layer goes by a card's warnings, so while it shows every card is built.
            boolean wasOff = slot.off;
            slot.off = entry.hidden() && !held && !focused(slot);
            if (slot.dirty && !slot.resting()) {
                slot.returning = wasOff;
                slot.rebuild();
                slot.returning = false;
            }
            slot.gone = entry.hidden() && !focused(slot) || slot.size.width() == 0 || slot.size.height() == 0;
            slot.show = entry.show() != null ? entry.show() : slot.widget.show();
            slot.placedAwake = awake(slot);
            slot.seat.id = null;
        }
        // Cards that take turns are one card for everything below: the place stands in for whose turn it is.
        seats.clear();
        for (int i = 0; i < order.size(); i++) {
            Slot slot = order.get(i);
            if (focus != null || !places().containsKey(slot.place())) {
                seats.add(slot.seat.of(slot.widget.id(), onSmallScreen(slot, space)));
                continue;
            }
            Id place = slot.place();
            Slot front = slot.turnTaken ? null : front(place);
            if (front == null) {
                slot.turnTaken = false;
                continue;
            }
            for (Slot card : places().get(place)) {
                card.turnTaken = card != slot;
            }
            seats.add(front.seat.of(place, front.entry.placedLike(entryFor(place, front, context))));
        }
        StandIns away = standIns(context).sharing(layout.cardScale());
        standIns = away.placements();
        // A card that shows nothing matters only while it fades and as the spot another one is placed against.
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            if (!seat.slot.gone || clock != null && presence(seat.slot) > 0) {
                need(seat);
            }
        }
        seats.removeIf(seat -> {
            if (!seat.needed && seat.slot.stretch != 0) {
                seat.slot.stretch = 0;
                seat.slot.restretch();
            }
            return !seat.needed;
        });
        dock(away, space);
        stretchStacks();
        if (dock != null) {
            placementsDirty = false; // the sizes that changed since are the ones used below
        }
        // Earlier cards keep their spot (CardFlow.settle); shared places make room for all the others.
        Map<Id, Size> sizes = new LinkedHashMap<>();
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            if (focus != null || !places().containsKey(seat.id)) {
                sizes.put(seat.id, seat.slot.size);
            }
        }
        // An idle card keeps its fade but takes no space, so the cards under it move up (round 4).
        Set<Id> asleep = new HashSet<>();
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            sizes.putIfAbsent(seat.id, seat.slot.size);
            if (seat.slot.gone || !seat.slot.placedAwake) {
                asleep.add(seat.id);
            }
        }
        for (Id id : standIns.keySet()) {
            sizes.put(id, Size.ZERO);
            asleep.add(id);
        }
        Map<VanillaElement, Rect> vanilla = new HashMap<>();
        vanillaGui.forEach((k, v) -> vanilla.put(k, space.toLayout(v)));
        Rect screen = space.screen();
        Map<Id, Rect> rects = PlacementResolver.resolve(this::placementOf, sizes, asleep, screen, vanilla);
        if (focus == null) {
            // Cards still at their default spot make room for each other and for placed ones (round 8).
            Set<Id> free = new HashSet<>();
            Set<Id> bars = new HashSet<>();
            Set<Id> loose = new HashSet<>();
            for (int i = 0; i < seats.size(); i++) {
                Seat seat = seats.get(i);
                if (alert(seat.slot)) {
                    loose.add(seat.id);
                } else if (!CardFlow.aimed(seat.entry.placement())
                        && CardFlow.untouched(seat.entry.placement(), defaultPlacement(seat.id))) {
                    free.add(seat.id);
                    if (CardFlow.docked(seat.entry.placement())) {
                        bars.add(seat.id);
                    }
                }
            }
            for (Id id : away.untouched()) {
                free.add(id);
                if (CardFlow.docked(placementOf(id))) {
                    bars.add(id);
                }
            }
            List<Id> settled = new ArrayList<>(away.order());
            settled.retainAll(sizes.keySet());
            ToDoubleFunction<Id> hang = id -> {
                Seat seat = seat(id);
                return seat != null && seat.slot.hangs ? CardLook.BADGE_OUT * seat.entry.placement().scale() : 0;
            };
            List<Rect> fixed = Stream.concat(Stream.of(CardFlow.sight(screen)),
                    keepClear.stream().map(vanilla::get).filter(Objects::nonNull)).toList();
            Dock.Scene asked = new Dock.Scene(settled, this::placementOf, docked,
                    id -> seat(id) != null && seat(id).slot.dockable(), dockWidths, free, bars, loose, fixed,
                    reserved.stream().map(space::toLayout).toList(), hang,
                    board == null ? null : space.toLayout(board), screen);
            if (hovered == null) { // a card that opens under the pointer moves nothing
                float low = Dock.foot(rects, asked);
                boardFoot = Float.isInfinite(low) ? low : space.toGui(low);
            }
            float foot = Float.isInfinite(boardFoot) ? boardFoot : space.toLayout(boardFoot);
            // The board follows within a tick; the cards already stand where they will hang.
            Dock.Scene scene = Dock.lifted(asked, rects, foot, asleep.contains(NEWS) ? null : rects.get(NEWS));
            List<Rect> kept = scene.reserved();
            Dock.aside(rects, scene);
            java.util.function.UnaryOperator<Map<Id, Rect>> again =
                    known -> PlacementResolver.resolve(this::placementOf, sizes, asleep, screen, vanilla, known);
            List<List<Id>> runs = docked.isEmpty() ? null : Dock.flow(rects, scene, again, false);
            if (runs == null) {
                Map<Id, Rect> columns = docked.isEmpty() ? null : new HashMap<>(rects);
                CardFlow.flow(rects, settled, this::placementOf, free, bars, loose, fixed, kept, hang, screen);
                if (columns != null && Dock.crowded(rects, scene, true)) {
                    runs = Dock.flow(columns, scene, again, true); // it is full either way: then in good order
                    if (runs != null) {
                        rects.putAll(columns);
                    }
                }
            }
            CardFlow.clearSight(rects, free, screen);
            if (runs != null) {
                for (List<Id> run : runs) {
                    List<Slot> members = new ArrayList<>(run.size());
                    for (Id id : run) {
                        if (seat(id) != null) {
                            members.add(seat(id).slot);
                        }
                    }
                    if (!members.isEmpty()) {
                        joined.add(new Panel(members, true));
                    }
                }
            }
            // News at its own place steps under what the game draws at the top (a boss bar with its name), never onto it.
            Rect news = rects.get(NEWS);
            if (news != null && news.width() > 0 && !asleep.contains(NEWS)
                    && CardFlow.untouched(placementOf(NEWS), defaultPlacement(NEWS))) {
                for (VanillaElement element : keepClear) {
                    Rect taken = vanilla.get(element);
                    if (taken != null && news.intersects(taken)) {
                        news = news.withPosition(news.x(), taken.bottom() + CardFlow.GAP);
                    }
                }
                rects.put(NEWS, news);
            }
            if (news != null && !asleep.contains(NEWS)) {
                CardFlow.clearNews(rects, free, asleep, NEWS, screen);
            }
        }
        if (focus != null) {
            // Columns from the top left, in focus order: a card that would run off the bottom starts
            // the next column, so nothing overlaps whatever the saved layout.
            float x = screen.x() + COLUMN_MARGIN;
            float y = screen.y() + COLUMN_MARGIN;
            float columnWidth = 0;
            for (Id id : focus) {
                Slot slot = slots.get(id);
                if (slot == null || slot.gone) {
                    continue;
                }
                Size size = slot.size;
                if (y > screen.y() + COLUMN_MARGIN && y + size.height() > screen.y() + screen.height() - COLUMN_MARGIN) {
                    x += columnWidth + COLUMN_GAP;
                    y = screen.y() + COLUMN_MARGIN;
                    columnWidth = 0;
                }
                rects.put(id, new Rect(x, y, size.width(), size.height()));
                y += size.height() + COLUMN_GAP;
                columnWidth = Math.max(columnWidth, size.width());
            }
        }
        for (Slot slot : order) {
            if (slot.seat.id == null || !slot.seat.needed) {
                slot.visible = false; // empty, or another card has its turn here: this one fades where it was
                continue;
            }
            Rect clamped = PlacementResolver.clamp(rects.get(slot.seat.id), screen);
            if (slot.widget.id().equals(hovered)) {
                clamped = stay(slot, clamped, screen);
            }
            slot.placedWidth = clamped.width();
            slot.placedHeight = clamped.height();
            slot.visible = !slot.gone && (focus == null || focused(slot) || alert(slot));
            slot.drawX = clamped.x();
            slot.drawY = clamped.y();
            slot.scale = focused(slot) ? 1 : slot.seat.entry.placement().scale();
        }
        if (clock == null) {
            for (Slot slot : order) {
                if (slot.visibility != null && slot.shown != onScreen(slot.widget.id())) slot.report(!slot.shown);
            }
        }
        for (Panel panel : joined) {
            if (!panel.dock) {
                panel.members.sort(java.util.Comparator.comparingDouble(s -> s.drawY));
            }
        }
        // A stack that had to split around a placed card is not one panel any more.
        joined.removeIf(panel -> {
            if (panel.dock) {
                return false;
            }
            boolean split = false;
            Slot above = null;
            for (Slot slot : panel.members) {
                if (asleep.contains(slot.seat.id)) {
                    continue;
                }
                split |= above != null && (slot.drawX != above.drawX
                        || slot.drawY - (above.drawY + above.size.height() * above.scale) > JOIN_REACH * above.scale);
                above = slot;
            }
            return split;
        });
        for (int i = 0; i < joined.size(); i++) {
            List<Slot> group = joined.get(i).members;
            for (int j = 0; j < group.size(); j++) {
                group.get(j).seat.joins = true;
            }
        }
        for (int i = 0; i < order.size(); i++) {
            Slot slot = order.get(i);
            if (slot.seat.id == null && slot.bare && dock != null && clock != null && presence(slot) > 0) {
                continue; // another card has its turn on the same panel, and this one fades on it
            }
            if (slot.seat.joins != slot.bare) {
                slot.bare = slot.seat.joins;
                slot.restretch();
            }
            slot.seat.joins = false;
        }
        seats.clear();
    }

    /** A drop's door at its shared size takes at most a quarter of the screen's height, in whole pixels of the window. */
    private static WidgetLayout onSmallScreen(Slot slot, HudSpace space) {
        float size = slot.entry.placement().scale();
        float pixels = space.guiScale() * space.factor(); // of the window, for one of the door's
        if (!(slot.content instanceof Element.Reveal) || pixels <= 0) {
            return slot.entry;
        }
        float fits = doorSize(size, space.screen().height(), pixels);
        return fits == size ? slot.entry : slot.entry.sharing(fits);
    }

    /**
     * The size a drop's door takes that the player gave no size of its own.
     *
     * @param pixels of the window, for one of the door's
     */
    public static float doorSize(float size, float screenHeight, float pixels) {
        float most = screenHeight / 4 / Element.Reveal.HEIGHT;
        return size <= most ? size : Math.min(size, Math.max(1, (float) Math.floor(most * pixels)) / pixels);
    }

    /** Finds the cards of the docked columns and how wide the columns are. */
    private void dock(StandIns away, HudSpace space) {
        docked = dock == null || focus != null ? Map.of() : Dock.sides(away.order(), this::placementOf, id -> {
            Seat seat = seat(id);
            if (board == null && Dock.onBoard(placementOf(id))) {
                return false; // no board of ours, or the player moved it and the card goes with it
            }
            return seat == null ? away.untouched().contains(id) && !CardFlow.docked(placementOf(id))
                    : seat.needed && !alert(seat.slot) && !seat.slot.widget.system() && !seat.entry.sized()
                    && !CardFlow.docked(seat.entry.placement())
                    && CardFlow.untouched(seat.entry.placement(), defaultPlacement(id));
        });
        leftOfBoard = noRoomUnderBoard(space);
        if (leftOfBoard) {
            docked.replaceAll((id, side) -> Dock.Side.LEFT);
            // The card in the middle of the top goes there too: between both sides nothing is left for it but the view.
            for (int i = 0; i < seats.size(); i++) {
                Seat seat = seats.get(i);
                if (Dock.topMiddle(seat.entry.placement()) && !alert(seat.slot) && !seat.slot.widget.system()
                        && !seat.entry.sized() && CardFlow.untouched(seat.entry.placement(), defaultPlacement(seat.id))) {
                    docked.put(seat.id, Dock.Side.LEFT);
                }
            }
        }
        Map<Dock.Side, Float> widest = new java.util.EnumMap<>(Dock.Side.class);
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            Slot slot = seat.slot;
            Dock.Side side = docked.get(seat.id);
            if (slot.gone) {
                continue; // it fades as it was
            }
            boolean onBoard = side == Dock.Side.RIGHT && board != null && boardCards != null && slot.plain();
            if (slot.inside != (side != null) || slot.onBoard != onBoard) {
                slot.inside = side != null;
                slot.onBoard = onBoard;
                slot.restretch();
            }
            if (side != null && slot.placedAwake && slot.plain()) {
                widest.merge(side, slot.natural.width() * seat.entry.placement().scale(), Math::max);
            }
        }
        if (dock != null) {
            dockWidths = Dock.widths(widest, dock, layout.cardScale(), board == null ? 0 : space.toLayout(board).width());
            dockRight = space.toGui(Dock.width(Dock.Side.RIGHT, dock, widest.getOrDefault(Dock.Side.RIGHT, 0f), layout.cardScale()));
        }
    }

    /**
     * Whether the cards under the scoreboard have to go to the left side: the screen is too low for all of them, and
     * the rows over the bars, which they may use otherwise, hold the game's own line of health and mana.
     */
    private boolean noRoomUnderBoard(HudSpace space) {
        Rect text = lastVanilla.get(VanillaElement.ACTION_BAR);
        if (board == null || text == null || text.width() < VanillaLayout.STATS_WIDTH) {
            return false;
        }
        float tall = 0;
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            if (docked.get(seat.id) == Dock.Side.RIGHT && !seat.slot.gone && seat.slot.placedAwake) {
                tall += seat.slot.natural.height() * seat.entry.placement().scale() + Dock.LINE;
            }
        }
        Rect bars = space.toLayout(VanillaLayout.bottomZone(Math.round(space.guiWidth()), Math.round(space.guiHeight())));
        float room = bars.y() - space.screen().y() - CardFlow.MARGIN - space.toLayout(board).height();
        return tall > 0 && tall > room - (leftOfBoard ? BACK_AGAIN : 0);
    }

    /** Whether the player left the card a group is named after where it starts, also while it is not here. */
    private boolean unmoved(Id group, Id context) {
        WidgetLayout entry = layout.effective(group, context).orElse(null);
        if (entry == null || entry.atDefault() && !entry.sized()) {
            return true;
        }
        Slot slot = slots.get(group);
        Known card = known.get(group);
        Placement start = slot != null ? slot.widget.defaultPlacement() : card != null ? card.layout().placement() : null;
        return start != null && !entry.sized() && CardFlow.untouched(entry.placement(), start);
    }

    /** Hidden cards at the places of absent ones that others are placed against. */
    private StandIns standIns(Id context) {
        // Shared places come last, as they make room for all the others.
        Map<Id, Seat> shown = new LinkedHashMap<>();
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            if (focus != null || !places().containsKey(seat.id)) {
                shown.put(seat.id, seat);
            }
        }
        for (int i = 0; i < seats.size(); i++) {
            shown.putIfAbsent(seats.get(i).id, seats.get(i));
        }
        return StandIns.of(shown, id -> shown.get(id).entry.placement(), this, id -> placed(id, context));
    }

    /** Keeps a card and all it is placed against, also through the places of absent cards. */
    private void need(Seat first) {
        Seat seat = first;
        while (seat != null && !seat.needed) {
            seat.needed = true;
            Placement at = seat.entry.placement();
            seat = null;
            for (int guard = 0; seat == null && at != null && guard <= standIns.size(); guard++) {
                if (!(at.target() instanceof Placement.Target.Widget(Id above))) {
                    break;
                }
                seat = seat(above);
                at = standIns.get(above);
            }
        }
    }

    /**
     * Cards stacked on each other (one placed straight above or below another at the same
     * horizontal anchor and scale) that are nearly as wide as the widest take its width, so they have one
     * straight edge and share a panel; a clearly narrower card keeps its own width and panel (round
     * 11). A stretched card is recorded again; its content is not rebuilt.
     */
    private void stretchStacks() {
        List<Id> shown = new ArrayList<>(seats.size());
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            if (!seat.slot.gone && !docked.containsKey(seat.id)) {
                seat.root = seat;
                shown.add(seat.id);
            }
        }
        if (focus == null) {
            CardFlow.stackRoots(shown, this::placementOf).forEach((id, root) -> seat(id).root = seat(root));
        }
        for (int i = 0; i < seats.size(); i++) {
            Seat root = seats.get(i).root;
            if (root != null) {
                float width = seats.get(i).slot.natural.width();
                root.widest = root.members == 0 ? width : Math.max(root.widest, width);
                root.members++;
            }
        }
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            Slot slot = seat.slot;
            Dock.Side side = docked.get(seat.id);
            if (side != null && (slot.gone || !slot.placedAwake)) {
                continue; // on its way out: as wide as it was
            }
            float want = side != null ? slot.plain() ? dockWidths.get(side) / seat.entry.placement().scale() : 0
                    : seat.root != null && seat.root.members > 1
                    ? CardFlow.width(slot.natural.width(), seat.root.widest) : 0;
            if (want != slot.stretch) {
                slot.stretch = want;
                slot.restretch();
            }
        }
        // Joined stacks: the plain cards of one stack share one panel (round 3).
        joined.clear();
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            Seat root = seat.root;
            if (root != null && root.members > 1 && seat.slot.joinable() && seat.slot.stretch == root.widest) {
                if (root.group == null) {
                    root.group = new ArrayList<>();
                    joined.add(new Panel(root.group, false));
                }
                root.group.add(seat.slot);
            }
        }
        joined.removeIf(panel -> panel.members.size() < 2);
    }

    /** Shared places use the front card for the warning exemption. */
    private WidgetLayout entryFor(Id id, Slot owner, Id context) {
        return layout.shown(id, storedFor(id, owner, context));
    }

    private WidgetLayout storedFor(Id id, Slot owner, Id context) {
        if (!held || alert(owner) || owner.alert) {
            return layout.effective(id, context).map(e -> e.at(() -> defaultPlacement(id))).orElseGet(() -> defaultLayout(id));
        }
        return layout.effectiveHeld(id, context, replaceHeld).map(e -> e.at(() -> defaultPlacement(id))).orElseGet(() -> {
            WidgetLayout fallback = defaultLayout(id);
            return replaceHeld ? fallback.withHidden(true) : fallback;
        });
    }

    /** Where the player put a card that is not here now, if anywhere. */
    private Optional<WidgetLayout> placed(Id id, Id context) {
        return held ? layout.effectiveHeld(id, context, replaceHeld) : layout.effective(id, context);
    }

    /** Applies the user's style changes on top of the widget's own element tree. */
    static Element styled(Element content, WidgetStyle style) {
        if (style.isEmpty() || content instanceof Element.Empty) {
            return content;
        }
        Element element = style.shadow() == null ? content : withShadow(content, style);
        if (style.background() == null && style.padding() == null && style.radius() == null) {
            return element;
        }
        float pad = style.padding() != null ? style.padding() : 0;
        BoxStyle box = new BoxStyle(style.background(), null, 0, style.radius() != null ? style.radius() : 0,
                Insets.all(pad), 0, 0);
        return new Element.Box(element, box);
    }

    private static Element withShadow(Element e, WidgetStyle style) {
        return switch (e) {
            case Element.Text t -> t.withShadow(style.shadow());
            case Element.Box b -> new Element.Box(withShadow(b.child(), style), b.style());
            case Element.Flex f -> new Element.Flex(withShadow(f.child(), style), f.weight());
            case Element.Flow f -> new Element.Flow(f.horizontal(),
                    f.children().stream().map(c -> withShadow(c, style)).toList(), f.gap(), f.cross());
            case Element.Columns row -> new Element.Columns(withShadow(row.label(), style),
                    row.cells().stream().map(cell -> cell.withShadow(style.shadow())).toList(), row.names());
            case Element.Stack s -> new Element.Stack(
                    s.children().stream().map(c -> withShadow(c, style)).toList(), s.alignment());
            default -> e;
        };
    }

    /** A card that was added this session: who owns it and how it starts. */
    record Known(Id id, Id place, Id feature, boolean shownByDefault, WidgetLayout layout) {
    }

    /** As it starts with the preset of now, which may be another one than when the card was added. */
    private Known now(Known card) {
        return new Known(card.id(), card.place(), card.feature(), card.shownByDefault(),
                card.layout().withHidden(!startsShown(card.id(), card.shownByDefault())));
    }

    /** The one card of a feature: the one with its id, else its only one. */
    java.util.Optional<Known> cardOf(Id feature) {
        Known same = known.get(feature);
        if (same != null) {
            return java.util.Optional.of(now(same));
        }
        List<Known> own = known.values().stream().filter(k -> k.feature().equals(feature)).toList();
        return own.size() == 1 ? java.util.Optional.of(now(own.getFirst())) : java.util.Optional.empty();
    }

    /** Whether the player has this card on the screen anywhere, also while its feature sleeps. */
    public boolean cardShown(Id widget) {
        boolean start = known.containsKey(widget) ? !known(widget).layout().hidden() : startsShown(widget, false);
        return layout.at(null, widget).map(own -> !own.hidden()).orElse(start) || layout.overrides().entrySet().stream()
                .anyMatch(e -> !HeldLayer.is(e.getKey()) && e.getValue().containsKey(widget) && !e.getValue().get(widget).hidden());
    }

    Known known(Id widget) {
        return now(known.get(widget));
    }

    // ---- WidgetCatalog (for the editor) ---------------------------------------------------------

    @Override
    public List<Id> widgets() {
        List<Id> out = new ArrayList<>(order.size());
        for (Slot slot : order) {
            out.add(slot.widget.id());
        }
        for (Id place : places().keySet()) {
            if (!slots.containsKey(place)) {
                out.add(place); // no card of its own, or its feature is off: the cards that share it are there
            }
        }
        return out;
    }

    @Override
    public Id place(Id widget) {
        return widget.equals(CardPlaces.ACTIVITY) ? widget : slot(widget).place();
    }

    @Override
    public Id group(Id widget) {
        return widget.equals(CardPlaces.ACTIVITY) ? widget : slot(widget).group();
    }

    @Override
    public List<Id> turns(Id place) {
        List<Slot> cards = places().get(place);
        return cards == null ? List.of(place) : cards.stream().map(s -> s.widget.id()).toList();
    }

    @Override
    public Placement defaultPlacement(Id widget) {
        return defaultLayout(widget).placement();
    }

    @Override
    public Optional<Away> away(Id widget) {
        if (widget.equals(CardPlaces.ACTIVITY)) {
            return Optional.of(new Away(widget, CardPlaces.ACTIVITY_START));
        }
        Slot slot = slots.get(widget);
        return Optional.ofNullable(known.get(widget)).map(card -> new Away(slot != null && slot.active ? CardPlaces.ACTIVITY
                : card.place(), card.layout().placement()));
    }

    @Override
    public WidgetLayout defaultLayout(Id widget) {
        if (widget.equals(CardPlaces.ACTIVITY)) {
            return WidgetLayout.byDefault(CardPlaces.ACTIVITY_START);
        }
        WidgetLayout own = defaultLayout(slot(widget).widget);
        // A place whose own card is away: where that card starts, not where the one with the turn would.
        return slots.containsKey(widget) || !known.containsKey(widget) ? own
                : WidgetLayout.byDefault(known.get(widget).layout().placement()).withHidden(own.hidden());
    }

    private WidgetLayout defaultLayout(HudWidget widget) {
        return WidgetLayout.byDefault(widget.defaultPlacement()).withHidden(!startsShown(widget.id(), widget.shownByDefault()));
    }

    /** Whether a card is there until the player says otherwise. */
    private boolean startsShown(Id widget, boolean byDefault) {
        return everyCard || layout.preset(widget).orElse(byDefault);
    }

    @Override
    public Show defaultShow(Id widget) {
        return slot(widget).widget.show();
    }

    @Override
    public Size previewSize(Id widget) {
        Slot slot = slot(widget);
        if (slot.previewDirty) {
            slot.rebuildPreview();
        }
        return slot.previewSize;
    }

    @Override
    public float hang(Id widget) {
        Slot slot = slot(widget);
        if (slot.previewDirty) {
            slot.rebuildPreview();
        }
        return slot.previewHangs ? CardLook.BADGE_OUT : 0;
    }

    @Override
    public void paintPreview(Id widget, DrawList out) {
        Slot slot = slot(widget);
        if (slot.previewDirty) {
            slot.rebuildPreview();
        }
        out.append(slot.previewList);
    }

    @Override
    public void paintPreview(Id widget, float width, DrawList out) {
        Slot slot = slot(widget);
        if (slot.previewDirty) {
            slot.rebuildPreview();
        }
        if (width <= slot.previewSize.width()) {
            out.append(slot.previewList);
            return;
        }
        LayoutNode wide = slot.previewCards().layout(slot.dressed(slot.previewContent, slot.previewCards(), false),
                new Constraints(width, Float.POSITIVE_INFINITY, 0, Float.POSITIVE_INFINITY));
        slot.previewCards().paint(wide, 0, 0, theme, out);
    }

    @Override
    public Dock.Widths dock() {
        return dock;
    }

    @Override
    public boolean docks(Id widget) {
        Slot slot = slot(widget);
        if (slot.previewDirty) {
            slot.rebuildPreview();
        }
        return slot.style.isEmpty() && slot.plain(slot.previewContent);
    }

    @Override
    public Size dockedSize(Id widget, boolean onBoard) {
        Slot slot = slot(widget);
        if (slot.previewDirty) {
            slot.rebuildPreview();
        }
        boolean lines = onBoard && boardCards != null && docks(widget);
        if (slot.dockedSize == null || slot.dockedLines != lines) {
            slot.dockedLines = lines;
            LayoutNode node = slot.dockedPreview(Constraints.UNBOUNDED, lines);
            slot.dockedSize = new Size(node.width(), node.height());
        }
        return slot.dockedSize;
    }

    @Override
    public void paintDocked(Id widget, float width, boolean onBoard, DrawList out) {
        Slot slot = slot(widget);
        if (slot.previewDirty) {
            slot.rebuildPreview();
        }
        boolean lines = onBoard && boardCards != null && docks(widget);
        LayoutNode node = slot.dockedPreview(new Constraints(width, Float.POSITIVE_INFINITY, 0, Float.POSITIVE_INFINITY), lines);
        if (lines) {
            boardCards.surface(out, theme, 0, 0, node.width(), node.height(), 0, 1);
            boardCards.ground(node, theme, out);
        }
        if (!lines) {
            cast(node, slot.previewCards(false), out);
        }
        slot.previewCards(lines).paint(node, 0, 0, theme, out);
    }

    @Override
    public String name(Id widget) {
        return slot(widget).widget.name();
    }

    /** Live while the widget has content to show in this context (it is drawn on the HUD). */
    @Override
    public boolean live(Id widget) {
        Slot slot = slot(widget);
        return slot.visible && !slot.drawList.isEmpty();
    }

    @Override
    public boolean onScreen(Id widget) {
        Slot slot = slot(widget);
        return slot.visible && !slot.drawList.isEmpty() && awake(slot);
    }

    /** The words on the card right now, for {@code /sbu note}. */
    public String text(Id widget) {
        return ElementText.of(slot(widget).content);
    }

    /** Whether the widget's happening signal is true now (round 4), for tests and the editor. */
    public boolean happening(Id widget) {
        return slot(widget).happening;
    }

    @Override
    public Id settingsLink(Id widget) {
        return slot(widget).widget.settings();
    }

    /** A mod-owned panel ({@link HudWidget#system()}) is never listed in the editor. */
    @Override
    public boolean listed(Id widget) {
        return !slot(widget).widget.system();
    }

    /** The widget as its feature registered it, for the card wording check and the card sheet. */
    public HudWidget widget(Id id) {
        return slot(id).widget;
    }

    private Slot slot(Id widget) {
        Slot slot = slots.get(widget);
        if (slot == null && places().containsKey(widget)) {
            return places().get(widget).getLast();
        }
        if (slot == null) {
            throw new IllegalArgumentException("no HUD widget " + widget);
        }
        return slot;
    }

    /**
     * One card, or the cards that take turns at one place, while places are resolved. Every card keeps one, since
     * there are hundreds of cards and most of them show nothing.
     */
    private static final class Seat {
        final Slot slot;
        /** What is placed: the card or the place it shares. Null when it has no place in this resolve. */
        Id id;
        WidgetLayout entry;
        /** It shows, or one that shows is placed against it. */
        boolean needed;
        /** The top card of its stack: itself when it stands alone, null when it does not show. */
        Seat root;
        /** Of a root: how many cards its stack has, how wide the widest is and which of them share a panel. */
        int members;
        float widest;
        List<Slot> group;
        /** It is drawn as part of a joined stack. */
        boolean joins;

        Seat(Slot slot) {
            this.slot = slot;
        }

        Seat of(Id id, WidgetLayout entry) {
            this.id = id;
            this.entry = entry;
            needed = false;
            root = null;
            members = 0;
            group = null;
            return this;
        }
    }

    // ---- Per-widget retained state --------------------------------------------------------------

    private final class Slot {
        final HudWidget widget;
        /** The player gave this card, which takes turns, a spot of its own: it stands there and waits for no other. */
        boolean apart;
        DrawList drawList = new DrawList();
        /** The content before the last rebuild, drawn while a widget that became empty fades out. */
        DrawList ghostList = new DrawList();
        Tween presence;
        /** 1 while nothing lies over the card, 0 behind the open chat or the dialogue box; null before the first time. */
        Tween uncovered;
        boolean covered;
        /** Whether a badge stands out of the card's panel. */
        boolean hangs;
        /** Whether it has a panel a season can dress. */
        boolean edged;
        boolean previewHangs;
        Tween glideX;
        Tween glideY;
        /** The size it is drawn at, on the way to {@link #size} while a line comes or goes. */
        Tween shownWidth;
        Tween shownHeight;
        /** How far it is from its place as it comes and goes, 1 to 0, and the same of the stack it is joined in. */
        Tween away;
        float groupAway;
        /** What its last rebuild changed, while that settles. */
        final ListChange change = new ListChange();
        /** The item that lands on it, and since when (UI time). */
        String lands;
        double landsAt = Double.NEGATIVE_INFINITY;
        java.util.function.Consumer<Boolean> visibility;
        boolean shown;

        /** It takes turns under the scoreboard ({@link CardPlaces#ACTIVITY}). */
        boolean active;
        /** It is drawn as lines of our scoreboard. */
        boolean onBoard;

        /** The card whose place it shares, or itself. */
        Id place() {
            return active ? CardPlaces.ACTIVITY : group();
        }

        /** The card it belongs with, wherever they stand. */
        Id group() {
            return apart ? widget.id() : widget.place();
        }

        int turn() {
            return active ? CardPlaces.order(widget.place(), widget.turn()) : widget.turn();
        }

        void report(boolean visibleNow) {
            shown = visibleNow;
            if (visibility != null) {
                try {
                    visibility.accept(visibleNow);
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    errors.report(widget.id(), "reporting HUD visibility", e);
                }
            }
        }
        final DrawList previewList = new DrawList();
        final Map<Id, Subscription> dependencies = new HashMap<>();
        WidgetStyle style = WidgetStyle.NONE;
        Size size = Size.ZERO;
        Size previewSize = Size.ZERO;
        Element previewContent = Element.EMPTY;
        /** The preview's size in a docked panel, or null until the editor asks. */
        Size dockedSize;
        boolean dockedLines;
        /** It stands in a docked column: its badge is inside the panel. */
        boolean inside;
        /** The size the content wants on its own, before a stack stretches it. */
        Size natural = Size.ZERO;
        /** The width its stack gives it (the stack's widest card), or 0 alone. */
        float stretch;
        /** The last content, recorded again when the stack width changes. */
        Element content = Element.EMPTY;
        /** Its content must be built again. */
        boolean dirty = true;
        /** It must also be recorded again when the content turns out the same: the theme, folding or style changed. */
        boolean stale = true;
        /** Switched off by the player or by default. It is not built again until it can be seen. */
        boolean off;
        /** Its layout entry the last time places were resolved. */
        WidgetLayout entry;
        private int entryRevision;
        private Id entryContext;
        private boolean entryHeld;
        /** Hidden, or nothing on it: while places are resolved. */
        boolean gone;
        final Seat seat = new Seat(this);
        /** The place it shares has been handled in this resolve. */
        boolean turnTaken;
        /** It is built for the first time since it was off. */
        boolean returning;
        /** UI time of the last change of a value it reads. */
        double touchedAt = Double.NEGATIVE_INFINITY;
        boolean previewDirty = true;
        boolean visible;
        float drawX;
        float drawY;
        float placedWidth;
        float placedHeight;
        float scale = 1;
        Show show = Show.WHEN_ACTIVE;
        /** UI time of the last change of an activity value, or of the card appearing. */
        double activeAt = Double.NEGATIVE_INFINITY;
        /** Cached during placement so idle checks never look up layout entries per frame. */
        boolean fromHeld;
        /** The card shows a warning value, so it shows even when idle. */
        boolean alert;
        /** The widget's happening signal was true at the last rebuild. */
        boolean happening;
        boolean readsChatOpen;
        boolean readsExpanded;
        /** Whether it was awake when places were last resolved: an idle card takes no space. */
        boolean placedAwake = true;
        /** Drawn without its own panel: it is part of a joined stack. */
        boolean bare;

        /** Until when (UI time) this card's values are only the old ones coming back. */
        final double settledAt;

        Slot(HudWidget widget, boolean returning) {
            this.widget = widget;
            this.settledAt = returning && clock != null ? now() + SETTLE_SECONDS * 1000.0 : Double.NEGATIVE_INFINITY;
        }

        /** Its layout entry in this context. The held layer also goes by its warnings, so nothing is kept there. */
        WidgetLayout entry(Id context) {
            if (entry == null || held || entryHeld || entryRevision != layout.revision()
                    || !Objects.equals(context, entryContext)) {
                entry = entryFor(widget.id(), this, context);
                entryRevision = layout.revision();
                entryContext = context;
                entryHeld = held;
            }
            return entry;
        }

        /** Off the HUD, and faded out since. */
        boolean resting() {
            return off && (presence == null || presence.value() <= 0);
        }

        /** Builds and records it again at the next frame, whatever its content says. */
        void redo() {
            dirty = true;
            stale = true;
        }

        /** A change of what the card shows, unless it is only being filled again after an island change. */
        void changed() {
            if (now() >= settledAt) {
                activeAt = now();
            }
        }

        void rebuild() {
            dirty = false;
            readsChatOpen = false;
            readsExpanded = false;
            builds++;
            Set<Id> read = new HashSet<>();
            ValueReader preview = previewing.contains(widget.id()) ? widget.previewReader() : null;
            ValueReader tracking = new ValueReader() {
                @Override
                public <T> Optional<T> get(ValueKey<T> key) {
                    if (key.id().equals(HudWidget.EXPANDED.id())) {
                        readsExpanded = true;
                        return Optional.of(key.type().cast(expanded || focused(Slot.this)));
                    }
                    if (key.id().equals(HudWidget.HOVERED.id())) {
                        return Optional.of(key.type().cast(widget.id().equals(hovered)));
                    }
                    if (key.id().equals(HudWidget.CHAT_OPEN.id())) {
                        readsChatOpen = true;
                        return Optional.of(key.type().cast(chatOpen));
                    }
                    read.add(key.id());
                    Optional<T> shown = preview != null ? preview.get(key) : Optional.empty();
                    return shown.isPresent() ? shown : values.get(key);
                }

                @Override
                public Optional<Object> get(Id id) {
                    if (id.equals(HudWidget.EXPANDED.id())) {
                        readsExpanded = true;
                        return Optional.of(expanded || focused(Slot.this));
                    }
                    if (id.equals(HudWidget.HOVERED.id())) {
                        return Optional.of(widget.id().equals(hovered));
                    }
                    if (id.equals(HudWidget.CHAT_OPEN.id())) {
                        readsChatOpen = true;
                        return Optional.of(chatOpen);
                    }
                    read.add(id);
                    Optional<Object> shown = preview != null ? preview.get(id) : Optional.empty();
                    return shown.isPresent() ? shown : values.get(id);
                }
            };
            Element element;
            Id outer = CostMeter.enter(widget.id());
            try {
                element = widget.content().apply(tracking);
                if (element == null) {
                    element = Element.EMPTY;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(widget.id(), "building HUD widget", e);
                element = Element.EMPTY;
            } finally {
                CostMeter.leave(outer);
            }
            boolean now = false;
            if (widget.happening() != null && !(element instanceof Element.Empty)) {
                try {
                    now = widget.happening().test(tracking);
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    errors.report(widget.id(), "reading HUD widget activity", e);
                }
            }
            happening = now;
            updateDependencies(read);
            boolean wasEmpty = content instanceof Element.Empty;
            // A screen-dependent warning (e.g. typing in Officer) must still respect the
            // card's chat visibility predicate and normal post-change idle timeout.
            boolean warned = alert;
            alert = !(readsChatOpen && widget.happening() != null) && ElementLayout.warns(element);
            if (held && warned != alert) placementsDirty = true;
            // A card without a happening signal treats appearing as its first change (a tracker's
            // first gain); one with a signal shows only while it is true (round 4: an idle player
            // sees an empty HUD even as island cards fill in).
            if (wasEmpty && !(element instanceof Element.Empty) && widget.happening() == null) {
                if (!returning) {
                    changed();
                } else if (touchedAt >= settledAt) {
                    activeAt = Math.max(activeAt, touchedAt); // it filled in while it was off
                }
            }
            Element next = styled(element, style);
            if (!stale && next.equals(content)) {
                return; // a value changed, but not what the card says
            }
            stale = false;
            Size before = natural;
            if (clock != null && !drawList.isEmpty()) {
                DrawList swap = ghostList;
                ghostList = drawList;
                drawList = swap;
            }
            content = next;
            try {
                record(drawList);
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(widget.id(), "laying out HUD widget", e);
                content = Element.EMPTY;
                record(drawList);
                stale = true;
            }
            if (!Objects.equals(lands, drawList.landing())) {
                lands = drawList.landing();
                if (lands != null) {
                    landsAt = now();
                }
            }
            if (clock != null && !drawList.isEmpty() && !ghostList.isEmpty() && !wasEmpty) {
                change.note(ghostList, drawList, now(), Surfaces.pixel(theme));
            }
            if (!natural.equals(before)) {
                placementsDirty = true;
            }
        }

        void rebuildPreview() {
            previewDirty = false;
            dockedSize = null;
            Element element;
            try {
                element = widget.content().apply(widget.previewReader());
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(widget.id(), "building HUD widget preview", e);
                element = null;
            }
            if (element == null || element instanceof Element.Empty) {
                // Something must be grabbable in the editor even without preview values.
                element = Element.panel(Element.text(widget.name()));
            }
            previewList.clear();
            // The editor shows a card as the HUD does (round 3: an organised editor, not every row).
            ElementLayout cards = previewCards();
            previewContent = styled(element, style);
            Element card = dressed(previewContent, cards, false);
            previewHangs = CardLook.hangs(card);
            LayoutNode node = cards.layout(card, Constraints.UNBOUNDED);
            cast(node, cards, previewList);
            cards.paint(node, 0, 0, theme, previewList);
            previewSize = new Size(node.width(), node.height());
        }

        LayoutNode dockedPreview(Constraints constraints, boolean lines) {
            ElementLayout cards = previewCards(lines);
            return cards.layout(lines ? lined(previewContent, cards) : dressed(previewContent, cards, true), constraints);
        }

        ElementLayout previewCards() {
            return previewCards(false);
        }

        ElementLayout previewCards(boolean lines) {
            return (lines && boardCards.gameFont() ? compactGame : compactLayouts)[!lines && cardLook.single() ? 1
                    : Math.clamp(widget.rows(), 1, Ui.DEFAULT_ROWS)];
        }

        /** A plain card as lines of our scoreboard. */
        Element lined(Element card, ElementLayout cards) {
            CardIcons.Icon icon = CardIcons.of(widget.id());
            return boardCards.apply(cards.folded((Element.Box) card), icon == null ? null : icon.item(), cards::width);
        }

        /** Records the content again at the stack's width, without rebuilding it. */
        void restretch() {
            record(drawList);
        }

        /** Lays out the content, at least {@link #stretch} wide, into a draw list; sets natural and size. */
        private void record(DrawList out) {
            out.clear();
            // Hovered in the open chat (round 5): open like the details key, up to four lines.
            boolean lines = onBoard && boardCards != null && plain();
            boolean open = expanded || widget.id().equals(hovered);
            boolean game = lines && boardCards.gameFont();
            ElementLayout cards = widget.system() || focused(this) ? fullLayout
                    : open ? game ? detailGame : detailLayout
                    : (game ? compactGame : compactLayouts)[!lines && cardLook.single() ? 1 : widget.rows()];
            Element card = lines ? lined(content, cards) : dressed(content, cards, inside);
            hangs = CardLook.hangs(card);
            edged = CardLook.edged(card);
            LayoutNode node = cards.layout(card, Constraints.UNBOUNDED);
            Size before = natural;
            natural = new Size(node.width(), node.height());
            if (!natural.equals(before)) {
                placementsDirty = true;
            }
            if (stretch > node.width() && !(content instanceof Element.Empty)) {
                node = cards.layout(card, new Constraints(stretch, Float.POSITIVE_INFINITY, 0,
                        Float.POSITIVE_INFINITY));
            }
            if (lines) {
                if (!bare) {
                    boardCards.surface(out, theme, 0, 0, node.width(), node.height(), 0, 1);
                }
                boardCards.ground(node, theme, out);
                cards.paintContent(node, 0, 0, theme, out, true);
            } else if (bare) {
                cast(node, cards, out);
                cards.paintContent(node, 0, 0, theme, out, true);
            } else {
                cast(node, cards, out);
                cards.paint(node, 0, 0, theme, out);
            }
            size = new Size(node.width(), node.height());
        }

        /** The card in the player's chosen look, folded to the lines {@code cards} shows. */
        Element dressed(Element card, ElementLayout cards, boolean docked) {
            if (!(card instanceof Element.Box box) || widget.system()) {
                return card;
            }
            // The player's own colour or padding is a box around the card.
            return box.child() instanceof Element.Box inner ? new Element.Box(dressed(inner, cards, docked), box.style())
                    : cardLook.apply(cards.folded(box), widget.id(), cards == fullLayout || cards == detailLayout,
                            docked);
        }

        /** A plain HUD card (the theme's panel, no player style), which can share a joined stack's panel. */
        boolean joinable() {
            return cardLook.joins() && plain();
        }

        boolean plain() {
            return style.isEmpty() && plain(content);
        }

        boolean plain(Element card) {
            return card instanceof Element.Box box && BoxStyle.HUD_PANEL.equals(box.style());
        }

        /** Whether it shares a docked panel; a card that became empty still fades on the one it stood on. */
        boolean dockable() {
            return gone ? bare : plain();
        }

        private void updateDependencies(Set<Id> ids) {
            for (Id id : ids) {
                if (!dependencies.containsKey(id)) {
                    // Without activity values any read value wakes the card, unless it has a happening
                    // signal, which then decides alone.
                    boolean wakes = widget.activity().isEmpty() ? widget.happening() == null
                            : widget.activity().contains(id);
                    // A card with a happening signal wakes on a change of a value it already had,
                    // not on the value first arriving (joining an island fills the tab list).
                    boolean known = widget.happening() == null || values.get(id).isPresent();
                    boolean[] had = {known};
                    dependencies.put(id, values.observe(id, v -> {
                        dirty = true;
                        touchedAt = now();
                        if (wakes && had[0]) {
                            changed();
                        }
                        had[0] = widget.happening() == null || v.isPresent();
                    }));
                }
            }
            dependencies.entrySet().removeIf(e -> {
                if (!ids.contains(e.getKey())) {
                    e.getValue().close();
                    return true;
                }
                return false;
            });
        }

        void dropDependencies() {
            dependencies.values().forEach(Subscription::close);
            dependencies.clear();
        }
    }
}
