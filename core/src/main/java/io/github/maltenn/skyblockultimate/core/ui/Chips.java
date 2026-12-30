package io.github.maltenn.skyblockultimate.core.ui;

/**
 * Pieces that are thrown, fall, bounce twice and stay where they come to rest. They have weight: nothing hangs in the
 * air and nothing fades. Where each one is follows from its number and the time alone.
 */
final class Chips {
    /** Pixels a second, each second. */
    private static final double GRAVITY = 460;
    /** What of its speed a piece keeps when it hits the floor. */
    private static final double SPRING = 0.36;
    private static final double SLOWED = 0.45;

    private Chips() {
    }

    /**
     * One throw of {@code count} pieces from {@code x}, {@code y}.
     *
     * @param looks the pieces' pictures, see {@link Fragments}
     * @param elapsed milliseconds since it was thrown
     * @param reach how far to each side the widest lie at the end, {@code lift} how high the highest rise
     * @param floor where they come to rest
     * @param pulled milliseconds since something at {@code toX}, {@code toY} draws them in, negative before
     */
    static void paint(Painter out, int[][] looks, int count, double elapsed, float x, float y, float reach, float lift,
            float floor, int salt, double pulled, double pullMs, float toX, float toY) {
        if (elapsed <= 0 || looks.length == 0) {
            return;
        }
        for (int i = 0; i < count; i++) {
            float pixel = i % 5 == 0 ? 2 : i % 5 < 3 ? 1.5f : 1;
            float size = Fragments.SIDE * pixel;
            double drop = Math.max(0, floor - size - y);
            double up = Math.sqrt(2 * GRAVITY * lift * (0.3 + 0.7 * Confetti.chance(i, salt + 1)));
            double hit = Math.sqrt(up * up + 2 * GRAVITY * drop);
            double first = (up + hit) / GRAVITY;
            double second = 2 * hit * SPRING / GRAVITY;
            double third = second * SPRING;
            // Each side in turn, the far ones as often as the near ones.
            double side = (i % 2 == 0 ? -1 : 1) * (0.12 + 0.88 * (i / 2 + Confetti.chance(i, salt + 2)) / ((count + 1) / 2));
            double whole = first + SLOWED * second + SLOWED * SLOWED * third;
            double t = elapsed / 1000;
            double gone;
            double high;
            if (t < first) {
                gone = t;
                high = drop + up * t - GRAVITY * t * t / 2;
            } else if (t < first + second) {
                double at = t - first;
                gone = first + SLOWED * at;
                high = hit * SPRING * at - GRAVITY * at * at / 2;
            } else if (t < first + second + third) {
                double at = t - first - second;
                gone = first + SLOWED * second + SLOWED * SLOWED * at;
                high = hit * SPRING * SPRING * at - GRAVITY * at * at / 2;
            } else {
                gone = whole;
                high = 0;
            }
            float px = (float) (x + side * reach * gone / whole - size / 2);
            float py = floor - size - (float) high;
            // The near ones go first; what has arrived is inside.
            double pull = (pulled - 1.6 * Math.abs(toX - px)) / (pullMs * 0.7);
            if (pull >= 1) {
                continue;
            }
            if (pull > 0) {
                px += (toX - size / 2 - px) * (float) (pull * pull);
                py += (toY - size / 2 - py) * (float) (pull * pull * pull);
            }
            piece(out, looks[(i * 3 + salt) % looks.length], Math.round(px * 2) / 2f, Math.round(py * 2) / 2f, pixel);
        }
    }

    /** Pixels of one colour side by side are one rectangle. */
    private static void piece(Painter out, int[] look, float x, float y, float pixel) {
        for (int row = 0; row < Fragments.SIDE; row++) {
            for (int from = 0; from < Fragments.SIDE;) {
                int color = look[row * Fragments.SIDE + from];
                int to = from + 1;
                while (to < Fragments.SIDE && look[row * Fragments.SIDE + to] == color) {
                    to++;
                }
                if (color != 0) {
                    out.fillRect(x + from * pixel, y + row * pixel, (to - from) * pixel, pixel, 0, color);
                }
                from = to;
            }
        }
    }
}
