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
        double factor = look.opacity() / 100.0;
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

    public static float labelScale(MarkerLook look, double d) {
        return (float) (Math.clamp(d / 8, .25, look.labelFar() / 8.0) * look.labelSize());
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

    public static boolean throughWalls(MarkerLook look, boolean feature) {
        return look.throughWalls().equals("keep") ? feature : look.throughWalls().equals("always");
    }

    public static boolean filled(MarkerLook look, boolean feature) {
        return look.box().equals("keep") ? feature : look.box().equals("filled");
    }

    public static boolean distanceText(MarkerLook look, boolean feature) {
        return look.distanceText().equals("keep") ? feature : look.distanceText().equals("on");
    }

    public static int withAlpha(int argb, float factor) {
        int alpha = Math.clamp(Math.round((argb >>> 24) * factor), 0, 255);
        return (alpha << 24) | (argb & 0xFFFFFF);
    }
}
