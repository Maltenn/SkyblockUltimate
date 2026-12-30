package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A weapon or a piece of armor as Hypixel's public item list describes it: without a reforge, books, gems or stars.
 *
 * @param category such as {@code SWORD} or {@code CHESTPLATE}
 * @param stats by the names our own tables use: {@code damage}, {@code strength}, {@code crit_damage}, {@code crit_chance},
 *     {@code attack_speed}, {@code ferocity}, {@code intelligence}, {@code ability_damage}, {@code health}, {@code defense}
 * @param scaling how much Intelligence adds to its ability, 0 when it has none
 * @param needs what the player must have to use it. Every one of them
 */
@Experimental
public record GearFacts(String id, String name, String category, Optional<Rarity> tier, Map<String, Double> stats,
                        double scaling, List<Need> needs) {
    public GearFacts {
        stats = Map.copyOf(stats);
        needs = List.copyOf(needs);
    }

    /**
     * @param kind as the list writes it, such as {@code SKILL}, {@code SLAYER} or {@code DUNGEON_TIER}
     * @param what the skill or boss in lower case, such as {@code combat} or {@code enderman}, empty when the kind says it all
     * @param level 0 when the list names none
     */
    @Experimental
    public record Need(String kind, String what, int level) {
    }
}
