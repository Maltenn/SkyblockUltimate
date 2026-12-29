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
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@RegisterFeature(id = "items.inventory_tidy", enabledByDefault = false)
public final class InventoryTidy implements Feature {
    private static final String PREFIX = "items.inventory_tidy";
    public static final Setting<Boolean> RECIPE_BOOK = Setting.toggle(PREFIX + ".recipe_book", true);
    /** Off: some players craft there. Shown all the same while something lies in it (platform). */
    public static final Setting<Boolean> CRAFTING_GRID = Setting.toggle(PREFIX + ".crafting_grid", false);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of(PREFIX + "_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of(PREFIX + "_available", Boolean.class);

    private Set<Part> hiding = Set.of();
    private boolean ready;

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var parts = context.service(InventoryParts.class);
        var values = context.service(Values.class);
        hiding = plan(settings);
        var handle = context.own(parts.hide(hiding));
        var active = context.own(values.publish(ACTIVE));
        active.set(!hiding.isEmpty());
        var available = context.own(values.publish(AVAILABLE));
        ready = working(parts);
        available.set(ready);
        Runnable check = () -> {
            boolean next = working(parts);
            if (next == ready) return;
            ready = next;
            available.set(ready);
        };
        for (var part : List.of(RECIPE_BOOK, CRAFTING_GRID)) context.own(settings.onChange(part, on -> {
            var next = plan(settings);
            if (next.equals(hiding)) return;
            hiding = next;
            handle.set(hiding);
            active.set(!hiding.isEmpty());
            check.run();
        }));
        context.scheduler().every(20, check);
    }

    private static Set<Part> plan(Settings settings) {
        var parts = EnumSet.noneOf(Part.class);
        if (settings.get(RECIPE_BOOK)) parts.add(Part.RECIPE_BOOK);
        if (settings.get(CRAFTING_GRID)) parts.add(Part.CRAFTING_GRID);
        return Set.copyOf(parts);
    }

    /** With nothing chosen it tells whether the book could be hidden. */
    private boolean working(InventoryParts parts) {
        return hiding.isEmpty() ? parts.available(Part.RECIPE_BOOK) : hiding.stream().allMatch(parts::available);
    }
}
