package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.Screenshots;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;

@RegisterFeature(id = "everyday.screenshots", enabledByDefault = false)
public final class ScreenshotCopy implements Feature {
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("everyday.screenshots_available", Boolean.class);

    @Override public void activate(FeatureContext context) {
        var screenshots = context.service(Screenshots.class);
        context.own(screenshots.copyOnSave());
        var health = context.own(context.service(Values.class).publish(AVAILABLE));
        health.set(screenshots.available());
        context.scheduler().every(20, () -> health.set(screenshots.available()));
    }
}
