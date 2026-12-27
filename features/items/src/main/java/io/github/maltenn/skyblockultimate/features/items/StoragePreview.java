package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.time.InstantSource;

/** What a storage page holds, over its icon. */
@RegisterFeature(id = "items.storage_preview")
public final class StoragePreview implements Feature {
    private static final String ID = "items.storage_preview";
    public static final Setting<Boolean> REQUIRE_SHIFT = Setting.toggle(ID + ".require_shift", false);
    public static final Setting<Boolean> VALUE = Setting.toggle(ID + ".value", true);
    public static final Setting<Long> STALE_HOURS = Setting.wholeNumber(ID + ".stale_hours", 24, 1, 720);
    public static final ValueKey<Long> KNOWN = ValueKey.of("items.storage_pages_known", Long.class);
    public static final ValueKey<Long> FREE = ValueKey.of("items.storage_free_slots", Long.class);
    public static final ValueKey<Double> BASE = ValueKey.of("items.storage_base_value", Double.class);

    private Settings settings;
    private MenuPanels panels;
    private Id owner;
    private Subscription hover;
    private Prices prices;
    private InstantSource clock;
    private StorageStore store;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        panels = context.service(MenuPanels.class);
        owner = context.featureId();
        hover = panels.addHover(owner, this::hover);
        context.own(() -> hover.close());
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        StorageReading.READING.join(context);
        context.on(PricesUpdated.class, event -> rehover());
        store = StorageStore.open(context, this::changed);
    }

    private void rehover() {
        hover.close();
        hover = panels.addHover(owner, this::hover);
    }

    private void changed() {
        // Identical overview icons can otherwise replay the old profile's card for a second.
        if (store != null && !store.ready()) rehover();
    }

    private Element hover(Menu menu, MenuItem item, boolean shift) {
        if ((!shift && settings.get(REQUIRE_SHIFT)) || StorageLayout.noPage(item)
                || !StorageLayout.overview(menu.title())) return Element.EMPTY;
        return StorageLayout.pageAt(item.slot()).map(id -> StorageCard.build(id,
                item.skyblockId().orElse("minecraft:ender_chest"), store.get(id), clock.millis(),
                settings.get(STALE_HOURS), settings.get(VALUE), prices::worthOf, prices.valuation() == Valuation.NPC)).orElse(Element.EMPTY);
    }
}
