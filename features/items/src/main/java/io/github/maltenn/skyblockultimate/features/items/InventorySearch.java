package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;

/**
 * The search box above every menu: slots that do not match fade out. Words match the name, lore,
 * SkyBlock id and reforge; {@code -word} excludes; {@code >1m} or {@code <500k} filters by value.
 * The query stays while moving between menus (pages of a backpack, storage, the Auction House)
 * and clears after {@link #KEEP_SECONDS} without a menu open. The box itself is drawn by the
 * platform while this feature is on, so the feature holds only its switch and settings.
 */
@RegisterFeature(id = "items.search")
public final class InventorySearch implements Feature {
    public static final Setting<Long> KEEP_SECONDS = Setting.wholeNumber("items.search.keep_seconds", 10, 0, 300);

    @Override
    public void activate(FeatureContext context) {
        // Nothing to start: the platform shows the box while this feature is active.
    }
}
