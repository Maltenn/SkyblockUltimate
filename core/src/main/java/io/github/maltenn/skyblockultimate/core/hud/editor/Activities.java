package io.github.maltenn.skyblockultimate.core.hud.editor;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.List;

/**
 * What a card is for (round 11, Marc: the HUD editor by activity, "list at the side"): the editor's
 * list is grouped by these, and shows the cards of the opened one on the canvas.
 */
public final class Activities {
    /** Cards that are not tied to one activity: coins, pets, timers, the Bazaar. */
    public static final String ALWAYS = "always";
    /** Every activity, in the order the editor shows them. */
    public static final List<String> ALL = List.of(ALWAYS, "farming", "foraging", "mining", "fishing", "combat",
            "kuudra", "dungeons", "diana", "rift");

    private Activities() {
    }

    /** The activity of a card, from the area its id starts with. */
    public static String of(Id card) {
        String value = card.value();
        int dot = value.indexOf('.');
        String area = dot < 0 ? value : value.substring(0, dot);
        return switch (area) {
            case "garden" -> "farming";
            case "everyday" -> value.contains("griffin") ? "diana" : ALWAYS;
            // Kuudra has a dozen cards of its own, and none of them shows with the other combat cards (#959).
            case "combat" -> value.startsWith("combat.kuudra") ? "kuudra"
                    : value.startsWith("combat.vampire") || value.startsWith("combat.melon") ? "rift" : area;
            case "items", "sbu", "performance" -> ALWAYS;
            case "world" -> value.startsWith("world.diana") ? "diana"
                    : value.startsWith("world.rift") || value.startsWith("world.enigma")
                            || value.startsWith("world.mirror") || value.startsWith("world.mcgrubber") ? "rift" : ALWAYS;
            default -> area;
        };
    }
}
