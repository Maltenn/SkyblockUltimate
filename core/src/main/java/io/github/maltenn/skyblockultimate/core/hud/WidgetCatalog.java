package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import java.util.List;

/** What the HUD editor needs to know about the installed widgets. {@link HudRuntime} implements it. */
public interface WidgetCatalog {
    /** Every registered widget, in drawing order (later ones on top). */
    List<Id> widgets();

    Placement defaultPlacement(Id widget);

    /** Content size of the editor preview, before the widget's own scale. */
    Size previewSize(Id widget);

    /** Records the editor preview with its top-left corner at 0, 0, before scaling. */
    void paintPreview(Id widget, DrawList out);

    /** Translation key of the widget's name. */
    String name(Id widget);

    /**
     * Whether the widget shows live values right now. The editor labels the others with a
     * Preview pill (design-language.md 9.13).
     */
    default boolean live(Id widget) {
        return true;
    }

    /** What right-clicking the widget opens. */
    Id settingsLink(Id widget);
}
