package io.github.maltenn.skyblockultimate.features.items;

/**
 * How different two colors look: CIEDE2000, worked out here from the published formula (CIE 142-2001). 1 is about the
 * smallest difference an eye can see side by side.
 */
final class ColorDistance {
    /** Under this two pieces look the same. */
    static final double SAME = 1;
    /** Up to this they still look like the same color. */
    static final double CLOSE = 6;
    /** Beyond this it makes no sense to name the other color. */
    static final double NEAR = 12;

    /** CIE L*a*b* under D65. */
    record Lab(double l, double a, double b) {
        static Lab of(int rgb) {
            double r = linear(rgb >> 16 & 0xFF), g = linear(rgb >> 8 & 0xFF), b = linear(rgb & 0xFF);
            double x = bent((0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047);
            double y = bent(0.2126729 * r + 0.7151522 * g + 0.0721750 * b);
            double z = bent((0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883);
            return new Lab(116 * y - 16, 500 * (x - y), 200 * (y - z));
        }

        private static double linear(int channel) {
            double c = channel / 255d;
            return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
        }

        private static double bent(double t) {
            return t > 216d / 24389 ? Math.cbrt(t) : (24389d / 27 * t + 16) / 116;
        }
    }

    private static final double FAR = Math.pow(25, 7);

    private ColorDistance() {}

    static double between(int one, int two) {
        return one == two ? 0 : between(Lab.of(one), Lab.of(two));
    }

    static double between(Lab one, Lab two) {
        double mean = (Math.hypot(one.a, one.b) + Math.hypot(two.a, two.b)) / 2;
        double stretch = 1 + 0.5 * (1 - gray(mean));
        double a1 = one.a * stretch, a2 = two.a * stretch;
        double c1 = Math.hypot(a1, one.b), c2 = Math.hypot(a2, two.b);
        double h1 = hue(a1, one.b), h2 = hue(a2, two.b);
        boolean colorless = c1 * c2 == 0;
        double turn = colorless ? 0 : h2 - h1;
        if (turn > 180) turn -= 360;
        else if (turn < -180) turn += 360;
        double dl = two.l - one.l, dc = c2 - c1, dh = 2 * Math.sqrt(c1 * c2) * sin(turn / 2);
        double l = (one.l + two.l) / 2, c = (c1 + c2) / 2, h = h1 + h2;
        if (!colorless) h = Math.abs(h1 - h2) <= 180 ? h / 2 : (h < 360 ? h + 360 : h - 360) / 2;
        double t = 1 - 0.17 * cos(h - 30) + 0.24 * cos(2 * h) + 0.32 * cos(3 * h + 6) - 0.20 * cos(4 * h - 63);
        double off = (l - 50) * (l - 50);
        double sl = 1 + 0.015 * off / Math.sqrt(20 + off), sc = 1 + 0.045 * c, sh = 1 + 0.015 * c * t;
        double blue = (h - 275) / 25;
        double rt = -2 * gray(c) * sin(60 * Math.exp(-blue * blue));
        double pl = dl / sl, pc = dc / sc, ph = dh / sh;
        return Math.sqrt(Math.max(0, pl * pl + pc * pc + ph * ph + rt * pc * ph));
    }

    private static double gray(double chroma) {
        double c = Math.pow(chroma, 7);
        return Math.sqrt(c / (c + FAR));
    }

    private static double hue(double a, double b) {
        if (a == 0 && b == 0) return 0;
        double h = Math.toDegrees(Math.atan2(b, a));
        return h < 0 ? h + 360 : h;
    }

    private static double sin(double degrees) { return Math.sin(Math.toRadians(degrees)); }
    private static double cos(double degrees) { return Math.cos(Math.toRadians(degrees)); }
}
