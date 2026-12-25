package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;

/** A burning boss without the flames in front of it. {@link FireOverlay} is about the flames on your own screen. */
@RegisterFeature(id = "performance.entity_fire", enabledByDefault = false)
public final class EntityFire implements Feature {
    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(RenderLimits.class).hideEntityFire());
    }
}
