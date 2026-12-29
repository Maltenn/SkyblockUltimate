package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;

/** Lights dark places without a Night Vision effect. Its key flips the feature's own switch. */
@RegisterFeature(id = "performance.full_bright", enabledByDefault = false)
public final class FullBright implements Feature {
    public static final Id ID = Id.of("performance.full_bright");
    public static final Setting<Long> STRENGTH = Setting.wholeNumber("performance.full_bright.strength", 100, 10, 100);

    private Subscription light = () -> {};

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var render = context.service(RenderLimits.class);
        light = render.fullBright(settings.get(STRENGTH).intValue());
        context.own((Subscription) () -> light.close());
        context.own(settings.onChange(STRENGTH, strength -> {
            light.close();
            light = render.fullBright(strength.intValue());
        }));
    }
}
