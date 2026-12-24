package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.features.world.GuideLineInput.Target;
import java.util.ArrayList;
import java.util.List;

record GuideLineShapes(int color, boolean throughWalls, boolean beam) {
    /** The straight line, for when no walked way is known. */
    List<Shape> draw(Target target, double height) {
        return draw(target, height, Route.NONE);
    }

    /**
     * The near end belongs to the renderer. Here only the height matters, for a target without one. With a known
     * way the line leads to it: solid when the player stands on it, faint when the stretch between is unknown.
     */
    List<Shape> draw(Target target, double height, Route route) {
        boolean block = target.y().isPresent();
        int y = target.y().orElse(0);
        Vec3 end = new Vec3(target.x() + .5, block ? y + .5 : height, target.z() + .5);
        List<Shape> shapes = new ArrayList<>(4);
        boolean known = route.firm();
        shapes.add(route.isEmpty() ? new Shape.Guide(end, !block, color, throughWalls)
                : new Shape.Guide(route.first(), false, known ? color : Route.faint(color), !route.joined() && throughWalls));
        if (block) shapes.add(new Shape.Outline(Box.block(target.x(), y, target.z()), color, true, throughWalls));
        if (beam) shapes.add(new Shape.Beam(block ? end : new Vec3(end.x(), 0, end.z()), color));
        shapes.add(new Shape.Label(end.add(0, 1.5, 0), target.label(), color, throughWalls, true));
        return List.copyOf(shapes);
    }
}
