package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.GuideLineInput.Target;
import java.util.ArrayList;
import java.util.List;

record GuideLineShapes(int color, boolean throughWalls, boolean beam) {
    static Vec3 start(Target target, Vec3 feet) {
        double dx = target.x() + .5 - feet.x();
        double dz = target.z() + .5 - feet.z();
        double horizontal = Math.hypot(dx, dz);
        double fraction = horizontal <= 3 ? .5 : 1.5 / horizontal;
        return feet.add(dx * fraction, 1, dz * fraction);
    }

    List<Shape> draw(Target target, Vec3 start) {
        boolean block = target.y().isPresent();
        int y = target.y().orElse(0);
        Vec3 end = new Vec3(target.x() + .5, block ? y + .5 : start.y(), target.z() + .5);
        List<Shape> shapes = new ArrayList<>(4);
        shapes.add(new Shape.Line(start, end, color, throughWalls));
        if (block) shapes.add(new Shape.Outline(Box.block(target.x(), y, target.z()), color, true, throughWalls));
        if (beam) shapes.add(new Shape.Beam(block ? end : new Vec3(end.x(), 0, end.z()), color));
        shapes.add(new Shape.Label(end.add(0, 1.5, 0), target.label(), color, throughWalls, true));
        return List.copyOf(shapes);
    }
}
