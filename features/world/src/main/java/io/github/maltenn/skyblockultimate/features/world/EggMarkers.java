package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

/** Only recorded points and explicit chat coordinates. Never render a live head. */
final class EggMarkers {
    private final WorldShapes.Handle shapes;
    private Vec3 origin;
    private boolean showingSpots;
    private int lastRange;
    private List<Shape> drawn = List.of();

    EggMarkers(WorldShapes.Handle shapes) {
        this.shapes = shapes;
        shapes.category(MarkerLook.HELPERS);
    }

    void invalidate() { origin = null; }

    void draw(Vec3 feet, List<EggSpots.Spot> here, EggSpots spots, Waypoint share, int range, boolean walls) {
        if (feet != null && origin != null && feet.distanceTo(origin) < 8
                && showingSpots == !here.isEmpty() && range == lastRange) return;
        showingSpots = !here.isEmpty();
        lastRange = range;
        origin = feet;
        if (feet == null && drawn.isEmpty()) return;
        List<Shape> out = new ArrayList<>();
        if (feet != null) {
            if (share != null) add(out, share, walls);
            here.stream().sorted(Comparator.comparingDouble(p -> p.point().distanceTo(feet))).forEach(p -> {
                if (out.size() >= 15 || share != null && share.center().distanceTo(p.point()) <= 5) return;
                double d = p.point().distanceTo(feet);
                if (d > range) return;
                if (spots.found(p)) {
                    if (d <= 8) out.add(new Shape.Label(p.point().add(.5, 1.5, .5),
                            "Found here before", 0xFFA9B1D6, false, false));
                } else if (out.size() <= 13) {
                    out.add(new Shape.Outline(Box.block(p.x(), p.y(), p.z()), 0xFF74B9FF, false, walls));
                    out.add(new Shape.Label(p.point().add(.5, 2, .5),
                            p.name().isBlank() ? "Egg spot" : "Egg spot · " + p.name(), 0xFF74B9FF, walls, true));
                }
            });
        }
        if (!drawn.equals(out)) shapes.set(drawn = List.copyOf(out));
    }

    private static void add(List<Shape> out, Waypoint w, boolean walls) {
        out.add(new Shape.Outline(Box.block(w.x(), w.y(), w.z()), w.argb(), false, walls));
        out.add(new Shape.Label(w.center().add(0, 1.5, 0), w.name(), w.argb(), walls, true));
    }
}
