package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/**
 * Keeps cards nobody has placed out of each other's way (round 8). Every feature picks a default
 * spot on its own, so several defaults land on the same corner. A card the player placed stays
 * exactly where it is; a card still at its default spot moves down (up at the bottom edge) past the
 * cards before it, and into the next column when the screen ends.
 *
 * <p>A card and the default cards under it move as one, so a joined stack stays one panel. Nothing
 * is stored: the layout keeps the default placement, and the cards move back when there is room.
 */
public final class CardFlow {
    /** Space between two cards the flow puts next to each other. */
    static final float GAP = 4;
    /** The HUD's margin to the screen's edges, {@code hud_margin}. */
    static final float MARGIN = 8;
    /** Default spots this close to the same edge count as one column, and line up. */
    private static final float SAME_COLUMN = 8;
    private static final int MAX_STEPS = 200;
    /** Other orders to try when a card finds no gap. Rare, and only on a full screen. */
    private static final int MAX_ORDERS = 12;
    /** Fewer while places are reserved: there is still a way out. */
    private static final int RESERVED_ORDERS = 2;

    /** A card this much narrower than its stack's widest still lines up with it. */
    private static final float SNUG = 14;

    private CardFlow() {
    }

    /**
     * The width a card in a stack is drawn at (round 11, Marc: cards "should be scaled to what they
     * are"): the widest card's when it is nearly as wide, so the edge is straight; else its own, with
     * no blank space in it.
     */
    public static float width(float own, float widest) {
        return widest - own <= SNUG ? widest : own;
    }

    /**
     * Whether a card is still where its feature put it. Its size and switches do not count: a card
     * scaled in place may still make room.
     */
    public static boolean untouched(Placement placement, Placement byDefault) {
        return placement.withScale(1).equals(byDefault.withScale(1));
    }

    /**
     * Whether a card belongs to the bars at the bottom of the screen (over the hotbar, beside the experience
     * bar): it stays with them, though they are a zone other cards keep out of.
     */
    public static boolean docked(Placement placement) {
        return placement.target() instanceof Placement.Target.Vanilla(VanillaElement element) && switch (element) {
            case HOTBAR, EXPERIENCE_BAR, HEALTH_AND_FOOD, ACTION_BAR -> true;
            default -> false;
        };
    }

    /**
     * Placed straight above or below its target, sharing the horizontal anchor with no sideways offset:
     * such cards form a stack (design-language.md 9.11); {@link #width} says how wide each is.
     */
    static boolean stacked(Placement p) {
        boolean vertical = p.at().fy() == 1 && p.self().fy() == 0 || p.at().fy() == 0 && p.self().fy() == 1;
        return vertical && p.at().fx() == p.self().fx() && p.offsetX() == 0;
    }

    /**
     * For every shown card the top card of the stack it belongs to; itself when it stands alone. A
     * hidden card in between does not break the stack.
     *
     * @param placements each card's placement, or null for a card that is not there at all
     */
    public static Map<Id, Id> stackRoots(List<Id> shown, Function<Id, Placement> placements) {
        Map<Id, Id> parent = new HashMap<>();
        for (Id id : shown) {
            Placement p = placements.apply(id);
            Placement at = p;
            for (int guard = 0; at != null && stacked(at) && guard < MAX_STEPS; guard++) {
                if (!(at.target() instanceof Placement.Target.Widget(Id above)) || above.equals(id)) {
                    break;
                }
                at = placements.apply(above);
                if (at != null && shown.contains(above)) {
                    if (p.scale() == at.scale()) {
                        parent.put(id, above);
                    }
                    break;
                }
            }
        }
        Map<Id, Id> roots = new LinkedHashMap<>();
        for (Id id : shown) {
            Id root = id;
            for (int guard = 0; parent.containsKey(root) && guard < shown.size(); guard++) {
                root = parent.get(root);
            }
            roots.put(id, root);
        }
        return roots;
    }

    /**
     * Puts the free cards whose default spot is in a screen corner or at a side on the HUD's margin
     * ({@link #MARGIN}, design-language.md 9.11), before they settle: features picked 4 in one place and 8 in another.
     * At the top a badge hangs into the margin, so it is the panel that keeps it.
     *
     * @param hang how far a card's badge stands out of its panel, 0 without one
     */
    private static void margin(Map<Id, Rect> rects, Function<Id, Placement> placements, Set<Id> free,
                              ToDoubleFunction<Id> hang, Rect screen) {
        for (Id id : free) {
            Rect r = rects.get(id);
            Placement p = placements.apply(id);
            if (r == null || !(p.target() instanceof Placement.Target.Screen)) {
                continue;
            }
            float x = r.x();
            float y = r.y();
            if (p.at().fx() == 0 && p.self().fx() == 0 && p.offsetX() <= MARGIN) {
                x = screen.x() + MARGIN;
            } else if (p.at().fx() == 1 && p.self().fx() == 1 && p.offsetX() >= -MARGIN) {
                x = screen.right() - MARGIN - r.width();
            }
            if (p.at().fy() == 0 && p.self().fy() == 0 && p.offsetY() <= MARGIN) {
                y = screen.y() + MARGIN - (float) hang.applyAsDouble(id);
            } else if (p.at().fy() == 1 && p.self().fy() == 1 && p.offsetY() >= -MARGIN) {
                y = screen.bottom() - MARGIN - r.height();
            }
            rects.put(id, r.withPosition(x, y));
        }
    }

    /** After they settled: the cards of the left column stand with their panels in one line, badges in the margin. */
    private static void hang(Map<Id, Rect> rects, Set<Id> free, ToDoubleFunction<Id> hang, Rect screen) {
        for (Id id : free) {
            Rect r = rects.get(id);
            if (r != null && solid(r) && Math.abs(r.x() - screen.x() - MARGIN) < 0.01f) {
                rects.put(id, r.translate(-(float) hang.applyAsDouble(id), 0));
            }
        }
    }

    /**
     * Moves the free cards in {@code rects} clear of everything else.
     *
     * @param rects resolved rectangles, changed in place
     * @param order the cards in drawing order; earlier ones keep their spot
     * @param free cards still at their default spot
     * @param loose cards that neither move nor push (being dragged, alerts)
     * @param fixed what the game itself draws there now, such as a boss bar
     */
    public static void settle(Map<Id, Rect> rects, List<Id> order, Function<Id, Placement> placements, Set<Id> free,
                              Set<Id> loose, List<Rect> fixed, Rect screen) {
        settle(rects, order, placements, free, loose, fixed, screen, MAX_ORDERS);
    }

    /**
     * The HUD's whole flow: the same, on the HUD's margin and clear of {@code reserved} as well (the scoreboard, the
     * bars, the chat's newest lines). A card on one of those is better than a card on a card, so when not all cards
     * fit, the last reserved place is given up first, then all of them and the margin.
     *
     * @param docked the free cards that belong to the bars: they stay with them, unless nothing is reserved
     * @param hang how far a card's badge stands out of its panel, 0 without one
     */
    public static void flow(Map<Id, Rect> rects, List<Id> order, Function<Id, Placement> placements, Set<Id> free,
                            Set<Id> docked, Set<Id> loose, List<Rect> fixed, List<Rect> reserved,
                            ToDoubleFunction<Id> hang, Rect screen) {
        Map<Id, Rect> home = new HashMap<>(rects);
        Set<Id> movable = new HashSet<>(free);
        movable.removeAll(docked);
        for (int keep = reserved.size(); keep >= Math.max(0, reserved.size() - 1); keep--) {
            List<Rect> clear = new ArrayList<>(fixed);
            clear.addAll(reserved.subList(0, keep));
            margin(rects, placements, free, hang, screen);
            if (settle(rects, order, placements, keep == 0 ? free : movable, loose, clear, screen, keep == 0 ? 0 : RESERVED_ORDERS)) {
                hang(rects, free, hang, screen);
                return;
            }
            rects.putAll(home);
        }
        settle(rects, order, placements, free, loose, fixed, screen);
    }

    /** Whether every card found a place of its own. */
    private static boolean settle(Map<Id, Rect> rects, List<Id> order, Function<Id, Placement> placements, Set<Id> free,
                                  Set<Id> loose, List<Rect> fixed, Rect screen, int orders) {
        Map<Id, Rect> home = new HashMap<>(rects);
        Id covered = pass(rects, order, placements, free, loose, fixed, screen);
        if (covered == null) {
            return true;
        }
        // A full screen (every card of an activity in the editor): a late card found no gap. Seat the cards
        // that did not fit first, the small ones then fill what is left.
        Map<Id, Rect> first = new HashMap<>(rects);
        List<Id> again = new ArrayList<>(order);
        for (int i = 0; i < orders && covered != null; i++) {
            again.remove(covered);
            again.addFirst(covered);
            rects.putAll(home);
            covered = pass(rects, again, placements, free, loose, fixed, screen);
        }
        if (covered != null) {
            rects.putAll(first);
        }
        return covered == null;
    }

    /** One try in this order. The first card (the top one of its stack) that ends up on another, or null. */
    private static Id pass(Map<Id, Rect> rects, List<Id> order, Function<Id, Placement> placements, Set<Id> free,
                           Set<Id> loose, List<Rect> fixed, Rect screen) {
        Id covered = null;
        Map<Id, List<Id>> under = new LinkedHashMap<>();
        List<Id> roots = new ArrayList<>();
        List<Rect> taken = new ArrayList<>(fixed);
        for (Id id : order) {
            Rect r = rects.get(id);
            if (r == null || loose.contains(id)) {
                continue;
            }
            if (!free.contains(id)) {
                if (solid(r)) {
                    taken.add(PlacementResolver.clamp(r, screen));
                }
                continue;
            }
            if (placements.apply(id).target() instanceof Placement.Target.Widget(Id above) && free.contains(above)
                    && !loose.contains(above) && rects.containsKey(above) && !loops(id, rects, placements, order.size())) {
                under.computeIfAbsent(above, a -> new ArrayList<>()).add(id);
            } else {
                roots.add(id);
            }
        }
        for (Id root : roots) {
            List<Id> stack = new ArrayList<>();
            collect(root, under, stack);
            // Two cards that both sit "under the Garden card" take turns first.
            List<Rect> own = new ArrayList<>();
            for (Id id : stack) {
                own(id, rects, placements, own, stack, screen);
            }
            if (own.isEmpty()) {
                continue;
            }
            Rect box = own.stream().reduce(Rect::union).orElseThrow();
            Rect at = place(box, own, taken, upward(placements.apply(root)), rightSide(box, screen), screen);
            if (own.size() > 1 && (!inside(at, screen) || hit(at, box, own, taken) != null)) {
                // The stack fits nowhere in one piece (many cards of one activity in the editor): card by card.
                // One that hangs off the screen would be pushed back over other cards when it is drawn.
                for (Id id : stack) {
                    Rect r = rects.get(id);
                    if (solid(r)) {
                        Rect spot = nearestFree(r, taken, screen);
                        rects.put(id, spot);
                        if (covered == null && firstHit(PlacementResolver.clamp(spot, screen), taken) != null) {
                            covered = root;
                        }
                        taken.add(PlacementResolver.clamp(spot, screen)); // where it is drawn
                    }
                }
                continue;
            }
            if (covered == null && hit(at, box, own, taken) != null) {
                covered = root;
            }
            float dx = at.x() - box.x();
            float dy = at.y() - box.y();
            for (Id id : stack) {
                rects.computeIfPresent(id, (i, r) -> r.translate(dx, dy));
            }
            own.forEach(r -> taken.add(PlacementResolver.clamp(r.translate(dx, dy), screen)));
        }
        return covered;
    }

    /**
     * The place nearest to {@code want} where a dropped card covers none of {@code taken}: beside,
     * above or below what is in the way. {@code want} itself when that is free, or nothing is.
     */
    public static Rect nearestFree(Rect want, List<Rect> taken, Rect screen) {
        Rect start = PlacementResolver.clamp(want, screen);
        if (firstHit(start, taken) == null) {
            return want;
        }
        Rect spaced = nearestFree(start, taken, screen, GAP);
        // On a full screen cards may touch: better than one on top of another.
        Rect at = spaced != null ? spaced : nearestFree(start, taken, screen, 0);
        return at != null ? at : want;
    }

    private static Rect nearestFree(Rect start, List<Rect> taken, Rect screen, float gap) {
        List<Float> xs = new ArrayList<>(List.of(start.x(), screen.x(), screen.right() - start.width()));
        List<Float> ys = new ArrayList<>(List.of(start.y(), screen.y(), screen.bottom() - start.height()));
        for (Rect r : taken) {
            xs.add(r.x() - gap - start.width());
            xs.add(r.right() + gap);
            ys.add(r.y() - gap - start.height());
            ys.add(r.bottom() + gap);
        }
        Rect best = null;
        double least = Double.MAX_VALUE;
        for (float x : xs) {
            for (float y : ys) {
                Rect at = start.withPosition(x, y);
                double away = Math.hypot(x - start.x(), y - start.y());
                if (away < least && x >= screen.x() && y >= screen.y() && at.right() <= screen.right()
                        && at.bottom() <= screen.bottom() && firstHit(at, taken) == null) {
                    best = at;
                    least = away;
                }
            }
        }
        return best;
    }

    /** Puts one card of a stack under its parent's new place and under the stack's earlier cards. */
    private static void own(Id id, Map<Id, Rect> rects, Function<Id, Placement> placements, List<Rect> own,
                            List<Id> stack, Rect screen) {
        Rect r = rects.get(id);
        Placement p = placements.apply(id);
        if (!id.equals(stack.getFirst()) && p.target() instanceof Placement.Target.Widget(Id above)) {
            Rect parent = rects.get(above);
            // A hidden card leaves its gap out, as in the resolver.
            float gap = !solid(r) && stacked(p) ? 0 : p.offsetY();
            r = r.withPosition(p.at().xIn(parent) + p.offsetX() - p.self().fx() * r.width(),
                    p.at().yIn(parent) + gap - p.self().fy() * r.height());
            if (stacked(p) && solid(parent) && solid(r) && rightSide(parent, screen)) {
                // Cards differ in width (round 11): at the right of the screen they line up on the right.
                r = r.withPosition(parent.right() - r.width(), r.y());
            }
        }
        if (solid(r)) {
            boolean up = upward(p);
            for (int i = 0; i < MAX_STEPS; i++) {
                Rect hit = firstHit(r, own);
                if (hit == null) {
                    break;
                }
                r = r.withPosition(r.x(), up ? hit.y() - GAP - r.height() : hit.bottom() + GAP);
            }
            own.add(r);
        }
        rects.put(id, r);
    }

    /** Where a stack goes: down its column past what is taken, then one column further in. */
    private static Rect place(Rect box, List<Rect> own, List<Rect> taken, boolean up, boolean fromRight, Rect screen) {
        Rect start = PlacementResolver.clamp(box, screen);
        Rect at = start;
        float column = fromRight ? -Float.MAX_VALUE : Float.MAX_VALUE;
        boolean moved = false;
        for (int i = 0; i < MAX_STEPS; i++) {
            Rect hit = hit(at, box, own, taken);
            if (hit == null) {
                return moved || !start.equals(box) ? at : box;
            }
            moved = true;
            // The nearest inner edge of what is in the way is where the next column can start.
            column = fromRight ? Math.max(column, hit.x()) : Math.min(column, hit.right());
            float x = at.x();
            if (fromRight && Math.abs(hit.right() - at.right()) <= SAME_COLUMN) {
                x = hit.right() - at.width();
            } else if (!fromRight && Math.abs(hit.x() - at.x()) <= SAME_COLUMN) {
                x = hit.x();
            }
            float y = up ? hit.y() - GAP - at.height() : hit.bottom() + GAP;
            if (y >= screen.y() && y + at.height() <= screen.bottom()) {
                at = at.withPosition(x, y);
                continue;
            }
            float nextX = fromRight ? column - GAP - at.width() : column + GAP;
            if (nextX < screen.x() || nextX + at.width() > screen.right()) {
                return nearestFree(box, taken, screen); // no column left: any gap, else at home
            }
            at = at.withPosition(nextX, up ? screen.bottom() - GAP - at.height() : screen.y() + GAP);
            column = fromRight ? -Float.MAX_VALUE : Float.MAX_VALUE;
        }
        return nearestFree(box, taken, screen);
    }

    /** The first taken rectangle any card of the stack meets when its box sits at {@code at}. */
    private static Rect hit(Rect at, Rect box, List<Rect> own, List<Rect> taken) {
        for (Rect r : own) {
            Rect h = firstHit(r.translate(at.x() - box.x(), at.y() - box.y()), taken);
            if (h != null) {
                return h;
            }
        }
        return null;
    }

    private static Rect firstHit(Rect r, List<Rect> others) {
        for (Rect o : others) {
            if (r.intersects(o)) {
                return o;
            }
        }
        return null;
    }

    private static void collect(Id id, Map<Id, List<Id>> under, List<Id> out) {
        out.add(id);
        for (Id child : under.getOrDefault(id, List.of())) {
            collect(child, under, out);
        }
    }

    private static boolean loops(Id id, Map<Id, Rect> rects, Function<Id, Placement> placements, int limit) {
        Id at = id;
        for (int i = 0; i <= limit; i++) {
            if (!(placements.apply(at).target() instanceof Placement.Target.Widget(Id next))) {
                return false;
            }
            if (next.equals(id)) {
                return true;
            }
            if (!rects.containsKey(next)) {
                return false; // under a card whose feature is off: it stands on its own
            }
            at = next;
        }
        return true;
    }

    private static boolean upward(Placement p) {
        return p.self().fy() == 1 && (p.at().fy() == 1 || p.target() instanceof Placement.Target.Widget);
    }

    private static boolean rightSide(Rect box, Rect screen) {
        return box.centerX() > screen.centerX() + screen.width() / 8;
    }

    private static boolean inside(Rect r, Rect screen) {
        return r.x() >= screen.x() - 0.5f && r.y() >= screen.y() - 0.5f && r.right() <= screen.right() + 0.5f
                && r.bottom() <= screen.bottom() + 0.5f;
    }

    private static boolean solid(Rect r) {
        return r.width() > 0 && r.height() > 0;
    }
}
