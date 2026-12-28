package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.function.Supplier;

/**
 * The player's name plate and SkyBlock level (round 9, feedback-round9.md): the plate from round 8's
 * idea 4 carries the name in every display, and one of four displays shows the way to the next level:
 * ten blocks (Marc and Lucas's default), a level bar, a banner, or the number filling up.
 *
 * <p>Drawn beside the player's head on the pause menu's card (round 10); the level only in SkyBlock. The colours are
 * Hypixel's own codes (Marc's table, 2026-12-19), one per 40 levels.
 */
public final class LevelPlate {
    public static final Setting<String> DISPLAY = Setting.choice("appearance.style.level_display", "blocks",
            "blocks", "bar", "banner", "number");

    /** One per 40 levels, from level 0. {@code §7 §f §e §a §2 §b §3 §9 §d §5 §6 §c §4}. */
    private static final int[] TIERS = {0xFFAAAAAA, 0xFFFFFFFF, 0xFFFFFF55, 0xFF55FF55, 0xFF00AA00, 0xFF55FFFF,
        0xFF00AAAA, 0xFF5555FF, 0xFFFF55FF, 0xFFAA00AA, 0xFFFFAA00, 0xFFFF5555, 0xFFAA0000};
    private static final ValueKey<Long> LEVEL = ValueKey.of("skyblock_level_bar.level", Long.class);
    private static final ValueKey<Long> PROGRESS = ValueKey.of("skyblock_level_bar.progress", Long.class);
    private static final int LINE = 0xFF05061A;
    private static final int PLATE_H = 18;
    private static final int BANNER_W = 24;
    private static final int BANNER_H = 32;
    private static final TextStyle NUMBER = new TextStyle(TextStyle.Weight.SEMIBOLD, 24);
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private static Supplier<Values> values = () -> null;
    private static long[] shownInstead;

    private LevelPlate() {
    }

    /** Hypixel's colour for a SkyBlock level. */
    public static int color(long level) {
        return TIERS[(int) Math.min(TIERS.length - 1, Math.max(0, level) / 40)];
    }

    public static void setValues(Supplier<Values> source) {
        values = source;
    }

    /** For the game test: shows this level and XP (0 to 100, or -1 for unknown) as if read; {@code null} clears. */
    public static void preview(long[] levelAndXp) {
        shownInstead = levelAndXp;
    }

    /** The level and the XP into it (-1 when only the level is known), or {@code null}. */
    private static long[] read() {
        if (shownInstead != null) {
            return shownInstead;
        }
        Values v = values.get();
        if (v == null) {
            return null;
        }
        Long level = v.get(LEVEL).or(() -> v.get(SkyblockValues.SKYBLOCK_LEVEL)).orElse(null);
        return level == null ? null : new long[] {level, v.get(PROGRESS).map(p -> Math.clamp(p, 0L, 100L)).orElse(-1L)};
    }

    /** Its height; without a level (not in SkyBlock, or not read yet) only the plate with the name. */
    public static int height(String display, boolean skyblock) {
        long[] now = skyblock || shownInstead != null ? read() : null;
        if (now == null || now[1] < 0) {
            return PLATE_H;
        }
        return switch (display) {
            case "banner" -> BANNER_H;
            case "number" -> PLATE_H + 4;
            case "bar" -> PLATE_H + 4 + 14;
            default -> PLATE_H + 4 + 8;
        };
    }

    /** "64 of 100 XP" under the displays that do not say it themselves; empty without a level. */
    static String progress(String display, boolean skyblock) {
        long[] now = skyblock || shownInstead != null ? read() : null;
        return now == null || now[1] < 0 || display.equals("banner") || display.equals("bar") ? "" : now[1] + " of 100 XP";
    }

    /** Draws the plate and the display with its top left at {@code x, y}, {@code w} wide. */
    public static void draw(Painter out, Theme theme, String display, String name, boolean skyblock, float x, float y,
            float w) {
        long[] now = skyblock || shownInstead != null ? read() : null;
        if (now == null) {
            plate(out, theme, x, y, w, theme.color(ThemeTokens.ACCENT), -1, name);
            return;
        }
        long level = now[0];
        long xp = now[1];
        int color = color(level);
        switch (xp < 0 ? "plate" : display) {
            case "plate" -> plate(out, theme, x, y, w, color, level, name);
            case "banner" -> {
                banner(out, x, y, color, xp);
                centred(out, Long.toString(level), x + BANNER_W / 2f, y + 10, TextStyle.MEDIUM);
                float left = x + BANNER_W + 6;
                plate(out, theme, left, y, x + w - left, color, -1, name);
                out.text(xp + " / 100 XP", left + 1, y + PLATE_H + 5, TextStyle.CAPTION,
                        theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.SHADOW);
            }
            case "number" -> {
                String text = Long.toString(level);
                float tw = MEASURE.width(text, NUMBER);
                // Oxanium's digits stand on 9 gp below the text's y whatever the size; the game font's grow down.
                boolean smooth = UiFonts.smooth();
                float ty = smooth ? y + PLATE_H - 9 : y;
                float digits = smooth ? 0.63f * NUMBER.size() : 7f / 9 * NUMBER.size();
                float foot = smooth ? y + PLATE_H + 0.5f : y + digits;
                out.text(text, x, ty, NUMBER, dark(color, 0.62f), TextShadow.SHADOW);
                // The colour stands in the digits as high as the XP.
                float rise = Math.round(digits * xp / 100f);
                out.pushClip(x, foot - rise, tw + 2, rise + 3);
                out.text(text, x, ty, NUMBER, color, TextShadow.NONE);
                out.popClip();
                float left = Math.round(x + tw + 7);
                plate(out, theme, left, y + 1, x + w - left, color, -1, name);
            }
            case "bar" -> {
                plate(out, theme, x, y, w, color, -1, name);
                float top = y + PLATE_H + 4;
                String text = Long.toString(level);
                float box = Math.round(MEASURE.width(text, TextStyle.MEDIUM)) + 11;
                out.fillRect(x, top, w, 14, 0, LINE);
                block(out, x + 1, top + 1, box, 12, color);
                centred(out, text, x + 1 + box / 2, top + 3, TextStyle.MEDIUM);
                float track = w - box - 3;
                out.fillRect(x + box + 2, top + 1, track, 12, 0, Themes.night(theme, 0xFF090A1B));
                float fill = Math.round(track * xp / 100f);
                if (fill > 0) {
                    block(out, x + box + 2, top + 1, fill, 12, color);
                }
                String label = xp + " / 100";
                out.text(label, x + w - 5 - MEASURE.width(label, TextStyle.CAPTION), top + 3, TextStyle.CAPTION, 0xFFFFFFFF,
                        TextShadow.OUTLINE);
            }
            default -> {
                plate(out, theme, x, y, w, color, level, name);
                float top = y + PLATE_H + 4;
                out.fillRect(x, top, w, 8, 0, LINE);
                float at = x + 1;
                for (int i = 0; i < 10; i++) {
                    float end = x + Math.round((w - 1) * (i + 1) / 10);
                    float cell = end - at - (i < 9 ? 1 : 0);
                    out.fillRect(at, top + 1, cell, 6, 0, Themes.night(theme, 0xFF191C3A));
                    float part = Math.round(cell * Math.clamp(xp / 10f - i, 0f, 1f));
                    if (part > 0) {
                        block(out, at, top + 1, part, 6, color);
                    }
                    at = end;
                }
            }
        }
    }

    /** The plate: dark, washed with the level's colour from the left. {@code level} below 0 leaves it out. */
    private static void plate(Painter out, Theme theme, float x, float y, float w, int color, long level, String name) {
        out.fillRect(x, y, w, PLATE_H, 0, LINE);
        int right = Themes.night(theme, 0xFF0C0D20);
        int wash = Colors.mix(right, color, 0.34f);
        out.fillHorizontalGradient(x + 1, y + 1, w - 2, PLATE_H - 2, 0, wash, Colors.mix(wash, right, 0.6f), 0.5f, right);
        int edge = dark(color, 0.35f);
        out.fillHorizontalGradient(x + 1, y + 1, w - 2, 1, 0, edge, Colors.mix(edge, right, 0.5f), 0.5f, right);
        out.fillRect(x + 1, y + 1, 1, PLATE_H - 2, 0, edge);
        float at = x + 6;
        float ty = y + 5;
        if (level >= 0) {
            int bracket = theme.color(ThemeTokens.TEXT_MUTED);
            at = run(out, "[", at, ty, bracket);
            at = run(out, Long.toString(level), at, ty, color);
            at = run(out, "]", at, ty, bracket) + 4;
        }
        out.text(name, at, ty, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT), TextShadow.SHADOW);
    }

    private static float run(Painter out, String text, float x, float y, int color) {
        out.text(text, x, y, TextStyle.MEDIUM, color, TextShadow.SHADOW);
        return x + MEASURE.width(text, TextStyle.MEDIUM);
    }

    private static void centred(Painter out, String text, float x, float y, TextStyle style) {
        out.text(text, Math.round(x - MEASURE.width(text, style) / 2), y, style, 0xFFFFFFFF, TextShadow.OUTLINE);
    }

    /** A lit block: lighter at its top and left, darker at its foot. */
    private static void block(Painter out, float x, float y, float w, float h, int color) {
        out.fillGradient(x, y, w, h, 0, color, dark(color, 0.12f), 0.5f, dark(color, 0.34f));
        out.fillRect(x, y, w, 1, 0, Colors.mix(color, 0xFFFFFFFF, 0.5f));
        out.fillRect(x, y + h - 1, w, 1, 0, dark(color, 0.55f));
    }

    /** Cloth from a brass rod with a swallow tail, dyed up to the XP. */
    private static void banner(Painter out, float x, float y, int color, long xp) {
        int tail = BANNER_W / 4;
        float dyed = BANNER_H - Math.round((BANNER_H - 3) * xp / 100f);
        for (int i = 2; i < BANNER_W - 2; i++) {
            int in = Math.min(i - 2, BANNER_W - 3 - i);
            int end = BANNER_H - Math.max(0, Math.round(tail * in / (BANNER_W / 2f - 2.5f)));
            boolean side = in == 0;
            boolean fold = i % 7 == 4;
            int lit = side ? LINE : dark(color, fold ? 0.3f : 0.1f);
            int dull = side ? LINE : dark(color, fold ? 0.78f : 0.7f);
            float split = Math.max(3, Math.min(end, dyed));
            out.fillRect(x + i, y + 3, 1, split - 3, 0, dull);
            out.fillRect(x + i, y + split, 1, end - split, 0, lit);
            out.fillRect(x + i, y + end - 1, 1, 1, 0, LINE);
        }
        out.fillRect(x, y, BANNER_W, 4, 0, LINE);
        out.fillRect(x + 1, y + 1, BANNER_W - 2, 1, 0, 0xFFFFE2A0);
        out.fillRect(x + 1, y + 2, BANNER_W - 2, 1, 0, 0xFFB87A2C);
    }

    private static int dark(int color, float by) {
        return Colors.mix(color, 0xFF0A0A28, by);
    }
}
