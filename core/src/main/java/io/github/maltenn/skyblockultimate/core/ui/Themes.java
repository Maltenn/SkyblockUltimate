package io.github.maltenn.skyblockultimate.core.ui;

/**
 * The built-in themes. {@code vanilla} looks like the game (square corners, dark translucent
 * panels); {@code modern} inherits from it and changes only what differs. {@code modern}, the blue
 * one, is the default (Marc, 2026-12-14: clean, smooth, minimal wording, responsive, blue).
 */
public final class Themes {
    private Themes() {
    }

    public static final Theme VANILLA = Theme.builder("vanilla")
            .color("text", 0xFFFFFFFF)
            .color("text_secondary", 0xFFCCCCCC)
            .color("text_muted", 0xFFAAAAAA)
            .color("text_on_accent", 0xFF000000)
            .color("accent", 0xFF55FFFF)
            .color("accent_soft", 0xFF1F4A4A)
            .color("success", 0xFF55FF55)
            .color("success_soft", 0xFF1F3F1F)
            .color("warning", 0xFFFFFF55)
            .color("warning_soft", 0xFF3F3F1F)
            .color("danger", 0xFFFF5555)
            .color("danger_soft", 0xFF3F1F1F)
            .color("surface", 0xC0101010)
            .color("surface_raised", 0xE0202020)
            .color("surface_hover", 0xE0303030)
            .color("border", 0xFF555555)
            .color("focus_ring", 0xFFFFFFFF)
            .color("scrim", 0x60000000)
            .color("shadow", 0x00000000)
            .color("hud_background", 0x60000000)
            .color("hud_border", 0x00000000)
            .color("bar_track", 0x80000000)
            .number("radius", 0)
            .number("radius_small", 0)
            .number("radius_large", 0)
            .number("spacing", 4)
            .number("border_width", 1)
            .number("hud_padding", 3)
            .number("surface_text_shadow", 1)
            .number("duration", 150)
            .number("duration_fast", 80)
            .number("duration_slow", 200)
            .build();

    /**
     * Deep navy surfaces with one clear blue. Cards are nearly opaque so they read the same over a
     * bright sky and a dark cave; text on them is flat (no game shadow); colour carries meaning
     * only through the tone tokens. Spec: docs/design-system.md.
     */
    public static final Theme MODERN = Theme.builder("modern")
            .parent(VANILLA)
            .color("text", 0xFFF1F6FF)
            .color("text_secondary", 0xFFBBCBE1)
            .color("text_muted", 0xFF8197B5)
            .color("text_on_accent", 0xFF0B1322)
            .color("accent", 0xFF69ADFF)
            .color("accent_soft", 0xFF1C3657)
            .color("success", 0xFF52D9A3)
            .color("success_soft", 0xFF153A33)
            .color("warning", 0xFFFFC466)
            .color("warning_soft", 0xFF3E3220)
            .color("danger", 0xFFFF7587)
            .color("danger_soft", 0xFF43202A)
            .color("surface", 0xFF0D1524)
            .color("surface_raised", 0xFF17243A)
            .color("surface_hover", 0xFF1F3150)
            .color("border", 0xFF30435E)
            .color("focus_ring", 0xFF91C8FF)
            .color("scrim", 0x85050B16)
            .color("shadow", 0x50000000)
            .color("hud_background", 0xD90B1322)
            .color("hud_border", 0x40486A96)
            .color("bar_track", 0xFF263953)
            .number("radius", 4)
            .number("radius_small", 2)
            .number("radius_large", 6)
            .number("spacing", 4)
            .number("hud_padding", 5)
            .number("surface_text_shadow", 0)
            .number("duration", 180)
            .number("duration_fast", 100)
            .number("duration_slow", 240)
            .build();
}
