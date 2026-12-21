package io.github.maltenn.skyblockultimate.core.ui;

import java.util.Locale;

/**
 * What moves on an item card in the colour of the item's rarity (rounds 11 to 13; the first is Marc's
 * own combination). Everything is a function of the time, so a still clock gives a still picture.
 */
public enum CardEffect {
    NONE,
    /** Diamond embers rise from the line under the header; rarer items have more of them. */
    EMBERS,
    /** Embers climb the outside of the card too. */
    BURNING,
    /** Slow light moves behind the embers. */
    AURORA,
    /** The item lights the header, brightest around its block. */
    FORGE;

    private static final int GLOW = 14;
    private static final float LIFE_MS = 2600;

    public static CardEffect of(String name) {
        for (CardEffect effect : values()) {
            if (effect.id().equals(name)) {
                return effect;
            }
        }
        return EMBERS;
    }

    /** The name the setting stores. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** How many embers an item of this rarity (0 for common) has. */
    public static int embers(int tier) {
        return 5 + 3 * Math.clamp(tier, 0, 6);
    }

    /**
     * Draws over the header's background and under its text.
     *
     * @param header the header's height; its foot is the line the embers rise from
     * @param well the item block's size, or 0 without one
     */
    public void header(Painter out, float x, float y, float width, float header, float well, int rgb, int tier,
            float timeMs) {
        if (this == NONE) {
            return;
        }
        float foot = y + header;
        out.pushClip(x, y, width, header);
        if (this == AURORA) {
            aurora(out, x, y, width, header, rgb, timeMs);
        }
        if (this == FORGE && well > 0) {
            float breathe = 0.85f + 0.15f * (float) Math.sin(timeMs / 900);
            float cx = x + well / 2 + 7;
            out.radialLight(cx, y + header / 2, well * 2.1f, header * 1.1f, argb(rgb, 0.42f * breathe));
            out.radialLight(cx, y + header / 2, well, header * 0.8f, argb(Colors.mix(0xFF000000 | rgb, 0xFFFFFFFF, 0.4f), 0.3f * breathe));
        }
        // The line glows like coal.
        out.fillGradient(x, foot - GLOW, width, GLOW, 0, argb(rgb, 0), argb(rgb, 0.10f), 0.5f, argb(rgb, 0.30f));
        embers(out, x + 3, width - 6, foot, header - 2, rgb, embers(tier), timeMs, 0);
        out.popClip();
    }

    /** Draws around the whole card, before its box. */
    public void around(Painter out, float x, float y, float width, float height, int rgb, int tier, float timeMs) {
        if (this != BURNING) {
            return;
        }
        float flicker = 0.85f + 0.15f * (float) Math.sin(timeMs / 230) * (float) Math.sin(timeMs / 370);
        out.shadow(x, y, width, height, 0, 7, 0, argb(rgb, 0.42f * flicker));
        float reach = Math.min(height, 110);
        int each = embers(tier) / 2 + 2;
        embers(out, x - 7, 7, y + height + 2, reach, rgb, each, timeMs, 41);
        embers(out, x + width, 7, y + height + 2, reach, rgb, each, timeMs, 83);
        embers(out, x, width, y + 1, 12, rgb, each, timeMs, 127);
    }

    private static void aurora(Painter out, float x, float y, float w, float h, int rgb, float timeMs) {
        int cool = Colors.mix(0xFF000000 | rgb, 0xFF6EE7FF, 0.55f);
        for (int i = 0; i < 3; i++) {
            float phase = timeMs / 4200 + i * 2.1f;
            float cx = x + w * (0.5f + 0.42f * (float) Math.sin(phase));
            float cy = y + h * (0.45f + 0.2f * (float) Math.cos(phase * 1.3f));
            out.radialLight(cx, cy, w * 0.34f, h * 0.85f, argb(i == 1 ? cool : rgb, 0.34f));
        }
    }

    private static void embers(Painter out, float x, float width, float foot, float reach, int rgb, int count,
            float timeMs, int seed) {
        int hot = Colors.mix(0xFF000000 | rgb, 0xFFFFF2C8, 0.55f);
        for (int i = 0; i < count; i++) {
            float speed = 0.75f + 0.5f * hash(seed + i * 7 + 1);
            float age = fraction(timeMs * speed / LIFE_MS + hash(seed + i * 7 + 2));
            float climb = reach * (0.45f + 0.55f * hash(seed + i * 7 + 3));
            float sway = (float) Math.sin(age * 5 + i) * 2.5f;
            float ex = x + width * hash(seed + i * 7 + 4) + sway;
            float ey = foot - age * climb;
            float seen = Math.min(1, age * 8) * (1 - age) * (1 - age);
            if (seen < 0.04f) {
                continue;
            }
            int color = argb(Colors.mix(hot, 0xFF000000 | rgb, Math.min(1, age * 1.6f)), 0.95f * seen);
            boolean large = i % 3 == 0 && age < 0.55f;
            ex = Math.round(ex * 2) / 2f;
            ey = Math.round(ey * 2) / 2f;
            if (large) {
                out.fillRect(ex, ey - 1, 1, 3, 0, color);
                out.fillRect(ex - 1, ey, 1, 1, 0, color);
                out.fillRect(ex + 1, ey, 1, 1, 0, color);
            } else {
                out.fillRect(ex, ey, 1, 1, 0, color);
            }
        }
    }

    private static int argb(int rgb, float alpha) {
        return Math.round(255 * Math.clamp(alpha, 0, 1)) << 24 | rgb & 0xFFFFFF;
    }

    private static float fraction(float v) {
        return v - (float) Math.floor(v);
    }

    /** 0 to 1, the same for the same number. */
    private static float hash(int n) {
        int h = n * 0x9E3779B1;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        return (h >>> 8 & 0xFFFF) / 65536f;
    }
}
