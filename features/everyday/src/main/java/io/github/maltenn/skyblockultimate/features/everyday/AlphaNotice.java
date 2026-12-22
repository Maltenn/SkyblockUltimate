package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature.Where;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Map;

/** Separation belongs to the session. This feature only announces it. */
@RegisterFeature(id = "everyday.alpha_notice", where = Where.HYPIXEL)
public final class AlphaNotice implements Feature {
    public static final Setting<Boolean> LINE = Setting.toggle("everyday.alpha_notice.line", true);
    static final Id ENTERED = Id.of("everyday.alpha_entered");
    // Feature instances are recreated on reconnect. The line has a launch-wide limit.
    private static boolean shown;

    static void resetForTests() {
        shown = false;
    }

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        Runnable notice = () -> {
            if (!shown && values.get(SkyblockValues.ALPHA).orElse(false)
                    && values.get(SkyblockValues.ISLAND).isPresent() && settings.get(LINE)) {
                shown = true;
                alerts.line("Alpha Network: stats kept apart", 5);
            }
        };
        Runnable entered = () -> {
            triggers.fire(ENTERED, Map.of("environment", values.get(SkyblockValues.ENVIRONMENT).orElse("sidebar")));
            notice.run();
        };
        context.own(values.observe(SkyblockValues.ALPHA, alpha -> {
            if (alpha.orElse(false)) entered.run();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, island -> notice.run()));
        // The first hello can precede activation. Re-enabling the feature is not another join.
        context.on(GameContextChanged.class, change -> {
            if (!change.previous().onHypixel() && values.get(SkyblockValues.ALPHA).orElse(false)) entered.run();
        });
    }
}
