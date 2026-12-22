package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryParts;
import io.github.maltenn.skyblockultimate.api.item.InventoryParts.Part;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Set;

@RegisterFeature(id = "items.inventory_tidy", enabledByDefault = false)
public final class InventoryTidy implements Feature {
    private static final String PREFIX = "items.inventory_tidy";
    public static final Setting<Boolean> RECIPE_BOOK = Setting.toggle(PREFIX + ".recipe_book", true);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of(PREFIX + "_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of(PREFIX + "_available", Boolean.class);

    private boolean hiding;
    private boolean ready;

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var parts = context.service(InventoryParts.class);
        var values = context.service(Values.class);
        hiding = settings.get(RECIPE_BOOK);
        var handle = context.own(parts.hide(plan()));
        var active = context.own(values.publish(ACTIVE));
        active.set(hiding);
        context.own(settings.onChange(RECIPE_BOOK, hide -> {
            if (hide == hiding) return;
            hiding = hide;
            handle.set(plan());
            active.set(hiding);
        }));

        var available = context.own(values.publish(AVAILABLE));
        ready = parts.available(Part.RECIPE_BOOK);
        available.set(ready);
        context.scheduler().every(20, () -> {
            boolean next = parts.available(Part.RECIPE_BOOK);
            if (next == ready) return;
            ready = next;
            available.set(ready);
        });
    }

    private Set<Part> plan() {
        return hiding ? Set.of(Part.RECIPE_BOOK) : Set.of();
    }
}
