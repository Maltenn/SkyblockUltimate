package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The built-in themes. {@code vanilla} looks like the game (square corners, dark translucent
 * panels, flat fills); {@code modern} inherits from it and changes only what differs. {@code
 * modern}, deep indigo with one indigo-violet accent, lit from above with a glass edge and faint
 * grain, is the default (Marc's overhaul brief, 2026-12-15: clean, minimal, futuristic,
 * purple-blue; round 2: shading and texture). Spec: docs/design/overhaul/design-language.md
 * sections 2 and 4.5; every theme and accent choice must pass the contrast test in section 2.9
 * ({@code ThemeContrastTest}).
 */
public final class Themes {
    private Themes() {
    }

    /**
     * One choice of the "Main color" setting: the accent, its hover and pressed steps, and the top and
     * bottom stops of its lighting gradient (section 4.5.1). The stops are tuned per choice so the
     * white knob keeps 3 : 1 at the top and the ink 4.5 : 1 at the bottom.
     *
     * @param set turns the panels too; {@code null} for a choice that changes only the accent
     */
    public record Accent(String name, int accent, int hover, int pressed, int top, int bottom, ColorSet set) {
        Accent(String name, int accent, int hover, int pressed, int top, int bottom) {
            this(name, accent, hover, pressed, top, bottom, null);
        }

        /** The indigo accent turned to another color set. */
        static Accent of(String name, ColorSet set) {
            return new Accent(name, set.accent(0xFF7C74FF), set.accent(0xFF8E87FF), set.accent(0xFF7068FA),
                    set.accent(0xFF8B84FF), set.accent(0xFF7068F4), set);
        }

        /** The hover glow: the accent at 22 % (section 7.1). */
        public int glow() {
            return 0x38000000 | accent & 0x00FFFFFF;
        }

        /** The key light on the frontmost sheet: the accent at 10 % (section 4.5.6). */
        public int keyLight() {
            return 0x1A000000 | accent & 0x00FFFFFF;
        }
    }

    /**
     * The choices, default first (design-language.md section 2.3). Saved styles and codes hold a place in this
     * list, so a new one goes at the end. Moss leans to yellow, away from our green for "good".
     */
    public static final List<Accent> ACCENTS = List.of(
            new Accent("indigo", 0xFF7C74FF, 0xFF8E87FF, 0xFF7068FA, 0xFF8B84FF, 0xFF7068F4),
            new Accent("blue", 0xFF6E8BFF, 0xFF829BFF, 0xFF637DFA, 0xFF708DFF, 0xFF607DF4),
            new Accent("violet", 0xFF9472FF, 0xFFA285FF, 0xFF8567FA, 0xFF9E7CFF, 0xFF8664F4),
            Accent.of("tide", new ColorSet(222, 0.85, 192, 0.62, 1)),
            Accent.of("moss", new ColorSet(158, 0.42, 122, 0.78, 0.5)),
            Accent.of("graphite", new ColorSet(262, 0.13, 252, 0.52, 1)));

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
        colors.put(Id.of("accent_top"), accent.top());
        colors.put(Id.of("accent_bottom"), accent.bottom());
        colors.put(Id.of("glow"), accent.glow());
        colors.put(Id.of("key_light"), accent.keyLight());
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
                // #7787FF, one step above the spec's #7686FF: the tooltip is 97 % opaque, and over snow its top stop
                // measured 4.49 : 1 with #7686FF.
                .color("mc_dark_blue", 0xFF7787FF)
                .color("mc_dark_green", 0xFF3FBF6F)
                .color("mc_dark_aqua", 0xFF3FC6C6)
                .color("mc_yellow", 0xFFFFE07A);
    }

    /**
     * The colour changes that apply an accent choice to the Lite theme: as {@link #accentColors},
     * with the lighting stops and the signature gradient's two ends all the flat accent.
     */
    public static Map<Id, Integer> flatAccentColors(Accent accent) {
        Map<Id, Integer> colors = accentColors(accent);
        for (String token : List.of("accent_top", "accent_bottom", "accent_start", "accent_end")) {
            colors.put(Id.of(token), accent.accent());
        }
        colors.put(Id.of("key_light"), 0);
        return colors;
    }

    /** The theme number that says which of {@link #ACCENTS} a theme wears. */
    private static final String WORN = "color_set";

    /**
     * Everything a choice changes in {@code parent}, for {@link Theme#derive} together with {@link #worn}. Tide, Moss
     * and Graphite turn the panels, lines and quiet text as well. What good, soon and bad, the rarities and the
     * server's colours look like never changes.
     */
    public static Map<Id, Integer> colors(Theme parent, Accent choice) {
        Map<Id, Integer> colors = new LinkedHashMap<>();
        ColorSet set = choice.set();
        if (set != null && parent != VANILLA) {
            for (Theme from = parent; from != null && from != VANILLA; from = from.parent()) {
                from.ownColors().forEach((token, argb) -> colors.putIfAbsent(token, turned(set, token.value(), argb)));
            }
        }
        colors.putAll(parent == LITE ? flatAccentColors(choice) : accentColors(choice));
        return colors;
    }

    private static int turned(ColorSet set, String token, int argb) {
        if (token.startsWith("rarity_") || token.startsWith("mc_") || token.startsWith("success")
                || token.startsWith("warning") || token.startsWith("danger") || token.startsWith("info")) {
            return argb;
        }
        return switch (token) {
            case "text_on_accent", "knob_on", "focus_ring" -> argb;
            case "text", "text_secondary", "text_muted", "text_disabled", "hud_label" -> set.text(argb);
            case "accent_text", "accent_soft", "accent_start", "accent_end", "guide", "aurora_a", "aurora_b",
                    "bevel_light", "hud_bevel_light" -> set.accent(argb);
            default -> set.surface(argb);
        };
    }

    /** The numbers that go with {@link #colors}. */
    public static Map<String, Float> worn(Accent choice) {
        return Map.of(WORN, (float) ACCENTS.indexOf(choice));
    }

    /** The color choice a theme wears. */
    public static Accent wornBy(Theme theme) {
        return ACCENTS.get((int) theme.number(WORN, 0));
    }

    /** One of our fixed shades of night blue as this theme's color set has it; the shade itself in the others. */
    public static int night(Theme theme, int argb) {
        ColorSet set = ACCENTS.get((int) theme.number(WORN, 0)).set();
        return set == null ? argb : set.surface(argb);
    }

    /** The same for a fixed shade of the accent. */
    static int glow(Theme theme, int argb) {
        ColorSet set = ACCENTS.get((int) theme.number(WORN, 0)).set();
        return set == null ? argb : set.accent(argb);
    }

    /** Every lighting stop set to its flat colour, and every light, edge, grain and glow off. */
    private static Theme.Builder unlit(Theme.Builder b, int sunken, int surface, int raised, int hover, int selected,
            int accent, int slotHover) {
        return b
                .color("surface_sunken_top", sunken).color("surface_sunken_bottom", sunken)
                .color("surface_top", surface).color("surface_bottom", surface)
                .color("surface_raised_top", raised).color("surface_raised_bottom", raised)
                .color("surface_hover_top", hover).color("surface_hover_bottom", hover)
                .color("surface_selected_top", selected).color("surface_selected_bottom", selected)
                .color("accent_top", accent).color("accent_bottom", accent)
                .color("slot_hover_top", slotHover).color("slot_hover_bottom", slotHover)
                .color("highlight_surface", 0).color("highlight_hud", 0).color("highlight_raised", 0)
                .color("highlight_tooltip", 0).color("highlight_hover", 0).color("highlight_row_hover", 0)
                .color("highlight_slot", 0).color("highlight_accent", 0)
                .color("shade_bottom", 0).color("shade_sidebar", 0).color("lip_sunken", 0).color("inner_shadow", 0)
                .color("edge_top", 0).color("edge_bottom", 0)
                .color("hud_edge_top", 0).color("hud_edge_bottom", 0)
                .color("button_edge_top", 0).color("button_edge_bottom", 0)
                .color("contact_ring", 0).color("key_light", 0).color("chip_quiet", 0).color("strip_divider", 0)
                .color("sheen", 0)
                .color("bevel_light", 0).color("bevel_dark", 0).color("pixel_outline", 0).number("pixel", 0)
                .color("hud_bevel_light", 0).color("hud_bevel_dark", 0).color("hud_outline", 0)
                .number("hud_blocky", 0).number("blocky", 0)
                .number("rarity_floor", 0).number("rarity_floor_line", 0).number("support_highlight", 100)
                .number("slot_hover_light", 0)
                .color("aurora_a", 0).color("aurora_b", 0)
                .number("light_mid_stop", 45)
                .number("grain_backdrop", 0).number("grain_surface", 0).number("grain_raised", 0)
                .number("grain_hud", 0).number("grain_accent", 0).number("grain_hud_min_height", 24)
                .number("shadow_contact_sheet", 0).number("shadow_alpha_sheet", 0)
                .number("shadow_contact_support", 0).number("shadow_alpha_support", 0)
                .number("shadow_alpha_float", 0).number("shadow_alpha_drag", 0).number("shadow_alpha_button", 0)
                .number("inner_shadow_depth", 0).number("highlight_fade", 15)
                .number("sheet_highlight_accent", 0).number("sheet_highlight_accent_mid", 0)
                .color("sheet_light", 0).number("sheet_depth", 80).number("vignette", 60)
                .number("glow_falloff", 0).number("hero_halo_alpha", 0).number("hero_halo_spread", 0)
                .number("shimmer_alpha", 0).number("drift_amplitude", 0);
    }

    public static final Theme VANILLA = unlit(rarities(Theme.builder("vanilla")),
            0xC0000000, 0xC0101010, 0xE0202020, 0xE0303030, 0xE0404040, 0xFF55FFFF, 0x80FFFFFF)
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
            .color("editor_scrim", 0x80000000)
            .color("shadow", 0x00000000)
            .color("glow", 0x00000000)
            .color("guide", 0xFF55FFFF)
            .color("strip_divider", 0xFF373737)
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
            .color("key_value", 0xFFFFFFFF)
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
            .color("hud_label", 0xFFCCCCCC)
            .color("bar_track", 0x80000000)
            .color("slot_hover", 0x80FFFFFF)
            .color("slot_hover_edge", 0x00000000)
            .color("slot_empty", 0x00000000)
            .color("dim", 0xA0000000)
            // geometry
            .number("radius", 0).number("radius_small", 0).number("radius_hud", 0).number("radius_large", 0)
            .number("radius_toggle", 0)
            .number("spacing", 4)
            .number("gap_xs", 2).number("gap_s", 4).number("gap_m", 8).number("gap_l", 12).number("gap_xl", 16)
            .number("pad_control", 6).number("pad_panel", 8).number("pad_sheet", 8)
            .number("row_height", 16).number("control_height", 20).number("hud_row", 9).number("hud_row_gap", 3)
            .number("segmented_width", 116)
            .number("hud_margin", 8).number("hud_stack_gap", 4)
            .number("border_width", 1)
            .number("hud_padding", 3).number("hud_padding_v", 3).number("hud_label_gap", 8)
            .number("hud_min_width", 40).number("hud_meter", 3).number("hud_meter_gap", 4).number("xp_bar", 2)
            .number("hud_opacity_min", 80)
            .number("surface_text_shadow", 1)
            // type: the game font is used at its own size
            .number("text_caption", 8).number("text_body", 9).number("text_card_title", 10)
            .number("text_title", 12).number("text_title_large", 14).number("text_display", 20)
            .number("tracking_baked", 0).number("tracking_caps_extra", 0)
            // motion
            .number("duration_fast", 80).number("duration", 120).number("duration_slow", 160)
            .number("duration_exit", 80).number("help_delay", 350).number("notice_hold", 2600)
            .number("glow_in", 120).number("glow_out", 200)
            .number("drift_period", 10000)
            .number("shimmer_sweep", 1600).number("shimmer_rest", 3400).number("rise_sweep", 600)
            .number("aurora_period_a", 23000).number("aurora_period_b", 31000).number("aurora_travel", 0)
            .build();

    /**
     * Deep indigo surfaces that separate by lightness and are lit from above, one indigo-violet
     * accent, text that is flat on our surfaces (no game shadow). Cards are nearly opaque, so they
     * read the same over a bright sky and a dark cave. Values: design-language.md section 2.8.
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
            .color("editor_scrim", 0x940A0B1E)
            .color("shadow", 0xFF000000)
            .color("glow", 0x387C74FF)
            // lighting (section 4.5): each level's top and bottom stop, about 6 % lightness from the flat colour
            .color("surface_sunken_top", 0xFF080914).color("surface_sunken_bottom", 0xFF0E0F22)
            .color("surface_top", 0xFF191C38).color("surface_bottom", 0xFF0D0F22)
            .color("surface_raised_top", 0xFF232749).color("surface_raised_bottom", 0xFF151831)
            .color("surface_hover_top", 0xFF2A2E57).color("surface_hover_bottom", 0xFF1F2345)
            .color("surface_selected_top", 0xFF363B6D).color("surface_selected_bottom", 0xFF282D56)
            .color("accent_top", 0xFF8B84FF).color("accent_bottom", 0xFF7068F4)
            .color("slot_hover_top", 0xFF383F76).color("slot_hover_bottom", 0xFF292E55)
            .color("highlight_surface", 0x12FFFFFF)
            .color("highlight_hud", 0x24FFFFFF)
            .color("highlight_raised", 0x1FFFFFFF)
            .color("highlight_tooltip", 0x17FFFFFF)
            .color("highlight_hover", 0x24FFFFFF)
            .color("highlight_row_hover", 0x12FFFFFF)
            .color("highlight_slot", 0x1CFFFFFF)
            .color("highlight_accent", 0x42FFFFFF)
            .color("shade_bottom", 0x40000000)
            .color("shade_sidebar", 0x2E000000)
            .color("lip_sunken", 0x0AFFFFFF)
            .color("inner_shadow", 0x66000000)
            .color("edge_top", 0x1FFFFFFF)
            .color("edge_bottom", 0x0AFFFFFF)
            .color("hud_edge_top", 0x29FFFFFF)
            .color("hud_edge_bottom", 0x05FFFFFF)
            .color("button_edge_top", 0x14FFFFFF)
            .color("button_edge_bottom", 0x05FFFFFF)
            .color("contact_ring", 0x4D000000)
            .color("key_light", 0x1A7C74FF)
            .color("sheen", 0x08FFFFFF)
            .color("chip_quiet", 0x0FFFFFFF)
            .color("strip_divider", 0x12FFFFFF)
            .color("guide", 0xD9A69BFF)
            .color("aurora_a", 0x1F5B8CFF)
            .color("aurora_b", 0x1AA66BFF)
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
            .color("key_value", 0xFFB7B4FF)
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
            .color("hud_border", 0xFF2C3260)
            .color("hud_label", 0xFFC6CAF0)
            .color("bar_track", 0xFF22264A)
            .color("slot_hover", 0xFF2D325E)
            .color("slot_hover_edge", 0xFF7F86CC)
            .color("slot_empty", 0x990B0C1D)
            .color("dim", 0xA60B0C1D)
            // geometry (section 4). Round 8 (Marc: "I like the blocky buttons more for everything than I do
            // the smooth edges ones"): no rounding anywhere; every surface has a 1 px bevel inside and a
            // dark outline. The light, grain, shadows and smooth text stay Overhaul's own.
            .number("radius_small", 0).number("radius", 0).number("radius_hud", 0).number("radius_large", 0)
            .number("radius_toggle", 0)
            .number("blocky", 1)
            .color("bevel_light", 0x2ECFCBFF).color("bevel_dark", 0x73000000).color("pixel_outline", 0xE6060714)
            .number("spacing", 4)
            .number("gap_xs", 2).number("gap_s", 4).number("gap_m", 8).number("gap_l", 12).number("gap_xl", 16)
            .number("pad_control", 6).number("pad_panel", 8).number("pad_sheet", 8)
            .number("row_height", 16).number("control_height", 20).number("hud_row", 9).number("hud_row_gap", 3)
            .number("segmented_width", 116)
            .number("hud_margin", 8).number("hud_stack_gap", 4)
            .number("border_width", 1)
            .number("hud_padding", 6).number("hud_padding_v", 4).number("hud_label_gap", 8)
            .number("hud_min_width", 40)
            .number("hud_meter", 3).number("hud_meter_gap", 4).number("xp_bar", 2)
            .number("hud_opacity_min", 80)
            .number("surface_text_shadow", 0)
            // lighting, texture, shadow (section 4.5)
            .number("light_mid_stop", 45)
            // grain: PEAK alpha of the two-sided noise, in tenths of a percent
            .number("grain_backdrop", 40).number("grain_surface", 30).number("grain_raised", 25)
            .number("grain_hud", 40).number("grain_accent", 20).number("grain_hud_min_height", 0)
            // shadows: alphas in percent
            .number("shadow_contact_sheet", 30).number("shadow_alpha_sheet", 50)
            .number("shadow_contact_support", 26).number("shadow_alpha_support", 36)
            .number("shadow_alpha_float", 32).number("shadow_alpha_drag", 40)
            .number("shadow_alpha_button", 28)
            .number("inner_shadow_depth", 2).number("highlight_fade", 15)
            .number("sheet_highlight_accent", 65).number("sheet_highlight_accent_mid", 72)
            // round 17, Spotlight: light from above on a full sheet (depth and corners are the same in every look)
            .color("sheet_light", 0xFF353B72)
            // containers (sections 9.4 and 9.5): the rarity well floor and the supporting panel, in percent
            .number("rarity_floor", 16).number("rarity_floor_line", 45).number("support_highlight", 60)
            .number("slot_hover_light", 14)
            // type (section 3): sizes in gp, tracking in thousandths of an em
            .number("text_caption", 8).number("text_body", 9).number("text_card_title", 10)
            .number("text_title", 12).number("text_title_large", 14).number("text_display", 20)
            .number("tracking_baked", 16)
            .number("tracking_caps_extra", 60)
            // motion (section 7)
            .number("duration_fast", 80).number("duration", 120).number("duration_slow", 160).number("duration_expand", 220)
            // Round 7 (Marc: "I like how the blocky widgets look and want to use those instead in Lite and
            // Overhaul"): square HUD cards with a fine bevel and a dark outline, smooth text kept.
            .number("hud_blocky", 1)
            .color("hud_bevel_light", 0x2ECFCBFF).color("hud_bevel_dark", 0x73000000).color("hud_outline", 0xE6060714)
            .number("duration_exit", 80).number("help_delay", 350).number("notice_hold", 2600)
            .number("glow_in", 120).number("glow_out", 200).number("glow_falloff", 3)
            .number("drift_period", 10000).number("drift_amplitude", 10)
            .number("shimmer_sweep", 1600).number("shimmer_rest", 3400).number("shimmer_alpha", 12)
            .number("rise_sweep", 600).number("hero_halo_alpha", 55).number("hero_halo_spread", 5)
            .number("aurora_period_a", 23000).number("aurora_period_b", 31000).number("aurora_travel", 8)
            .build();

    /**
     * The Lite look (docs/themes.md section 2; round 6, Marc: "lean into that Minecraft pixelated
     * look"): {@code modern}'s indigo palette drawn the way the game draws its own GUI. Square
     * corners, flat fills (no lighting gradient, glass edge, key light, grain or soft shadow), a
     * 1 px bevel inside every raised surface and a pressed-in one on wells, a 1 px dark outline
     * outside panels, cards and tooltips, and the game's text shadow; the platform pairs it with
     * the game font. The signature gradient is the flat accent. The rarity floor in chest menus
     * stays: it carries information, not decoration.
     */
    public static final Theme LITE = unlit(Theme.builder("lite").parent(MODERN),
            0xFF090A18, 0xFF15172F, 0xFF20234A, 0xFF2A2E5C, 0xFF333873, 0xFF7C74FF, 0xFF333873)
            // Flat wells need more depth than lit ones to read as slots: a darker sunken and an
            // opaque empty well.
            .color("surface_sunken", 0xFF090A18)
            .color("surface", 0xFF15172F)
            .color("surface_raised", 0xFF20234A)
            .color("surface_hover", 0xFF2A2E5C)
            .color("surface_selected", 0xFF333873)
            .color("slot_hover", 0xFF333873)
            .color("slot_empty", 0xE6090A18)
            .color("accent_start", 0xFF7C74FF)
            .color("accent_end", 0xFF7C74FF)
            .color("hud_background", 0xD915172F)
            .color("hud_border", 0xFF05060F)
            .color("tooltip_background", 0xF2100F26)
            .color("menu_background", 0xF515172F)
            .color("bar_track", 0xFF090A18)
            .color("strip_divider", 0x1FFFFFFF)
            // The pixel recipe: bevels like the game's button and slot textures, tinted indigo.
            .color("bevel_light", 0x4DC4C0FF)
            .color("bevel_dark", 0x8C000000)
            .color("pixel_outline", 0xF205060F)
            .number("pixel", 1)
            .color("sheet_light", 0xFF262B55)
            // Round 8: Lite moves too, in whole pixels, a little quicker than Overhaul.
            .number("duration_expand", 180)
            .number("radius", 0).number("radius_small", 0).number("radius_hud", 0).number("radius_large", 0)
            .number("radius_toggle", 0)
            .number("surface_text_shadow", 1)
            .number("tracking_baked", 0).number("tracking_caps_extra", 0)
            .number("hud_padding", 5).number("hud_padding_v", 4)
            .number("rarity_floor", 16).number("rarity_floor_line", 45).number("support_highlight", 60)
            .build();

    /** Every built-in theme. */
    public static final List<Theme> ALL = List.of(VANILLA, MODERN, LITE);

    /** The latest {@link #blocky} results: several looks can be on screen at once in the setup tour. */
    private static final Map<Integer, Theme> BLOCKY = new java.util.LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Theme> eldest) {
            return size() > 8;
        }
    };

    /**
     * The theme of our own screens (settings, HUD editor, tour). Overhaul and Lite are blocky
     * already and come back as they are. Classic keeps the game's look on everything the game
     * draws, but our own screens are blocky there too (round 8): its greys with the game's button
     * bevel and outline, the pixel way.
     */
    public static synchronized Theme blocky(Theme theme) {
        if (Surfaces.blocky(theme)) {
            return theme;
        }
        return BLOCKY.computeIfAbsent(theme.revision(), revision -> theme.derive(Id.of(theme.id().value() + "_blocky"),
                Map.of(Id.of("bevel_light"), 0x40FFFFFF, Id.of("bevel_dark"), 0x80000000,
                        Id.of("pixel_outline"), 0xFF000000),
                Map.of("blocky", 1f, "pixel", 1f, "radius", 0f, "radius_small", 0f, "radius_hud", 0f,
                        "radius_large", 0f, "radius_toggle", 0f, "duration_expand", 180f)));
    }

    /**
     * The theme for our cards beside an open menu: solid like the menu itself, whatever the card opacity, so
     * the scoreboard behind does not shine through the text. Cards without a background stay that way.
     */
    public static Theme solidCards(Theme theme) {
        int background = theme.color(ThemeTokens.HUD_BACKGROUND);
        int alpha = background >>> 24;
        return alpha == 0 || alpha == 255 ? theme
                : theme.derive(Id.of("solid_" + theme.id().value()), Map.of(Id.of("hud_background"), background | 0xFF000000),
                        Map.of());
    }
}
