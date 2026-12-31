package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.UnaryOperator;

/**
 * The docked HUD (round 17, Marc's pick; design-language.md 9.11): cards at the default spot at the top of a side
 * stand in one column there, {@link CardFlow#MARGIN} from the edges. A column has one width, cards that touch are
 * one panel with a line between them, and the right column hangs under our scoreboard. Whatever the player placed
 * or sized stays where it is, and the columns go around it.
 *
 * <p>Pure geometry in layout space, used by the HUD ({@link HudRuntime}) and the editor alike.
 */
public final class Dock {
    /**
     * How wide the columns are, in the cards' own pixels. A card that needs more makes its column wider.
     *
     * @param narrow the left column while all its cards fit in it
     * @param wide the left column otherwise
     * @param right the right side: the scoreboard and the cards under it
     */
    public record Widths(float narrow, float wide, float right) {
    }

    /** The side of the screen a card is docked to. */
    public enum Side { LEFT, RIGHT }

    /** The line between two cards of one panel. */
    public static final float LINE = 1;
    private static final int MAX_STEPS = 200;

    private Dock() {
    }

    /**
     * The cards that dock, and where: at their default spot at the top left or top right, at the scoreboard, or under
     * such a card. One that asks for the very corner at the top right stays there, away from the scoreboard.
     *
     * @param placements each card's placement, or null for a card nobody knows
     * @param free whether a card may dock: the player neither placed nor sized it
     */
    public static Map<Id, Side> sides(Iterable<Id> cards, Function<Id, Placement> placements, Predicate<Id> free) {
        Map<Id, Side> out = new LinkedHashMap<>();
        Set<Id> none = new HashSet<>();
        for (Id id : cards) {
            side(id, placements, free, out, none);
        }
        return out;
    }

    private static Side side(Id id, Function<Id, Placement> placements, Predicate<Id> free, Map<Id, Side> known, Set<Id> none) {
        Side done = known.get(id);
        if (done != null || !none.add(id)) {
            return done; // also the way out of a circle
        }
        Placement p = placements.apply(id);
        if (p == null || !free.test(id)) {
            return null;
        }
        Side side = null;
        if (p.target() instanceof Placement.Target.Screen) {
            boolean top = p.at().fy() == 0 && p.self().fy() == 0;
            if (top && p.at().fx() == 0 && p.self().fx() == 0 && p.offsetX() <= CardFlow.MARGIN) {
                side = Side.LEFT;
            } else if (top && p.at().fx() == 1 && p.self().fx() == 1 && p.offsetX() >= -CardFlow.MARGIN
                    && p.offsetY() > CardFlow.MARGIN) {
                side = Side.RIGHT;
            }
        } else if (onBoard(p)) {
            side = Side.RIGHT;
        } else if (p.target() instanceof Placement.Target.Widget(Id above) && under(p)) {
            side = placements.apply(above) == null ? Side.LEFT : side(above, placements, free, known, none);
        }
        if (side != null) {
            known.put(id, side);
        }
        return side;
    }

    /** Whether a feature put the card straight under or over the scoreboard: with our board it docks at the right. */
    public static boolean onBoard(Placement p) {
        return p.target() instanceof Placement.Target.Vanilla(VanillaElement element) && element == VanillaElement.SIDEBAR
                && p.at().fx() == 1 && p.self().fx() == 1 && p.at().fy() + p.self().fy() == 1;
    }

    /** Whether a card stands in the middle of the screen's top edge. */
    static boolean topMiddle(Placement p) {
        return p.target() instanceof Placement.Target.Screen && p.at().fx() == 0.5f && p.self().fx() == 0.5f
                && p.at().fy() == 0 && p.self().fy() == 0;
    }

    /**
     * Where the foot of our scoreboard has to be, so that all cards of the right column fit under it, over the bars at
     * the bottom of the screen where they reach that far. Infinite when nothing hangs there.
     *
     * <p>On the smallest screens the cards may use the rows over those bars, which are empty most of the time (the held
     * item's name, the action bar): better than a card in the middle of the view.
     *
     * @param rects the cards' sizes; one that takes no space has size zero
     */
    public static float foot(Map<Id, Rect> rects, Scene s) {
        float tall = tall(rects, s);
        if (tall == 0 || s.board() == null) {
            return Float.POSITIVE_INFINITY;
        }
        float foot = floor(s, 0) - tall;
        if (foot - s.board().height() < s.screen().y() + CardFlow.MARGIN) {
            foot = floor(s, VanillaLayout.EMPTY_ROWS) - tall;
        }
        return (float) Math.floor(foot);
    }

    /** How much height the cards of the right column take under the scoreboard. */
    private static float tall(Map<Id, Rect> rects, Scene s) {
        float tall = 0;
        for (Map.Entry<Id, Side> card : s.sides().entrySet()) {
            Rect r = rects.get(card.getKey());
            if (card.getValue() == Side.RIGHT && r != null && solid(r)) {
                tall += r.height() + (s.joins().test(card.getKey()) ? LINE : CardFlow.GAP);
            }
        }
        return tall;
    }

    /** How far down the right column may go. */
    private static float floor(Scene s, float share) {
        float least = s.screen().bottom() - CardFlow.MARGIN;
        for (Rect place : s.reserved()) {
            if (bars(place, s)) {
                least = Math.min(least, place.y() + place.height() * share);
            }
        }
        return least;
    }

    /** Whether a reserved place is the bars at the bottom, and the right column reaches over it. */
    private static boolean bars(Rect place, Scene s) {
        return place.right() > s.screen().right() - CardFlow.MARGIN - s.widths().getOrDefault(Side.RIGHT, 0f)
                && place.bottom() >= s.screen().bottom() - 2 * CardFlow.MARGIN;
    }

    /**
     * The scene once the scoreboard went up for its cards ({@link #foot}). It stays when even the top of the screen is too
     * low for them, or when news is in the way.
     *
     * @param news what lies at the top right for some seconds, or null
     */
    public static Scene lifted(Scene s, Map<Id, Rect> rects, float foot, Rect news) {
        if (s.board() == null || Float.isInfinite(foot)) {
            return s;
        }
        Rect board = s.board();
        float up = Math.min(0, foot - board.bottom());
        Rect at = board.translate(0, up);
        if (at.y() < s.screen().y() + CardFlow.MARGIN || up < 0 && news != null && solid(news) && news.intersects(at)) {
            return s;
        }
        float low = foot + tall(rects, s);
        List<Rect> reserved = s.reserved().stream().map(r -> r.contains(board.centerX(), board.centerY()) ? r.translate(0, up)
                : bars(r, s) && r.y() < low ? new Rect(r.x(), low, r.width(), Math.max(0, r.bottom() - low)) : r).toList();
        return new Scene(s.order(), s.placements(), s.sides(), s.joins(), s.widths(), s.free(), s.bars(), s.loose(), s.fixed(),
                reserved, s.hang(), at, s.screen());
    }

    /** A card in the middle of the top that reaches under the scoreboard steps aside when half its width is enough, never down. */
    public static void aside(Map<Id, Rect> rects, Scene s) {
        if (s.board() == null) {
            return;
        }
        for (Id id : s.free()) {
            Rect r = rects.get(id);
            if (r != null && solid(r) && !s.sides().containsKey(id) && !s.loose().contains(id) && r.intersects(s.board())
                    && r.y() < s.screen().y() + 2 * CardFlow.MARGIN) {
                float left = s.board().x() - CardFlow.GAP - r.width();
                if (left < r.x() && r.x() - left <= r.width() / 2 && left >= s.screen().x()) {
                    rects.put(id, r.withPosition(left, r.y()));
                }
            }
        }
    }

    private static boolean under(Placement p) {
        return p.at().fy() == 1 && CardFlow.stacked(p);
    }

    /** How wide a column is whose widest card needs {@code widest}; {@code scale} is the size of all cards. */
    public static float width(Side side, Widths widths, float widest, float scale) {
        float least = side == Side.RIGHT ? widths.right() : widest <= widths.narrow() * scale ? widths.narrow() : widths.wide();
        // Whole pixels, so that the board and the cards under it end at the same one.
        return Math.max(least * scale, (float) Math.ceil(widest - 0.01f));
    }

    /**
     * What a docked layout is made of besides the cards' rectangles.
     *
     * @param order all cards in drawing order
     * @param sides the docked ones, from {@link #sides}
     * @param joins whether a docked card can share a panel with its neighbours
     * @param widths each side's column width, in layout space
     * @param free cards at their default spot, as in {@link CardFlow#flow}, the docked ones among them
     * @param bars of those, the ones that belong to the bars at the bottom
     * @param loose cards that neither move nor push
     * @param fixed what the game draws now
     * @param reserved places cards keep out of
     * @param board our own scoreboard at its own place, or null
     */
    public record Scene(List<Id> order, Function<Id, Placement> placements, Map<Id, Side> sides, Predicate<Id> joins,
                        Map<Side, Float> widths, Set<Id> free, Set<Id> bars, Set<Id> loose, List<Rect> fixed,
                        List<Rect> reserved, ToDoubleFunction<Id> hang, Rect board, Rect screen) {
    }

    /**
     * Places every card. Where the columns are full they go over the chat, and as a last way over the bars at the
     * bottom, as a small screen can hold less than is switched on; never over the scoreboard or another card.
     *
     * @param rects resolved rectangles, changed in place; a card that takes no space has size zero
     * @param again resolves all placements anew with these cards already in place, for cards that hang on them
     * @param force keeps the columns although cards that are not docked find no free place: when nothing else helps either
     * @return the cards that stand in one panel each, from top to bottom; null when the columns do not hold all cards
     *     without one on another, and {@code rects} is then as it was
     */
    public static List<List<Id>> flow(Map<Id, Rect> rects, Scene s, UnaryOperator<Map<Id, Rect>> again, boolean force) {
        if (force) {
            return flow(rects, s, again, List.of(), true, false, true);
        }
        float foot = s.screen().bottom() - 2 * CardFlow.MARGIN;
        List<Rect> bars = s.reserved().stream().filter(r -> r.bottom() >= foot).toList();
        List<List<Rect>> avoid = s.reserved().isEmpty() ? List.of(List.of()) : List.of(s.reserved(), bars, List.of());
        // First with every card in its column, then with the ones that do not fit wherever there is a gap.
        for (boolean scatter : new boolean[] {false, true}) {
            for (int i = 0; i < avoid.size(); i++) {
                List<List<Id>> runs = flow(rects, s, again, avoid.get(i), i > 0 && !scatter, scatter, false);
                if (runs != null) {
                    return runs;
                }
            }
        }
        return null;
    }

    /**
     * @param avoid the reserved places the columns keep out of
     * @param first whether the columns come before the other cards nobody placed, which then go around them
     * @param last whether a card with no room in its column may stand anywhere else that is free
     */
    private static List<List<Id>> flow(Map<Id, Rect> rects, Scene s, UnaryOperator<Map<Id, Rect>> again, List<Rect> avoid,
                                       boolean first, boolean last, boolean force) {
        Map<Id, Rect> before = new HashMap<>(rects);
        Set<Id> hangers = new HashSet<>();
        Map<Id, List<Id>> placedOn = new HashMap<>();
        for (Id id : s.order()) {
            if (!s.sides().containsKey(id) && rects.containsKey(id) && hangsOnDock(id, s)) {
                hangers.add(id);
                if (!s.free().contains(id) && !s.loose().contains(id)
                        && s.placements().apply(id).target() instanceof Placement.Target.Widget(Id on)) {
                    placedOn.computeIfAbsent(on, key -> new ArrayList<>()).add(id);
                }
            }
        }
        // What the player sized or a feature put elsewhere settles first, as without a dock: the columns go around it.
        Set<Id> aside = new HashSet<>(s.loose());
        aside.addAll(s.sides().keySet());
        aside.addAll(hangers);
        Set<Id> others = new HashSet<>(s.free());
        others.removeAll(aside);
        Set<Id> bars = new HashSet<>(s.bars());
        bars.retainAll(others);
        if (first) {
            aside.addAll(others);
        } else if (!others.isEmpty()) {
            CardFlow.flow(rects, s.order(), s.placements(), others, bars, aside, s.fixed(), s.reserved(), s.hang(), s.screen());
        }
        List<Rect> taken = new ArrayList<>(s.fixed());
        for (Rect place : avoid) {
            if (s.board() == null || !place.contains(s.board().centerX(), s.board().centerY())) {
                taken.add(place);
            }
        }
        if (s.board() != null) {
            taken.add(s.board());
        }
        Map<Id, Rect> known = new HashMap<>();
        for (Id id : s.order()) {
            Rect r = rects.get(id);
            if (r != null && !aside.contains(id)) {
                known.put(id, r);
                if (solid(r)) {
                    taken.add(PlacementResolver.clamp(r, s.screen()));
                }
            }
        }
        List<List<Id>> runs = new ArrayList<>();
        Set<Id> left = new HashSet<>();
        for (Side side : new Side[] {Side.RIGHT, Side.LEFT}) {
            column(side, rects, s, placedOn, taken, known, runs, left);
        }
        if (!left.isEmpty() && !last) {
            rects.putAll(before);
            return null;
        }
        rects.putAll(again.apply(known));
        Set<Id> rest = new HashSet<>(hangers);
        rest.retainAll(s.free());
        rest.addAll(left);
        if (first) {
            rest.addAll(others);
        }
        if (!rest.isEmpty()) {
            CardFlow.flow(rects, s.order(), s.placements(), rest, first ? bars : Set.of(), s.loose(), s.fixed(), s.reserved(), s.hang(), s.screen());
        }
        if (!force && (first || !left.isEmpty()) && crowded(rects, s, true)) {
            rects.putAll(before);
            return null;
        }
        return runs;
    }

    /** Stacks one side's cards, column by column. */
    private static void column(Side side, Map<Id, Rect> rects, Scene s, Map<Id, List<Id>> placedOn, List<Rect> taken,
                               Map<Id, Rect> known, List<List<Id>> runs, Set<Id> left) {
        List<Id> cards = inOrder(side, s);
        float width = s.widths().getOrDefault(side, 0f);
        float start = start(side, cards, s);
        int segment = 0;
        float y = Float.NaN; // where the next card goes; none yet in this segment
        boolean open = false; // the next card may join the last run
        List<Id> run = null;
        List<Id> waiting = new ArrayList<>(); // cards on their way out before the first one that stands
        for (Id id : cards) {
            Rect own = rects.get(id);
            boolean joins = s.joins().test(id);
            if (!solid(own)) {
                Rect at = segment(side, segment, start, width, s);
                known.put(id, new Rect(at == null ? own.x() : at.x(), Float.isNaN(y) ? at == null ? own.y() : at.y() : y, 0, 0));
                if (joins) {
                    (run != null ? run : waiting).add(id);
                }
                continue;
            }
            float w = joins ? width : own.width();
            int at = segment;
            float top = Float.isNaN(y) ? Float.NaN : y + (open && joins ? LINE : CardFlow.GAP);
            boolean touches = open && joins;
            Rect spot = null;
            for (int i = 0; i < MAX_STEPS; i++) {
                Rect room = segment(side, at, start, width, s);
                if (room == null) {
                    break;
                }
                float from = Float.isNaN(top) ? room.y() : top;
                Rect want = new Rect(side == Side.RIGHT ? room.right() - w : room.x(), from, w, own.height());
                if (want.right() > s.screen().right() + 0.5f || want.x() < s.screen().x() - 0.5f) {
                    break;
                }
                if (want.bottom() > room.bottom() + 0.01f) {
                    at++;
                    top = Float.NaN;
                    touches = false;
                    continue;
                }
                float down = blocked(id, want, rects, s, placedOn, taken, known);
                if (Float.isNaN(down)) {
                    spot = want;
                    break;
                }
                top = Math.max(down, from + 1);
                touches = false;
            }
            if (spot == null) {
                left.add(id);
                continue;
            }
            segment = at;
            y = spot.bottom();
            open = joins;
            known.put(id, spot);
            taken.add(spot);
            hanging(id, spot, rects, s, placedOn, (on, r) -> taken.add(r), 0);
            if (!joins) {
                continue;
            }
            if (!touches || run == null) {
                run = new ArrayList<>(waiting);
                waiting.clear();
                runs.add(run);
            }
            run.add(id);
        }
        if (!waiting.isEmpty()) {
            runs.add(waiting); // the last cards of the side fade out on their panel
        }
    }

    /** Where a card has to go down to instead, or NaN where it can stand with what the player hung on it. */
    private static float blocked(Id id, Rect want, Map<Id, Rect> rects, Scene s, Map<Id, List<Id>> placedOn, List<Rect> taken,
                                 Map<Id, Rect> known) {
        for (int i = 0; i < taken.size(); i++) {
            if (want.intersects(taken.get(i))) {
                return taken.get(i).bottom() + CardFlow.GAP;
            }
        }
        float[] down = {Float.NaN};
        hanging(id, want, rects, s, placedOn, (on, r) -> {
            for (Id other : s.sides().keySet()) {
                Rect there = known.get(other);
                if (there != null && solid(there) && r.intersects(there) && Float.isNaN(down[0])) {
                    down[0] = want.y() + there.bottom() + CardFlow.GAP - r.y();
                }
            }
        }, 0);
        return down[0];
    }

    private interface Hung {
        void at(Id id, Rect place);
    }

    /** Where the cards the player hung on {@code id} are when it stands at {@code at}. */
    private static void hanging(Id id, Rect at, Map<Id, Rect> rects, Scene s, Map<Id, List<Id>> placedOn, Hung out, int depth) {
        for (Id on : placedOn.getOrDefault(id, List.of())) {
            Rect own = rects.get(on);
            Placement p = s.placements().apply(on);
            Rect r = own.withPosition(p.at().xIn(at) + p.offsetX() - p.self().fx() * own.width(),
                    p.at().yIn(at) + p.offsetY() - p.self().fy() * own.height());
            if (solid(r)) {
                out.at(on, r);
            }
            if (depth < MAX_STEPS) {
                hanging(on, r, rects, s, placedOn, out, depth + 1);
            }
        }
    }

    /**
     * The room of the {@code index}th column of a side, or null when the screen has no more. With a scoreboard the
     * right side begins under it, then goes on over it, then further in.
     */
    private static Rect segment(Side side, int index, float start, float width, Scene s) {
        Rect screen = s.screen();
        float top = screen.y() + CardFlow.MARGIN;
        float bottom = screen.bottom() - CardFlow.MARGIN;
        int column = index;
        if (side == Side.RIGHT && s.board() != null) {
            if (index == 0) {
                top = s.board().bottom() + LINE;
            } else {
                column = index - 1;
                bottom = column == 0 ? s.board().y() - CardFlow.GAP : bottom;
            }
        } else if (index == 0) {
            top = Math.max(top, start);
        }
        float step = column * (width + CardFlow.GAP);
        float x = side == Side.LEFT ? screen.x() + CardFlow.MARGIN + step : screen.right() - CardFlow.MARGIN - width - step;
        if (index > 0 && (x < screen.x() + CardFlow.MARGIN || x + width > screen.right() - CardFlow.MARGIN)) {
            return null;
        }
        return new Rect(x, top, width, Math.max(0, bottom - top));
    }

    /** Without a scoreboard the right column begins where its highest card asks to be: news has the corner. */
    private static float start(Side side, List<Id> cards, Scene s) {
        if (side == Side.LEFT) {
            return 0;
        }
        float least = Float.MAX_VALUE;
        for (Id id : cards) {
            Placement p = s.placements().apply(id);
            if (p.target() instanceof Placement.Target.Screen) {
                least = Math.min(least, s.screen().y() + p.offsetY());
            }
        }
        return least == Float.MAX_VALUE ? 0 : least;
    }

    /** A side's cards from the top down: by the height their features ask for, each followed by those under it. */
    private static List<Id> inOrder(Side side, Scene s) {
        List<Id> tops = new ArrayList<>();
        Map<Id, List<Id>> under = new HashMap<>();
        for (Id id : s.order()) {
            if (s.sides().get(id) != side) {
                continue;
            }
            if (s.placements().apply(id).target() instanceof Placement.Target.Widget(Id above) && s.sides().containsKey(above)) {
                under.computeIfAbsent(above, key -> new ArrayList<>()).add(id);
            } else {
                tops.add(id);
            }
        }
        tops.sort(Comparator.comparingDouble(id -> {
            Placement p = s.placements().apply(id);
            return p.target() instanceof Placement.Target.Screen ? p.offsetY() : onBoard(p) ? -1 : Float.MAX_VALUE;
        }));
        List<Id> out = new ArrayList<>();
        tops.forEach(id -> collect(id, under, out));
        return out;
    }

    private static void collect(Id id, Map<Id, List<Id>> under, List<Id> out) {
        out.add(id);
        under.getOrDefault(id, List.of()).forEach(child -> collect(child, under, out));
    }

    private static boolean hangsOnDock(Id id, Scene s) {
        Id at = id;
        for (int i = 0; i <= s.order().size(); i++) {
            Placement p = s.placements().apply(at);
            if (p == null || !(p.target() instanceof Placement.Target.Widget(Id on))) {
                return false;
            }
            if (s.sides().containsKey(on)) {
                return true;
            }
            at = on;
        }
        return false;
    }

    /** Whether a card nobody placed lies on another one, or, with {@code board}, on the scoreboard. */
    public static boolean crowded(Map<Id, Rect> rects, Scene s, boolean board) {
        List<Rect> all = new ArrayList<>();
        List<Rect> ours = new ArrayList<>(); // of those, what the player placed or sized: two of these may overlap
        if (board && s.board() != null) {
            all.add(s.board());
            ours.add(s.board());
        }
        for (Id id : s.order()) {
            Rect r = rects.get(id);
            if (r == null || !solid(r) || s.loose().contains(id)) {
                continue;
            }
            Rect at = PlacementResolver.clamp(r, s.screen());
            boolean free = s.free().contains(id);
            for (Rect other : all) {
                if (at.intersects(other) && (free || !ours.contains(other))) {
                    return true;
                }
            }
            all.add(at);
            if (!free) {
                ours.add(at);
            }
        }
        return false;
    }

    /** Each side's column width from what its cards need; both sides are always there. */
    public static Map<Side, Float> widths(Map<Side, Float> widest, Widths widths, float scale, float board) {
        Map<Side, Float> out = new EnumMap<>(Side.class);
        for (Side side : Side.values()) {
            float width = width(side, widths, widest.getOrDefault(side, 0f), scale);
            out.put(side, side == Side.RIGHT ? Math.max(width, board) : width);
        }
        return out;
    }

    private static boolean solid(Rect r) {
        return r.width() > 0 && r.height() > 0;
    }
}
