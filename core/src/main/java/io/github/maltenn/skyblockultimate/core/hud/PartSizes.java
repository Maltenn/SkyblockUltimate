package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import java.util.ArrayList;
import java.util.List;

/** The size of one card or part of the game's HUD in a layout, read and set from outside the HUD editor. */
public final class PartSizes {
    private PartSizes() {
    }

    /** The size it has on islands without a layout of their own. */
    public static float of(HudLayout layout, Id widget) {
        WidgetLayout entry = layout.at(null, widget).orElse(null);
        // A part of the game that is switched off stands and looks as the game has it.
        return entry == null || VanillaMoves.part(widget) != null && entry.hidden() ? common(layout, widget)
                : layout.shown(widget, entry).placement().scale();
    }

    /**
     * Sets the size everywhere, also on islands with a layout of their own, and leaves its place alone.
     *
     * @return whether anything changed
     */
    public static boolean set(HudLayout layout, Id widget, float scale) {
        List<Id> scopes = new ArrayList<>();
        scopes.add(null);
        layout.overrides().forEach((context, entries) -> {
            if (entries.containsKey(widget)) {
                scopes.add(context);
            }
        });
        boolean changed = false;
        for (Id scope : scopes) {
            WidgetLayout entry = layout.at(scope, widget).orElse(null);
            WidgetLayout next = sized(layout, widget, entry, scale, scope == null);
            if (next == null ? entry != null : !next.equals(entry)) {
                layout.put(scope, widget, next);
                changed = true;
            }
        }
        return changed;
    }

    /** What a card has that nobody sized: the size of all cards, or its own for a pop-up or a part of the game. */
    private static float common(HudLayout layout, Id widget) {
        return layout.shown(widget, fresh(false)).placement().scale();
    }

    private static WidgetLayout fresh(boolean hidden) {
        return WidgetLayout.byDefault(Placement.screen(Anchor.TOP_LEFT, 0, 0)).withHidden(hidden);
    }

    private static WidgetLayout sized(HudLayout layout, Id widget, WidgetLayout entry, float scale, boolean base) {
        boolean plain = scale == common(layout, widget);
        boolean part = VanillaMoves.part(widget) != null;
        boolean hidden = !part && !layout.preset(widget).orElse(true);
        if (part && entry != null && entry.hidden()) {
            entry = null; // switched off: it goes on standing where the game has it
        }
        if (entry == null) {
            if (plain && base) {
                return null;
            }
            entry = fresh(hidden);
        }
        if (!plain) {
            return entry.withSize(scale);
        }
        WidgetLayout own = new WidgetLayout(entry.placement().withScale(1), entry.hidden(), entry.locked(), entry.style(), entry.show(),
                entry.atDefault(), false);
        boolean untouched = own.atDefault() && own.hidden() == hidden && !own.locked() && own.show() == null
                && own.style().equals(WidgetStyle.NONE);
        return base && untouched ? null : own;
    }
}
