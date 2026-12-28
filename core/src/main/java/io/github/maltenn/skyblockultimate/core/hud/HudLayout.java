package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The user's HUD layout: one base layout plus sparse overrides per context (an island, a dungeon
 * floor, "in a menu"). An override holds only the widgets changed for that context; everything
 * else comes from the base, so changing the base moves a widget everywhere it was not overridden.
 *
 * <p>Widgets with no entry use their default placement. Entries for widgets that are not
 * installed right now are kept untouched, so removing an add-on never loses its layout.
 */
public final class HudLayout {
    private final Map<Id, WidgetLayout> base = new LinkedHashMap<>();
    private final Map<Id, Map<Id, WidgetLayout>> overrides = new LinkedHashMap<>();
    /** Cards the player's preset shows or hides where they have no entry. Not theirs: never saved nor compared. */
    private Map<Id, Boolean> preset = Map.of();
    private float hudScale = 1f;
    private boolean constantPixelSize;
    private int revision;

    /** Global HUD scale, applied on top of each widget's own scale. */
    public float hudScale() {
        return hudScale;
    }

    public void setHudScale(float value) {
        hudScale = Float.isFinite(value) ? Math.max(0.25f, Math.min(4f, value)) : 1f;
        revision++;
    }

    /** Keep widgets the same size on screen whatever the game's GUI scale is. */
    public boolean constantPixelSize() {
        return constantPixelSize;
    }

    public void setConstantPixelSize(boolean value) {
        constantPixelSize = value;
        revision++;
    }

    /** Changes on every edit, so the runtime can tell when to resolve placements again. */
    public int revision() {
        return revision;
    }

    /** Which cards the player's preset puts on the HUD ({@code true}) or takes off it. */
    public void preset(Map<Id, Boolean> cards) {
        if (!preset.equals(cards)) {
            preset = Map.copyOf(cards);
            revision++;
        }
    }

    /** Whether the preset says something about a card, and what. */
    public Optional<Boolean> preset(Id widget) {
        return Optional.ofNullable(preset.get(widget));
    }

    /** This layout with the preset's cards as entries of its own, as it looks for somebody without that preset. */
    public HudLayout whole() {
        HudLayout out = copy();
        preset.forEach((id, shown) -> {
            if (!base.containsKey(id)) {
                out.base.put(id, WidgetLayout.byDefault(Placement.screen(Anchor.TOP_LEFT, 0, 0)).withHidden(!shown));
            }
        });
        return out;
    }

    /**
     * Gives the preset's cards that have no entry the entry that undoes the preset: a layout from somebody else says
     * nothing about them because they are at their default there.
     */
    public void undoPreset(HudLayout of) {
        of.preset.forEach((id, shown) -> {
            if (!base.containsKey(id)) {
                put(null, id, WidgetLayout.byDefault(Placement.screen(Anchor.TOP_LEFT, 0, 0)).withHidden(shown));
            }
        });
    }

    /** Held island, held everywhere, then the ordinary island and base placements. */
    public Optional<WidgetLayout> effectiveHeld(Id widget, Id context, boolean replace) {
        var held = at(HeldLayer.of(context), widget);
        if (held.isEmpty() && context != null) held = at(HeldLayer.GLOBAL, widget);
        if (held.isPresent()) return held;
        var normal = effective(widget, context);
        return replace ? normal.map(entry -> entry.withHidden(true)) : normal;
    }

    /** The entry that applies in a context: its override, else the base, else empty. */
    public Optional<WidgetLayout> effective(Id widget, Id context) {
        if (context != null) {
            Map<Id, WidgetLayout> layer = overrides.get(context);
            if (layer != null && layer.containsKey(widget)) {
                return Optional.of(layer.get(widget));
            }
        }
        return Optional.ofNullable(base.get(widget));
    }

    /** The entry stored at exactly this scope ({@code null} = base), without falling back. */
    public Optional<WidgetLayout> at(Id scope, Id widget) {
        Map<Id, WidgetLayout> layer = scope == null ? base : overrides.get(scope);
        return layer == null ? Optional.empty() : Optional.ofNullable(layer.get(widget));
    }

    /** Stores an entry at a scope ({@code null} = base); {@code null} removes it. */
    public void put(Id scope, Id widget, WidgetLayout entry) {
        Objects.requireNonNull(widget);
        if (scope == null) {
            if (entry == null) {
                base.remove(widget);
            } else {
                base.put(widget, entry);
            }
        } else if (entry == null) {
            Map<Id, WidgetLayout> layer = overrides.get(scope);
            if (layer != null) {
                layer.remove(widget);
                if (layer.isEmpty()) {
                    overrides.remove(scope);
                }
            }
        } else {
            overrides.computeIfAbsent(scope, k -> new LinkedHashMap<>()).put(widget, entry);
        }
        revision++;
    }

    public Map<Id, WidgetLayout> base() {
        return Map.copyOf(base);
    }

    /** Contexts that have overrides. */
    public Map<Id, Map<Id, WidgetLayout>> overrides() {
        Map<Id, Map<Id, WidgetLayout>> copy = new LinkedHashMap<>();
        overrides.forEach((k, v) -> copy.put(k, Map.copyOf(v)));
        return copy;
    }

    /** Drops every entry, base and overrides. */
    public void clear() {
        base.clear();
        overrides.clear();
        revision++;
    }

    /** Replaces this layout's content with another's. */
    public void replaceWith(HudLayout other) {
        base.clear();
        base.putAll(other.base);
        overrides.clear();
        other.overrides.forEach((k, v) -> overrides.put(k, new LinkedHashMap<>(v)));
        hudScale = other.hudScale;
        constantPixelSize = other.constantPixelSize;
        revision++;
    }

    public HudLayout copy() {
        HudLayout copy = new HudLayout();
        copy.replaceWith(this);
        return copy;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof HudLayout other && base.equals(other.base) && overrides.equals(other.overrides)
                && hudScale == other.hudScale && constantPixelSize == other.constantPixelSize;
    }

    @Override
    public int hashCode() {
        return new HashMap<>(base).hashCode() * 31 + overrides.hashCode();
    }
}
