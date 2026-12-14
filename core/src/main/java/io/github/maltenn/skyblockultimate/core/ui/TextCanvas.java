package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

/**
 * A {@link Painter} that draws into a grid of characters, for golden layout tests and for
 * explaining layouts in docs without the game. One cell covers {@code cellWidth x cellHeight} GUI
 * pixels (by default one vanilla glyph). Fills draw {@code .}, outlines {@code #}, items {@code @},
 * and text draws its own characters.
 */
public final class TextCanvas implements Painter {
    private final char[][] cells;
    private final float cellWidth;
    private final float cellHeight;
    private final Deque<float[]> transforms = new ArrayDeque<>();
    private final Deque<float[]> clips = new ArrayDeque<>();
    private float tx;
    private float ty;
    private float scale = 1;

    public TextCanvas(int columns, int rows, float cellWidth, float cellHeight) {
        cells = new char[rows][columns];
        for (char[] row : cells) {
            Arrays.fill(row, ' ');
        }
        this.cellWidth = cellWidth;
        this.cellHeight = cellHeight;
    }

    public TextCanvas(int columns, int rows) {
        this(columns, rows, 6, 9);
    }

    @Override
    public void fillRect(float x, float y, float w, float h, float radius, int argb) {
        forCells(x, y, w, h, (c, r, edge) -> cells[r][c] = '.');
    }

    @Override
    public void strokeRect(float x, float y, float w, float h, float lineWidth, float radius, int argb) {
        forCells(x, y, w, h, (c, r, edge) -> {
            if (edge) {
                cells[r][c] = '#';
            }
        });
    }

    @Override
    public void text(String text, float x, float y, float textScale, int argb, boolean bold, TextShadow shadow) {
        int col = col(x);
        int row = row(y);
        for (int i = 0; i < text.length(); i++) {
            set(col + i, row, text.charAt(i));
        }
    }

    @Override
    public void item(String itemId, float x, float y, float size) {
        set(col(x), row(y), '@');
    }

    @Override
    public void pushClip(float x, float y, float w, float h) {
        clips.push(new float[] {sx(x), sy(y), sx(x + w), sy(y + h)});
    }

    @Override
    public void popClip() {
        clips.pop();
    }

    @Override
    public void pushTransform(float translateX, float translateY, float s) {
        transforms.push(new float[] {tx, ty, scale});
        tx = tx + translateX * scale;
        ty = ty + translateY * scale;
        scale *= s;
    }

    @Override
    public void popTransform() {
        float[] t = transforms.pop();
        tx = t[0];
        ty = t[1];
        scale = t[2];
    }

    /** The grid as lines, trailing spaces removed, trailing empty lines dropped. */
    @Override
    public String toString() {
        StringBuilder out = new StringBuilder();
        int last = cells.length - 1;
        while (last >= 0 && new String(cells[last]).isBlank()) {
            last--;
        }
        for (int r = 0; r <= last; r++) {
            out.append(new String(cells[r]).stripTrailing()).append('\n');
        }
        return out.toString();
    }

    private interface CellAction {
        void apply(int col, int row, boolean edge);
    }

    private void forCells(float x, float y, float w, float h, CellAction action) {
        int c0 = col(x);
        int r0 = row(y);
        int c1 = Math.max(c0, (int) Math.ceil(sx(x + w) / cellWidth) - 1);
        int r1 = Math.max(r0, (int) Math.ceil(sy(y + h) / cellHeight) - 1);
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                if (inside(c, r)) {
                    action.apply(c, r, r == r0 || r == r1 || c == c0 || c == c1);
                }
            }
        }
    }

    private void set(int c, int r, char ch) {
        if (inside(c, r)) {
            cells[r][c] = ch;
        }
    }

    private boolean inside(int c, int r) {
        if (r < 0 || r >= cells.length || c < 0 || c >= cells[r].length) {
            return false;
        }
        float px = (c + 0.5f) * cellWidth;
        float py = (r + 0.5f) * cellHeight;
        for (float[] clip : clips) {
            if (px < clip[0] || py < clip[1] || px >= clip[2] || py >= clip[3]) {
                return false;
            }
        }
        return true;
    }

    private float sx(float x) {
        return tx + x * scale;
    }

    private float sy(float y) {
        return ty + y * scale;
    }

    private int col(float x) {
        return (int) Math.floor(sx(x) / cellWidth + 1e-3f);
    }

    private int row(float y) {
        return (int) Math.floor(sy(y) / cellHeight + 1e-3f);
    }
}
