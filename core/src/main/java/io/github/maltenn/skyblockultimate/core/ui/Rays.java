package io.github.maltenn.skyblockultimate.core.ui;

/**
 * Rays of light in square cells that turn around a point, fading outward: the backdrop of a drop or a high level. The
 * angles of a size are worked out once, so a frame is a walk over about a thousand cells. Client thread only.
 */
public final class Rays {
    /** One cell, in GUI pixels. */
    static final int CELL = 4;
    private static final int BANDS = 4;

    private int columns = -1;
    private int rows = -1;
    /** Each cell's direction as a part of a full turn; -1 where nothing is drawn. */
    private float[] turn = {};
    private byte[] band = {};

    /**
     * @param radiusX how far they reach to the sides, {@code radiusY} up and down
     * @param turned how far they have turned, in full turns
     * @param argb their colour at the middle
     */
    public void paint(Painter out, float centerX, float centerY, float radiusX, float radiusY, int count, double turned,
            int argb) {
        if (radiusX < CELL || radiusY < CELL || argb >>> 24 == 0) {
            return;
        }
        // Whole cells inside the radius, so nothing reaches past it.
        prepare((int) (radiusX / CELL) * 2, (int) (radiusY / CELL) * 2);
        float left = centerX - columns * CELL / 2f;
        float top = centerY - rows * CELL / 2f;
        double shift = -(turned * count) % count;
        for (int row = 0; row < rows; row++) {
            int from = 0;
            int lit = -1;
            for (int column = 0; column <= columns; column++) {
                int here = -1;
                if (column < columns) {
                    int cell = row * columns + column;
                    if (turn[cell] >= 0) {
                        double phase = turn[cell] * count + shift;
                        here = phase - Math.floor(phase) < 0.5 ? band[cell] : -1;
                    }
                }
                if (here != lit) {
                    if (lit >= 0) {
                        out.fillRect(left + from * CELL, top + row * CELL, (column - from) * CELL, CELL, 0,
                                Colors.scaleAlpha(argb, (lit + 1f) / BANDS));
                    }
                    from = column;
                    lit = here;
                }
            }
        }
    }

    private void prepare(int wide, int high) {
        if (wide == columns && high == rows) {
            return;
        }
        columns = wide;
        rows = high;
        if (turn.length < wide * high) {
            turn = new float[wide * high];
            band = new byte[wide * high];
        }
        for (int row = 0; row < high; row++) {
            for (int column = 0; column < wide; column++) {
                double x = column + 0.5 - wide / 2.0;
                double y = row + 0.5 - high / 2.0;
                double far = Math.hypot(x / (wide / 2.0), y / (high / 2.0));
                int cell = row * wide + column;
                turn[cell] = far >= 1 ? -1 : (float) (Math.atan2(y, x) / (2 * Math.PI) + 0.5);
                band[cell] = (byte) Math.clamp((int) ((1 - far) * BANDS), 0, BANDS - 1);
            }
        }
    }
}
