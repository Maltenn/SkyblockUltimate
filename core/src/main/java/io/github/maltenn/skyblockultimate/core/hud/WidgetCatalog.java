package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import java.util.List;
import java.util.Optional;

/** What the HUD editor needs to know about the installed widgets. {@link HudRuntime} implements it. */
public interface WidgetCatalog {
    default boolean heldReplaces() { return false; }

    /** Every registered widget, in drawing order (later ones on top). */
    List<Id> widgets();

    Placement defaultPlacement(Id widget);

    /**
     * The widget's entry when no layout has one: its default placement, and hidden for a card the
     * player adds in the editor (density first).
     */
    default WidgetLayout defaultLayout(Id widget) {
        return WidgetLayout.byDefault(defaultPlacement(widget));
    }

    /** When the widget shows unless the player picked otherwise. */
    default Show defaultShow(Id widget) {
        return Show.ALWAYS;
    }

    /** Content size of the editor preview, before the widget's own scale. */
    Size previewSize(Id widget);

    /** How far the preview's badge stands out of its panel at the left and top, before scaling. */
    default float hang(Id widget) {
        return 0;
    }

    /** Records the editor preview with its top-left corner at 0, 0, before scaling. */
    void paintPreview(Id widget, DrawList out);

    /**
     * The preview at least {@code width} wide, for a card that takes its stack's width (round 8: the
     * editor shows a stack as the HUD does).
     */
    default void paintPreview(Id widget, float width, DrawList out) {
        paintPreview(widget, out);
    }

    /** The docked HUD's column widths, or null while every card stands on its own. */
    default Dock.Widths dock() {
        return null;
    }

    /** Whether a docked card takes its column's width: a plain card the player did not restyle ({@link Dock}). */
    default boolean docks(Id widget) {
        return false;
    }

    /**
     * Whether such cards share one panel where they touch, which not every card design does.
     *
     * @param onBoard whether they hang under our scoreboard, whose look they take on
     */
    default boolean sharesPanels(boolean onBoard) {
        return true;
    }

    /** {@link #previewSize(Id)} of a card in a docked panel. */
    default Size dockedSize(Id widget, boolean onBoard) {
        return previewSize(widget);
    }

    /** {@link #paintPreview(Id, float, DrawList)} of a card in a docked panel. */
    default void paintDocked(Id widget, float width, boolean onBoard, DrawList out) {
        paintPreview(widget, width, out);
    }

    /** Translation key of the widget's name. */
    String name(Id widget);

    /**
     * Whether the widget shows live values right now. The editor labels the others with a
     * Preview pill (design-language.md 9.13).
     */
    default boolean live(Id widget) {
        return true;
    }

    /**
     * Whether the card is on the HUD right now: live, and pinned, happening or recently changed
     * (round 4). The editor's Widgets list marks it.
     */
    default boolean onScreen(Id widget) {
        return live(widget);
    }

    /**
     * Whether the HUD editor lists and places the widget. False for a panel the mod itself owns
     * (data notices, the recording guide; round 5: the editor never shows "Mod notices").
     */
    default boolean listed(Id widget) {
        return true;
    }

    /** The card whose place a widget shares ({@link io.github.maltenn.skyblockultimate.api.hud.HudWidget#place()}), or itself. */
    default Id place(Id widget) {
        return widget;
    }

    /** The card a widget is listed under, which its place is named after unless many of them share one ({@link CardPlaces}). */
    default Id group(Id widget) {
        return place(widget);
    }

    /** The widgets that take turns at this place, the first to show first; only itself for most cards. */
    default List<Id> turns(Id place) {
        return List.of(place);
    }

    /**
     * A card that other cards may be placed against but that has no rectangle of its own now.
     *
     * @param place the card whose place it shares, or itself
     * @param placement where it starts
     */
    record Away(Id place, Placement placement) {
    }

    /** What is known of a widget that is not there (its feature is off or sleeps), or that takes turns at another's place. */
    default Optional<Away> away(Id widget) {
        return Optional.empty();
    }

    /** What right-clicking the widget opens. */
    Id settingsLink(Id widget);

    /**
     * The part of the game's own HUD this widget moves ({@link VanillaMoves}), or null for a card. Such a widget is
     * only ever placed against the screen, and makes no room and takes none.
     */
    default io.github.maltenn.skyblockultimate.api.hud.VanillaElement moves(Id widget) {
        return null;
    }

    /**
     * Where the game's HUD elements are for a layout, in GUI pixels: {@code reported} with the parts the player
     * moved there at their own place, so that cards set against a part follow it in the editor as on the HUD.
     */
    default java.util.Map<io.github.maltenn.skyblockultimate.api.hud.VanillaElement, io.github.maltenn.skyblockultimate.api.ui.Rect> vanilla(
            java.util.Map<io.github.maltenn.skyblockultimate.api.hud.VanillaElement, io.github.maltenn.skyblockultimate.api.ui.Rect> reported,
            HudLayout layout, Id scope, HudSpace space) {
        return reported;
    }
}
