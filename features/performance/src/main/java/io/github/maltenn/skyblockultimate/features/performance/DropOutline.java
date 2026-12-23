package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.render.DropOutlines;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.EnumMap;

@RegisterFeature(id = "performance.drop_outline", enabledByDefault = false)
public final class DropOutline implements Feature {
    private static final String PREFIX = "performance.drop_outline.";
    public static final Setting<String> MIN_RARITY = Setting.choice(PREFIX + "min_rarity", "rare",
            "common", "uncommon", "rare", "epic", "legendary", "mythic", "divine", "special",
            "very_special", "ultimate", "admin");
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 24, 8, 48);
    public static final Setting<Long> MAX_ITEMS = Setting.wholeNumber(PREFIX + "max_items", 40, 1, 64);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var handle = context.own(context.service(DropOutlines.class).show(plan(settings)));
        context.own(settings.onChange(MIN_RARITY, ignored -> handle.set(plan(settings))));
        context.own(settings.onChange(RANGE, ignored -> handle.set(plan(settings))));
        context.own(settings.onChange(MAX_ITEMS, ignored -> handle.set(plan(settings))));
    }

    private static DropOutlines.Rules plan(Settings settings) {
        var min = Rarity.parse(settings.get(MIN_RARITY)).orElse(Rarity.RARE);
        var colors = new EnumMap<Rarity, Integer>(Rarity.class);
        for (var rarity : Rarity.values()) {
            if (rarity.compareTo(min) >= 0) colors.put(rarity, rarity.rgb());
        }
        return new DropOutlines.Rules(colors, settings.get(RANGE).intValue(), settings.get(MAX_ITEMS).intValue());
    }
}
