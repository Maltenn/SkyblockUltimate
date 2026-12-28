package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;

/**
 * The surface recipes of the round 2 look (design-language.md section 4.5): light from above, a
 * fine top highlight, a glass edge, static grain and soft shadows, built from the {@link Painter}
 * shading primitives and the theme's tokens. Every widget and card draws its surfaces through
 * these, so a theme (or the vanilla theme, whose lighting tokens are flat and whose light, grain
 * and shadow tokens are zero) restyles them all at once.
 *
 * <p>Order of a surface: shadow, fill (gradient), grain, highlight and shades, edge, then content.
 */
public final class Surfaces {
    private Surfaces() {
    }

    /** What a surface is, which decides its lighting stops, highlight and grain (section 4.4). */
    public enum Kind {
        /** Wells: slots, fields, tracks. Darker at the top, a bottom lip, no top highlight. */
        SUNKEN("surface_sunken", ThemeTokens.LIP_SUNKEN, ThemeTokens.GRAIN_SURFACE),
        /** Sheets and panels on a screen. */
        SURFACE("surface", ThemeTokens.HIGHLIGHT_SURFACE, ThemeTokens.GRAIN_SURFACE),
        /** HUD cards and the hotbar (surface stops, the HUD highlight, grain only on tall cards). */
        HUD("surface", ThemeTokens.HIGHLIGHT_HUD, ThemeTokens.GRAIN_HUD),
        /** Buttons at rest, the settings sidebar, chips, keycaps. */
        RAISED("surface_raised", ThemeTokens.HIGHLIGHT_RAISED, ThemeTokens.GRAIN_RAISED),
        /** Tooltips (raised stops, a quieter highlight). */
        TOOLTIP("surface_raised", ThemeTokens.HIGHLIGHT_TOOLTIP, ThemeTokens.GRAIN_RAISED),
        /** A hovered button or control. */
        HOVER("surface_hover", ThemeTokens.HIGHLIGHT_HOVER, ThemeTokens.GRAIN_RAISED),
        /** A hovered list row: half a hovered button's highlight, so hover never outranks a selection. */
        ROW_HOVER("surface_hover", ThemeTokens.HIGHLIGHT_ROW_HOVER, ThemeTokens.GRAIN_RAISED),
        /** A selected row or segment, a pressed button. */
        SELECTED("surface_selected", ThemeTokens.HIGHLIGHT_HOVER, ThemeTokens.GRAIN_RAISED),
        /** The accent fill: primary button, toggle track when on. */
        ACCENT("accent", ThemeTokens.HIGHLIGHT_ACCENT, ThemeTokens.GRAIN_ACCENT),
        /** The hovered slot well, behind the item. */
        SLOT_HOVER("slot_hover", ThemeTokens.HIGHLIGHT_SLOT, ThemeTokens.GRAIN_RAISED);

        private final ColorRef top;
        private final ColorRef bottom;
        private final ColorRef light;
        private final String grain;

        Kind(String base, ColorRef light, String grain) {
            this.top = ColorRef.token(base + "_top");
            this.bottom = ColorRef.token(base + "_bottom");
            this.light = light;
            this.grain = grain;
        }

        /** The lighting stop at the top edge. */
        public ColorRef top() {
            return top;
        }

        public ColorRef bottom() {
            return bottom;
        }
    }

    /**
     * The kind of surface a background token is drawn as, or {@code null} for a colour that is
     * drawn flat (chip fills, overlays, fixed colours).
     */
    public static Kind kindOf(ColorRef background) {
        if (!(background instanceof ColorRef.Token token)) {
            return null;
        }
        return switch (token.token().value()) {
            case "surface_sunken" -> Kind.SUNKEN;
            case "surface", "menu_background" -> Kind.SURFACE;
            case "hud_background" -> Kind.HUD;
            case "surface_raised" -> Kind.RAISED;
            case "tooltip_background" -> Kind.TOOLTIP;
            case "surface_hover" -> Kind.HOVER;
            case "surface_selected" -> Kind.SELECTED;
            case "accent" -> Kind.ACCENT;
            case "slot_hover" -> Kind.SLOT_HOVER;
            default -> null;
        };
    }

    /**
     * A lit surface: the vertical gradient through {@code flat} (whose alpha the whole surface
     * keeps), grain, and the top highlight; a sunken well gets its bottom lip and, when 12 px tall
     * or more, the inner shadow instead.
     */
    public static void fill(Painter out, Theme theme, Kind kind, float x, float y, float w, float h, float radius,
            int flat) {
        if (w <= 0 || h <= 0 || flat >>> 24 == 0) {
            return;
        }
        int top = Colors.rgbWithAlphaOf(theme.color(kind.top), flat);
        int bottom = Colors.rgbWithAlphaOf(theme.color(kind.bottom), flat);
        float mid = theme.number(ThemeTokens.LIGHT_MID_STOP, 45) / 100f;
        if (top == flat && bottom == flat) {
            out.fillRect(x, y, w, h, radius, flat);
        } else {
            out.fillGradient(x, y, w, h, radius, top, flat, mid, bottom);
        }
        if (kind != Kind.HUD || h >= theme.number(ThemeTokens.GRAIN_HUD_MIN_HEIGHT, 24)) {
            out.grain(x, y, w, h, radius, theme.number(kind.grain, 0) / 1000f);
        }
        boolean hudOnly = kind == Kind.HUD && !blocky(theme) && hudBlocky(theme);
        boolean bevelled = blocky(theme) || hudOnly;
        float edge = kind == Kind.HUD ? edgeFade(flat) : 1;
        if (kind == Kind.HUD && bevelled) {
            bevel(out, x, y, w, h, false,
                    Colors.scaleAlpha(theme.color(hudOnly ? ThemeTokens.HUD_BEVEL_LIGHT : ThemeTokens.BEVEL_LIGHT), edge),
                    Colors.scaleAlpha(theme.color(hudOnly ? ThemeTokens.HUD_BEVEL_DARK : ThemeTokens.BEVEL_DARK), edge));
        } else if (bevelled) {
            bevel(out, theme, x, y, w, h, kind == Kind.SUNKEN);
        }
        if (kind == Kind.SUNKEN) {
            if (h >= 12) {
                innerShadow(out, theme, x, y, w, radius);
            }
            line(out, theme, x, y + h - 1, w, radius, theme.color(ThemeTokens.LIP_SUNKEN));
        } else if (!bevelled || !pixel(theme) && kind != Kind.HUD) {
            // A blocky HUD card's bevel is its highlight and shade; other blocky surfaces of a
            // smooth theme keep the fading top highlight over the bevel.
            line(out, theme, x + (bevelled ? 1 : 0), y + (bevelled ? 1 : 0), w - (bevelled ? 2 : 0), radius,
                    Colors.scaleAlpha(theme.color(kind.light), edge));
            if (kind == Kind.HUD && !bevelled) {
                // Round 3, more shading: HUD cards get the sheet's bottom shade too, so they read as lit objects.
                bottomShade(out, theme, x, y, w, h, radius);
            }
        }
    }

    /** True when the theme draws the pixel way (Lite, round 6): bevels, outlines, square knobs. */
    public static boolean pixel(Theme theme) {
        return theme.number(ThemeTokens.PIXEL, 0) >= 1;
    }

    /**
     * True when every surface is drawn blocky (round 8: Overhaul, Lite, and our own screens in
     * Classic): square, bevelled, outlined. Overhaul keeps its light, grain and smooth text on it.
     */
    public static boolean blocky(Theme theme) {
        return pixel(theme) || theme.number(ThemeTokens.BLOCKY, 0) >= 1;
    }

    /** True when HUD cards are drawn blocky (round 7: Overhaul and Lite; not Classic). */
    public static boolean hudBlocky(Theme theme) {
        return blocky(theme) || theme.number(ThemeTokens.HUD_BLOCKY, 0) >= 1;
    }

    /** A radius written in code as the theme draws it: none when the theme is blocky. */
    public static float round(Theme theme, float radius) {
        return blocky(theme) ? 0 : radius;
    }

    /**
     * The line between two cards of one docked panel: the outline's color, a little lighter than the edge itself; on
     * cards without an outline (Classic) a faint light one.
     */
    public static int hudDivider(Theme theme) {
        int line = Colors.scaleAlpha(hudOutline(theme), 0.8f * edgeFade(theme.color(ThemeTokens.HUD_BACKGROUND)));
        return line >>> 24 >= 24 ? line : Colors.scaleAlpha(theme.color(ThemeTokens.HUD_LABEL), 0.25f);
    }

    /** The color of a HUD card's edge, before it fades with the card. */
    public static int hudOutline(Theme theme) {
        return theme.color(blocky(theme) ? ThemeTokens.PIXEL_OUTLINE : hudBlocky(theme) ? ThemeTokens.HUD_OUTLINE
                : ThemeTokens.HUD_BORDER);
    }

    /** The corner radius of a HUD card: square when the HUD is blocky. */
    public static float hudRadius(Theme theme) {
        return hudBlocky(theme) ? 0 : theme.number(ThemeTokens.RADIUS_HUD, theme.number(ThemeTokens.RADIUS, 0));
    }

    /**
     * The game's GUI bevel in whole pixels: {@code bevel_light} along the top and left inside edge,
     * {@code bevel_dark} along the bottom and right; swapped for a sunken well, which reads pressed
     * in like an inventory slot. The corners belong to the edge they start (top-left light, bottom-right
     * dark), as in the game's button textures.
     */
    public static void bevel(Painter out, Theme theme, float x, float y, float w, float h, boolean sunken) {
        if (w < 3 || h < 3) {
            return;
        }
        bevel(out, x, y, w, h, sunken, theme.color(ThemeTokens.BEVEL_LIGHT), theme.color(ThemeTokens.BEVEL_DARK));
    }

    /** {@link #bevel(Painter, Theme, float, float, float, float, boolean)} in the given colours. */
    public static void bevel(Painter out, float x, float y, float w, float h, boolean sunken, int light, int dark) {
        if (w < 3 || h < 3) {
            return;
        }
        int first = sunken ? dark : light;
        int second = sunken ? light : dark;
        if (first >>> 24 != 0) {
            out.fillRect(x, y, w - 1, 1, 0, first);
            out.fillRect(x, y + 1, 1, h - 2, 0, first);
        }
        if (second >>> 24 != 0) {
            out.fillRect(x + 1, y + h - 1, w - 1, 1, 0, second);
            out.fillRect(x + w - 1, y + 1, 1, h - 2, 0, second);
        }
    }

    /** The 1 px {@code pixel_outline} just outside a pixel-look panel, card or tooltip. */
    public static void pixelOutline(Painter out, Theme theme, float x, float y, float w, float h) {
        int outline = theme.color(ThemeTokens.PIXEL_OUTLINE);
        if (outline >>> 24 != 0) {
            out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, 0, outline);
        }
    }

    /** How thick a button's base shows under its face at rest, in GUI pixels. */
    public static final float BUTTON_DEPTH = 2;

    /**
     * A blocky control (round 8): a lit, bevelled face standing on a dark base of {@code depth}
     * pixels, outlined together. {@code offset} moves the face only: -1 raises it (the pointer is
     * on it), 1 sinks it onto the base and turns the bevel over (pressed). The box it covers at
     * rest is exactly {@code x, y, w, h}, so controls keep their place and their hit box.
     *
     * @return the top of the face, for the label on it ({@code h - depth} tall)
     */
    public static float control(Painter out, Theme theme, Kind kind, float x, float y, float w, float h, float depth,
            float offset, int flat) {
        float top = y + offset;
        float face = h - depth;
        if (w <= 2 || face <= 2 || flat >>> 24 == 0) {
            return top;
        }
        int outline = Colors.scaleAlpha(theme.color(ThemeTokens.PIXEL_OUTLINE), (flat >>> 24) / 255f);
        if (outline >>> 24 != 0) {
            out.strokeRect(x - 1, top - 1, w + 2, y + h - top + 2, 1, 0, outline);
        }
        float foot = y + h - (top + face);
        if (foot > 0) {
            out.fillRect(x, top + face, w, foot, 0,
                    Colors.rgbWithAlphaOf(Colors.mix(theme.color(kind.bottom) | 0xFF000000, 0xFF000000, 0.55f), flat));
        }
        boolean pressed = offset > 0.5f;
        int first = Colors.rgbWithAlphaOf(theme.color(pressed ? kind.bottom : kind.top), flat);
        int last = Colors.rgbWithAlphaOf(theme.color(pressed ? kind.top : kind.bottom), flat);
        if (first == flat && last == flat) {
            out.fillRect(x, top, w, face, 0, flat);
        } else {
            out.fillGradient(x, top, w, face, 0, first, flat, theme.number(ThemeTokens.LIGHT_MID_STOP, 45) / 100f, last);
        }
        out.grain(x, top, w, face, 0, theme.number(kind.grain, 0) / 1000f);
        bevel(out, theme, x, top, w, face, pressed);
        if (!pressed && !pixel(theme)) {
            line(out, theme, x + 1, top + 1, w - 2, 0, theme.color(kind.light));
        }
        return top;
    }

    /** {@link #fill} with the kind's own flat colour from the theme. */
    public static void fill(Painter out, Theme theme, Kind kind, float x, float y, float w, float h, float radius,
            ColorRef flat) {
        fill(out, theme, kind, x, y, w, h, radius, theme.color(flat));
    }

    /**
     * A 1 px line {@code y}, inset by the corner radius, at full strength in the middle and fading
     * to nothing over the outer {@code highlight_fade} percent at each end (section 4.5.2).
     */
    public static void line(Painter out, Theme theme, float x, float y, float w, float radius, int argb) {
        if (argb >>> 24 == 0) {
            return;
        }
        float x0 = x + radius;
        float len = w - 2 * radius;
        if (len <= 2) {
            return;
        }
        float fade = Math.max(0, Math.min(0.5f, theme.number(ThemeTokens.HIGHLIGHT_FADE, 15) / 100f)) * len;
        int clear = argb & 0x00FFFFFF;
        if (fade < 1) {
            out.fillRect(x0, y, len, 1, 0, argb);
            return;
        }
        out.fillHorizontalGradient(x0, y, fade, 1, 0, clear, Colors.mix(clear, argb, 0.5f), 0.5f, argb);
        out.fillRect(x0 + fade, y, len - 2 * fade, 1, 0, argb);
        out.fillHorizontalGradient(x0 + len - fade, y, fade, 1, 0, argb, Colors.mix(argb, clear, 0.5f), 0.5f, clear);
    }

    /** The bottom shade of sheets and container panels: black 25 % just inside the foot. */
    public static void bottomShade(Painter out, Theme theme, float x, float y, float w, float h, float radius) {
        line(out, theme, x, y + h - 1, w, radius, theme.color(ThemeTokens.SHADE_BOTTOM));
    }

    /** The inner shadow of a deep well: black 40 % at the top inside edge, gone after inner_shadow_depth. */
    public static void innerShadow(Painter out, Theme theme, float x, float y, float w, float radius) {
        int dark = theme.color(ThemeTokens.INNER_SHADOW);
        float depth = theme.number(ThemeTokens.INNER_SHADOW_DEPTH, 0);
        if (dark >>> 24 == 0 || depth <= 0) {
            return;
        }
        int clear = dark & 0x00FFFFFF;
        float inset = Math.min(radius, w / 2) * 0.5f;
        out.fillGradient(x + inset, y, w - 2 * inset, depth, 0, dark, Colors.mix(dark, clear, 0.5f), 0.5f, clear);
    }

    /**
     * The glass edge of a floating sheet, popover or tooltip: white 12 % at the top to 4 % by 35 %
     * of the height. A theme without it (vanilla) draws the flat {@code border} instead.
     */
    public static void glassEdge(Painter out, Theme theme, float x, float y, float w, float h, float radius) {
        if (blocky(theme)) {
            pixelOutline(out, theme, x, y, w, h);
            return;
        }
        int top = theme.color(ThemeTokens.EDGE_TOP);
        int bottom = theme.color(ThemeTokens.EDGE_BOTTOM);
        if ((top | bottom) >>> 24 == 0) {
            out.strokeRect(x, y, w, h, 1, radius, theme.color(ThemeTokens.BORDER));
            return;
        }
        out.strokeGradient(x, y, w, h, 1, radius, top, bottom, 0.35f);
    }

    /** A card see-through below this fades its edge with it; above it the edge is whole. */
    private static final float FULL_EDGE = 0.85f;

    /** How strong the edge of a HUD card with this background is (round 11: opacity fades the border too). */
    private static float edgeFade(int background) {
        return Math.min(1, (background >>> 24) / 255f / FULL_EDGE);
    }

    /**
     * The edge of a HUD card: {@code hud_border} with the glass tint (12 % to 2 %) over it, as
     * see-through as the card itself.
     */
    public static void hudEdge(Painter out, Theme theme, float x, float y, float w, float h, float radius, int border) {
        float fade = edgeFade(theme.color(ThemeTokens.HUD_BACKGROUND));
        int base = Colors.scaleAlpha(border, fade);
        if (blocky(theme)) {
            int outline = Colors.scaleAlpha(theme.color(ThemeTokens.PIXEL_OUTLINE), fade);
            if (base >>> 24 != 0 && outline >>> 24 != 0) {
                out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, 0, outline);
            }
            return;
        }
        if (hudBlocky(theme)) {
            int outline = Colors.scaleAlpha(theme.color(ThemeTokens.HUD_OUTLINE), fade);
            if (base >>> 24 != 0 && outline >>> 24 != 0) {
                out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, 0, outline);
            }
            return;
        }
        out.strokeRect(x, y, w, h, 1, radius, base);
        int top = Colors.scaleAlpha(theme.color(ThemeTokens.HUD_EDGE_TOP), fade);
        int bottom = Colors.scaleAlpha(theme.color(ThemeTokens.HUD_EDGE_BOTTOM), fade);
        if ((top | bottom) >>> 24 != 0 && base >>> 24 != 0) {
            out.strokeGradient(x, y, w, h, 1, radius, top, bottom, 0.35f);
        }
    }

    /** The two-layer shadow of a sheet or frontmost panel: contact y+1 2 px, ambient y+4 14 px. */
    public static void sheetShadow(Painter out, Theme theme, float x, float y, float w, float h, float radius) {
        int tint = theme.color(ThemeTokens.SHADOW);
        int contact = percent(tint, theme.number(ThemeTokens.SHADOW_CONTACT_SHEET, 0));
        int ambient = percent(tint & 0xFF000000 | 0x030410, theme.number(ThemeTokens.SHADOW_ALPHA_SHEET, 0));
        out.shadow(x, y, w, h, radius, 14, 4, ambient);
        out.shadow(x, y, w, h, radius, 2, 1, contact);
    }

    /** The shadow of a popover, dropdown or tooltip: 32 %, y+1, 6 px. */
    public static void floatShadow(Painter out, Theme theme, float x, float y, float w, float h, float radius) {
        out.shadow(x, y, w, h, radius, 6, 1,
                percent(theme.color(ThemeTokens.SHADOW), theme.number(ThemeTokens.SHADOW_ALPHA_FLOAT, 0)));
    }

    /** The shadow of a dragged HUD card in the editor: 40 %, y+3, 8 px. */
    public static void dragShadow(Painter out, Theme theme, float x, float y, float w, float h, float radius) {
        out.shadow(x, y, w, h, radius, 8, 3,
                percent(theme.color(ThemeTokens.SHADOW), theme.number(ThemeTokens.SHADOW_ALPHA_DRAG, 0)));
    }

    /**
     * A full sheet (section 6.3): two-layer shadow, lit fill, grain, top highlight (the signature
     * gradient when it is the frontmost sheet), bottom shade and glass edge.
     */
    public static void sheet(Painter out, Theme theme, float x, float y, float w, float h, float radius, int flat,
            boolean frontmost) {
        sheetShadow(out, theme, x, y, w, h, radius);
        fill(out, theme, Kind.SURFACE, x, y, w, h, radius, flat);
        if (frontmost) {
            signatureHighlight(out, theme, x, y, w, radius);
        }
        bottomShade(out, theme, x, y, w, h, radius);
        glassEdge(out, theme, x, y, w, h, radius);
    }

    /** How far down a full sheet its light reaches, and how tall Lite's one hard step of it is. */
    private static final float LIGHT_SHARE = 0.16f;
    private static final float LIGHT_STEP = 12;

    /**
     * A full screen of ours under the spotlight (round 17): a sheet with light from above and a deep shadow
     * under it. Lite takes the light in one hard step, Classic has none.
     */
    public static void spotlit(Painter out, Theme theme, Rect at, int flat) {
        float x = at.x(), y = at.y(), w = at.width(), h = at.height();
        if (w <= 16 || h <= 2) {
            return;
        }
        float radius = round(theme, theme.number(ThemeTokens.RADIUS_LARGE, 5));
        float depth = theme.number(ThemeTokens.SHEET_DEPTH, 0) / 100f;
        out.shadow(x + 8, y, w - 16, h, radius, 44, 22, Colors.withAlpha(0x02030C, Math.round(140 * depth)));
        out.shadow(x, y, w, h, radius, 20, 10, Colors.withAlpha(0x02030C, Math.round(190 * depth)));
        out.shadow(x, y, w, h, radius, 3, 3, Colors.withAlpha(0x05061A, Math.round(130 * depth)));
        fill(out, theme, Kind.SURFACE, x, y, w, h, radius, flat);
        int light = theme.color(ThemeTokens.SHEET_LIGHT);
        if (light >>> 24 != 0) {
            if (pixel(theme)) {
                out.fillRect(x + 1, y + 1, w - 2, LIGHT_STEP, 0, light);
            } else {
                int clear = light & 0x00FFFFFF;
                out.fillGradient(x + 1, y + 1, w - 2, Math.round(h * LIGHT_SHARE), radius, light,
                        Colors.mix(clear, light, 0.4f), 0.5f, clear);
            }
        }
        signatureHighlight(out, theme, x, y, w, radius);
        bottomShade(out, theme, x, y, w, h, radius);
        glassEdge(out, theme, x, y, w, h, radius);
    }

    /** A popover or floating panel: float shadow, lit fill, highlight, glass edge. */
    public static void floating(Painter out, Theme theme, Kind kind, float x, float y, float w, float h, float radius,
            int flat) {
        floatShadow(out, theme, x, y, w, h, radius);
        fill(out, theme, kind, x, y, w, h, radius, flat);
        glassEdge(out, theme, x, y, w, h, radius);
    }

    /**
     * The frontmost sheet's top highlight in the signature gradient: {@code accent_start} and
     * {@code accent_end} at 65 % at the ends, a {@code #8475FF} middle at 72 % (section 4.5.2).
     * Static: it does not drift. Drawn over the white highlight.
     */
    public static void signatureHighlight(Painter out, Theme theme, float x, float y, float w, float radius) {
        float ends = theme.number(ThemeTokens.SHEET_HIGHLIGHT_ACCENT, 0) / 100f;
        float middle = theme.number(ThemeTokens.SHEET_HIGHLIGHT_ACCENT_MID, 0) / 100f;
        if (ends <= 0 && middle <= 0) {
            return;
        }
        float x0 = x + radius;
        float len = w - 2 * radius;
        if (len <= 2) {
            return;
        }
        int start = Colors.withAlpha(theme.color(ThemeTokens.ACCENT_START), Math.round(255 * ends));
        int end = Colors.withAlpha(theme.color(ThemeTokens.ACCENT_END), Math.round(255 * ends));
        int mid = Colors.withAlpha(Themes.glow(theme, 0xFF8475FF), Math.round(255 * middle));
        float fade = Math.max(1, theme.number(ThemeTokens.HIGHLIGHT_FADE, 15) / 100f * len);
        out.fillHorizontalGradient(x0, y, fade, 1, 0, start & 0x00FFFFFF, Colors.mix(start & 0x00FFFFFF, start, 0.5f),
                0.5f, start);
        out.fillHorizontalGradient(x0 + fade, y, len - 2 * fade, 1, 0, start, mid, 0.5f, end);
        out.fillHorizontalGradient(x0 + len - fade, y, fade, 1, 0, end, Colors.mix(end, end & 0x00FFFFFF, 0.5f), 0.5f,
                end & 0x00FFFFFF);
    }

    /**
     * A meter's filled part in the signature gradient (accent_start to accent_end), its midpoint
     * drifting on the ambient clock (section 7.1). A run shorter than 8 px uses the flat accent,
     * because a short gradient looks stepped.
     */
    public static void signatureFill(Painter out, Theme theme, float x, float y, float w, float h, float radius) {
        if (w < 8) {
            out.fillRect(x, y, w, h, radius, theme.color(ThemeTokens.ACCENT));
            return;
        }
        out.driftGradient(x, y, w, h, radius, theme.color(ThemeTokens.ACCENT_START), theme.color(ThemeTokens.ACCENT_END),
                theme.number(ThemeTokens.DRIFT_AMPLITUDE, 0) / 100f);
    }

    private static int percent(int argb, float percent) {
        return Colors.withAlpha(argb, Math.round(255 * Math.max(0, Math.min(100, percent)) / 100f));
    }
}
