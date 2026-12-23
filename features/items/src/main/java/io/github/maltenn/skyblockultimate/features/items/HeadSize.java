package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.HeadSizes;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;

@RegisterFeature(id = "items.head_size", enabledByDefault = false)
public final class HeadSize implements Feature {
    public static final Setting<Long> SIZE = Setting.wholeNumber("items.head_size.size", 115, HeadSizes.MIN, HeadSizes.MAX);
    public static final Setting<Boolean> MENUS = Setting.toggle("items.head_size.menus", true);
    public static final Setting<Boolean> HOTBAR = Setting.toggle("items.head_size.hotbar", true);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("items.head_size_available", Boolean.class);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var sizes = context.service(HeadSizes.class);
        var handle = context.own(sizes.show(percent(settings, MENUS), percent(settings, HOTBAR)));
        Runnable refresh = () -> handle.set(percent(settings, MENUS), percent(settings, HOTBAR));
        context.own(settings.onChange(SIZE, ignored -> refresh.run()));
        context.own(settings.onChange(MENUS, ignored -> refresh.run()));
        context.own(settings.onChange(HOTBAR, ignored -> refresh.run()));
        var values = context.service(Values.class);
        var status = context.own(values.publish(AVAILABLE));
        status.set(sizes.available());
        context.scheduler().every(20, () -> {
            boolean ready = sizes.available();
            if (values.get(AVAILABLE).orElse(!ready) != ready) status.set(ready);
        });
    }

    private static int percent(Settings settings, Setting<Boolean> surface) {
        return settings.get(surface) ? settings.get(SIZE).intValue() : 100;
    }
}
