package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * Names of the design tokens every theme provides. Widgets refer to these, never to raw colours or
 * sizes, so a theme or a pack can restyle everything at once. What each token is for:
 * docs/design/overhaul/design-language.md section 2 (colours), 4 (sizes) and 7 (motion).
 */
@Experimental
public final class ThemeTokens {
    private ThemeTokens() {
    }

    // Text, strongest first. Values use TEXT, labels TEXT_SECONDARY, hints and units TEXT_MUTED.
    public static final ColorRef TEXT = ColorRef.token("text");
    public static final ColorRef TEXT_SECONDARY = ColorRef.token("text_secondary");
    /** Section labels, hints, the description line. Never on the HUD, never on SURFACE_SELECTED. */
    public static final ColorRef TEXT_MUTED = ColorRef.token("text_muted");
    /** Disabled labels only. */
    public static final ColorRef TEXT_DISABLED = ColorRef.token("text_disabled");
    /** Text drawn on an accent fill (a primary button, a selected chip). */
    public static final ColorRef TEXT_ON_ACCENT = ColorRef.token("text_on_accent");

    // Accent. ACCENT is for shapes only (toggle track, slider fill, selection bar, primary button);
    // accent-coloured text uses ACCENT_TEXT.
    public static final ColorRef ACCENT = ColorRef.token("accent");
    /** Primary button under the pointer. */
    public static final ColorRef ACCENT_HOVER = ColorRef.token("accent_hover");
    /** Primary button pressed. */
    public static final ColorRef ACCENT_PRESSED = ColorRef.token("accent_pressed");
    /** Accent-coloured text: a screen title, the active tab, a search match, a highlighted value. */
    public static final ColorRef ACCENT_TEXT = ColorRef.token("accent_text");
    /** The one number of a card the player came for ({@link Ui#key}): accent text, plain in the Classic look. */
    public static final ColorRef KEY_VALUE = ColorRef.token("key_value");
    public static final ColorRef ACCENT_SOFT = ColorRef.token("accent_soft");
    /** Toggle knob when on. */
    public static final ColorRef KNOB_ON = ColorRef.token("knob_on");
    /** Left end of the one accent gradient (HUD meters, XP bar, boss bar only). */
    public static final ColorRef ACCENT_START = ColorRef.token("accent_start");
    /** Right end of the accent gradient. */
    public static final ColorRef ACCENT_END = ColorRef.token("accent_end");
    public static final ColorRef FOCUS_RING = ColorRef.token("focus_ring");
    /** The dark 1 px line between a control and its focus ring. */
    public static final ColorRef FOCUS_GAP = ColorRef.token("focus_gap");

    // Status tones. Each has a "soft" partner: a dark tinted fill for chips only.
    public static final ColorRef SUCCESS = ColorRef.token("success");
    public static final ColorRef SUCCESS_SOFT = ColorRef.token("success_soft");
    public static final ColorRef WARNING = ColorRef.token("warning");
    public static final ColorRef WARNING_SOFT = ColorRef.token("warning_soft");
    public static final ColorRef DANGER = ColorRef.token("danger");
    public static final ColorRef DANGER_SOFT = ColorRef.token("danger_soft");
    public static final ColorRef INFO = ColorRef.token("info");
    public static final ColorRef INFO_SOFT = ColorRef.token("info_soft");

    // Surfaces, back to front (elevation by lightness): sunken wells, SURFACE sheets, SURFACE_RAISED
    // controls, then the hover and selected states.
    /** Wells: slots, text fields, tracks. */
    public static final ColorRef SURFACE_SUNKEN = ColorRef.token("surface_sunken");
    public static final ColorRef SURFACE = ColorRef.token("surface");
    public static final ColorRef SURFACE_RAISED = ColorRef.token("surface_raised");
    /** A control under the pointer. */
    public static final ColorRef SURFACE_HOVER = ColorRef.token("surface_hover");
    /** Selected row, active segment, pressed secondary button. */
    public static final ColorRef SURFACE_SELECTED = ColorRef.token("surface_selected");
    public static final ColorRef TOOLTIP_BACKGROUND = ColorRef.token("tooltip_background");
    /** Container and chest panels. */
    public static final ColorRef MENU_BACKGROUND = ColorRef.token("menu_background");
    /** Outer edge of floating sheets only, never inside a panel. */
    public static final ColorRef BORDER = ColorRef.token("border");
    /** A 1 px break between groups in dense tables. */
    public static final ColorRef DIVIDER = ColorRef.token("divider");
    /** Dims the world behind a screen. */
    public static final ColorRef SCRIM = ColorRef.token("scrim");
    /** Used instead of SCRIM when the game's blur is off. */
    public static final ColorRef SCRIM_OPAQUE = ColorRef.token("scrim_opaque");
    /** Behind the pause menu's button column. */
    public static final ColorRef SCRIM_RAIL = ColorRef.token("scrim_rail");
    /** Behind the HUD editor. */
    public static final ColorRef EDITOR_SCRIM = ColorRef.token("editor_scrim");
    /** Tint of the drop shadow under floating sheets and raised boxes ({@link BoxStyle#elevation()}); its strength comes from the shadow_alpha_* numbers. Never on the HUD. */
    public static final ColorRef SHADOW = ColorRef.token("shadow");
    /** Peak of the hover glow on buttons: the accent at 22 % (section 7.1). Follows the Accent setting. */
    public static final ColorRef GLOW = ColorRef.token("glow");

    /** HUD editor snap guides. */
    public static final ColorRef GUIDE = ColorRef.token("guide");

    // Lighting (section 4.5.1): every surface is a vertical gradient from its _TOP stop through its
    // flat colour (at light_mid_stop percent of the height) to its _BOTTOM stop. Sunken wells are
    // darker at the top. Only RGB moves; a translucent surface keeps its own alpha.
    public static final ColorRef SURFACE_SUNKEN_TOP = ColorRef.token("surface_sunken_top");
    public static final ColorRef SURFACE_SUNKEN_BOTTOM = ColorRef.token("surface_sunken_bottom");
    /** Also HUD cards and container panels. */
    public static final ColorRef SURFACE_TOP = ColorRef.token("surface_top");
    public static final ColorRef SURFACE_BOTTOM = ColorRef.token("surface_bottom");
    /** Also tooltips. */
    public static final ColorRef SURFACE_RAISED_TOP = ColorRef.token("surface_raised_top");
    public static final ColorRef SURFACE_RAISED_BOTTOM = ColorRef.token("surface_raised_bottom");
    public static final ColorRef SURFACE_HOVER_TOP = ColorRef.token("surface_hover_top");
    public static final ColorRef SURFACE_HOVER_BOTTOM = ColorRef.token("surface_hover_bottom");
    public static final ColorRef SURFACE_SELECTED_TOP = ColorRef.token("surface_selected_top");
    public static final ColorRef SURFACE_SELECTED_BOTTOM = ColorRef.token("surface_selected_bottom");
    /** The accent fill's lighting (primary button, toggle track when on); follows the Accent setting. */
    public static final ColorRef ACCENT_TOP = ColorRef.token("accent_top");
    public static final ColorRef ACCENT_BOTTOM = ColorRef.token("accent_bottom");
    public static final ColorRef SLOT_HOVER_TOP = ColorRef.token("slot_hover_top");
    public static final ColorRef SLOT_HOVER_BOTTOM = ColorRef.token("slot_hover_bottom");

    // Top highlights (section 4.5.2): a 1 px white line inside the top edge, fading out at its ends.
    public static final ColorRef HIGHLIGHT_SURFACE = ColorRef.token("highlight_surface");
    public static final ColorRef HIGHLIGHT_HUD = ColorRef.token("highlight_hud");
    public static final ColorRef HIGHLIGHT_RAISED = ColorRef.token("highlight_raised");
    public static final ColorRef HIGHLIGHT_TOOLTIP = ColorRef.token("highlight_tooltip");
    public static final ColorRef HIGHLIGHT_HOVER = ColorRef.token("highlight_hover");
    public static final ColorRef HIGHLIGHT_ROW_HOVER = ColorRef.token("highlight_row_hover");
    public static final ColorRef HIGHLIGHT_SLOT = ColorRef.token("highlight_slot");
    public static final ColorRef HIGHLIGHT_ACCENT = ColorRef.token("highlight_accent");
    /** 1 px inside the foot of sheets and container panels. */
    public static final ColorRef SHADE_BOTTOM = ColorRef.token("shade_bottom");
    /** 1 px inside the right edge of the settings sidebar. */
    public static final ColorRef SHADE_SIDEBAR = ColorRef.token("shade_sidebar");
    /** The bottom lip of sunken wells. */
    public static final ColorRef LIP_SUNKEN = ColorRef.token("lip_sunken");
    /** Top of deep wells, fading out over inner_shadow_depth. */
    public static final ColorRef INNER_SHADOW = ColorRef.token("inner_shadow");

    // Glass edges (section 4.5.3): a vertical gradient outline drawn over the surface.
    public static final ColorRef EDGE_TOP = ColorRef.token("edge_top");
    public static final ColorRef EDGE_BOTTOM = ColorRef.token("edge_bottom");
    /** Over HUD_BORDER on HUD cards and the hotbar. */
    public static final ColorRef HUD_EDGE_TOP = ColorRef.token("hud_edge_top");
    public static final ColorRef HUD_EDGE_BOTTOM = ColorRef.token("hud_edge_bottom");
    /** Buttons drawn straight over the world (title screen, pause menu). */
    public static final ColorRef BUTTON_EDGE_TOP = ColorRef.token("button_edge_top");
    public static final ColorRef BUTTON_EDGE_BOTTOM = ColorRef.token("button_edge_bottom");
    /** The optional 1 px ring outside HUD cards ("Card outline"). */
    public static final ColorRef CONTACT_RING = ColorRef.token("contact_ring");
    /** The soft radial light on the frontmost sheet (section 4.5.6); follows the Accent setting. */
    public static final ColorRef KEY_LIGHT = ColorRef.token("key_light");
    /** The centred white sheen on a supporting sheet, which gets no key light (section 4.5.6). */
    public static final ColorRef SHEEN = ColorRef.token("sheen");
    /** The quiet chip fill over SURFACE_RAISED (HUD editor scope chip). */
    public static final ColorRef CHIP_QUIET = ColorRef.token("chip_quiet");
    /**
     * The pixel bevel of the Lite look (round 6): 1 px lighter on the top and left inside edge of a
     * raised surface, 1 px darker on the bottom and right (swapped on sunken wells), like the
     * game's own GUI textures. Transparent in the smooth themes.
     */
    public static final ColorRef BEVEL_LIGHT = ColorRef.token("bevel_light");
    public static final ColorRef BEVEL_DARK = ColorRef.token("bevel_dark");
    /** The 1 px outline just outside a pixel-look panel, card or tooltip. Transparent in the smooth themes. */
    public static final ColorRef PIXEL_OUTLINE = ColorRef.token("pixel_outline");
    /**
     * The blocky HUD of a smooth theme (round 7, Marc liked Lite's "blocky widgets" for Overhaul
     * too): the bevel inside a HUD card, lighter top and left, darker bottom and right ...
     */
    public static final ColorRef HUD_BEVEL_LIGHT = ColorRef.token("hud_bevel_light");
    /** ... and the darker bottom and right edge of that bevel. */
    public static final ColorRef HUD_BEVEL_DARK = ColorRef.token("hud_bevel_dark");
    /** The 1 px dark outline just outside a blocky HUD card. */
    public static final ColorRef HUD_OUTLINE = ColorRef.token("hud_outline");
    /** Between groups in a toolbar strip. */
    public static final ColorRef STRIP_DIVIDER = ColorRef.token("strip_divider");
    /** The two additive aurora glows behind the title and settings screens (section 7.1). */
    public static final ColorRef AURORA_A = ColorRef.token("aurora_a");
    public static final ColorRef AURORA_B = ColorRef.token("aurora_b");

    // HUD
    public static final ColorRef HUD_BACKGROUND = ColorRef.token("hud_background");
    /** Base of the 1 px edge on HUD cards, so they keep an edge over dark caves; the glass tint lies over it. */
    public static final ColorRef HUD_BORDER = ColorRef.token("hud_border");
    /** HUD labels, units and card titles: quieter than TEXT_SECONDARY, so values lead. */
    public static final ColorRef HUD_LABEL = ColorRef.token("hud_label");
    public static final ColorRef BAR_TRACK = ColorRef.token("bar_track");

    // Slots and overlays
    /** Slot well under the pointer, drawn behind the item. */
    public static final ColorRef SLOT_HOVER = ColorRef.token("slot_hover");
    public static final ColorRef SLOT_HOVER_EDGE = ColorRef.token("slot_hover_edge");
    /** An empty storage slot. */
    public static final ColorRef SLOT_EMPTY = ColorRef.token("slot_empty");
    /** Over a slot that misses a search, or the world behind a popover. */
    public static final ColorRef DIM = ColorRef.token("dim");

    // Rarity display colours (names and the slot or tooltip edge). Read from the tier word.
    public static final ColorRef RARITY_COMMON = ColorRef.token("rarity_common");
    public static final ColorRef RARITY_UNCOMMON = ColorRef.token("rarity_uncommon");
    public static final ColorRef RARITY_RARE = ColorRef.token("rarity_rare");
    public static final ColorRef RARITY_EPIC = ColorRef.token("rarity_epic");
    public static final ColorRef RARITY_LEGENDARY = ColorRef.token("rarity_legendary");
    public static final ColorRef RARITY_MYTHIC = ColorRef.token("rarity_mythic");
    public static final ColorRef RARITY_DIVINE = ColorRef.token("rarity_divine");
    public static final ColorRef RARITY_SPECIAL = ColorRef.token("rarity_special");
    public static final ColorRef RARITY_VERY_SPECIAL = ColorRef.token("rarity_very_special");
    public static final ColorRef RARITY_ULTIMATE = ColorRef.token("rarity_ultimate");
    public static final ColorRef RARITY_ADMIN = ColorRef.token("rarity_admin");
    public static final ColorRef RARITY_UNKNOWN = ColorRef.token("rarity_unknown");

    // Tuned server colours that have no other token (section 2.7: the other codes map to text,
    // text_secondary, text_muted and the rarity colours).
    /** {@code §1}. */
    public static final ColorRef MC_DARK_BLUE = ColorRef.token("mc_dark_blue");
    /** {@code §2}. */
    public static final ColorRef MC_DARK_GREEN = ColorRef.token("mc_dark_green");
    /** {@code §3}. */
    public static final ColorRef MC_DARK_AQUA = ColorRef.token("mc_dark_aqua");
    /** {@code §e}. */
    public static final ColorRef MC_YELLOW = ColorRef.token("mc_yellow");

    // Numbers (names of number tokens, read with Theme.number). Sizes are GUI pixels.
    /** Buttons, fields, rows, HUD cards, tooltips. */
    public static final String RADIUS = "radius";
    /** Chips, meters, slots, toggle tracks, scroll thumbs. */
    public static final String RADIUS_SMALL = "radius_small";
    /** Floating panels: screen sheets, container panels, popovers. */
    public static final String RADIUS_LARGE = "radius_large";
    /** HUD cards, the hotbar, the HUD editor strip. */
    public static final String RADIUS_HUD = "radius_hud";
    /** The toggle track: a full pill. */
    public static final String RADIUS_TOGGLE = "radius_toggle";
    public static final String SPACING = "spacing";
    /** Spacing scale on a 4 px grid (2 only inside a control or HUD card). */
    public static final String GAP_XS = "gap_xs";
    public static final String GAP_S = "gap_s";
    public static final String GAP_M = "gap_m";
    public static final String GAP_L = "gap_l";
    public static final String GAP_XL = "gap_xl";
    public static final String PAD_CONTROL = "pad_control";
    public static final String PAD_PANEL = "pad_panel";
    public static final String PAD_SHEET = "pad_sheet";
    /** A list row's height; the whole row is the hit target. */
    public static final String ROW_HEIGHT = "row_height";
    /** Buttons, fields, tabs. */
    public static final String CONTROL_HEIGHT = "control_height";
    /** One HUD text line. */
    public static final String HUD_ROW = "hud_row";
    public static final String HUD_MARGIN = "hud_margin";
    public static final String HUD_STACK_GAP = "hud_stack_gap";
    public static final String BORDER_WIDTH = "border_width";
    /** HUD card padding left and right. */
    public static final String HUD_PADDING = "hud_padding";
    /** HUD card padding top and bottom. */
    public static final String HUD_PADDING_V = "hud_padding_v";
    /** The lowest HUD card opacity in percent the player may choose (the contrast floor). */
    public static final String HUD_OPACITY_MIN = "hud_opacity_min";
    /**
     * 1 draws every control the pixel way (Lite, round 6): bevels, square knobs, stepped tracks and
     * whole-pixel edges; 0 (the default) draws them smooth.
     */
    public static final String PIXEL = "pixel";
    /**
     * 1 draws HUD cards blocky in a smooth theme (round 7): square corners, the {@code hud_bevel}
     * inside and the {@code hud_outline} outside, keeping the theme's font, light and grain. The
     * HUD editor then draws its own controls the same way.
     */
    public static final String HUD_BLOCKY = "hud_blocky";
    /** 1 draws every surface of a smooth theme blocky (the HUD editor's own theme, round 7). */
    public static final String BLOCKY = "blocky";
    /** 1 draws Minecraft's text shadow on filled surfaces too; 0 (modern) keeps text flat there. */
    public static final String SURFACE_TEXT_SHADOW = "surface_text_shadow";
    /** Toggle knob, tab underline, screen and HUD card fade-in, in milliseconds; 0 with reduced motion. */
    public static final String DURATION = "duration";
    /** Hover colour in and out, in milliseconds. */
    public static final String DURATION_FAST = "duration_fast";
    /** HUD neighbours settling into freed space, a meter fill easing, in milliseconds. */
    public static final String DURATION_SLOW = "duration_slow";
    /**
     * A settings group growing open or shut (round 7), in milliseconds; 0 opens at once (the pixel
     * look and Classic, like the game's own menus).
     */
    public static final String DURATION_EXPAND = "duration_expand";
    /** Screen close fade, a HUD card disappearing, in milliseconds. */
    public static final String DURATION_EXIT = "duration_exit";
    /** Pointer dwell before optional help, in milliseconds. Not shortened by reduced motion. */
    public static final String HELP_DELAY = "help_delay";
    /** How long a notice stays, in milliseconds. Not shortened by reduced motion. */
    public static final String NOTICE_HOLD = "notice_hold";

    /** HUD text line gap. */
    public static final String HUD_ROW_GAP = "hud_row_gap";
    /** At least this much between a HUD label and its value. */
    public static final String HUD_LABEL_GAP = "hud_label_gap";
    /** Narrowest HUD card. */
    public static final String HUD_MIN_WIDTH = "hud_min_width";
    /** HUD meter height, and its gap below the last row. */
    public static final String HUD_METER = "hud_meter";
    public static final String HUD_METER_GAP = "hud_meter_gap";
    /** Width of segmented choices in the settings content column, so every strip shares one left edge. */
    public static final String SEGMENTED_WIDTH = "segmented_width";

    // Lighting, texture and shadow (section 4.5). Grain is the PEAK alpha of the two-sided noise in
    // tenths of a percent; shadow alphas are in percent.
    /** Percent of a surface's height where its flat colour sits in the lighting gradient. */
    public static final String LIGHT_MID_STOP = "light_mid_stop";
    public static final String GRAIN_BACKDROP = "grain_backdrop";
    public static final String GRAIN_SURFACE = "grain_surface";
    public static final String GRAIN_RAISED = "grain_raised";
    public static final String GRAIN_HUD = "grain_hud";
    public static final String GRAIN_ACCENT = "grain_accent";
    /** HUD cards shorter than this get no grain. */
    public static final String GRAIN_HUD_MIN_HEIGHT = "grain_hud_min_height";
    /** Sheets: contact layer (y+1, 2 px) and ambient layer (y+4, 14 px). */
    public static final String SHADOW_CONTACT_SHEET = "shadow_contact_sheet";
    public static final String SHADOW_ALPHA_SHEET = "shadow_alpha_sheet";
    /** A supporting panel (the player inventory under a chest). */
    public static final String SHADOW_CONTACT_SUPPORT = "shadow_contact_support";
    public static final String SHADOW_ALPHA_SUPPORT = "shadow_alpha_support";
    /** Popovers, dropdowns, tooltips (y+1, 6 px). */
    public static final String SHADOW_ALPHA_FLOAT = "shadow_alpha_float";
    /** A dragged HUD card in the editor (y+3, 8 px). */
    public static final String SHADOW_ALPHA_DRAG = "shadow_alpha_drag";
    /** Buttons drawn straight over the world (y+1, 3 px). */
    public static final String SHADOW_ALPHA_BUTTON = "shadow_alpha_button";
    /** Depth of the inner shadow in deep wells, in GUI pixels. */
    public static final String INNER_SHADOW_DEPTH = "inner_shadow_depth";
    /** Percent of a highlight line's length over which each end fades out. */
    public static final String HIGHLIGHT_FADE = "highlight_fade";
    /** The frontmost sheet's signature-gradient highlight: alpha at the ends and at the middle, percent. */
    public static final String SHEET_HIGHLIGHT_ACCENT = "sheet_highlight_accent";
    public static final String SHEET_HIGHLIGHT_ACCENT_MID = "sheet_highlight_accent_mid";
    /** The light from above on a full sheet of ours, over the first part of its height. Clear for none. */
    public static final ColorRef SHEET_LIGHT = ColorRef.token("sheet_light");
    /** The deep shadow under a full sheet of ours, and how dark the corners of the screen go behind it, in percent. */
    public static final String SHEET_DEPTH = "sheet_depth";
    public static final String VIGNETTE = "vignette";
    /** The rarity tint at the bottom of a slot well, in percent (section 9.4). */
    public static final String RARITY_FLOOR = "rarity_floor";
    /** The 1 px rarity line near the bottom of a slot well, in percent. */
    public static final String RARITY_FLOOR_LINE = "rarity_floor_line";
    /** A supporting panel's top highlight, in percent of a sheet's (section 4.5.5). */
    public static final String SUPPORT_HIGHLIGHT = "support_highlight";
    /** The accent light inside the top of the hovered slot well, in percent (section 6.2). */
    public static final String SLOT_HOVER_LIGHT = "slot_hover_light";

    // Type (section 3): sizes in GUI pixels; tracking in thousandths of an em.
    public static final String TEXT_CAPTION = "text_caption";
    public static final String TEXT_BODY = "text_body";
    public static final String TEXT_CARD_TITLE = "text_card_title";
    public static final String TEXT_TITLE = "text_title";
    public static final String TEXT_TITLE_LARGE = "text_title_large";
    public static final String TEXT_DISPLAY = "text_display";
    /** Tracking baked into the font files; for reference only. */
    public static final String TRACKING_BAKED = "tracking_baked";
    /** Extra spacing for chips and keycaps, applied per glyph. */
    public static final String TRACKING_CAPS_EXTRA = "tracking_caps_extra";

    // Ambient motion (section 7.1), in milliseconds unless noted. All loops share one clock and
    // stop with Ambient motion or Reduce motion.
    public static final String GLOW_IN = "glow_in";
    public static final String GLOW_OUT = "glow_out";
    /** How far the hover glow reaches past a button, GUI pixels. */
    public static final String GLOW_FALLOFF = "glow_falloff";
    /** One full cycle of the signature gradient's drift. */
    public static final String DRIFT_PERIOD = "drift_period";
    /** How far the signature gradient's midpoint moves each way, percent of the run. */
    public static final String DRIFT_AMPLITUDE = "drift_amplitude";
    public static final String SHIMMER_SWEEP = "shimmer_sweep";
    public static final String SHIMMER_REST = "shimmer_rest";
    /** Percent. */
    public static final String SHIMMER_ALPHA = "shimmer_alpha";
    public static final String RISE_SWEEP = "rise_sweep";
    /** Percent. */
    public static final String HERO_HALO_ALPHA = "hero_halo_alpha";
    /** GUI pixels past the button. */
    public static final String HERO_HALO_SPREAD = "hero_halo_spread";
    public static final String AURORA_PERIOD_A = "aurora_period_a";
    public static final String AURORA_PERIOD_B = "aurora_period_b";
    /** Percent of the screen width. */
    public static final String AURORA_TRAVEL = "aurora_travel";
}
