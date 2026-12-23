package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.GuideLineInput.Target;
import java.util.ArrayList;
import java.util.List;

record GuideLineShapes(int color, boolean throughWalls, boolean beam) {
    /** The near end belongs to the renderer. Here only the height matters, for a target without one. */
    List<Shape> draw(Target target, double height) {
        boolean block = target.y().isPresent();
        int y = target.y().orElse(0);
        Vec3 end = new Vec3(target.x() + .5, block ? y + .5 : height, target.z() + .5);
        List<Shape> shapes = new ArrayList<>(4);
        shapes.add(new Shape.Guide(end, !block, color, throughWalls));
        if (block) shapes.add(new Shape.Outline(Box.block(target.x(), y, target.z()), color, true, throughWalls));
        if (beam) shapes.add(new Shape.Beam(block ? end : new Vec3(end.x(), 0, end.z()), color));
        shapes.add(new Shape.Label(end.add(0, 1.5, 0), target.label(), color, throughWalls, true));
        return List.copyOf(shapes);
    }
}
