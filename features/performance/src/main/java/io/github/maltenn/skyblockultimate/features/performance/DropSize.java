package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.DropSizes;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "performance.drop_size", enabledByDefault = false)
public final class DropSize implements Feature {
    private static final String PREFIX = "performance.drop_size";
    public static final Setting<Long> COMMON = size("common", 100);
    public static final Setting<Long> UNCOMMON = size("uncommon", 100);
    public static final Setting<Long> RARE = size("rare", 100);
    public static final Setting<Long> EPIC = size("epic", 125);
    public static final Setting<Long> LEGENDARY = size("legendary", 150);
    public static final Setting<Long> MYTHIC = size("mythic", 175);
    public static final Setting<Long> DIVINE = size("divine", 200);
    public static final Setting<Long> SPECIAL = size("special", 150);
    public static final Setting<Long> ULTIMATE = size("ultimate", 150);
    static final List<Setting<Long>> SIZES = List.of(COMMON, UNCOMMON, RARE, EPIC, LEGENDARY,
            MYTHIC, DIVINE, SPECIAL, ULTIMATE);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of(PREFIX + "_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of(PREFIX + "_available", Boolean.class);

    private Settings settings;
    private Values values;
    private DropSizes sizes;
    private DropSizes.Handle handle;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Boolean> available;
    private Map<Rarity, Integer> applied;

    private static Setting<Long> size(String name, int percent) {
        return Setting.wholeNumber(PREFIX + "." + name, percent, DropSizes.MIN, DropSizes.MAX);
    }

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        sizes = context.service(DropSizes.class);
        applied = plan();
        handle = context.own(sizes.show(applied));
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        active.set(!applied.isEmpty());
        publishStatus();
        for (var size : SIZES) context.own(settings.onChange(size, ignored -> refresh()));
        context.scheduler().every(20, this::publishStatus);
    }

    private Map<Rarity, Integer> plan() {
        return DropSizePlan.plan(settings::get);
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
        boolean ready = sizes.available();
        if (values.get(AVAILABLE).orElse(!ready) != ready) available.set(ready);
    }
}
