package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import java.util.function.IntFunction;
import java.util.ArrayList;
import java.util.List;

final class MapGrid {
    private MapGrid() {}

    static Element.Flow render(int cols, int rows, int size, IntFunction<ColorRef> colorAt) {
        List<Element> lines = new ArrayList<>();
        for (int start = 0; start < cols * rows; start += cols) {
            var runs = new ArrayList<Element>();
            int end = start + cols;
            for (int i = start; i < end;) {
                var color = colorAt.apply(i);
                int first = i++;
                while (i < end && color.equals(colorAt.apply(i))) i++;
                runs.add(new Element.Bar(1f, (i - first) * size, size, color, color));
            }
            lines.add(Element.row(0, runs.toArray(Element[]::new)));
        }
        return Element.column(0, lines);
    }
}
