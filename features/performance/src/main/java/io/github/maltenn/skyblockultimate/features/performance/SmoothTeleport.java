package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.CameraGlides;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import java.util.List;

@RegisterFeature(id = "performance.smooth_teleport", enabledByDefault = false)
public final class SmoothTeleport implements Feature {
    private static final String ID = "performance.smooth_teleport";
    public static final Setting<Long> DURATION = Setting.wholeNumber(ID + ".duration", 80, 40, 200);
    public static final Setting<Boolean> ETHERWARP = Setting.toggle(ID + ".etherwarp", true);
    public static final Setting<Boolean> ASPECT = Setting.toggle(ID + ".aspect", true);
    public static final Setting<Boolean> WITHER = Setting.toggle(ID + ".wither", true);
    public static final Setting<Boolean> OTHER = Setting.toggle(ID + ".other", true);
    static final Setting<Boolean> REDUCE = Setting.toggle("appearance.style.reduce_motion", false);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of(ID + "_available", Boolean.class);
    private CameraGlides.Handle handle;

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var glides = context.service(CameraGlides.class);
        var health = context.own(context.service(Values.class).publish(AVAILABLE));
        health.set(glides.available());
        context.scheduler().every(20, () -> health.set(glides.available()));
        context.own(this::release);
        configure(settings, glides);
        context.own(settings.onChange(REDUCE, ignored -> configure(settings, glides)));
        context.own(settings.onChange(DURATION, ignored -> configure(settings, glides)));
        for (var ability : List.of(ETHERWARP, ASPECT, WITHER, OTHER))
            context.own(settings.onChange(ability, ignored -> configure(settings, glides)));
        context.on(ItemUsed.class, use -> {
            if (handle != null) handle.used(use, wanted(use, settings) ? range(use, settings.get(ETHERWARP)) : 0);
        });
    }

    private void release() {
        if (handle != null) handle.close();
        handle = null;
    }

    private void configure(Settings settings, CameraGlides glides) {
        int millis = settings.get(DURATION).intValue();
        if (settings.get(REDUCE)) release();
        else if (handle == null) handle = glides.request(millis);
        else handle.set(millis);
    }

    /** Etherwarp has its own part in {@link #range}. */
    static boolean wanted(ItemUsed use, Settings settings) {
        return switch (use.item().id()) {
            case "ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID" -> etherwarp(use) || settings.get(ASPECT);
            case "NECRON_BLADE", "ASTRAEA", "HYPERION", "SCYLLA", "VALKYRIE" -> settings.get(WITHER);
            case "ASPECT_OF_THE_LEECH_1", "ASPECT_OF_THE_LEECH_2", "ASPECT_OF_THE_LEECH_3",
                    "SINSEEKER_SCYTHE" -> settings.get(OTHER);
            default -> true;
        };
    }

    private static boolean etherwarp(ItemUsed use) {
        return use.sneaking() && use.item().number("ethermerge").orElse(0).intValue() == 1;
    }

    /** A Necron's Blade teleports only with all three scrolls. Ids: SkyHanni SkyBlockItemModifierUtils.kt; OBSERVED */
    private static boolean witherImpact(ItemUsed use) {
        return use.item().attribute("ability_scroll").orElse(null) instanceof List<?> scrolls
                && (scrolls.contains("ULTIMATE_WITHER_SCROLL") || scrolls.containsAll(
                        List.of("IMPLOSION_SCROLL", "WITHER_SHIELD_SCROLL", "SHADOW_WARP_SCROLL")));
    }

    static int range(ItemUsed use, boolean etherwarp) {
        var item = use.item();
        int tuning = Math.clamp(item.number("tuned_transmission").orElse(0).intValue(), 0, 8);
        return switch (item.id()) {
            case "ASPECT_OF_THE_LEECH_1" -> 3;
            case "ASPECT_OF_THE_LEECH_2" -> 4;
            case "ASPECT_OF_THE_LEECH_3" -> 5;
            case "ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID" ->
                    etherwarp(use)
                            ? (etherwarp ? 57 + tuning : 0) : 8 + tuning;
            case "ETHERWARP_CONDUIT" -> etherwarp ? 57 + tuning : 0;
            case "SINSEEKER_SCYTHE" -> 4 + tuning;
            case "NECRON_BLADE", "ASTRAEA", "HYPERION", "SCYLLA", "VALKYRIE" -> witherImpact(use) ? 10 : 0;
            default -> 0;
        };
    }
}
