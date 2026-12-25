package io.github.maltenn.skyblockultimate.core.pack;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** What adding a pack would change here, worked out before anything is. Adding does exactly this. */
public record PackPlan(List<Value> values, Optional<String> look, Optional<HudLayout> hud, List<Placed> widgets,
                       List<Ruled> rules, Map<String, List<Waypoint>> places, Map<Pack.Part, String> notes,
                       Set<Pack.Part> open, List<String> leftOut) {
    /**
     * A setting that gets another value.
     *
     * @param feature what the settings screen calls the feature
     * @param toggle whether it is the switch of the whole feature
     */
    public record Value(Setting<?> setting, String feature, String name, boolean toggle, Object from, Object to) {
    }

    /** @param widget with the id it gets here  @param replaces whether the player has one of that name */
    public record Placed(CustomWidget widget, boolean replaces) {
    }

    public record Ruled(Rule rule, boolean replaces) {
    }

    public PackPlan {
        values = List.copyOf(values);
        widgets = List.copyOf(widgets);
        rules = List.copyOf(rules);
        places = Map.copyOf(places);
        notes = Map.copyOf(notes);
        open = Set.copyOf(open);
        leftOut = List.copyOf(leftOut);
    }

    /** One short line: what this part adds and what it replaces. */
    public String note(Pack.Part part) {
        return notes.getOrDefault(part, "");
    }

    /** Whether there is something to add in this part. */
    public boolean open(Pack.Part part) {
        return open.contains(part);
    }
}
