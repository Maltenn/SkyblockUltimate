package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;

/** Fades or hides the frost the game draws around the screen while you freeze. */
@RegisterFeature(id = "performance.frost", enabledByDefault = false)
public final class FrostOverlay implements Feature {
    private static final String PREFIX = "performance.frost.";
    public static final Setting<Long> OPACITY = Setting.wholeNumber(PREFIX + "opacity", 0, 0, 100);
    public static final Setting<String> WHERE = Setting.choice(PREFIX + "where", "everywhere", "everywhere", "safari");

    private Subscription handle = () -> {};

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var values = context.service(Values.class);
        var render = context.service(RenderLimits.class);
        Runnable update = () -> {
            handle.close();
            boolean here = settings.get(WHERE).equals("everywhere")
                    || Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("safari");
            handle = here ? render.fadeFrost(settings.get(OPACITY).intValue()) : () -> {};
        };
        update.run();
        context.own((Subscription) () -> handle.close());
        context.own(settings.onChange(OPACITY, ignored -> update.run()));
        context.own(settings.onChange(WHERE, ignored -> update.run()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> update.run()));
    }
}
