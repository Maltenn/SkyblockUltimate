package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

/** The fish Coral still wants, beside her Fish Family menu. Only a click on a row sends anything. */
@RegisterFeature(id = "items.coral_fish", islands = {"foraging_2", "galatea"})
public final class CoralFish implements Feature {
    public static final Setting<Long> ROWS = Setting.wholeNumber("items.coral_fish.rows", 8, 3, 31);

    /** All only while the menu is open. */
    public static final ValueKey<Long> MISSING = ValueKey.of("coral.missing", Long.class);
    /** Known lowest BINs of the fish the player has nowhere; absent without any. */
    public static final ValueKey<Long> COST = ValueKey.of("coral.cost", Long.class);
    public static final ValueKey<String> CHEAPEST = ValueKey.of("coral.cheapest", String.class);
    public static final ValueKey<Long> CHEAPEST_PRICE = ValueKey.of("coral.cheapest_price", Long.class);

    private Values values;
    private Settings settings;
    private Prices prices;
    private InventoryQuery inventory;
    private MenuPanels panels;
    private ValuePublisher<Long> missing;
    private ValuePublisher<Long> cost;
    private ValuePublisher<String> cheapest;
    private ValuePublisher<Long> cheapestPrice;
    private Menu menu;
    private CoralFishReading reading;
    private CoralFishPanel panel = CoralFishPanel.NONE;
    private Map<String, List<String>> ids = Map.of();
    private long catalog = -1;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        inventory = context.service(InventoryQuery.class);
        panels = context.service(MenuPanels.class);
        missing = context.own(values.publish(MISSING));
        cost = context.own(values.publish(COST));
        cheapest = context.own(values.publish(CHEAPEST));
        cheapestPrice = context.own(values.publish(CHEAPEST_PRICE));
        context.own(panels.add(context.featureId(), contents -> menu != null && menu.equals(contents.menu().orElse(null))
                ? panel.card() : Element.EMPTY, element -> Optional.ofNullable(panel.parts().get(element))));
        context.on(MenuChanged.class, event -> read(event.menu().orElse(null)));
        context.on(InventorySnapshot.class, ignored -> refresh());
        context.on(PricesUpdated.class, ignored -> refresh());
        context.own(values.observe(StorageStock.STOCK, ignored -> refresh()));
        context.own(values.observe(IslandChestStock.STOCK, ignored -> refresh()));
        context.own(settings.onChange(ROWS, ignored -> refresh()));
        // The item list loads without an event.
        context.scheduler().every(20, () -> {
            if (reading != null && catalog != prices.catalogVersion()) refresh();
        });
        read(context.service(SkyblockState.class).menu().orElse(null));
    }

    private void read(Menu next) {
        var before = reading;
        reading = next == null ? null : CoralFishReading.read(next).orElse(null);
        menu = reading == null ? null : next;
        if (reading != null) {
            if (reading.equals(before)) panels.refresh();
            else refresh();
        } else if (before != null) {
            panel = CoralFishPanel.NONE;
            missing.clear();
            cost.clear();
            cheapest.clear();
            cheapestPrice.clear();
            panels.refresh();
        }
    }

    private void refresh() {
        if (reading == null) return;
        if (catalog != prices.catalogVersion()) {
            catalog = prices.catalogVersion();
            ids = ids(prices.itemNames());
        }
        var owned = new CoralFishPlan.Owned();
        inventory.contains(item -> {
            owned.add(item.id(), item.name(), "Inventory");
            return false; // visit every slot once
        });
        values.get(StorageStock.STOCK).ifPresent(owned::add);
        values.get(IslandChestStock.STOCK).ifPresent(owned::add);
        var plan = CoralFishPlan.of(reading, owned, ids, prices);
        panel = CoralFishPanel.build(plan, settings.get(ROWS).intValue());
        missing.set((long) plan.missing());
        if (plan.cost() > 0) cost.set(Math.round(plan.cost()));
        else cost.clear();
        plan.cheapest().ifPresentOrElse(row -> {
            cheapest.set(row.fish().name());
            cheapestPrice.set(Math.round(row.price()));
        }, () -> {
            cheapest.clear();
            cheapestPrice.clear();
        });
        panels.refresh();
    }

    private static Map<String, List<String>> ids(Map<String, String> names) {
        var ids = new HashMap<String, List<String>>();
        names.forEach((id, name) -> {
            if (!id.contains("_THE_FISH")) return;
            ids.computeIfAbsent(name.replaceAll("§.", "").strip().toLowerCase(Locale.ROOT), key -> new ArrayList<>()).add(id);
        });
        ids.values().forEach(Collections::sort);
        return ids;
    }
}
