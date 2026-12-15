package io.github.maltenn.skyblockultimate.platform.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2fStack;

/**
 * Round 4 font variants (branch claude/font-variants, test only): knobs that make the smooth text
 * heavier, edged or brighter, so the finalists can be compared in game. The defaults change
 * nothing. Letter spacing and the supersampled raster are font families of their own
 * ({@code <font>_ls25}, {@code <font>_ss}, see platform/build.gradle). Client thread only.
 */
public final class FontTuning {
    /** A dark edge under every smooth text, one device pixel wide. */
    public enum Edge { NONE, SOFT, OUTLINE }

    /** The edge colour: the darkest indigo of the modern theme, not pure black. */
    private static final int EDGE_RGB = 0x07061A;

    private static int weightShift;
    private static Edge edge = Edge.NONE;
    private static float lift;

    private FontTuning() {
    }

    /**
     * Sets the knobs: {@code weightShift} moves every weight up (Regular to Medium, Medium to
     * SemiBold; SemiBold stays), {@code lift} moves text colours that far towards white (0 to 1).
     * Call {@link UiFonts#setFamily} afterwards so cached fonts and styles start over.
     */
    public static void set(int weightShift, Edge edge, float lift) {
        FontTuning.weightShift = Math.max(0, weightShift);
        FontTuning.edge = edge;
        FontTuning.lift = Math.clamp(lift, 0, 1);
    }

    static int weightShift() {
        return weightShift;
    }

    public static Edge edge() {
        return edge;
    }

    /** {@code argb} moved towards white by the lift, alpha kept. */
    public static int lift(int argb) {
        if (lift <= 0) {
            return argb;
        }
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        r += Math.round((255 - r) * lift);
        g += Math.round((255 - g) * lift);
        b += Math.round((255 - b) * lift);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    /**
     * The edge passes for one text, drawn before it: SOFT is a shadow one device pixel down and
     * right with a fainter one straight down, OUTLINE four faint copies one device pixel around.
     * {@code px} is one device pixel in the current pose's units; {@code draw} draws the text
     * at the origin in the given colour.
     */
    static void edge(GuiGraphicsExtractor graphics, float px, int alpha, TextDraw draw) {
        if (edge == Edge.NONE || alpha < 8) {
            return;
        }
        float[][] steps = edge == Edge.SOFT
                ? new float[][] {{px, px, 0.55f}, {0, px, 0.30f}}
                : new float[][] {{-px, 0, 0.42f}, {px, 0, 0.42f}, {0, -px, 0.42f}, {0, px, 0.5f}};
        Matrix3x2fStack pose = graphics.pose();
        for (float[] step : steps) {
            int a = Math.round(alpha * step[2]);
            if (a < 8) {
                continue; // the game draws a very low alpha as opaque
            }
            pose.pushMatrix();
            pose.translate(step[0], step[1]);
            draw.draw((a << 24) | EDGE_RGB);
            pose.popMatrix();
        }
    }

    /** {@link #edge} for a vanilla line drawn at {@code x, y} (tooltips). */
    public static void edge(GuiGraphicsExtractor graphics, Font font, FormattedCharSequence text, int x, int y) {
        if (edge == Edge.NONE || !UiFonts.smooth()) {
            return;
        }
        edge(graphics, 1f / UiFonts.guiScale(), 0xFF, color -> {
            int rgb = color & 0xFFFFFF;
            FormattedCharSequence dark = sink -> text.accept((index, style, codepoint) ->
                    sink.accept(index, style.withColor(rgb).withoutShadow(), codepoint));
            graphics.text(font, dark, x, y, color, false);
        });
    }

    /** Draws a text at the origin in one colour. */
    @FunctionalInterface
    interface TextDraw {
        void draw(int argb);
    }
}
