package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;

/**
 * Style changes the user made to one widget in the editor, applied the same way to every widget
 * by the HUD runtime. Each field is {@code null} when unchanged.
 *
 * @param background panel colour behind the widget
 * @param padding space between the panel edge and the content
 * @param radius corner radius of the panel
 * @param shadow text shadow for all text in the widget
 */
public record WidgetStyle(ColorRef background, Float padding, Float radius, TextShadow shadow) {
    public static final WidgetStyle NONE = new WidgetStyle(null, null, null, null);

    public boolean isEmpty() {
        return background == null && padding == null && radius == null && shadow == null;
    }
}
