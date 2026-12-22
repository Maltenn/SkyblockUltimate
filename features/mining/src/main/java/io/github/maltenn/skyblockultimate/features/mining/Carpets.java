package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.BlockLooks;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "mining.carpets", islands = {"mining_3", "dwarven_mines"}, enabledByDefault = false)
public final class Carpets implements Feature {
    private static final String PREFIX = "mining.carpets.";
    public static final Setting<String> COLOR = Setting.choice(PREFIX + "color", "red",
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    public static final Setting<Boolean> GRAY = Setting.toggle(PREFIX + "gray", true);
    public static final Setting<Boolean> LIGHT_BLUE = Setting.toggle(PREFIX + "light_blue", true);
    public static final Setting<Boolean> LIGHT_GRAY = Setting.toggle(PREFIX + "light_gray", true);

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("mining.carpets_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("mining.carpets_available", Boolean.class);

    private Settings settings;
    private Values values;
    private BlockLooks.Handle handle;
    private ValuePublisher<Boolean> active;
    private Map<String, String> plan;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        var looks = context.service(BlockLooks.class);
        plan = rules();
        handle = context.own(looks.show(plan));
        active = context.own(values.publish(ACTIVE));
        active.set(!plan.isEmpty());
        var available = context.own(values.publish(AVAILABLE));
        available.set(looks.available());
        context.scheduler().every(20, () -> {
            boolean working = looks.available();
            if (values.get(AVAILABLE).orElse(!working) != working) available.set(working);
        });
        for (Setting<?> setting : List.of(COLOR, GRAY, LIGHT_BLUE, LIGHT_GRAY)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
    }

    private Map<String, String> rules() {
        return CarpetPlan.looks(values.get(SkyblockValues.ISLAND).orElse(""), settings.get(COLOR),
                settings.get(GRAY), settings.get(LIGHT_BLUE), settings.get(LIGHT_GRAY));
    }

    private void refresh() {
        var next = rules();
        if (plan.equals(next)) return;
        handle.set(next);
        if (plan.isEmpty() != next.isEmpty()) active.set(!next.isEmpty());
        plan = next;
    }
}
