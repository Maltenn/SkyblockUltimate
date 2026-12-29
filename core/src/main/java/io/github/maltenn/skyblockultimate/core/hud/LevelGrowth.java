package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.core.ui.Colors;

/**
 * How much is made of a new level (round 18): a little more with every one, visibly more for each ten, and a finale of
 * its own for the highest there is. Pure arithmetic.
 *
 * @param heat 0 for the first level to 1 for the highest
 * @param peak whether this is the highest level there is
 * @param step 1 for a level that ends a ten, 2 for one that ends a hundred, else 0
 * @param size of the number, in GUI pixels
 * @param pixels how many small blocks fly
 * @param rings how many rings run outward; the last one as strong as the part after the comma
 * @param light 0 to 1, of the light behind the box
 * @param color of the box, the light and the rings
 * @param length from the first frame to the last, in milliseconds
 */
public record LevelGrowth(float heat, boolean peak, int step, float size, int pixels, float rings, float light, int color,
        double length) {
    private static final int GREEN = 0xFFA9F25C;
    private static final int CYAN = 0xFF55DDF0;
    private static final int PURPLE = 0xFFB184FF;
    public static final int GOLD = 0xFFFFC44F;
    static final double PEAK_MS = 5000;
    /** Without a highest level half of the way is behind the player here, and the end is never reached. */
    private static final float OPEN_HALF = 60;

    /** @param top the highest level, or 0 when there is none or nobody knows it */
    public static LevelGrowth of(int level, int top) {
        if (level > 0 && level == top) {
            return new LevelGrowth(1, true, 0, 46, 90, 5, 1, GOLD, PEAK_MS);
        }
        int at = Math.max(0, level);
        // Past a highest level that was raised since, nobody knows how far it goes.
        float heat = top > at ? at / (float) top : at / (at + OPEN_HALF) * 0.9f;
        int step = at == 0 || at % 10 != 0 ? 0 : at % 100 == 0 ? 2 : 1;
        return new LevelGrowth(heat, false, step, 24 + 13 * heat + 3 * step,
                Math.round((10 + 38 * heat) * (1 + 0.6f * step)), 1 + 2 * heat + step, 0.25f + 0.5f * heat + 0.12f * step,
                color(heat), 2600 + 1000 * heat + 500 * step);
    }

    /** Green, cyan, purple and gold, as the way to the highest level goes on. */
    public static int color(float heat) {
        return heat < 0.35f ? Colors.mix(GREEN, CYAN, heat / 0.35f)
                : heat < 0.7f ? Colors.mix(CYAN, PURPLE, (heat - 0.35f) / 0.35f)
                : Colors.mix(PURPLE, GOLD, Math.min(1, (heat - 0.7f) / 0.3f));
    }

    public float boxHeight() {
        return Math.round(size + 6);
    }

    /** The size in the game's own font, which is drawn in whole steps only. */
    public int pixelSteps() {
        return peak ? 4 : step > 0 || heat > 0.6f ? 3 : 2;
    }

    /** How strong ring {@code i} is, 0 to 1. */
    public float ring(int i) {
        return Math.clamp(rings - i, 0f, 1f);
    }
}
