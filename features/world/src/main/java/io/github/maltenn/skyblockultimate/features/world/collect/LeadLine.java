package io.github.maltenn.skyblockultimate.features.world.collect;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;

/** The line along a known way to one place. Nothing where none is known. */
public final class LeadLine {
    private final WorldShapes.Handle shapes;
    private Route drawn = Route.NONE;
    private int color;

    public LeadLine(FeatureContext context) {
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.ROUTE);
    }

    public void show(Route way, int argb) {
        if (way == drawn && (argb == color || way.isEmpty())) return;
        drawn = way;
        color = argb;
        shapes.set(shapes(way, argb));
    }

    /** From the player to the way, faint where that stretch is unknown, and along it. Blocks in front hide it. */
    public static List<Shape> shapes(Route way, int argb) {
        if (way.isEmpty()) return List.of();
        List<Shape> lines = new ArrayList<>(way.lines(argb, false));
        lines.addFirst(new Shape.Guide(way.first(), false, way.firm() ? argb : Route.faint(argb), false));
        return List.copyOf(lines);
    }
}
