package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.item.MenuScale;

/** Conversions between window GUI units and the local coordinates of a menu or tooltip. */
public final class MenuScaleMath {
    private MenuScaleMath() {}

    public static double round(double f) {
        return MenuScale.Config.factor(f);
    }

    public static double snap(double f, int guiScale, boolean wholePixels) {
        if (!wholePixels || f == 1) return f;
        double pixels = guiScale * f;
        return Math.max(1, f < 1 ? Math.floor(pixels) : Math.ceil(pixels)) / guiScale;
    }

    public static double fit(double f, int guiW, int guiH, int panelW, int panelH, int margin) {
        double limit = Math.min((guiW - 2.0 * margin) / panelW, (guiH - 2.0 * margin) / panelH);
        return Math.min(f, Math.max(0.5, limit));
    }

    public static int virtual(int gui, double f) { return (int) Math.ceil(toFrame(gui, f)); }
    public static double toFrame(double gui, double f) { return gui / f; }
    public static double toGui(double frame, double f) { return frame * f; }
    public static int anchor(int coord, double from, double to) {
        return (int) Math.round(coord * from / to);
    }

    public static double tooltipFit(double t, int height, int guiH, int margin, boolean fit, double min) {
        int room = guiH - 2 * margin;
        if (!fit || height <= 0 || height * t <= room) return t;
        return Math.min(t, Math.max(min, room / (double) height));
    }
}
