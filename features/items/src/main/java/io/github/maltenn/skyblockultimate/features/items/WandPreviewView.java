package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.FacePlane;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import java.util.ArrayList;
import java.util.List;

final class WandPreviewView {
    private static final int ACCENT = 0x739DFF;
    private static final int WHITE = 0xFFFFFFFF;

    private WandPreviewView() {}

    static List<Shape> draw(FacePlane plane, boolean boxes, boolean count, long opacity) {
        if (plane.cells().isEmpty()) return List.of();
        var marks = new ArrayList<Shape>();
        if (boxes && !plane.partial()) {
            int alpha = (int) Math.round(opacity * 255.0 / 100);
            for (var cell : plane.cells()) {
                var box = new Box(cell, cell.add(1, 1, 1)).grow(-.04);
                marks.add(new Shape.Outline(box, (alpha << 24) | ACCENT, true, false));
            }
        }
        if (count) {
            int size = plane.cells().size();
            String text = plane.partial() ? WandPreview.MAX_BLOCKS + "+ blocks"
                    : size == 1 ? "1 block" : size + " blocks";
            marks.add(new Shape.Label(plane.cells().getFirst().add(.5, .5, .5), text, WHITE, false, false));
        }
        return List.copyOf(marks);
    }
}
