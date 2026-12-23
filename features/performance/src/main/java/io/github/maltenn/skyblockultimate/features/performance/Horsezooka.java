package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Optional;
import java.util.Set;

/** Clears nearby loose horses from view while aiming the Horsezooka. The rule is open only while it is held. */
@RegisterFeature(id = "performance.horsezooka", islands = {"rift", "the_rift"}, enabledByDefault = false)
public final class Horsezooka implements Feature {
    public static final Setting<Long> DISTANCE = Setting.wholeNumber("performance.horsezooka.distance", 16, 4, 48);
    // OBSERVED: SkyHanni RiftHorsezookaHider.kt (item id and the plain horse as its animal).
    private static final String ITEM = "HORSEZOOKA";
    private static final Set<String> HORSES = Set.of("minecraft:horse");

    private Settings settings;
    private RenderLimits limits;
    private Subscription handle;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        limits = context.service(RenderLimits.class);
        var values = context.service(Values.class);
        context.own((Subscription) this::show);
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::hold));
        context.own(settings.onChange(DISTANCE, ignored -> {
            show();
            hold(values.get(SkyblockValues.HELD_ITEM));
        }));
        hold(values.get(SkyblockValues.HELD_ITEM));
    }

    private void hold(Optional<SkyblockItem> item) {
        if (item.filter(held -> ITEM.equals(held.id())).isEmpty()) {
            show();
        } else if (handle == null) {
            handle = limits.hideUnridden(new RenderLimits.Unridden(HORSES, settings.get(DISTANCE)));
        }
    }

    private void show() {
        if (handle == null) return;
        handle.close();
        handle = null;
    }
}
