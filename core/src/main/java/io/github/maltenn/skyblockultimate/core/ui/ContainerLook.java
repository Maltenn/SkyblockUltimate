package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;

/**
 * The surface recipes of containers and SkyBlock chest menus (design-language.md sections 9.4,
 * 9.5 and the slot row of 6.2): the panel that replaces the vanilla container texture, the slot
 * wells, the lit hover well and the rarity well floor. Pure drawing over a {@link Painter}; the
 * platform decides which slot gets which well and never changes where anything is.
 *
 * <p>Wells are drawn 1 px smaller than the 18 px slot cell, centred, so neighbouring wells keep a
 * hairline of panel between them instead of merging into one dark grid. In the pixel look (Lite) a well
 * fills its cell, like the game's own slots, so every edge is on a whole pixel, and nothing fades.
 */
public final class ContainerLook {
    /** The vanilla slot cell, in GUI pixels; the item sits 1 px inside it. */
    public static final float CELL = 18;
    private static final float WELL = 17;

    private static float size(Theme theme) {
        return Surfaces.pixel(theme) ? CELL : WELL;
    }

    private ContainerLook() {
    }

    /** What a slot cell draws under its item (section 9.5). */
    public enum Well {
        /** Nothing: a menu button on a confirmed {@code buttons} menu, or a hidden filler pane. */
        NONE,
        /** An empty storage slot: {@code slot_empty}, gradient only, so empty wells recede. */
        EMPTY,
        /** A filled slot: the deep sunken well (inverted gradient, inner shadow, lip, grain). */
        FILLED,
        /** Close, Go Back, the page arrows, Confirm and Cancel: a raised well that reads as a control. */
        NAVIGATION
    }

    /**
     * A container panel where the vanilla texture was. The frontmost panel (the chest, or the
     * inventory on its own) is a full sheet with the signature highlight and the key light; a
     * supporting panel (the inventory under a chest) is one step darker, with the lighter shadow,
     * a 60 % highlight and a centred white sheen instead of the key light (section 4.5.5).
     */
    public static void panel(Painter out, Theme theme, float x, float y, float w, float h, boolean frontmost) {
        if (w <= 0 || h <= 0) {
            return;
        }
        float radius = theme.number(ThemeTokens.RADIUS_LARGE, 0);
        int flat = theme.color(ThemeTokens.MENU_BACKGROUND);
        float mid = theme.number(ThemeTokens.LIGHT_MID_STOP, 45) / 100f;
        int top;
        int middle;
        int bottom;
        if (frontmost) {
            Surfaces.sheetShadow(out, theme, x, y, w, h, radius);
            top = Colors.rgbWithAlphaOf(theme.color(ThemeTokens.SURFACE_TOP), flat);
            middle = flat;
            bottom = Colors.rgbWithAlphaOf(theme.color(ThemeTokens.SURFACE_BOTTOM), flat);
        } else {
            supportShadow(out, theme, x, y, w, h, radius);
            // One surface step darker: the flat surface at the top, sunken at the foot.
            top = flat;
            bottom = Colors.rgbWithAlphaOf(theme.color(ThemeTokens.SURFACE_SUNKEN), flat);
            middle = Colors.mix(top, bottom, 0.5f);
        }
        if (top == middle && middle == bottom) {
            out.fillRect(x, y, w, h, radius, flat);
        } else {
            out.fillGradient(x, y, w, h, radius, top, middle, mid, bottom);
        }
        if (frontmost) {
            keyLight(out, theme, x, y, w, h, radius);
        } else {
            sheen(out, theme, x, y, w, h, radius);
        }
        out.grain(x, y, w, h, radius, theme.number(ThemeTokens.GRAIN_SURFACE, 0) / 1000f);
        int highlight = theme.color(ThemeTokens.HIGHLIGHT_SURFACE);
        if (frontmost) {
            Surfaces.line(out, theme, x, y, w, radius, highlight);
            Surfaces.signatureHighlight(out, theme, x, y, w, radius);
        } else {
            float share = theme.number(ThemeTokens.SUPPORT_HIGHLIGHT, 100) / 100f;
            Surfaces.line(out, theme, x, y, w, radius, Colors.scaleAlpha(highlight, share));
        }
        Surfaces.bottomShade(out, theme, x, y, w, h, radius);
        if (Surfaces.pixel(theme)) {
            pixelGrain(out, x, y, w, h);
        }
        if (Surfaces.blocky(theme)) {
            Surfaces.bevel(out, theme, x, y, w, h, false);
        }
        Surfaces.glassEdge(out, theme, x, y, w, h, radius);
    }

    /**
     * The pixel look's panel texture (round 7, Marc on Lite's chest menu: "needs some texture"): a
     * sparse, fixed speckle of whole GUI pixels a step lighter or darker than the panel, like the
     * grain in the game's own stone-grey GUI texture. The pattern is hashed from the pixel's place
     * in the panel, so it never shimmers, and stays out of the outer two pixels (the bevel's).
     */
    public static void pixelGrain(Painter out, float x, float y, float w, float h) {
        int cols = (int) w - 4;
        int rows = (int) h - 4;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                int hash = col * 0x27D4EB2D ^ row * 0x165667B1;
                hash ^= hash >>> 15;
                hash *= 0x2C1B3C6D;
                hash ^= hash >>> 12;
                int pick = hash & 0xFF;
                if (pick < GRAIN_LIGHT) {
                    out.fillRect(x + 2 + col, y + 2 + row, 1, 1, 0, 0x0AFFFFFF);
                } else if (pick < GRAIN_LIGHT + GRAIN_DARK) {
                    out.fillRect(x + 2 + col, y + 2 + row, 1, 1, 0, 0x1C000000);
                }
            }
        }
    }

    /** Of 256, how many panel pixels the pixel grain lightens and darkens. */
    private static final int GRAIN_LIGHT = 10;
    private static final int GRAIN_DARK = 14;

    /** The supporting panel's two shadow layers: 26 % contact and 36 % ambient (section 4.5.5). */
    private static void supportShadow(Painter out, Theme theme, float x, float y, float w, float h, float radius) {
        int tint = theme.color(ThemeTokens.SHADOW);
        int contact = Colors.withAlpha(tint, percent(theme.number(ThemeTokens.SHADOW_CONTACT_SUPPORT, 0)));
        int ambient = Colors.withAlpha(tint & 0xFF000000 | 0x030410,
                percent(theme.number(ThemeTokens.SHADOW_ALPHA_SUPPORT, 0)));
        out.shadow(x, y, w, h, radius, 14, 4, ambient);
        out.shadow(x, y, w, h, radius, 2, 1, contact);
    }

    /**
     * The key light (section 4.5.6): one soft accent light from the top edge, centred 30 % across,
     * reaching 90 % of the width and 75 % of the height. Clipped so it stays inside the rounded
     * top corners.
     */
    public static void keyLight(Painter out, Theme theme, float x, float y, float w, float h, float radius) {
        int light = theme.color(ThemeTokens.KEY_LIGHT);
        if (light >>> 24 == 0) {
            return;
        }
        clippedLight(out, x, y, w, h, radius, x + w * 0.3f, y, w * 0.9f, h * 0.75f, light);
    }

    /** A centred white sheen on a sheet without the key light. */
    private static void sheen(Painter out, Theme theme, float x, float y, float w, float h, float radius) {
        int sheen = theme.color(ThemeTokens.SHEEN);
        if (sheen >>> 24 == 0) {
            return;
        }
        clippedLight(out, x, y, w, h, radius, x + w / 2, y, w * 0.7f, h * 0.8f, sheen);
    }

    private static void clippedLight(Painter out, float x, float y, float w, float h, float radius, float cx, float cy,
            float rx, float ry, int argb) {
        float r = RoundedRect.clampRadius(w, h, radius);
        // Below the corner row, full width; the corner row itself inset by the radius.
        out.pushClip(x, y + r, w, h - r);
        out.radialLight(cx, cy, rx, ry, argb);
        out.popClip();
        if (r > 0) {
            out.pushClip(x + r, y, w - 2 * r, r);
            out.radialLight(cx, cy, rx, ry, argb);
            out.popClip();
        }
    }

    /** The well of one 18 px slot cell whose top left corner is ({@code x}, {@code y}). */
    public static void well(Painter out, Theme theme, Well kind, float x, float y) {
        float size = size(theme);
        float wx = x + (CELL - size) / 2;
        float wy = y + (CELL - size) / 2;
        float radius = theme.number(ThemeTokens.RADIUS_SMALL, 0);
        switch (kind) {
            case NONE -> {
            }
            case EMPTY -> {
                int flat = theme.color(ThemeTokens.SLOT_EMPTY);
                if (flat >>> 24 == 0) {
                    return;
                }
                if (Surfaces.pixel(theme)) {
                    out.fillRect(wx, wy, size, size, 0, flat);
                } else {
                    int top = Colors.rgbWithAlphaOf(theme.color(ThemeTokens.SURFACE_SUNKEN_TOP), flat);
                    int bottom = Colors.rgbWithAlphaOf(theme.color(ThemeTokens.SURFACE_SUNKEN_BOTTOM), flat);
                    out.fillGradient(wx, wy, size, size, radius, top, flat,
                            theme.number(ThemeTokens.LIGHT_MID_STOP, 45) / 100f, bottom);
                }
                if (Surfaces.blocky(theme)) {
                    Surfaces.bevel(out, theme, wx, wy, size, size, true);
                }
            }
            case FILLED -> Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, wx, wy, size, size, radius,
                    ThemeTokens.SURFACE_SUNKEN);
            case NAVIGATION -> Surfaces.fill(out, theme, Surfaces.Kind.RAISED, wx, wy, size, size, radius,
                    ThemeTokens.SURFACE_RAISED);
        }
    }

    /**
     * The well under the pointer (section 6.2): the lit {@code slot_hover} well with its 11 %
     * highlight, a soft accent light inside its top, and a 1 px {@code slot_hover_edge} inset.
     * Drawn behind the item, instantly, with no glow.
     */
    public static void hoverWell(Painter out, Theme theme, float x, float y) {
        float size = size(theme);
        float wx = x + (CELL - size) / 2;
        float wy = y + (CELL - size) / 2;
        float radius = theme.number(ThemeTokens.RADIUS_SMALL, 0);
        Surfaces.fill(out, theme, Surfaces.Kind.SLOT_HOVER, wx, wy, size, size, radius, ThemeTokens.SLOT_HOVER);
        int light = Colors.withAlpha(theme.color(ThemeTokens.ACCENT),
                percent(theme.number(ThemeTokens.SLOT_HOVER_LIGHT, 0)));
        if (light >>> 24 != 0) {
            out.fillGradient(wx + 1, wy + 1, size - 2, 2, 0, light, Colors.scaleAlpha(light, 0.5f), 0.5f,
                    light & 0x00FFFFFF);
        }
        int edge = theme.color(ThemeTokens.SLOT_HOVER_EDGE);
        if (edge >>> 24 != 0) {
            out.strokeRect(wx, wy, size, size, 1, radius, edge);
        }
    }

    /**
     * The rarity mark (section 9.4): the tier colour rising from nothing at 40 % of the well to
     * {@code rarity_floor} at its bottom, plus a 1 px floor line at {@code rarity_floor_line},
     * inset 4 px, its ends fading. Drawn under the item. In the pixel look two flat steps and a plain line.
     */
    public static void rarityFloor(Painter out, Theme theme, float x, float y, int rgb) {
        int floor = percent(theme.number(ThemeTokens.RARITY_FLOOR, 0));
        int lineAlpha = percent(theme.number(ThemeTokens.RARITY_FLOOR_LINE, 0));
        if (floor == 0 && lineAlpha == 0) {
            return;
        }
        int clear = rgb & 0x00FFFFFF;
        if (Surfaces.pixel(theme)) {
            if (floor > 0) {
                out.fillRect(x + 1, y + 9, CELL - 2, 4, 0, floor / 2 << 24 | clear);
                out.fillRect(x + 1, y + 13, CELL - 2, 4, 0, floor << 24 | clear);
            }
            if (lineAlpha > 0) {
                out.fillRect(x + 1, y + CELL - 2, CELL - 2, 1, 0, lineAlpha << 24 | clear);
            }
            return;
        }
        float wx = x + (CELL - WELL) / 2;
        float wy = y + (CELL - WELL) / 2;
        float radius = theme.number(ThemeTokens.RADIUS_SMALL, 0);
        if (floor > 0) {
            float from = WELL * 0.4f;
            int bottom = floor << 24 | clear;
            out.fillGradient(wx, wy + from, WELL, WELL - from, radius, clear, Colors.mix(clear, bottom, 0.5f), 0.5f,
                    bottom);
        }
        if (lineAlpha > 0) {
            int line = lineAlpha << 24 | clear;
            float lx = wx + 4;
            float len = WELL - 8;
            float fade = len * 0.3f;
            float ly = wy + WELL - 2;
            out.fillHorizontalGradient(lx, ly, fade, 1, 0, clear, Colors.mix(clear, line, 0.5f), 0.5f, line);
            out.fillRect(lx + fade, ly, len - 2 * fade, 1, 0, line);
            out.fillHorizontalGradient(lx + len - fade, ly, fade, 1, 0, line, Colors.mix(line, clear, 0.5f), 0.5f,
                    clear);
        }
    }

    /** The recess behind the player model: a deep sunken well with {@code radius} 3 (section 9.4). */
    public static void recess(Painter out, Theme theme, float x, float y, float w, float h) {
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, x, y, w, h, theme.number(ThemeTokens.RADIUS, 0),
                ThemeTokens.SURFACE_SUNKEN);
    }

    /**
     * A quiet arrow pointing right inside the box (the crafting arrow the vanilla texture carried):
     * a 1 px shaft and a three-step head in {@code text_muted}.
     */
    public static void arrow(Painter out, Theme theme, float x, float y, float w, float h) {
        int color = theme.color(ThemeTokens.TEXT_MUTED);
        float cy = y + Math.round(h / 2) - 1;
        float end = x + w;
        // The shaft runs to the tip pixel; the head steps back diagonally from it, so the two
        // strokes meet in a point instead of a blunt bar.
        out.fillRect(x, cy, w, 1, 0, color);
        for (int i = 1; i <= 3; i++) {
            out.fillRect(end - 1 - i, cy - i, 1, 1, 0, color);
            out.fillRect(end - 1 - i, cy + i, 1, 1, 0, color);
        }
    }

    /** The furnace's rising heat, 13 px square: three wavering 1 px strokes in {@code text_muted}. */
    public static void flames(Painter out, Theme theme, float x, float y) {
        int color = theme.color(ThemeTokens.TEXT_MUTED);
        for (int i = 0; i < 3; i++) {
            for (int part = 0; part < 4; part++) {
                out.fillRect(x + 1 + i * 5 + part % 2, y + 1 + part * 3, 1, 3, 0, color);
            }
        }
    }

    private static int percent(float value) {
        return Math.round(255 * Math.max(0, Math.min(100, value)) / 100f);
    }
}
