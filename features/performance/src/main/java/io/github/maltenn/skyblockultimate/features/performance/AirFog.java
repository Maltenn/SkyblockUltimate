package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Set;

/** Moves the haze in the air farther away on chosen open islands. Every other fog stays as the game draws it. */
@RegisterFeature(id = "performance.air_fog", enabledByDefault = false)
public final class AirFog implements Feature {
    private static final String PREFIX = "performance.air_fog.";
    public static final Setting<String> ISLANDS = Setting.text(PREFIX + "islands", "crimson_isle");
    public static final Setting<Long> DISTANCE = Setting.wholeNumber(PREFIX + "distance", 256, 96, 512);

    /** Open islands only. Fog in a dungeon or in Kuudra's Hollow can be part of the fight. */
    private static final Set<String> OPEN = Set.of(
            "private_island", "hub", "garden", "farming_islands", "the_park", "galatea", "torrhus_canyon",
            "gold_mine", "deep_caverns", "dwarven_mines", "crystal_hollows", "glacite_mineshafts",
            "spiders_den", "the_end", "crimson_isle", "backwater_bayou", "dungeon_hub", "jerrys_workshop",
            "the_rift", "safari", "lotus_atoll");

    private Settings settings;
    private Values values;
    private RenderLimits render;
    private Subscription rule;
    private int applied;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        render = context.service(RenderLimits.class);
        rule = null;
        applied = 0;
        context.own((Subscription) () -> set(0));
        context.own(settings.onChange(ISLANDS, ignored -> refresh()));
        context.own(settings.onChange(DISTANCE, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        refresh();
    }

    private void refresh() {
        String id = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        set(OPEN.contains(id) && listed(id) ? settings.get(DISTANCE).intValue() : 0);
    }

    private boolean listed(String island) {
        for (String entry : settings.get(ISLANDS).split(",")) {
            String id = Islands.id(entry);
            if (id.equals("all") || id.equals(island)) return true;
        }
        return false;
    }

    private void set(int blocks) {
        if (blocks == applied) return;
        if (rule != null) rule.close();
        rule = blocks == 0 ? null : render.clearAir(blocks);
        applied = blocks;
    }
}
