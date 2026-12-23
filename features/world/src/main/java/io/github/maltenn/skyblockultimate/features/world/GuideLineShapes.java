package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.features.world.GuideLineInput.Target;
import java.util.ArrayList;
import java.util.List;

record GuideLineShapes(int color, boolean throughWalls, boolean beam) {
    static Vec3 start(Target target, Vec3 feet) {
        return start(target.x() + .5, target.z() + .5, feet);
    }

    static Vec3 start(double x, double z, Vec3 feet) {
        double dx = x - feet.x();
        double dz = z - feet.z();
        double horizontal = Math.hypot(dx, dz);
        double fraction = horizontal <= 3 ? .5 : 1.5 / horizontal;
        return feet.add(dx * fraction, 1, dz * fraction);
    }

    /** The straight line, for when no walked way is known. */
    List<Shape> draw(Target target, Vec3 start) {
        List<Shape> shapes = marks(target, start);
        shapes.addFirst(new Shape.Line(start, end(target, start), color, throughWalls));
        return List.copyOf(shapes);
    }

    /** From the player to a walked way: solid when they stand on it, faint when the stretch between is unknown. */
    List<Shape> draw(Target target, Vec3 start, Route route) {
        List<Shape> shapes = marks(target, start);
        boolean known = route.joined();
        shapes.addFirst(new Shape.Line(start, route.first(), known ? color : Route.faint(color), !known && throughWalls));
        return List.copyOf(shapes);
    }

    private static Vec3 end(Target target, Vec3 start) {
        return new Vec3(target.x() + .5, target.y().isPresent() ? target.y().getAsInt() + .5 : start.y(), target.z() + .5);
    }

    private List<Shape> marks(Target target, Vec3 start) {
        boolean block = target.y().isPresent();
        int y = target.y().orElse(0);
        Vec3 end = end(target, start);
        List<Shape> shapes = new ArrayList<>(4);
        if (block) shapes.add(new Shape.Outline(Box.block(target.x(), y, target.z()), color, true, throughWalls));
        if (beam) shapes.add(new Shape.Beam(block ? end : new Vec3(end.x(), 0, end.z()), color));
        shapes.add(new Shape.Label(end.add(0, 1.5, 0), target.label(), color, throughWalls, true));
        return shapes;
    }
}
