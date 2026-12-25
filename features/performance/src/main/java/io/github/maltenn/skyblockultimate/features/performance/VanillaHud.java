package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.HudFixes;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;

@RegisterFeature(id = "performance.hud_fixes", where = RegisterFeature.Where.ALWAYS, enabledByDefault = false)
public final class VanillaHud implements Feature {
    private static final String ID = "performance.hud_fixes";
    public static final Setting<Boolean> CENTER = Setting.toggle(ID + ".center", true);
    public static final Setting<Boolean> BACK = Setting.toggle(ID + ".back", false);
    public static final Setting<Boolean> FRONT = Setting.toggle(ID + ".front", false).more();
    public static final Setting<Boolean> STEADY = Setting.toggle(ID + ".steady", true);
    public static final Setting<Boolean> COMPACT = Setting.toggle(ID + ".compact", true);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of(ID + "_available", Boolean.class);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var fixes = context.service(HudFixes.class);
        var handle = context.own(fixes.show(view(settings)));
        for (Setting<?> key : List.of(CENTER, BACK, FRONT, STEADY, COMPACT)) {
            context.own(settings.onChange(key, ignored -> handle.set(view(settings))));
        }
        var status = context.own(context.service(Values.class).publish(AVAILABLE));
        status.set(fixes.available());
        context.scheduler().every(20, () -> status.set(fixes.available()));
    }

    private static HudFixes.View view(Settings settings) {
        return new HudFixes.View(settings.get(CENTER), settings.get(BACK),
                settings.get(STEADY), settings.get(COMPACT), settings.get(FRONT));
    }
}
