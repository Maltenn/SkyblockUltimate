package io.github.maltenn.skyblockultimate.core.pack;

import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What one pack holds. Reading or making one changes nothing.
 *
 * @param settings by id, only what {@link PackPolicy} lets through
 * @param look a style code, checked by whoever wears it
 * @param places waypoints and routes by island
 */
public record Pack(Map<String, JsonPrimitive> settings, Optional<String> look, Optional<HudLayout> hud,
                   List<CustomWidget> widgets, List<Rule> rules, Map<String, List<Waypoint>> places) {
    /** The parts a player can take or leave. */
    public enum Part {
        SETTINGS("Settings"), LOOK("Look"), HUD("HUD places"), WIDGETS("Widgets"), RULES("Rules"), PLACES("Waypoints");

        private final String title;

        Part(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    public Pack {
        settings = Collections.unmodifiableMap(new LinkedHashMap<>(settings));
        widgets = List.copyOf(widgets);
        rules = List.copyOf(rules);
        var copy = new LinkedHashMap<String, List<Waypoint>>();
        places.forEach((island, list) -> copy.put(island, List.copyOf(list)));
        places = Collections.unmodifiableMap(copy);
    }

    /** How many things a part holds. */
    public int size(Part part) {
        return switch (part) {
            case SETTINGS -> settings.size();
            case LOOK -> look.isPresent() ? 1 : 0;
            case HUD -> hud.map(h -> h.base().size() + h.overrides().values().stream().mapToInt(Map::size).sum()).orElse(0);
            case WIDGETS -> widgets.size();
            case RULES -> rules.size();
            case PLACES -> places.values().stream().mapToInt(List::size).sum();
        };
    }

    public boolean has(Part part) {
        return part == Part.HUD ? hud.isPresent() : size(part) > 0;
    }

    /** Only these parts. */
    public Pack only(java.util.Set<Part> parts) {
        return new Pack(parts.contains(Part.SETTINGS) ? settings : Map.of(), look.filter(l -> parts.contains(Part.LOOK)),
                hud.filter(h -> parts.contains(Part.HUD)), parts.contains(Part.WIDGETS) ? widgets : List.of(),
                parts.contains(Part.RULES) ? rules : List.of(), parts.contains(Part.PLACES) ? places : Map.of());
    }
}
