package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Turns placements into rectangles in layout space. Placements form a graph (a widget may be
 * placed against another widget); it is resolved in dependency order, once per change, not per
 * frame.
 *
 * <ul>
 *   <li>A widget placed against one that is missing, or against a vanilla element the platform
 *       did not report, is placed against the screen instead.</li>
 *   <li>A cycle (A against B against A) is broken by placing the widget that closes it against
 *       the screen. The editor refuses to create cycles; this only guards loaded files.</li>
 *   <li>A hidden widget takes no space (size zero at its anchor), so the widgets stacked under it
 *       close up. A hidden card of a stack leaves its gap out too, so every gap in a stack stays even.</li>
 * </ul>
 */
public final class PlacementResolver {
    private PlacementResolver() {
    }

    /**
     * @param placements each widget's placement
     * @param sizes each widget's content size before its own scale; widgets without a size are skipped
     * @param hidden widgets that take no space
     * @param screen the screen in layout space
     * @param vanilla vanilla HUD elements in layout space, as reported this frame
     * @return each widget's rectangle in layout space, unclamped
     */
    public static Map<Id, Rect> resolve(Function<Id, Placement> placements, Map<Id, Size> sizes, Set<Id> hidden,
                                        Rect screen, Map<VanillaElement, Rect> vanilla) {
        return resolve(placements, sizes, hidden, screen, vanilla, Map.of());
    }

    /** The same with some widgets already in place ({@code known}): the others are placed against them there. */
    public static Map<Id, Rect> resolve(Function<Id, Placement> placements, Map<Id, Size> sizes, Set<Id> hidden, Rect screen,
                                 Map<VanillaElement, Rect> vanilla, Map<Id, Rect> known) {
        Map<Id, Rect> out = new HashMap<>(known);
        Set<Id> visiting = new HashSet<>();
        for (Id id : sizes.keySet()) {
            resolveOne(id, placements, sizes, hidden, screen, vanilla, out, visiting);
        }
        return out;
    }

    private static Rect resolveOne(Id id, Function<Id, Placement> placements, Map<Id, Size> sizes, Set<Id> hidden,
                                   Rect screen, Map<VanillaElement, Rect> vanilla, Map<Id, Rect> out,
                                   Set<Id> visiting) {
        Rect done = out.get(id);
        if (done != null) {
            return done;
        }
        Placement p = placements.apply(id);
        visiting.add(id);
        Rect target = screen;
        if (p.target() instanceof Placement.Target.Widget w && sizes.containsKey(w.id()) && !visiting.contains(w.id())) {
            target = resolveOne(w.id(), placements, sizes, hidden, screen, vanilla, out, visiting);
        } else if (p.target() instanceof Placement.Target.Vanilla v && vanilla.containsKey(v.element())) {
            target = vanilla.get(v.element());
        }
        visiting.remove(id);
        boolean off = hidden.contains(id);
        Size size = off ? Size.ZERO : sizes.get(id);
        Placement at = off && CardFlow.stacked(p) && p.target() instanceof Placement.Target.Widget
                ? p.withOffset(p.offsetX(), 0) : p;
        Rect rect = place(at, size, target);
        if (!off && p.target() instanceof Placement.Target.Widget(Id above) && out.containsKey(above)
                && CardFlow.hangsAtRight(p, above, placements, hidden::contains, target, screen)) {
            rect = rect.withPosition(target.x() - rect.width(), rect.y());
        }
        out.put(id, rect);
        return rect;
    }

    /** The rectangle of a widget of the given content size placed against {@code target}. */
    public static Rect place(Placement p, Size size, Rect target) {
        float w = size.width() * p.scale();
        float h = size.height() * p.scale();
        float x = p.at().xIn(target) + p.offsetX() - p.self().fx() * w;
        float y = p.at().yIn(target) + p.offsetY() - p.self().fy() * h;
        return new Rect(x, y, w, h);
    }

    /** The offset that puts a widget of the placement's anchors and scale at {@code desired}. */
    public static Placement offsetFor(Placement p, Rect desired, Rect target) {
        float ox = desired.x() + p.self().fx() * desired.width() - p.at().xIn(target);
        float oy = desired.y() + p.self().fy() * desired.height() - p.at().yIn(target);
        return p.withOffset(ox, oy);
    }

    /** Moves a rectangle the least amount that puts it fully on screen (or at the top-left if bigger). */
    public static Rect clamp(Rect rect, Rect screen) {
        float x = Math.max(screen.x(), Math.min(rect.x(), screen.right() - rect.width()));
        float y = Math.max(screen.y(), Math.min(rect.y(), screen.bottom() - rect.height()));
        return rect.withPosition(x, y);
    }
}
