package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.EnumMap;
import java.util.Map;

/**
 * Client-thread rules for drawing dropped items only. Name tags, hitboxes and pickup
 * stay unchanged. Never reveals hidden items or extends drawing distance.
 */
@Experimental
public interface DropSizes {
    int MIN = 25;
    int MAX = 1600;

    /** The newest open handle wins per rarity. */
    Handle show(Map<Rarity, Integer> percents);

    /** Whether the renderer supports scaling. */
    default boolean available() { return false; }

    @Experimental
    interface Handle extends Subscription {
        /** Replace the rules without changing priority. Close to withdraw them. */
        void set(Map<Rarity, Integer> percents);
    }

    /** Clamp to the supported range and omit vanilla sizes. */
    static Map<Rarity, Integer> normalize(Map<Rarity, Integer> percents) {
        var result = new EnumMap<Rarity, Integer>(Rarity.class);
        percents.forEach((rarity, percent) -> {
            if (percent != 100) result.put(rarity, Math.clamp(percent, MIN, MAX));
        });
        return Map.copyOf(result);
    }
}
