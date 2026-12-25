package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;

/** Your own name above your head in third person, as others see it. */
@RegisterFeature(id = "performance.own_name", enabledByDefault = false)
public final class OwnName implements Feature {
    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(RenderLimits.class).showOwnName());
    }
}
