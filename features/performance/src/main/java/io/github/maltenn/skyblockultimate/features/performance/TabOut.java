package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.GameWindow;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;

/** Leaving the game for another window does not slow the PC down. */
@RegisterFeature(id = "performance.tab_out", where = RegisterFeature.Where.ALWAYS)
public final class TabOut implements Feature {
    private static final String ID = "performance.tab_out";
    public static final Setting<Boolean> BORDERLESS = Setting.toggle(ID + ".borderless", true);
    public static final Setting<Long> FPS = Setting.wholeNumber(ID + ".fps", 30, 10, 240);

    private Subscription limit = () -> {};
    private Subscription borderless = () -> {};

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var window = context.service(GameWindow.class);
        limit = window.limitUnfocused(settings.get(FPS).intValue());
        borderless(settings, window, settings.get(BORDERLESS));
        context.own(settings.onChange(FPS, fps -> {
            limit.close();
            limit = window.limitUnfocused(fps.intValue());
        }));
        context.own(settings.onChange(BORDERLESS, on -> borderless(settings, window, on)));
        context.own(() -> {
            limit.close();
            borderless.close();
        });
    }

    private void borderless(Settings settings, GameWindow window, boolean on) {
        borderless.close();
        borderless = on ? window.borderless(() -> settings.set(BORDERLESS, false)) : () -> {};
    }
}
