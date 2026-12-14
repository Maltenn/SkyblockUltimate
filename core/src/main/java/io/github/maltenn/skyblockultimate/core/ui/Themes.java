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
            .color("text_muted", 0xFFAAAAAA)
            .color("accent", 0xFF55FFFF)
            .color("danger", 0xFFFF5555)
            .color("success", 0xFF55FF55)
            .color("surface", 0xC0101010)
            .color("surface_raised", 0xE0202020)
            .color("border", 0xFF555555)
            .color("focus_ring", 0xFFFFFFFF)
            .color("hud_background", 0x60000000)
            .color("bar_track", 0x80000000)
            .number("radius", 0)
            .number("spacing", 4)
            .number("border_width", 1)
            .number("hud_padding", 3)
            .number("duration", 150)
            .build();

    public static final Theme MODERN = Theme.builder("modern")
            .parent(VANILLA)
            .color("accent", 0xFF7AA2F7)
            .color("surface", 0xE01A1B26)
            .color("surface_raised", 0xF024283B)
            .color("border", 0xFF3B4261)
            .color("focus_ring", 0xFF7AA2F7)
            .color("hud_background", 0x901A1B26)
            .number("radius", 4)
            .number("spacing", 6)
            .number("duration", 180)
            .build();
}
