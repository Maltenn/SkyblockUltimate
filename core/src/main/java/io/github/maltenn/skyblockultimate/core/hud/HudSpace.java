package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.ui.Rect;

/**
 * The one conversion between the game's GUI pixels and HUD layout space. Layout space is GUI space
 * divided by the HUD factor (global HUD scale, and the GUI-scale correction when "constant pixel
 * size" is on). Every mouse position is converted here and nowhere else, so editor maths never
 * mixes the two spaces.
 *
 * @param guiWidth screen width in GUI pixels
 * @param guiHeight screen height in GUI pixels
 * @param guiScale the game's GUI scale (window pixels per GUI pixel)
 */
public record HudSpace(float guiWidth, float guiHeight, float guiScale, float factor) {
    /** GUI scale that "constant pixel size" keeps widgets looking like. */
    public static final float REFERENCE_GUI_SCALE = 2f;

    public static HudSpace of(float guiWidth, float guiHeight, float guiScale, HudLayout layout) {
        float factor = layout.hudScale();
        if (layout.constantPixelSize() && guiScale > 0) {
            factor *= REFERENCE_GUI_SCALE / guiScale;
        }
        return new HudSpace(guiWidth, guiHeight, guiScale, factor);
    }

    /** The screen in layout space. */
    public Rect screen() {
        return new Rect(0, 0, guiWidth / factor, guiHeight / factor);
    }

    public float toLayout(float gui) {
        return gui / factor;
    }

    public float toGui(float layout) {
        return layout * factor;
    }

    public Rect toLayout(Rect gui) {
        return new Rect(gui.x() / factor, gui.y() / factor, gui.width() / factor, gui.height() / factor);
    }
}
