package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.Locale;

/**
 * Health and mana as glass orbs at the two ends of the hotbar (round 5, Marc picked direction 2
 * of mocks/r4-bars.html; research/ui-overhaul/round4-mmo-bars.md). Each orb is a dark glass well
 * with an indigo rim; the liquid inside is lit from the upper left, its surface wobbles slowly,
 * two faint light pools swirl in it, a hit leaves a pale trail that holds and then drains, a heal
 * sends a shimmer and rising motes, and low health makes the orb breathe a red glow (at most one
 * pulse a second). Health over its maximum (absorption) is a gold layer on top with a gold rim;
 * overflow mana is a violet arc around the mana orb with its {@code +N}. Reduced motion keeps the
 * surface flat and every effect still. The numbers sit in the middle in Semibold 12 (10 when that does not fit) with a dark
 * outline and a drop shadow, the maximum under them.
 *
 * <p>Drawn in device pixels (a transform of one over the GUI scale), so the round edges and the
 * liquid columns are one screen pixel fine at every GUI scale. Client thread only.
 */
final class StatOrbs {
    /** Orb diameter, gap to the hotbar and lift from the screen's bottom, in GUI pixels. */
    static final float SIZE = 40;
    static final float GAP = 5;
    static final float LIFT = 1;
    /** A hit's trail holds this long before it drains; every new hit restarts the hold. */
    private static final long HOLD_NANOS = 400_000_000L;
    private static final long FLASH_NANOS = 110_000_000L;
    private static final long SHIMMER_NANOS = 900_000_000L;
    private static final TextStyle VALUE = new TextStyle(TextStyle.Weight.SEMIBOLD, 12);
    private static final TextStyle SMALL_VALUE = new TextStyle(TextStyle.Weight.SEMIBOLD, 10);
    private static final TextStyle MAX = TextStyle.CHIP;
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    /** One orb's animation state. */
    static final class Orb {
        private final float phase;
        float shown = Float.NaN;
        float trail = Float.NaN;
        long last = -1;
        long holdUntil;
        long flashUntil;
        long shimmerUntil;
        float shimmerStrength;
        long lastNanos;
        long frames;

        Orb(float phase) {
            this.phase = phase;
        }

        void reset() {
            shown = Float.NaN;
            trail = Float.NaN;
            last = -1;
            holdUntil = 0;
            flashUntil = 0;
            shimmerUntil = 0;
            lastNanos = 0;
        }
    }

    /** What one orb shows. */
    record Reading(long value, long max, long overflow, boolean health) {
    }

    private StatOrbs() {
    }

    /**
     * Draws one orb with its top left corner at ({@code x}, {@code y}) in GUI pixels.
     */
    static void draw(MinecraftPainter painter, Theme theme, Orb orb, Reading reading, float x, float y,
            boolean motion) {
        long now = System.nanoTime();
        float dt = orb.lastNanos == 0 ? 1 : Math.min(0.1f, (now - orb.lastNanos) / 1e9f);
        orb.lastNanos = now;
        double time = now / 1e9;

        long max = Math.max(1, reading.max());
        long value = Math.max(0, reading.value());
        long capacity = reading.health() ? Math.max(value, max) : max;
        float level = Math.min(1f, value / (float) capacity);
        float ratio = value / (float) max;
        boolean over = reading.health() && value > max;

        // A change of value: a drop holds a trail (health always, mana only for a real spend), a
        // rise shimmers (health always, softly for regen ticks; mana only for a real refill).
        if (orb.last >= 0 && value != orb.last) {
            float change = (value - orb.last) / (float) max;
            if (change < 0 && (reading.health() || change < -0.08f)) {
                orb.holdUntil = now + HOLD_NANOS;
                orb.flashUntil = reading.health() ? now + FLASH_NANOS : orb.flashUntil;
            } else if (change > 0 && (reading.health() || change > 0.05f)) {
                orb.shimmerUntil = now + SHIMMER_NANOS;
                orb.shimmerStrength = Math.min(1f, 0.35f + change * 5);
            }
        }
        orb.last = value;
        orb.shown = ease(orb.shown, level, dt, 9, motion);
        if (Float.isNaN(orb.trail) || orb.trail < orb.shown || !motion) {
            orb.trail = orb.shown;
        } else if (now >= orb.holdUntil) {
            orb.trail += (orb.shown - orb.trail) * (1 - (float) Math.exp(-dt * 3.5));
            if (orb.trail - orb.shown < 0.002f) {
                orb.trail = orb.shown;
            }
        }
        float flash = motion && now < orb.flashUntil ? (orb.flashUntil - now) / (float) FLASH_NANOS : 0;
        float shimmer = motion && now < orb.shimmerUntil
                ? orb.shimmerStrength * (orb.shimmerUntil - now) / (float) SHIMMER_NANOS : 0;
        boolean low = reading.health() && ratio < 0.3f;
        float pulse = !low ? 0 : motion ? 0.5f + 0.5f * (float) Math.sin(time * 2 * Math.PI / 1.2) : 0.6f;

        int base = theme.color(reading.health() ? ThemeTokens.DANGER : ThemeTokens.INFO);
        int gold = theme.color(ThemeTokens.WARNING);
        int accent = theme.color(ThemeTokens.ACCENT);

        float scale = UiFonts.guiScale();
        painter.pushTransform(x, y, 1 / scale);
        try {
            float d = Math.round(SIZE * scale);
            float r = d / 2;
            float u = scale; // one GUI pixel in device pixels

            // Ground shadow, and the low-health glow breathing around the orb.
            painter.shadow(0, u, d, d, r, 4 * u, u, 0x90000000);
            if (low) {
                int glow = Colors.withAlpha(base, Math.round(255 * (0.45f + 0.55f * pulse) * Math.min(1, 1.25f - ratio)));
                painter.shadow(-u, -u, d + 2 * u, d + 2 * u, r + u, 7 * u, 0, glow);
            }
            // Bezel and the dark glass well, tinted a little toward the accent.
            painter.fillRect(-1.5f * u, -1.5f * u, d + 3 * u, d + 3 * u, r + 1.5f * u, 0xF0070814);
            int wellTop = Colors.mix(0xFF181B40, accent | 0xFF000000, 0.10f);
            painter.fillGradient(0, 0, d, d, r, wellTop, 0xFF0D0F2A, 0.55f, 0xFF06071A);
            painter.grain(r - 0.78f * r, r - 0.78f * r, 1.56f * r, 1.56f * r, 0.55f * r, 0.07f);

            liquid(painter, orb, reading, d, r, u, base, gold, over ? max / (float) capacity : 1f,
                    flash, shimmer, pulse, motion, time);

            // Glass: inner rim shade, the window highlight upper left, a faint lower reflection.
            painter.strokeRect(u, u, d - 2 * u, d - 2 * u, 1.5f * u, r - u, 0x50000000);
            painter.radialLight(r - 0.30f * r, r - 0.52f * r, 0.50f * r, 0.28f * r, 0x58FFFFFF);
            painter.fillRect(r - 0.56f * r, r - 0.66f * r, 0.20f * r, 0.12f * r, 0.06f * r, 0x60FFFFFF);
            painter.radialLight(r + 0.18f * r, r + 0.74f * r, 0.42f * r, 0.12f * r, 0x1CFFFFFF);
            // The rim: indigo metal lit from above, gold while health is over its maximum.
            int rim = over ? gold : Colors.mix(accent | 0xFF000000, 0xFFFFFFFF, 0.15f);
            if (low) {
                rim = Colors.mix(rim, base | 0xFF000000, 0.45f + 0.45f * pulse);
            }
            painter.strokeGradient(-0.5f * u, -0.5f * u, d + u, d + u, 1.5f * u, r + 0.5f * u,
                    Colors.withAlpha(Colors.mix(rim, 0xFFFFFFFF, 0.25f), 0xF0), Colors.withAlpha(
                            Colors.mix(rim, 0xFF000000, 0.55f), 0xE0), 1f);
            if (!reading.health() && reading.overflow() > 0) {
                overflowArc(painter, theme, d, r, u, Math.min(1f, reading.overflow() / (float) max));
            }
        } finally {
            painter.popTransform();
        }

        numbers(painter, theme, reading, x, y, low, over);
        orb.frames++;
    }

    /**
     * The liquid, one device-pixel column at a time: a vertical gradient lit from the upper left,
     * the trail above it, the gold layer over the maximum, the bright surface line, the swirling
     * light pools and the heal motes.
     */
    private static void liquid(MinecraftPainter painter, Orb orb, Reading reading, float d, float r, float u,
            int base, int gold, float maxLine, float flash, float shimmer, float pulse, boolean motion, double time) {
        float shown = orb.shown;
        float trail = orb.trail;
        if (shown <= 0.001f && trail <= 0.001f) {
            return;
        }
        int light = Colors.mix(base, 0xFFFFFFFF, 0.42f);
        int deep = Colors.mix(base, 0xFF000000, 0.58f);
        int goldLight = Colors.mix(gold, 0xFFFFFFFF, 0.45f);
        int goldDeep = Colors.mix(gold, 0xFF000000, 0.45f);
        int trailColor = reading.health() ? 0xE0FFF1E2 : 0xD0E4F5FF;
        int surface = Colors.mix(base, 0xFFFFFFFF, 0.62f);
        float brighten = 0.30f * flash + 0.10f * pulse;

        // The surface wobbles: two slow waves, calmer near empty and full, livelier after a hit.
        float edgeCalm = Math.min(1f, Math.min(shown, 1 - shown) * 10);
        float slosh = motion ? Math.max(0, (orb.holdUntil - System.nanoTime()) / (float) HOLD_NANOS) : 0;
        float amp = motion ? (1.0f + 1.4f * slosh) * u * edgeCalm : 0;
        double t = time;
        float level = d - d * shown;
        float trailLevel = d - d * trail;
        float goldLine = d - d * maxLine;

        for (float cx = 0; cx < d; cx += 1) {
            float mid = cx + 0.5f - r;
            float half = (float) Math.sqrt(Math.max(0, r * r - mid * mid));
            float top = r - half;
            float bottom = r + half;
            if (bottom - top < 0.5f) {
                continue;
            }
            float px = cx / d;
            float wave = amp == 0 ? 0 : amp * (float) (0.65 * Math.sin(px * 2 * Math.PI * 1.15 + t * 1.6 + orb.phase)
                    + 0.35 * Math.sin(px * 2 * Math.PI * 1.9 - t * 1.1 + orb.phase * 1.7));
            float surfaceY = level + wave;
            float liquidTop = Math.min(bottom, Math.max(top, surfaceY));
            // Light from the upper left, darker toward both sides.
            float hx = mid / r;
            float lit = 0.20f * Math.max(0, 1 - Math.abs(hx + 0.35f) * 1.3f) + brighten;
            float shade = 0.40f * hx * hx * hx * hx;

            if (trail > shown + 0.002f) {
                float trailTop = Math.max(top, trailLevel + wave * 0.5f);
                if (trailTop < liquidTop && trailTop < bottom) {
                    painter.fillRect(cx, trailTop, 1, liquidTop - trailTop, 0, trailColor);
                }
            }
            if (liquidTop >= bottom) {
                continue;
            }
            float split = Math.max(liquidTop, Math.min(bottom, goldLine));
            if (split > liquidTop) {
                column(painter, cx, liquidTop, split, d, goldLight, gold, goldDeep, lit, shade);
            }
            if (bottom > split) {
                column(painter, cx, split, bottom, d, light, base, deep, lit, shade);
            }
            if (surfaceY > top && shown < 0.995f) {
                int line = Colors.mix(split > liquidTop ? Colors.mix(gold, 0xFFFFFFFF, 0.6f) : surface, 0xFFFFFFFF,
                        0.5f * shimmer);
                painter.fillRect(cx, surfaceY - 0.35f * u, 1, Math.min(0.9f * u, bottom - surfaceY + 0.35f * u), 0,
                        Colors.withAlpha(line, Math.round(200 + 55 * shimmer)));
            }
        }

        float liquidY = Math.max(0, level);
        if (motion && liquidY < d - 6 * u) {
            // Two faint light pools turning slowly in the liquid.
            painter.pushClip(0, liquidY + 2 * u, d, d - liquidY - 2 * u);
            for (int i = 0; i < 2; i++) {
                double a = t * 0.45 + orb.phase + i * Math.PI;
                float bx = r + (float) Math.cos(a) * 0.30f * r;
                float by = r + 0.22f * r + (float) Math.sin(a) * 0.16f * r;
                painter.radialLight(bx, by, 0.36f * r, 0.24f * r, Colors.withAlpha(light, 0x30));
            }
            painter.popClip();
        }
        if (shimmer > 0.01f && liquidY < d - 4 * u) {
            // Heal: a light along the surface and three motes rising through the liquid.
            painter.radialLight(r, Math.max(liquidY, 0.2f * d), 0.7f * r, 0.18f * r,
                    Colors.withAlpha(0xFFFFFFFF, Math.round(0x70 * shimmer)));
            for (int i = 0; i < 3; i++) {
                float p = (float) ((t * 0.9 + i / 3.0) % 1.0);
                float my = d - 0.18f * d - p * (d - 0.18f * d - liquidY);
                float mx = r + (i - 1) * 0.36f * r + (float) Math.sin(t * 3 + i * 2) * 1.2f * u;
                int alpha = Math.round(0xC0 * shimmer * (float) Math.sin(Math.PI * p));
                if (my > liquidY + u && alpha > 4) {
                    painter.fillRect(mx - 0.8f * u, my - 0.8f * u, 1.6f * u, 1.6f * u, 0.8f * u,
                            Colors.withAlpha(0xFFFFFFFF, alpha));
                }
            }
        }
    }

    /** One column of liquid from {@code from} to {@code to}: the orb-wide gradient over that span. */
    private static void column(MinecraftPainter painter, float x, float from, float to, float d, int light, int base,
            int deep, float lit, float shade) {
        int a = tone(Colors.threeStop(light, base, 0.45f, deep, from / d), lit, shade);
        int m = tone(Colors.threeStop(light, base, 0.45f, deep, (from + to) / 2 / d), lit, shade);
        int b = tone(Colors.threeStop(light, base, 0.45f, deep, to / d), lit, shade);
        painter.fillGradient(x, from, 1, to - from, 0, a, m, 0.5f, b);
    }

    private static int tone(int color, float lit, float shade) {
        int c = lit > 0 ? Colors.mix(color, 0xFFFFFFFF, Math.min(1, lit)) : color;
        return shade > 0 ? Colors.mix(c, 0xFF000000, Math.min(1, shade)) : c;
    }

    /** Overflow mana: a violet arc around the orb, clockwise from the lower left, as long as overflow over max. */
    private static void overflowArc(MinecraftPainter painter, Theme theme, float d, float r, float u, float share) {
        int start = theme.color(ThemeTokens.ACCENT_START);
        int end = theme.color(ThemeTokens.ACCENT_END);
        float ring = r + 3f * u;
        float dot = 1.6f * u;
        double from = Math.toRadians(120);
        double sweep = 2 * Math.PI * share;
        int steps = Math.max(2, (int) Math.ceil(ring * sweep / (0.6f * u)));
        for (int i = 0; i <= steps; i++) {
            double k = i / (double) steps;
            double a = from + sweep * k;
            float px = r + (float) Math.cos(a) * ring;
            float py = r + (float) Math.sin(a) * ring;
            painter.fillRect(px - dot / 2, py - dot / 2, dot, dot, dot / 2,
                    Colors.mix(start, end, (float) k));
        }
    }

    /** The value in Semibold 12 and the maximum under it, centred, outlined and shadowed. */
    private static void numbers(MinecraftPainter painter, Theme theme, Reading reading, float x, float y, boolean low,
            boolean over) {
        float r = SIZE / 2;
        float cx = x + r;
        float cy = y + r;
        String value = compact(reading.value());
        String max = compact(reading.max());
        // A soft dark pool behind the digits so they hold on any fill.
        painter.radialLight(cx, cy, 0.78f * r, 0.52f * r, 0x58000000);
        int color = over ? Colors.mix(theme.color(ThemeTokens.WARNING), 0xFFFFFFFF, 0.35f)
                : low ? 0xFFFFD0D9 : 0xFFFFFFFF;
        // Semibold 12 when it fits inside the glass, else Semibold 10 (five characters such as 7,065).
        TextStyle style = MEASURE.width(value, VALUE) <= SIZE - 9 ? VALUE : SMALL_VALUE;
        float vw = MEASURE.width(value, style);
        float mw = MEASURE.width(max, MAX);
        float vy = Math.round(cy - (style == VALUE ? 9.5f : 8.5f));
        strong(painter, value, Math.round(cx - vw / 2), vy, style, color);
        strong(painter, max, Math.round(cx - mw / 2), vy + (style == VALUE ? 12 : 11), MAX, 0xE0FFFFFF);
        if (!reading.health() && reading.overflow() > 0) {
            String extra = "+" + compact(reading.overflow());
            float ew = MEASURE.width(extra, MAX);
            strong(painter, extra, Math.round(cx - ew / 2), y - 12, MAX, theme.color(ThemeTokens.ACCENT_TEXT));
        }
    }

    /** Text with a two-pixel dark outline and a drop shadow: readable over red, blue, gold or empty glass. */
    private static void strong(MinecraftPainter painter, String text, float x, float y, TextStyle style, int color) {
        float px = 1f / UiFonts.guiScale();
        int dark = Colors.withAlpha(0xFF070814, Math.round((color >>> 24) * 0.92f));
        painter.text(text, x, y + 2 * px, style, Colors.withAlpha(0xFF000000, Math.round((color >>> 24) * 0.6f)),
                TextShadow.NONE);
        float[][] ring = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1},
                {-2, 0}, {2, 0}, {0, 2}};
        for (float[] step : ring) {
            painter.text(text, x + step[0] * px, y + step[1] * px, style, dark, TextShadow.NONE);
        }
        painter.text(text, x, y, style, color, TextShadow.NONE);
    }

    /** {@code 2,450}, {@code 12.4k}, {@code 124k}, {@code 1.2M}. */
    static String compact(long value) {
        if (value < 10_000) {
            return String.format(Locale.ROOT, "%,d", value);
        }
        if (value < 100_000) {
            return String.format(Locale.ROOT, "%.1fk", Math.floor(value / 100.0) / 10);
        }
        if (value < 1_000_000) {
            return (value / 1000) + "k";
        }
        return String.format(Locale.ROOT, "%.1fM", Math.floor(value / 100_000.0) / 10);
    }

    private static float ease(float shown, float target, float dt, float speed, boolean motion) {
        if (Float.isNaN(shown) || !motion) {
            return target;
        }
        float next = shown + (target - shown) * (1 - (float) Math.exp(-dt * speed));
        return Math.abs(target - next) < 0.001f ? target : next;
    }
}
