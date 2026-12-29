package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.MarkerLook;

/** Allocation-free waypoint drawing rules. */
public final class MarkerMath {
    public static final double NEAR_FLOOR = .25;
    public static final int SKY = 320;

    private MarkerMath() {}

    public static boolean shown(MarkerLook look, double d) {
        return look.maxDistance() == 0 || d <= look.maxDistance();
    }

    public static float alpha(MarkerLook look, double d, boolean body) {
        if (Double.isNaN(d)) return 1;
        return faded(look, d, body, look.opacity());
    }

    /** Labels have an opacity of their own but fade out with distance like the rest. */
    public static float labelAlpha(MarkerLook look, double d) {
        return faded(look, d, false, look.labelOpacity());
    }

    private static float faded(MarkerLook look, double d, boolean body, int opacity) {
        double factor = opacity / 100.0;
        int far = look.fadeFar();
        if (far > 0 && far < look.maxDistance() && d > far) {
            factor *= 1 - smooth((d - far) / (look.maxDistance() - far));
        }
        if (body && look.fadeNear() > 0 && d < look.fadeNear()) {
            factor *= NEAR_FLOOR + (1 - NEAR_FLOOR) * smooth(d / look.fadeNear());
        }
        return (float) factor;
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** A width drawn at the usual thickness, in the chosen one. */
    public static float width(MarkerLook look, float usual) {
        return (float) (usual * look.lineWidth() / MarkerLook.LINE_WIDTH);
    }

    public static float labelScale(MarkerLook look, double d) {
        return (float) (Math.clamp(d / 8, .25, look.labelFar() / 8.0) * look.labelSize());
    }

    /** A letter pixel of the usual label, in blocks per block of distance. */
    private static final double LETTER_PIXEL = .32 / 16 / 8;

    /**
     * How many screen pixels one pixel of a label's letters covers. Always a whole number: at 2.2 some
     * strokes are twice as thick as others and a name looks squeezed. A label within its distance never
     * gets smaller than text of the interface at the same height, however wide the view. Beyond it the letters
     * shrink to half of that, so that far marks do not ask for attention.
     * @param distance blocks from the eyes, so turning the head changes no size
     * @param focal screen pixels of one block at a depth of one
     * @param height of the picture in pixels
     */
    public static int labelPixels(MarkerLook look, double distance, double focal, int height) {
        int least = Math.max(1, (int) Math.round(height / 540.0 * look.labelSize()));
        double usual = LETTER_PIXEL * look.labelSize() * focal;
        double near = Math.clamp(usual, least, 2 * least);
        if (distance <= look.labelFar()) return (int) Math.round(near);
        return Math.max(Math.max(1, least / 2), (int) Math.round(near * look.labelFar() / distance));
    }

    /** Text that shows through walls is drawn this close to the eyes at most, before any fog begins. */
    private static final double TEXT_REACH = 8;

    /** What to multiply the way from the eyes to a text with, so that it ends before the fog and names keep their order. */
    public static double beforeFog(double depth) {
        return TEXT_REACH / (TEXT_REACH + depth);
    }

    public static boolean labelShown(MarkerLook look, double d) {
        return look.labels() && d >= look.labelHideNear();
    }

    public static boolean beamShown(MarkerLook look, double d) {
        return look.beam() && d >= look.beamHideNear();
    }

    public static double beamTop(MarkerLook look, double baseY) {
        return look.beamHeight() == 0 ? Math.max(SKY, baseY + 1) : baseY + look.beamHeight();
    }

    public static boolean boxShown(MarkerLook look) {
        return !look.box().equals("off");
    }

    /** The look for shapes that follow a mob or a player: walls hide those, whatever the player picked for places. */
    public static MarkerLook living(MarkerLook look) {
        if (!look.throughWalls().equals("always")) return look;
        return new MarkerLook(look.opacity(), look.fadeNear(), look.fadeFar(), look.maxDistance(), look.beam(),
                look.beamHeight(), look.beamHideNear(), look.box(), look.labels(), look.distanceText(), look.labelSize(),
                look.labelFar(), look.labelHideNear(), "keep", look.labelOpacity(), look.labelShadow(), look.lineWidth());
    }

    public static boolean throughWalls(MarkerLook look, boolean feature) {
        return look.throughWalls().equals("keep") ? feature : look.throughWalls().equals("always");
    }

    public static boolean filled(MarkerLook look, boolean feature) {
        return look.box().equals("keep") ? feature : look.box().equals("filled");
    }

    public static boolean distanceText(MarkerLook look, boolean feature) {
        return look.distanceText().equals("keep") ? feature : look.distanceText().equals("on");
    }

    /** A name with how far it is, as distances are written everywhere: {@code Forge · 10 m}. */
    public static String labelText(String text, boolean distance, double d) {
        if (!distance) return text;
        String far = Math.round(d) + " m";
        return text.isBlank() ? far : text + " · " + far;
    }

    public static int withAlpha(int argb, float factor) {
        int alpha = Math.clamp(Math.round((argb >>> 24) * factor), 0, 255);
        return (alpha << 24) | (argb & 0xFFFFFF);
    }
}
