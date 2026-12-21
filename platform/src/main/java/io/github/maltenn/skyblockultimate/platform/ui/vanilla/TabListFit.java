package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

/** How wide the tab list sheet may be, and how far apart its columns stand. All sizes in GUI pixels. */
final class TabListFit {
    static final int GAP = 16;
    /** The gap when the usual one would push the sheet off the screen. */
    static final int GAP_NARROW = 8;
    private static final int MARGIN = 8;

    private TabListFit() {
    }

    /** The widest sheet that keeps a margin on both sides of the screen. */
    static int room(int screenWidth) {
        return screenWidth - 2 * MARGIN;
    }

    /** The gap between columns: the usual one, or the narrow one when only that fits the screen. */
    static int columnGap(float columnsWidth, int columns, int screenWidth, int padding) {
        float sheet = columnsWidth + GAP * (columns - 1) + 2 * padding;
        return Math.ceil(sheet) <= room(screenWidth) ? GAP : GAP_NARROW;
    }
}
