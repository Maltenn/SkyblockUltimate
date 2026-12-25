package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.ShulkerLooks;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Map;

@RegisterFeature(id = "foraging.shulker_colors", enabledByDefault = false,
        islands = {"foraging_2", "galatea", "foraging_3", "torrhus_canyon"})
public final class ShulkerColors implements Feature {
    private static final String PREFIX = "foraging.shulker_colors";
    public static final Setting<String> HIDEONLEAF = dye("hideonleaf", "magenta");
    public static final Setting<String> HIDEONSUN = dye("hideonsun", "magenta");
    public static final Setting<String> OTHERS = dye("others", "off");
    static final ValueKey<Boolean> ACTIVE = ValueKey.of(PREFIX + "_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of(PREFIX + "_available", Boolean.class);

    private Settings settings;
    private Values values;
    private ShulkerLooks looks;
    private ShulkerLooks.Handle handle;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Boolean> available;
    private Map<String, String> applied;

    private static Setting<String> dye(String name, String standard) {
        var choices = new ArrayList<>(ShulkerLooks.DYES);
        choices.addFirst("off");
        return Setting.choice(PREFIX + "." + name, standard, choices.toArray(String[]::new));
    }

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        looks = context.service(ShulkerLooks.class);
        applied = plan();
        handle = context.own(looks.show(applied));
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        active.set(!applied.isEmpty());
        publishStatus();
        context.own(settings.onChange(HIDEONLEAF, ignored -> refresh()));
        context.own(settings.onChange(HIDEONSUN, ignored -> refresh()));
        context.own(settings.onChange(OTHERS, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.scheduler().every(20, this::publishStatus);
    }

    private Map<String, String> plan() {
        return ShulkerColorPlan.plan(values.get(SkyblockValues.ISLAND).orElse(""),
                settings.get(HIDEONLEAF), settings.get(HIDEONSUN), settings.get(OTHERS));
    }

    private void refresh() {
        var next = plan();
        if (applied.equals(next)) return;
        handle.set(next);
        boolean changed = applied.isEmpty() != next.isEmpty();
        applied = next;
        if (changed) active.set(!next.isEmpty());
    }

    private void publishStatus() {
        boolean ready = looks.available();
        if (values.get(AVAILABLE).orElse(!ready) != ready) available.set(ready);
    }
}
