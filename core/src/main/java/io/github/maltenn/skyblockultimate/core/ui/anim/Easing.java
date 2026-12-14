package io.github.maltenn.skyblockultimate.core.ui.anim;

/**
 * Maps animation progress 0..1 to eased progress. A small named set plus CSS-style cubic Béziers,
 * which themes and packs can name.
 */
@FunctionalInterface
public interface Easing {
    float apply(float t);

    Easing LINEAR = t -> t;
    Easing EASE_IN = t -> t * t * t;
    Easing EASE_OUT = t -> 1 - (1 - t) * (1 - t) * (1 - t);
    Easing EASE_IN_OUT = t -> t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
    Easing EXPO_OUT = t -> t >= 1 ? 1 : 1 - (float) Math.pow(2, -10 * t);

    /** The curve CSS calls {@code cubic-bezier(x1, y1, x2, y2)}; x1 and x2 must be within 0..1. */
    static Easing cubicBezier(float x1, float y1, float x2, float y2) {
        if (x1 < 0 || x1 > 1 || x2 < 0 || x2 > 1) {
            throw new IllegalArgumentException("x1 and x2 must be within 0..1");
        }
        return t -> {
            if (t <= 0) {
                return 0;
            }
            if (t >= 1) {
                return 1;
            }
            // Solve x(s) = t for s by bisection (monotonic in s), then return y(s).
            float lo = 0;
            float hi = 1;
            float s = t;
            for (int i = 0; i < 24; i++) {
                float x = bezier(s, x1, x2);
                if (Math.abs(x - t) < 1e-5f) {
                    break;
                }
                if (x < t) {
                    lo = s;
                } else {
                    hi = s;
                }
                s = (lo + hi) / 2;
            }
            return bezier(s, y1, y2);
        };
    }

    /** By name, for themes: linear, ease_in, ease_out, ease_in_out, expo_out. */
    static Easing named(String name) {
        return switch (name) {
            case "linear" -> LINEAR;
            case "ease_in" -> EASE_IN;
            case "ease_out" -> EASE_OUT;
            case "ease_in_out" -> EASE_IN_OUT;
            case "expo_out" -> EXPO_OUT;
            default -> throw new IllegalArgumentException("unknown easing " + name);
        };
    }

    private static float bezier(float s, float p1, float p2) {
        float u = 1 - s;
        return 3 * u * u * s * p1 + 3 * u * s * s * p2 + s * s * s;
    }
}
