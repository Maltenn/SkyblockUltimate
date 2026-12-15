package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The built-in themes. {@code vanilla} looks like the game (square corners, dark translucent
 * panels); {@code modern} inherits from it and changes only what differs. {@code modern}, deep
 * indigo with one indigo-violet accent, is the default (Marc's overhaul brief, 2026-12-15:
 * clean, minimal, futuristic, purple-blue). Spec: docs/design/overhaul/design-language.md
 * section 2; every theme and accent choice must pass the contrast test in section 2.9
 * ({@code ThemeContrastTest}).
 */
public final class Themes {
    private Themes() {
    }

    /** One choice of the "Accent" setting: the accent and its hover and pressed steps. */
    public record Accent(String name, int accent, int hover, int pressed) {
    }

    /** The accent choices, default first (design-language.md section 2.3). */
    public static final List<Accent> ACCENTS = List.of(
            new Accent("indigo", 0xFF7C74FF, 0xFF8E87FF, 0xFF7068FA),
            new Accent("blue", 0xFF6E8BFF, 0xFF829BFF, 0xFF637DFA),
            new Accent("violet", 0xFF9472FF, 0xFFA285FF, 0xFF8567FA));

    /** The default accent choice. */
    public static final Accent DEFAULT_ACCENT = ACCENTS.getFirst();

    /** The accent choice with this name, or the default for an unknown name. */
    public static Accent accent(String name) {
        for (Accent a : ACCENTS) {
            if (a.name().equals(name)) {
                return a;
            }
        }
        return DEFAULT_ACCENT;
    }

    /** The colour changes that apply an accent choice to a theme, for {@link Theme#derive}. */
    public static Map<Id, Integer> accentColors(Accent accent) {
        Map<Id, Integer> colors = new LinkedHashMap<>();
        colors.put(Id.of("accent"), accent.accent());
        colors.put(Id.of("accent_hover"), accent.hover());
        colors.put(Id.of("accent_pressed"), accent.pressed());
        return colors;
    }

    /**
     * Rarity display colours and the tuned server ({@code §}) colours, shared by both themes:
     * tuned so every one reads at 4.5 : 1 on our dark surfaces (section 2.7).
     */
    private static Theme.Builder rarities(Theme.Builder b) {
        return b
                .color("rarity_common", 0xFFE8EAF6)
                .color("rarity_uncommon", 0xFF5EE08A)
                .color("rarity_rare", 0xFF7A9BFF)
                .color("rarity_epic", 0xFFBC85FF)
                .color("rarity_legendary", 0xFFFFB547)
                .color("rarity_mythic", 0xFFFF73D9)
                .color("rarity_divine", 0xFF5EE3FF)
                .color("rarity_special", 0xFFFF7A8A)
                .color("rarity_very_special", 0xFFFF7A8A)
                .color("rarity_ultimate", 0xFFF45F74)
                .color("rarity_admin", 0xFFF45F74)
                .color("rarity_unknown", 0xFFC3C7EE)
                .color("mc_dark_blue", 0xFF6B7BFF)
                .color("mc_dark_green", 0xFF3FBF6F)
                .color("mc_dark_aqua", 0xFF3FC6C6)
                .color("mc_yellow", 0xFFFFE07A);
    }

    public static final Theme VANILLA = rarities(Theme.builder("vanilla"))
            // surfaces and lines
            .color("surface_sunken", 0xC0000000)
            .color("surface", 0xC0101010)
            .color("surface_raised", 0xE0202020)
            .color("surface_hover", 0xE0303030)
            .color("surface_selected", 0xE0404040)
            .color("tooltip_background", 0xF0100010)
            .color("menu_background", 0xE0101010)
            .color("border", 0xFF555555)
            .color("divider", 0xFF373737)
            .color("scrim", 0x60000000)
            .color("scrim_opaque", 0xC0000000)
            .color("scrim_rail", 0xD0000000)
            .color("editor_scrim", 0x40000000)
            .color("shadow", 0x00000000)
            .color("glow", 0x00000000)
            // text
            .color("text", 0xFFFFFFFF)
            .color("text_secondary", 0xFFCCCCCC)
            .color("text_muted", 0xFFAAAAAA)
            .color("text_disabled", 0xFF808080)
            .color("text_on_accent", 0xFF000000)
            // accent
            .color("accent", 0xFF55FFFF)
            .color("accent_hover", 0xFF99FFFF)
            .color("accent_pressed", 0xFF3FD4D4)
            .color("accent_text", 0xFF55FFFF)
            .color("accent_soft", 0xFF1F4A4A)
            .color("knob_on", 0xFF000000)
            .color("accent_start", 0xFF55FFFF)
            .color("accent_end", 0xFF55FFFF)
            .color("focus_ring", 0xFFFFFFFF)
            .color("focus_gap", 0xFF000000)
            // status
            .color("success", 0xFF55FF55).color("success_soft", 0xFF1F3F1F)
            .color("warning", 0xFFFFFF55).color("warning_soft", 0xFF3F3F1F)
            .color("danger", 0xFFFF5555).color("danger_soft", 0xFF3F1F1F)
            .color("info", 0xFF55FFFF).color("info_soft", 0xFF1F3F4A)
            // HUD and slots
            .color("hud_background", 0xCC000000)
            .color("hud_border", 0x00000000)
            .color("bar_track", 0x80000000)
            .color("slot_hover", 0x80FFFFFF)
            .color("slot_hover_edge", 0x00000000)
            .color("slot_empty", 0x00000000)
            .color("dim", 0xA0000000)
            // geometry
            .number("radius", 0).number("radius_small", 0).number("radius_large", 0)
            .number("spacing", 4)
            .number("gap_xs", 2).number("gap_s", 4).number("gap_m", 8).number("gap_l", 12).number("gap_xl", 16)
            .number("pad_control", 6).number("pad_panel", 8).number("pad_sheet", 8)
            .number("row_height", 16).number("control_height", 20).number("hud_row", 9)
            .number("hud_margin", 8).number("hud_stack_gap", 4)
            .number("border_width", 1)
            .number("hud_padding", 3).number("hud_padding_v", 3)
            .number("hud_opacity_min", 80)
            .number("surface_text_shadow", 1)
            // motion
            .number("duration_fast", 80).number("duration", 120).number("duration_slow", 160)
            .number("duration_exit", 80).number("help_delay", 350).number("notice_hold", 2600)
            .build();

    /**
     * Deep indigo surfaces that separate by lightness, one indigo-violet accent, text that is flat
     * on our surfaces (no game shadow). Cards are nearly opaque, so they read the same over a
     * bright sky and a dark cave. Values: design-language.md section 2.8.
     */
    public static final Theme MODERN = Theme.builder("modern")
            .parent(VANILLA)
            // surfaces and lines
            .color("surface_sunken", 0xFF0B0C1D)
            .color("surface", 0xFF111328)
            .color("surface_raised", 0xFF1A1D3A)
            .color("surface_hover", 0xFF23274C)
            .color("surface_selected", 0xFF2D325E)
            .color("tooltip_background", 0xF715172F)
            .color("menu_background", 0xF5111328)
            .color("border", 0xFF2A2E55)
            .color("divider", 0xFF22264A)
            .color("scrim", 0x8C0A0B1E)
            .color("scrim_opaque", 0xC70A0B1E)
            .color("scrim_rail", 0xD90A0B1E)
            .color("editor_scrim", 0x660A0B1E)
            .color("shadow", 0x00000000)
            .color("glow", 0x00000000)
            // text
            .color("text", 0xFFEDEEFF)
            .color("text_secondary", 0xFFC3C7EE)
            .color("text_muted", 0xFF9196C8)
            .color("text_disabled", 0xFF6A6F9E)
            .color("text_on_accent", 0xFF0B0A1E)
            // accent
            .color("accent", 0xFF7C74FF)
            .color("accent_hover", 0xFF8E87FF)
            .color("accent_pressed", 0xFF7068FA)
            .color("accent_text", 0xFFB7B4FF)
            .color("accent_soft", 0xFF272A60)
            .color("knob_on", 0xFFFFFFFF)
            .color("accent_start", 0xFF5B8CFF)
            .color("accent_end", 0xFFA66BFF)
            .color("focus_ring", 0xFFDEF5FF)
            .color("focus_gap", 0xFF0A0B19)
            // status
            .color("success", 0xFF4FD6A8).color("success_soft", 0xFF14302E)
            .color("warning", 0xFFFFC870).color("warning_soft", 0xFF3A2F22)
            .color("danger", 0xFFFF7A92).color("danger_soft", 0xFF3D1B2C)
            .color("info", 0xFF6CCBFF).color("info_soft", 0xFF162E45)
            // HUD and slots
            .color("hud_background", 0xEB111328)
            .color("hud_border", 0xFF343A68)
            .color("bar_track", 0xFF22264A)
            .color("slot_hover", 0xFF2D325E)
            .color("slot_hover_edge", 0xFF5A5FA0)
            .color("slot_empty", 0x990B0C1D)
            .color("dim", 0xA60B0C1D)
            // geometry (section 4)
            .number("radius_small", 2).number("radius", 3).number("radius_large", 5)
            .number("spacing", 4)
            .number("gap_xs", 2).number("gap_s", 4).number("gap_m", 8).number("gap_l", 12).number("gap_xl", 16)
            .number("pad_control", 6).number("pad_panel", 8).number("pad_sheet", 8)
            .number("row_height", 16).number("control_height", 20).number("hud_row", 9)
            .number("hud_margin", 8).number("hud_stack_gap", 4)
            .number("border_width", 1)
            .number("hud_padding", 4).number("hud_padding_v", 3)
            .number("hud_opacity_min", 80)
            .number("surface_text_shadow", 0)
            // motion (section 7)
            .number("duration_fast", 80).number("duration", 120).number("duration_slow", 160)
            .number("duration_exit", 80).number("help_delay", 350).number("notice_hold", 2600)
            .build();

    /** Every built-in theme. */
    public static final List<Theme> ALL = List.of(VANILLA, MODERN);
}
