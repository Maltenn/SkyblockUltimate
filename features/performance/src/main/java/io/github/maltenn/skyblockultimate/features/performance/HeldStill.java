package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.HeldItems;

/** The hand does not dip when the server only updates the held item's lore or counters. */
@RegisterFeature(id = "performance.held_still")
public final class HeldStill implements Feature {
    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(HeldItems.class).keepStill());
    }
}
