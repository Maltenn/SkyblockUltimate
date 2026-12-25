package io.github.maltenn.skyblockultimate.core.pictures;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Changes to one screenshot, kept as areas in parts of its size (0 to 1) so they fit the preview and the
 * full picture alike. The file itself is never touched: {@link #apply} makes the pixels of a copy.
 */
public final class PictureEdit {
    /** The colour over a hidden area, in the preview and in the copy. */
    public static final int COVER = 0xFF1B1D2E;

    /** What a drag across the picture does. */
    public enum Tool { CROP, HIDE }

    /** Edges in parts of the whole picture, left and top first. */
    public record Area(double left, double top, double right, double bottom) {
        public static final Area ALL = new Area(0, 0, 1, 1);

        /** Between two corners, in any order, cut to the picture. */
        public static Area between(double x1, double y1, double x2, double y2) {
            return new Area(Math.clamp(Math.min(x1, x2), 0, 1), Math.clamp(Math.min(y1, y2), 0, 1),
                    Math.clamp(Math.max(x1, x2), 0, 1), Math.clamp(Math.max(y1, y2), 0, 1));
        }

        /** Smaller than this is a click, not an area. */
        boolean tiny() {
            return right - left < 0.01 || bottom - top < 0.01;
        }
    }

    private record Step(Area crop, List<Area> hidden) {}

    /** Pixels row by row, as 0xAARRGGBB. */
    public record Pixels(int width, int height, int[] argb) {}

    private final List<Step> steps = new ArrayList<>(List.of(new Step(Area.ALL, List.of())));

    private Step now() {
        return steps.getLast();
    }

    public Area crop() {
        return now().crop();
    }

    public List<Area> hidden() {
        return now().hidden();
    }

    public boolean changed() {
        return steps.size() > 1;
    }

    /** Adds an area. False when it is only a click. */
    public boolean add(Tool tool, Area area) {
        if (area.tiny()) return false;
        if (tool == Tool.CROP) {
            steps.add(new Step(area, now().hidden()));
        } else {
            var hidden = new ArrayList<>(now().hidden());
            hidden.add(area);
            steps.add(new Step(now().crop(), List.copyOf(hidden)));
        }
        return true;
    }

    public void undo() {
        if (changed()) steps.removeLast();
    }

    /** The picture with every hidden area covered, cut to the crop. */
    public Pixels apply(Pixels from) {
        int[] argb = from.argb().clone();
        for (Area area : hidden()) hide(argb, from.width(), from.height(), area);
        int left = (int) Math.floor(crop().left() * from.width());
        int top = (int) Math.floor(crop().top() * from.height());
        int width = Math.max(1, (int) Math.ceil(crop().right() * from.width()) - left);
        int height = Math.max(1, (int) Math.ceil(crop().bottom() * from.height()) - top);
        int[] cut = new int[width * height];
        for (int y = 0; y < height; y++) System.arraycopy(argb, (top + y) * from.width() + left, cut, y * width, width);
        return new Pixels(width, height, cut);
    }

    private static void hide(int[] argb, int width, int height, Area area) {
        int x0 = (int) Math.floor(area.left() * width), x1 = (int) Math.ceil(area.right() * width);
        int y0 = (int) Math.floor(area.top() * height), y1 = (int) Math.ceil(area.bottom() * height);
        // Flat, not blurred or in blocks: those can be matched against known letters.
        for (int y = y0; y < y1; y++) Arrays.fill(argb, y * width + x0, y * width + x1, COVER);
    }
}
