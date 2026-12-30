package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * What a player must have reached to use an item, from Hypixel's item list. It holds however they got the item.
 *
 * @param type as the list writes it: {@code SLAYER}, {@code HEART_OF_THE_MOUNTAIN}, {@code TROPHY_FISHING}, {@code SKILL}
 * @param what of that type, in the list's letter case: {@code zombie}, {@code COMBAT}, {@code LAVA GOLD}. Empty where one
 *     type is one thing
 * @param level the level or tier, 0 where the type has none
 */
@Experimental
public record ItemNeed(String type, String what, int level) {}
