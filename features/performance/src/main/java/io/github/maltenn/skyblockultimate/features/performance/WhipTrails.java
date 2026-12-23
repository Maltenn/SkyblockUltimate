package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;

@RegisterFeature(id = "performance.whip_trails", enabledByDefault = false)
public final class WhipTrails implements Feature {
    private static final String PREFIX = "performance.whip_trails.";
    public static final Setting<String> WEAPON = Setting.choice(PREFIX + "weapon", "both", "both", "flay", "whip");
    public static final Setting<Long> DISTANCE = Setting.wholeNumber(PREFIX + "distance", 16, 1, 64);
    private Subscription handle;

    @Override
    public void activate(FeatureContext ctx) {
        var settings = ctx.service(Settings.class);
        var limits = ctx.service(RenderLimits.class);
        Runnable update = () -> {
            if (handle != null) handle.close();
            String weapon = settings.get(WEAPON);
            int radius = settings.get(DISTANCE).intValue();
            handle = limits.hideWhipTrails(new RenderLimits.WhipTrails(
                    weapon.equals("whip") ? 0 : radius, weapon.equals("flay") ? 0 : radius));
        };
        update.run();
        ctx.own((Subscription) () -> handle.close());
        ctx.own(settings.onChange(WEAPON, ignored -> update.run()));
        ctx.own(settings.onChange(DISTANCE, ignored -> update.run()));
    }
}
