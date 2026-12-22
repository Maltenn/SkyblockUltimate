package io.github.maltenn.skyblockultimate.core.render;

/** Frame-independent camera motion. All calculations use magnification ratios. */
public final class ZoomMotion {
    static final double MIN_ZOOMED = 1.25;
    static final double MAX = 32;

    private ZoomMotion() {}

    public static double follow(double current, double target, long elapsedNanos, int transitionMillis) {
        target = Double.isNaN(target) ? 1 : Math.clamp(target, 1, MAX);
        if (transitionMillis == 0 || elapsedNanos > 250_000_000L || Double.isNaN(current)) return target;
        current = Math.clamp(current, 1, MAX);
        if (current == target) return target;
        double weight = -Math.expm1(-3.0 * Math.max(0, elapsedNanos) / (transitionMillis * 1_000_000.0));
        double start = Math.log(current);
        double next = Math.exp(start + (Math.log(target) - start) * weight);
        return Math.abs(next - target) <= target * 0.002 ? target : next;
    }

    public static double stepped(double current, double step, int notches) {
        double next = notches > 0 ? current * step : notches < 0 ? current / step : current;
        return Math.clamp(next, MIN_ZOOMED, MAX);
    }

    public static float fov(float vanilla, double magnification) {
        return magnification == 1 ? vanilla : Math.max(1f, (float) (vanilla / magnification));
    }

    public static double sensitivity(String mouse, double magnification) {
        return "vanilla".equals(mouse) ? 1 : 1 / magnification;
    }
}
