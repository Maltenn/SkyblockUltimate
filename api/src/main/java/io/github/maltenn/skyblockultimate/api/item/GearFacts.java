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
                        double scaling, List<ItemNeed> needs) {
    public GearFacts {
        stats = Map.copyOf(stats);
        needs = List.copyOf(needs);
    }
}
