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

    // Colours
    public static final ColorRef TEXT = ColorRef.token("text");
    public static final ColorRef TEXT_MUTED = ColorRef.token("text_muted");
    public static final ColorRef ACCENT = ColorRef.token("accent");
    public static final ColorRef DANGER = ColorRef.token("danger");
    public static final ColorRef SUCCESS = ColorRef.token("success");
    public static final ColorRef SURFACE = ColorRef.token("surface");
    public static final ColorRef SURFACE_RAISED = ColorRef.token("surface_raised");
    public static final ColorRef BORDER = ColorRef.token("border");
    public static final ColorRef FOCUS_RING = ColorRef.token("focus_ring");
    public static final ColorRef HUD_BACKGROUND = ColorRef.token("hud_background");
    public static final ColorRef BAR_TRACK = ColorRef.token("bar_track");

    // Numbers (names of number tokens, read with Theme.number)
    public static final String RADIUS = "radius";
    public static final String SPACING = "spacing";
    public static final String BORDER_WIDTH = "border_width";
    public static final String HUD_PADDING = "hud_padding";
    /** Default animation length in milliseconds; 0 when the user turned motion off. */
    public static final String DURATION = "duration";
}
