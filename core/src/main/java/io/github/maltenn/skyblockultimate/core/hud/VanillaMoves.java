package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.HudParts;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The game's own HUD parts the player moves in the HUD editor (issue #1452): the hotbar, the experience bar,
 * health and mana, the action bar, the held item's name and the scoreboard.
 *
 * <p>A part is a row of the {@link HudLayout} like a card's, under its own id, so islands, undo, snapping and
 * share codes work for it as they do for cards. It is no card of the {@link HudRuntime}: nothing of ours is drawn
 * for it. This class only says where a part goes ({@link #resolve}); the platform draws the game's part there.
 *
 * <p><b>A part is moved exactly when</b> a feature offers it ({@link #movable}), its row is switched on in the
 * layout that applies, and that row is not the place the game itself picks. In every other case there is no
 * {@link Move} for it and the game draws it untouched: with no choice made by the player nothing differs by a pixel.
 *
 * <p>A part is only ever placed against the screen, never against a card or another part: cards may hang on
 * parts, so the other way round would be a circle. A row from a file that says otherwise counts as the screen.
 */
public final class VanillaMoves implements HudParts {
    /** The feature that offers the parts; its switch is what a part's row opens. */
    public static final Id FEATURE = Id.of("everyday.vanilla_hud");
    /** The parts that can be moved, in the order the editor lists them. */
    public static final List<VanillaElement> PARTS = List.of(VanillaElement.HOTBAR, VanillaElement.EXPERIENCE_BAR,
            VanillaElement.HEALTH_AND_FOOD, VanillaElement.ACTION_BAR, VanillaElement.HELD_ITEM_NAME,
            VanillaElement.SIDEBAR);
    /** The width the bars at the bottom share; the action bar's box has it whatever its text is. */
    private static final float BAR_WIDTH = 182;
    private static final Size UNKNOWN = new Size(BAR_WIDTH, 10);
    /** What stands on what over the hotbar, from the bottom, with the height each takes there, its number included. */
    private static final Map<VanillaElement, Float> STACK = new LinkedHashMap<>();

    static {
        STACK.put(VanillaElement.HOTBAR, 22f);
        STACK.put(VanillaElement.EXPERIENCE_BAR, 6f);
        STACK.put(VanillaElement.HEALTH_AND_FOOD, 15f);
        STACK.put(VanillaElement.HELD_ITEM_NAME, 9f);
        STACK.put(VanillaElement.ACTION_BAR, 9f);
    }

    private static final Map<VanillaElement, Id> IDS = new EnumMap<>(Map.of(
            VanillaElement.HOTBAR, Id.of("everyday.vanilla_hud.hotbar"),
            VanillaElement.EXPERIENCE_BAR, Id.of("everyday.vanilla_hud.xp"),
            VanillaElement.HEALTH_AND_FOOD, Id.of("everyday.vanilla_hud.stats"),
            VanillaElement.ACTION_BAR, Id.of("everyday.vanilla_hud.action_bar"),
            VanillaElement.HELD_ITEM_NAME, Id.of("everyday.vanilla_hud.item_name"),
            VanillaElement.SIDEBAR, Id.of("everyday.vanilla_hud.scoreboard")));

    private final ClientThread thread;
    private final Map<VanillaElement, Integer> offers = new EnumMap<>(VanillaElement.class);
    private int revision;

    public VanillaMoves(ClientThread thread) {
        this.thread = thread;
    }

    /** The layout row of a part, or null for an element that cannot be moved. */
    public static Id id(VanillaElement part) {
        return IDS.get(part);
    }

    /** The part a layout row stands for, or null for a card. */
    public static VanillaElement part(Id widget) {
        if (!widget.value().startsWith("everyday.vanilla_hud.")) {
            return null;
        }
        for (Map.Entry<VanillaElement, Id> e : IDS.entrySet()) {
            if (e.getValue().equals(widget)) {
                return e.getKey();
            }
        }
        return null;
    }

    @Override
    public Subscription movable(VanillaElement part) {
        thread.check("HudParts.movable");
        if (!IDS.containsKey(part)) {
            return () -> { };
        }
        offers.merge(part, 1, Integer::sum);
        revision++;
        boolean[] closed = {false};
        return () -> {
            thread.check("HudParts.close");
            if (closed[0]) {
                return;
            }
            closed[0] = true;
            offers.computeIfPresent(part, (key, count) -> count > 1 ? count - 1 : null);
            revision++;
        };
    }

    /** The parts offered now, in {@link #PARTS} order. */
    public List<VanillaElement> offered() {
        List<VanillaElement> out = new ArrayList<>(offers.size());
        for (VanillaElement part : PARTS) {
            if (offers.containsKey(part)) {
                out.add(part);
            }
        }
        return out;
    }

    /** Changes whenever a part is offered or taken back. */
    public int revision() {
        return revision;
    }

    /**
     * Where the game draws its parts on one screen, in GUI pixels.
     *
     * @param places each element's rectangle as the game draws it now
     * @param boxes the rectangle a part is moved by: its place, or a steadier one (the action bar's text comes and
     *     goes and changes its width, so its box is as wide as the hotbar). A part without a box stays
     * @param sidebarMargin how much of the scoreboard's box is air at its right: a larger one keeps that distance
     */
    public record Parts(Map<VanillaElement, Rect> places, Map<VanillaElement, Rect> boxes, float sidebarMargin) {
        public Parts {
            places = Map.copyOf(places);
            boxes = Map.copyOf(boxes);
        }

        public Parts(Map<VanillaElement, Rect> places, Map<VanillaElement, Rect> boxes) {
            this(places, boxes, 0);
        }

        /** The boxes that follow from the places alone. */
        public static Parts of(Map<VanillaElement, Rect> places) {
            Map<VanillaElement, Rect> boxes = new EnumMap<>(VanillaElement.class);
            for (VanillaElement part : PARTS) {
                Rect place = places.get(part);
                if (place == null) {
                    continue;
                }
                boxes.put(part, part != VanillaElement.ACTION_BAR ? place
                        : new Rect(place.centerX() - BAR_WIDTH / 2, place.y(), BAR_WIDTH, place.height()));
            }
            return new Parts(places, boxes);
        }

        /** The same with another box for one part; {@code null} leaves the part where it is. */
        public Parts withBox(VanillaElement part, Rect box) {
            Map<VanillaElement, Rect> next = new EnumMap<>(VanillaElement.class);
            next.putAll(boxes);
            if (box == null) {
                next.remove(part);
            } else {
                next.put(part, box);
            }
            return new Parts(places, next, sidebarMargin);
        }

        public Parts withSidebarMargin(float margin) {
            return new Parts(places, boxes, margin);
        }
    }

    /**
     * How one part is drawn: what the game draws at {@code from} lands at {@code to}, {@code scale} times as large.
     * All in GUI pixels.
     *
     * @param inPlace whether it only has another size, or made room for one that has: it still stands where the game puts it
     */
    public record Move(Rect from, Rect to, float scale, boolean inPlace) {
        public Move(Rect from, Rect to, float scale) {
            this(from, to, scale, false);
        }

        /** Where something the game draws at {@code place} is now. */
        public Rect apply(Rect place) {
            return new Rect(to.x() + (place.x() - from.x()) * scale, to.y() + (place.y() - from.y()) * scale,
                    place.width() * scale, place.height() * scale);
        }
    }

    /**
     * What follows from the player's layout on one screen.
     *
     * @param places every element where it really is, moved or not
     * @param moves the parts that are moved; empty when the player moved none
     * @param bottom what cards at their default spot keep out of at the bottom of the screen: the zone of the bars
     *     that are still there, then each moved one's own place
     */
    public record Moved(Map<VanillaElement, Rect> places, Map<VanillaElement, Move> moves, List<Rect> bottom) {
    }

    /**
     * Where every part is for a layout.
     *
     * @param context the island's layout context, or null; never a held layer
     */
    public Moved resolve(HudLayout layout, Id context, HudSpace space, Parts parts) {
        Map<VanillaElement, Move> moves = new EnumMap<>(VanillaElement.class);
        Rect screen = space.screen();
        Parts settled = settled(layout, context, space, parts);
        for (VanillaElement part : PARTS) {
            Rect box = parts.boxes().get(part);
            if (box == null || !offers.containsKey(part)) {
                continue;
            }
            WidgetLayout row = layout.effective(IDS.get(part), context).orElse(null);
            boolean off = row == null || row.hidden();
            if (off || inPlace(row, part, box, space)) {
                float scale = off ? 1 : row.placement().scale();
                Rect stands = settled.boxes().get(part);
                if (scale != 1 || !stands.equals(box)) {
                    Move move = new Move(box, sized(part, stands, scale, parts.sidebarMargin(), space.guiHeight()), scale, true);
                    moves.put(part, part == VanillaElement.ACTION_BAR ? whole(move, parts.places().get(part), space.guiWidth()) : move);
                }
                continue;
            }
            Placement placed = onScreen(row.placement());
            Rect at = PlacementResolver.clamp(PlacementResolver.place(placed, layoutSize(box, space), screen), screen);
            float f = space.factor();
            float x = at.x() * f;
            float y = at.y() * f;
            if (placed.scale() == 1) {
                // Whole GUI pixels from the game's place, so the part is as sharp as it was.
                x = box.x() + Math.round(x - box.x());
                y = box.y() + Math.round(y - box.y());
            }
            Move move = new Move(box, new Rect(x, y, box.width() * placed.scale(), box.height() * placed.scale()),
                    placed.scale());
            moves.put(part, part == VanillaElement.ACTION_BAR ? whole(move, parts.places().get(part), space.guiWidth()) : move);
        }
        int w = Math.round(space.guiWidth());
        int h = Math.round(space.guiHeight());
        if (moves.isEmpty()) {
            return new Moved(parts.places(), Map.of(), List.of(VanillaLayout.bottomZone(w, h)));
        }
        Map<VanillaElement, Rect> places = new EnumMap<>(VanillaElement.class);
        places.putAll(parts.places());
        moves.forEach((part, move) -> places.computeIfPresent(part, (key, place) -> move.apply(place)));
        return new Moved(Map.copyOf(places), Map.copyOf(moves), bottom(w, h, parts, moves));
    }

    /** Whether the player left a part where the game puts it, though perhaps in another size. */
    private static boolean inPlace(WidgetLayout row, VanillaElement part, Rect box, HudSpace space) {
        return row.atDefault() || CardFlow.untouched(onScreen(row.placement()), start(part, box, space));
    }

    /**
     * The parts as they stand once those left in place have the player's sizes: what stands over a larger one moves up, over a
     * smaller one down. The boxes keep their own size.
     */
    public Parts settled(HudLayout layout, Id context, HudSpace space, Parts parts) {
        Parts out = parts;
        float up = 0;
        for (Map.Entry<VanillaElement, Float> each : STACK.entrySet()) {
            VanillaElement part = each.getKey();
            Rect box = parts.boxes().get(part);
            if (box == null || !offers.containsKey(part)) {
                continue;
            }
            if (Math.round(up) != 0) {
                out = out.withBox(part, box.translate(0, -Math.round(up)));
            }
            WidgetLayout row = layout.effective(IDS.get(part), context).orElse(null);
            if (row != null && !row.hidden() && inPlace(row, part, box, space)) {
                up += each.getValue() * (row.placement().scale() - 1);
            }
        }
        return out;
    }

    /** A part in another size where it stands: the bars grow up from the bottom, the scoreboard to the left. */
    private static Rect sized(VanillaElement part, Rect box, float scale, float margin, float guiHeight) {
        float w = box.width() * scale;
        float h = box.height() * scale;
        if (part == VanillaElement.SIDEBAR) {
            float y = Math.max(0, Math.min(box.centerY() - h / 2, guiHeight - h));
            return new Rect(box.right() - margin - (box.width() - margin) * scale, y, w, h);
        }
        return new Rect(box.centerX() - w / 2, box.bottom() - h, w, h);
    }

    /**
     * The action bar's text is often wider than its box: near the side of the screen it steps in, so no word is
     * cut. One wider than the screen stands in its middle, as the game has it.
     */
    private static Move whole(Move move, Rect text, float guiWidth) {
        if (text == null) {
            return move;
        }
        Rect at = move.apply(text);
        float in = at.width() > guiWidth ? guiWidth / 2 - at.centerX()
                : at.x() < 0 ? -at.x() : Math.min(0, guiWidth - at.right());
        if (in == 0) {
            return move;
        }
        int step = (int) (in > 0 ? Math.ceil(in) : Math.floor(in));
        return new Move(move.from(), move.to().translate(step, 0), move.scale(), move.inPlace());
    }

    /** The bars still at the bottom as one zone, which holds whether or not each of them shows; then the moved ones. */
    private static List<Rect> bottom(int w, int h, Parts parts, Map<VanillaElement, Move> moves) {
        List<Rect> out = new ArrayList<>();
        Rect zone = null;
        for (VanillaElement part : PARTS) {
            Rect box = parts.boxes().get(part);
            Move move = moves.get(part);
            if (part == VanillaElement.SIDEBAR || box == null || move != null && !move.inPlace()) {
                continue;
            }
            if (part == VanillaElement.ACTION_BAR) {
                // The air over the action bar's row that the whole zone has too.
                float air = box.y() - VanillaLayout.bottomZone(w, h).y();
                box = air > 0 ? new Rect(box.x(), box.y() - air, box.width(), box.height() + air) : box;
            }
            box = move == null ? box : move.apply(box);
            zone = zone == null ? box : zone.union(box);
        }
        if (zone != null) {
            out.add(zone);
        }
        for (VanillaElement part : PARTS) {
            Move move = moves.get(part);
            if (part != VanillaElement.SIDEBAR && move != null && !move.inPlace()) {
                out.add(move.to());
            }
        }
        return List.copyOf(out);
    }

    /**
     * The place the game picks for a part, as a placement: the bars by the middle of the bottom edge, the
     * scoreboard by the right edge. A part switched on and never dragged has it, on every screen.
     */
    public static Placement start(VanillaElement part, Rect box, HudSpace space) {
        Anchor anchor = part == VanillaElement.SIDEBAR ? Anchor.CENTER_RIGHT : Anchor.BOTTOM_CENTER;
        return PlacementResolver.offsetFor(new Placement(Placement.Target.SCREEN, anchor, anchor, 0, 0, 1),
                space.toLayout(box), space.screen());
    }

    private static Size layoutSize(Rect box, HudSpace space) {
        return new Size(space.toLayout(box.width()), space.toLayout(box.height()));
    }

    private static Placement onScreen(Placement p) {
        return p.target() instanceof Placement.Target.Screen ? p
                : new Placement(Placement.Target.SCREEN, p.at(), p.self(), p.offsetX(), p.offsetY(), p.scale());
    }

    /**
     * The editor's catalog with the offered parts in it, each a widget that is as large as the part's box and
     * starts switched off where the game draws the part.
     *
     * @param cards the cards
     * @param space the space being edited
     * @param parts where the game draws its parts on a screen of that space, once {@link #settled}
     * @param theme for the hairline that frames a part on the canvas
     */
    public WidgetCatalog catalog(WidgetCatalog cards, Supplier<HudSpace> space, Function<HudSpace, Parts> parts,
                                 Supplier<Theme> theme) {
        return new Catalog(cards, space, parts, theme);
    }

    private final class Catalog implements WidgetCatalog {
        private final WidgetCatalog cards;
        private final Supplier<HudSpace> space;
        private final Function<HudSpace, Parts> parts;
        private final Supplier<Theme> theme;

        Catalog(WidgetCatalog cards, Supplier<HudSpace> space, Function<HudSpace, Parts> parts, Supplier<Theme> theme) {
            this.cards = cards;
            this.space = space;
            this.parts = parts;
            this.theme = theme;
        }

        /** The part of a row that is offered now, else null: its row is then a card's, or nobody's. */
        private VanillaElement partOf(Id widget) {
            VanillaElement part = part(widget);
            return part != null && offers.containsKey(part) ? part : null;
        }

        private Rect box(VanillaElement part, HudSpace in) {
            return parts.apply(in).boxes().get(part);
        }

        @Override
        public boolean heldReplaces() {
            return cards.heldReplaces();
        }

        /** The parts first: a card lying on one is the one a click takes. */
        @Override
        public List<Id> widgets() {
            List<VanillaElement> offered = offered();
            if (offered.isEmpty()) {
                return cards.widgets();
            }
            List<Id> out = new ArrayList<>();
            for (VanillaElement part : offered) {
                out.add(IDS.get(part));
            }
            out.addAll(cards.widgets());
            return out;
        }

        @Override
        public Placement defaultPlacement(Id widget) {
            VanillaElement part = partOf(widget);
            if (part == null) {
                return cards.defaultPlacement(widget);
            }
            HudSpace in = space.get();
            Rect box = box(part, in);
            return box == null ? Placement.screen(Anchor.BOTTOM_CENTER, 0, 0) : start(part, box, in);
        }

        @Override
        public WidgetLayout defaultLayout(Id widget) {
            return partOf(widget) == null ? cards.defaultLayout(widget)
                    : WidgetLayout.byDefault(defaultPlacement(widget)).withHidden(true);
        }

        @Override
        public Show defaultShow(Id widget) {
            return partOf(widget) == null ? cards.defaultShow(widget) : Show.WHEN_ACTIVE;
        }

        @Override
        public Size previewSize(Id widget) {
            VanillaElement part = partOf(widget);
            if (part == null) {
                return cards.previewSize(widget);
            }
            HudSpace in = space.get();
            Rect box = box(part, in);
            return box == null ? UNKNOWN : layoutSize(box, in);
        }

        @Override
        public float hang(Id widget) {
            return partOf(widget) == null ? cards.hang(widget) : 0;
        }

        @Override
        public Dock.Widths dock() {
            return cards.dock();
        }

        @Override
        public boolean docks(Id widget) {
            return partOf(widget) == null && cards.docks(widget);
        }

        @Override
        public Size dockedSize(Id widget, boolean onBoard) {
            return partOf(widget) == null ? cards.dockedSize(widget, onBoard) : previewSize(widget);
        }

        @Override
        public void paintDocked(Id widget, float width, boolean onBoard, DrawList out) {
            if (partOf(widget) == null) {
                cards.paintDocked(widget, width, onBoard, out);
            } else {
                paintPreview(widget, out);
            }
        }

        /** Only a hairline: the part itself is the game's, drawn under the editor where the layout puts it. */
        @Override
        public void paintPreview(Id widget, DrawList out) {
            if (partOf(widget) == null) {
                cards.paintPreview(widget, out);
                return;
            }
            Size size = previewSize(widget);
            out.strokeRect(0, 0, size.width(), size.height(), 1, 0, theme.get().color(ThemeTokens.BORDER));
        }

        @Override
        public void paintPreview(Id widget, float width, DrawList out) {
            if (partOf(widget) == null) {
                cards.paintPreview(widget, width, out);
            } else {
                paintPreview(widget, out);
            }
        }

        @Override
        public String name(Id widget) {
            return partOf(widget) == null ? cards.name(widget) : "hud." + widget.value();
        }

        @Override
        public boolean live(Id widget) {
            return partOf(widget) != null || cards.live(widget);
        }

        @Override
        public boolean onScreen(Id widget) {
            return partOf(widget) != null || cards.onScreen(widget);
        }

        @Override
        public boolean listed(Id widget) {
            return partOf(widget) != null || cards.listed(widget);
        }

        @Override
        public Id place(Id widget) {
            return partOf(widget) == null ? cards.place(widget) : widget;
        }

        @Override
        public Id group(Id widget) {
            return partOf(widget) == null ? cards.group(widget) : widget;
        }

        @Override
        public List<Id> turns(Id place) {
            return partOf(place) == null ? cards.turns(place) : List.of(place);
        }

        @Override
        public Optional<Away> away(Id widget) {
            return part(widget) == null ? cards.away(widget) : Optional.empty();
        }

        @Override
        public Id settingsLink(Id widget) {
            return partOf(widget) == null ? cards.settingsLink(widget) : FEATURE;
        }

        @Override
        public VanillaElement moves(Id widget) {
            VanillaElement part = partOf(widget);
            return part != null ? part : cards.moves(widget);
        }

        @Override
        public Map<VanillaElement, Rect> vanilla(Map<VanillaElement, Rect> reported, HudLayout layout, Id scope,
                                                 HudSpace in) {
            if (reported.isEmpty() || offers.isEmpty()) {
                return cards.vanilla(reported, layout, scope, in);
            }
            return resolve(layout, scope, in, parts.apply(in)).places();
        }
    }
}
