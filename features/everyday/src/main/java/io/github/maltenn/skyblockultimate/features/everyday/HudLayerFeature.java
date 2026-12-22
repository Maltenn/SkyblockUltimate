package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.HudLayer;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Map;

/** Selects the held HUD layout and exposes changes to rules. */
@RegisterFeature(id = "everyday.hud_layer", where = RegisterFeature.Where.ALWAYS, enabledByDefault = true)
public final class HudLayerFeature implements Feature {
    private static final String ID = "everyday.hud_layer";
    private static final Id TRIGGER = Id.of(ID);
    public static final Setting<String> KEY = Setting.choice(ID + ".key", "hold", "hold", "toggle");
    public static final Setting<String> MODE = Setting.choice(ID + ".mode", "add", "add", "replace");
    public static final ValueKey<Boolean> SHOWN = ValueKey.of(ID + "_shown", Boolean.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of(ID + "_available", Boolean.class);

    private HudLayer layer;
    private Settings settings;
    private Triggers triggers;
    private ValuePublisher<Boolean> shown;
    private ValuePublisher<Boolean> available;
    private boolean baseline;
    private boolean lastShown;
    private boolean lastAvailable;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        layer = context.service(HudLayer.class);
        var handle = context.own(layer.apply(config()));
        context.own(settings.onChange(KEY, ignored -> handle.set(config())));
        context.own(settings.onChange(MODE, ignored -> handle.set(config())));
        Values values = context.service(Values.class);
        shown = context.own(values.publish(SHOWN));
        available = context.own(values.publish(AVAILABLE));
        baseline = true;
        context.scheduler().every(1, this::publish);
    }

    private HudLayer.Config config() {
        return new HudLayer.Config(settings.get(KEY), settings.get(MODE).equals("replace"));
    }

    private void publish() {
        boolean visible = layer.shown();
        boolean registered = layer.available();
        if (baseline || registered != lastAvailable) {
            lastAvailable = registered;
            available.set(registered);
        }
        if (baseline || visible != lastShown) {
            lastShown = visible;
            shown.set(visible);
            if (!baseline) triggers.fire(TRIGGER, Map.of("shown", visible));
        }
        baseline = false;
    }
}
