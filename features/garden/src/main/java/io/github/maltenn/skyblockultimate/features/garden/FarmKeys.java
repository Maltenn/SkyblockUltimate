package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ToolKeys;

/**
 * Own movement and break keys while a farming tool is in hand (Marc, 2026-12-28). It only says when they count; the keys
 * are set in Controls and pressed by the player. Setting the first one turns this on.
 */
@RegisterFeature(id = "garden.farm_keys", islands = {"garden"}, ownOnly = true, rating = RulesRating.GREY,
        enabledByDefault = false)
public final class FarmKeys implements Feature {
    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        context.own(context.service(ToolKeys.class).during(() -> farming(values)));
    }

    /** Any tool made for crops, or the empty hand that Sun's Grasp farms with. Never a vacuum, a rod or a weapon. */
    static boolean farming(Values values) {
        return values.get(SkyblockValues.HELD_ITEM).filter(item -> FarmingRate.crop(item).isPresent()
                || ToolCheck.generic(item)).isPresent() || SunsGrasp.active(values);
    }
}
