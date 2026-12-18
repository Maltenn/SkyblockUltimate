package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.ArrayList;
import java.util.List;

/** Geometry in scaled GUI pixels. A rail wraps into columns on short screens. */
record MenuButtonsLayout(String side, Rect occupied, List<Rect> tabs) {
    static final MenuButtonsLayout EMPTY = new MenuButtonsLayout("", Rect.EMPTY, List.of());
    private static final int STEP = 22;

    static MenuButtonsLayout fit(Rect frame, int width, int height, int count, List<Rect> blocked, String preferred) {
        if (count == 0) return EMPTY;
        for (String side : List.of(preferred, "below", "right", "left")) {
            if (side.equals("auto")) continue;
            boolean below = side.equals("below");
            int span = below ? (int) frame.width() : height - 4;
            int capacity = Math.min(count, (span + 2) / STEP);
            // A side search field can leave room for fewer rows in each column.
            for (int across = capacity; across >= (below ? capacity : 1) && across > 0; across--) {
                int lines = Math.ceilDiv(count, across);
                if (below && lines > 2) continue;
                int w = (below ? across : lines) * STEP - 2;
                int h = (below ? lines : across) * STEP - 2;
                float x = below ? Math.round(frame.centerX() - w / 2f)
                        : side.equals("right") ? frame.right() + 6 : frame.x() - 6 - w;
                if (x < 2 || x + w > width - 2) continue;
                int y = below ? (int) frame.bottom() + 2
                        : Math.max(2, Math.min(height - 2 - h, Math.round(frame.centerY() - h / 2f)));
                for (; y + h <= height - 2; y++) {
                    Rect area = new Rect(x, y, w, h);
                    if (blocked.stream().anyMatch(area::intersects)) continue;
                    var tabs = new ArrayList<Rect>();
                    for (int i = 0; i < count; i++) {
                        int line = i / across;
                        int offset = i % across * STEP;
                        if (below) offset += (across - Math.min(across, count - line * across)) * STEP / 2;
                        tabs.add(new Rect(x + (below ? offset : line * STEP), y + (below ? line * STEP : offset), 20, 20));
                    }
                    return new MenuButtonsLayout(side, area, List.copyOf(tabs));
                }
            }
        }
        return EMPTY;
    }
}
