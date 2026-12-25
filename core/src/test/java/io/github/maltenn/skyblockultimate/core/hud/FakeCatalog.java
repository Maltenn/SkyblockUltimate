package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A widget catalog with fixed sizes, for editor tests. */
final class FakeCatalog implements WidgetCatalog {
    private final List<Id> ids = new ArrayList<>();
    private final Map<Id, Size> sizes = new HashMap<>();
    private final Map<Id, Placement> defaults = new HashMap<>();
    /** Widgets that show nothing on the HUD right now (the editor collapses them). */
    final java.util.Set<Id> idle = new java.util.HashSet<>();
    /** The mod's own panels: drawn on the HUD, never in the editor. */
    final java.util.Set<Id> system = new java.util.HashSet<>();

    @Override
    public boolean listed(Id widget) {
        return !system.contains(widget);
    }

    @Override
    public boolean live(Id widget) {
        return !idle.contains(widget);
    }

    Id add(String id, float w, float h, Placement placement) {
        Id key = Id.of(id);
        ids.add(key);
        sizes.put(key, new Size(w, h));
        defaults.put(key, placement);
        return key;
    }

    void moveDefault(Id id, Placement placement) {
        defaults.put(id, placement);
    }

    void forget(Id id) {
        ids.remove(id);
        sizes.remove(id);
        defaults.remove(id);
    }

    /** Cards whose feature is off or sleeps: known, not there. */
    final Map<Id, Away> away = new HashMap<>();

    @Override
    public java.util.Optional<Away> away(Id widget) {
        Away gone = away.get(widget);
        return java.util.Optional.ofNullable(gone != null || !ids.contains(widget) ? gone
                : new Away(place(widget), defaults.get(widget)));
    }

    /** Cards that share another card's place. */
    final Map<Id, Id> places = new HashMap<>();

    @Override
    public Id place(Id widget) {
        return places.getOrDefault(widget, widget);
    }

    @Override
    public List<Id> turns(Id place) {
        List<Id> out = new ArrayList<>(ids.stream().filter(id -> !id.equals(place) && place(id).equals(place)).toList());
        out.add(place);
        return out;
    }

    @Override
    public List<Id> widgets() {
        return ids;
    }

    @Override
    public Placement defaultPlacement(Id widget) {
        return defaults.get(widget);
    }

    @Override
    public Size previewSize(Id widget) {
        return sizes.get(widget);
    }

    @Override
    public void paintPreview(Id widget, DrawList out) {
        Size s = sizes.get(widget);
        out.fillRect(0, 0, s.width(), s.height(), 0, 0xFF000000);
    }

    @Override
    public String name(Id widget) {
        return "hud." + widget;
    }

    @Override
    public Id settingsLink(Id widget) {
        return widget;
    }
}
