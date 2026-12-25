package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.FacePlane;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

final class WandPreviewView {
    private static final int ACCENT = 0x739DFF;
    private static final int REMOVE = 0xFF5555;
    private static final int WHITE = 0xFFFFFFFF;
    /** Beyond this many boxes one box around the whole shape stands for its parts. */
    static final int MAX_BOXES = 500;
    private static final Box CUBE = new Box(new Vec3(0, 0, 0), new Vec3(1, 1, 1));

    private WandPreviewView() {}

    /**
     * @param collect the cells are blocks to be taken, so the marks go around them instead of inside
     * @param texture how solid the block's own texture looks in percent, 0 for boxes
     */
    static List<Shape> draw(FacePlane plane, boolean collect, boolean boxes, long texture, boolean count, long opacity) {
        if (plane.cells().isEmpty()) return List.of();
        var marks = new ArrayList<Shape>();
        if (boxes && !plane.partial()) {
            int argb = (int) Math.round(opacity * 255.0 / 100) << 24 | (collect ? REMOVE : ACCENT);
            var parts = plane.shape().isEmpty() ? List.of(CUBE) : plane.shape();
            if (parts.size() * plane.cells().size() > MAX_BOXES) parts = List.of(around(parts));
            if (texture > 0 && !collect && !plane.state().isEmpty()) {
                marks.add(new Shape.Ghost(plane.state(), plane.cells(), texture / 100.0, parts, argb));
            } else for (var cell : plane.cells()) {
                for (var part : parts) {
                    var min = part.min();
                    var max = part.max();
                    var box = new Box(cell.add(min.x(), min.y(), min.z()), cell.add(max.x(), max.y(), max.z()));
                    marks.add(new Shape.Outline(box.grow(collect ? .01 : -inset(box)), argb, true, false));
                }
            }
        }
        if (count) {
            int size = plane.cells().size();
            String text = plane.partial() ? WandPreview.MAX_BLOCKS + "+ blocks"
                    : size == 1 && !plane.covered() ? "1 block" : size + (plane.covered() ? "+ blocks" : " blocks");
            boolean solid = marks.stream().anyMatch(Shape.Ghost.class::isInstance);
            marks.add(new Shape.Label(label(plane, collect || solid), text, WHITE, false, false));
        }
        return List.copyOf(marks);
    }

    /** Blocks out of sight go too, so the count says what it covers. At the limit nobody knows which ones go. */
    static List<Shape> zapCount(List<Shape> boxes, FacePlane plane) {
        int size = plane.cells().size();
        String text = size == WandPreview.MAX_ZAP ? size + " blocks, the most" : size + (size == 1 ? " block" : " blocks") + " in view";
        var marks = new ArrayList<>(boxes);
        marks.add(new Shape.Label(label(plane, true), text, WHITE, false, false));
        return List.copyOf(marks);
    }

    /** Thin parts such as a carpet keep a third of their height. */
    private static double inset(Box box) {
        double least = Math.min(box.max().x() - box.min().x(),
                Math.min(box.max().y() - box.min().y(), box.max().z() - box.min().z()));
        return Math.min(.04, least / 3);
    }

    private static Box around(List<Box> parts) {
        double x = 1, y = 1, z = 1, toX = 0, toY = 0, toZ = 0;
        for (var part : parts) {
            x = Math.min(x, part.min().x());
            y = Math.min(y, part.min().y());
            z = Math.min(z, part.min().z());
            toX = Math.max(toX, part.max().x());
            toY = Math.max(toY, part.max().y());
            toZ = Math.max(toZ, part.max().z());
        }
        return new Box(new Vec3(x, y, z), new Vec3(toX, toY, toZ));
    }

    /** Placing and taking differ by colour alone. */
    static Shape.Label takes(FacePlane plane) {
        return new Shape.Label(label(plane, true).add(0, .3, 0), "Takes away", 0xFF000000 | REMOVE, false, false);
    }

    /** Above the middle of the first free cell, where the crosshair is not. One that is drawn solid hides its middle, so there it goes before the aimed face. */
    private static Vec3 label(FacePlane plane, boolean before) {
        boolean lifted = !plane.side().equals("down") && !(before && plane.side().equals("up"));
        Vec3 at = plane.cells().getFirst().add(.5, lifted ? .95 : .5, .5);
        if (!before) return at;
        return switch (plane.side()) {
            case "west" -> at.add(-.8, 0, 0);
            case "east" -> at.add(.8, 0, 0);
            case "down" -> at.add(0, -.8, 0);
            case "up" -> at.add(0, .8, 0);
            case "north" -> at.add(0, 0, -.8);
            default -> at.add(0, 0, .8);
        };
    }
}
