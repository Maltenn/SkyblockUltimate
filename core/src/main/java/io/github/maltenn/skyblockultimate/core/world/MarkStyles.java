package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws a mark the way the player chose ({@link MarkStyle}). The way to it (lines and guides) is not a part of it. This only
 * takes away: a mark shows through walls where its feature allows that and the player wants it.
 */
public final class MarkStyles {
    private MarkStyles() {}

    public static List<Shape> apply(List<Shape> shapes, String style) {
        boolean named = MarkStyle.named(style), walls = MarkStyle.throughWalls(style);
        var out = new ArrayList<Shape>(shapes.size());
        for (Shape shape : shapes) {
            switch (shape) {
                case Shape.Outline o -> out.add(walls || !o.throughWalls() ? o
                        : new Shape.Outline(o.box(), o.argb(), o.filled(), false));
                case Shape.Label l -> {
                    if (named) out.add(walls || !l.throughWalls() ? l
                            : new Shape.Label(l.position(), l.text(), l.argb(), false, l.showDistance()));
                }
                case Shape.Icon icon -> {
                    if (named) out.add(icon);
                }
                case Shape.Tag tag -> {
                    if (named) out.add(tag);
                }
                default -> out.add(shape);
            }
        }
        return List.copyOf(out);
    }
}
