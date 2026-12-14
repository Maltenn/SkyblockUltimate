package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * Names of the design tokens every theme provides. Widgets refer to these, never to raw colours or
 * sizes, so a theme or a pack can restyle everything at once.
 */
@Experimental
public final class ThemeTokens {
    private ThemeTokens() {
    }

    // Text, strongest first. Values use TEXT, labels TEXT_SECONDARY, hints and units TEXT_MUTED.
    public static final ColorRef TEXT = ColorRef.token("text");
    public static final ColorRef TEXT_SECONDARY = ColorRef.token("text_secondary");
    public static final ColorRef TEXT_MUTED = ColorRef.token("text_muted");
    /** Text drawn on an accent fill (a primary button, a selected chip). */
    public static final ColorRef TEXT_ON_ACCENT = ColorRef.token("text_on_accent");

    // Tones. Each has a "soft" partner: a dark tinted fill for chips, selections and badges.
    public static final ColorRef ACCENT = ColorRef.token("accent");
    public static final ColorRef ACCENT_SOFT = ColorRef.token("accent_soft");
    public static final ColorRef SUCCESS = ColorRef.token("success");
    public static final ColorRef SUCCESS_SOFT = ColorRef.token("success_soft");
    public static final ColorRef WARNING = ColorRef.token("warning");
    public static final ColorRef WARNING_SOFT = ColorRef.token("warning_soft");
    public static final ColorRef DANGER = ColorRef.token("danger");
    public static final ColorRef DANGER_SOFT = ColorRef.token("danger_soft");

    // Surfaces, back to front: screens use SURFACE, controls and menus SURFACE_RAISED.
    public static final ColorRef SURFACE = ColorRef.token("surface");
    public static final ColorRef SURFACE_RAISED = ColorRef.token("surface_raised");
    /** A control under the pointer. */
    public static final ColorRef SURFACE_HOVER = ColorRef.token("surface_hover");
    public static final ColorRef BORDER = ColorRef.token("border");
    public static final ColorRef FOCUS_RING = ColorRef.token("focus_ring");
    /** Dims the world behind a screen. */
    public static final ColorRef SCRIM = ColorRef.token("scrim");
    /** The soft shadow under raised boxes ({@link BoxStyle#elevation()}). */
    public static final ColorRef SHADOW = ColorRef.token("shadow");

    // HUD
    public static final ColorRef HUD_BACKGROUND = ColorRef.token("hud_background");
    /** Hairline around HUD cards, so they keep an edge over dark caves. */
    public static final ColorRef HUD_BORDER = ColorRef.token("hud_border");
    public static final ColorRef BAR_TRACK = ColorRef.token("bar_track");

    // Numbers (names of number tokens, read with Theme.number). Sizes are GUI pixels.
    /** Controls and HUD cards. */
    public static final String RADIUS = "radius";
    /** Chips, meters and handles. */
    public static final String RADIUS_SMALL = "radius_small";
    /** Floating panels: screens, popovers, toasts. */
    public static final String RADIUS_LARGE = "radius_large";
    public static final String SPACING = "spacing";
    public static final String BORDER_WIDTH = "border_width";
    public static final String HUD_PADDING = "hud_padding";
    /** 1 draws Minecraft's text shadow on filled surfaces too; 0 (modern) keeps text flat there. */
    public static final String SURFACE_TEXT_SHADOW = "surface_text_shadow";
    /** Default animation length in milliseconds; 0 when the user turned motion off. */
    public static final String DURATION = "duration";
    /** Hover and press feedback, in milliseconds. */
    public static final String DURATION_FAST = "duration_fast";
    /** Panels and screens opening, in milliseconds. */
    public static final String DURATION_SLOW = "duration_slow";
}
