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
    /** The soft shadow under raised boxes ({@link BoxStyle#elevation()}); off in the built-in themes. */
    public static final ColorRef SHADOW = ColorRef.token("shadow");
    /** Off in the built-in themes; kept for a future shader theme. */
    public static final ColorRef GLOW = ColorRef.token("glow");

    // HUD
    public static final ColorRef HUD_BACKGROUND = ColorRef.token("hud_background");
    /** Hairline around HUD cards, so they keep an edge over dark caves. */
    public static final ColorRef HUD_BORDER = ColorRef.token("hud_border");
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
    /** 1 draws Minecraft's text shadow on filled surfaces too; 0 (modern) keeps text flat there. */
    public static final String SURFACE_TEXT_SHADOW = "surface_text_shadow";
    /** Toggle knob, tab underline, screen and HUD card fade-in, in milliseconds; 0 with reduced motion. */
    public static final String DURATION = "duration";
    /** Hover colour in and out, in milliseconds. */
    public static final String DURATION_FAST = "duration_fast";
    /** HUD neighbours settling into freed space, a meter fill easing, in milliseconds. */
    public static final String DURATION_SLOW = "duration_slow";
    /** Screen close fade, a HUD card disappearing, in milliseconds. */
    public static final String DURATION_EXIT = "duration_exit";
    /** Pointer dwell before optional help, in milliseconds. Not shortened by reduced motion. */
    public static final String HELP_DELAY = "help_delay";
    /** How long a notice stays, in milliseconds. Not shortened by reduced motion. */
    public static final String NOTICE_HOLD = "notice_hold";
}
