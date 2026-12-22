package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.CameraViews;
import io.github.maltenn.skyblockultimate.api.render.CameraViews.View;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;

@RegisterFeature(id = "everyday.camera_views", enabledByDefault = false)
public final class CameraViewSkip implements Feature {
    public static final Setting<String> SKIP = Setting.choice("everyday.camera_views.skip", "front", "front", "back");
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("everyday.camera_views_available", Boolean.class);

    private View applied;
    private boolean available;

    @Override
    public void activate(FeatureContext context) {
        var views = context.service(CameraViews.class);
        var settings = context.service(Settings.class);
        applied = view(settings.get(SKIP));
        var handle = context.own(views.skip(applied));
        context.own(settings.onChange(SKIP, choice -> {
            View next = view(choice);
            if (next != applied) {
                handle.set(next);
                applied = next;
            }
        }));

        var health = context.own(context.service(Values.class).publish(AVAILABLE));
        available = views.available();
        health.set(available);
        context.scheduler().every(20, () -> {
            boolean current = views.available();
            if (current != available) {
                available = current;
                health.set(current);
            }
        });
    }

    private static View view(String choice) {
        return "back".equals(choice) ? View.BACK : View.FRONT;
    }
}
