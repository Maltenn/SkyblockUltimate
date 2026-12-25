package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;

/**
 * Carrolyn in Scarleton takes 3,000 of each of eight rare crops for lasting Health and Fortune. Shows how many are
 * there, storage included, and says once when it is enough. What the level guide shows as given needs no count.
 */
@RegisterFeature(id = "items.carrolyn")
public final class Carrolyn implements Feature {
    public static final Setting<Boolean> ALERT = Setting.toggle("items.carrolyn.alert", true);
    static final long NEEDED = 3000;
    // Ids and the amount: NotEnoughUpdates-REPO items/*.json (MIT), the lore SkyHanni's CarrolynHelper reads.
    private static final Set<String> ITEMS = Set.of("EXPIRED_PUMPKIN", "EXPORTABLE_CARROTS", "FINE_FLOUR",
            "HALF_EATEN_MUSHROOM", "POTTED_CACTUS", "PRICKLY_KISS", "SUPREME_CHOCOLATE_BAR", "WARTY");
    /** What was enough already, per profile, so only the last missing one is news. */
    private static final Kept<Map<String, Boolean>> ENOUGH = new Kept<>(HashMap::new);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Supplier<StorageStore> storage;
    /** Remembers per profile which crops she already has. */
    private Tracker given;
    private final Map<String, Long> carried = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        storage = () -> StorageStore.lookUp(context);
        given = context.service(Trackers.class).tracker(context.featureId());
        ENOUGH.open(context);
        carried.clear();
        context.own(context.service(Tooltips.class).add(context.featureId(), this::tooltip));
        context.on(InventorySnapshot.class, this::inventory);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(menu -> menu.items().stream()
                .filter(item -> CarrolynPatterns.TASK.compiled().matcher(item.name()).matches()).findFirst().ifPresent(this::read)));
    }

    private void read(MenuItem task) {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        var done = new TreeSet<String>();
        for (String line : task.lore()) {
            var crop = CarrolynPatterns.CROP.compiled().matcher(line.strip());
            if (!crop.matches() || !crop.group("mark").equals("✔")) continue;
            String id = crop.group("crop").toUpperCase(Locale.ROOT).replaceAll("[ -]", "_");
            if (ITEMS.contains(id)) done.add(id);
        }
        String text = String.join(",", done);
        if (!text.equals(given.label("given").orElse(""))) given.setLabel("given", text);
    }

    private boolean given(String id) {
        return List.of(given.label("given").orElse("").split(",")).contains(id);
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!ITEMS.contains(item.id())) return List.of();
        if (given(item.id())) return List.of(new TooltipLine("Carrolyn has these", TooltipLine.GRAY));
        long count = count(item.id());
        return List.of(count >= NEEDED ? new TooltipLine("Enough for Carrolyn", TooltipLine.GREEN)
                : new TooltipLine(String.format(Locale.US, "Carrolyn: %,d of 3,000", count), TooltipLine.GRAY));
    }

    private long count(String id) {
        long count = carried.getOrDefault(id, 0L) + values.get(SackStock.STOCK).flatMap(stock -> stock.forItem(id))
                .map(SackStock.Entry::amount).orElse(0L);
        for (var page : storage.get().pages()) {
            for (var slot : page.slots()) if (slot.skyblockId().filter(id::equals).isPresent()) count += slot.count();
        }
        return count;
    }

    private void inventory(InventorySnapshot snapshot) {
        var before = carried.isEmpty() ? Map.<String, Long>of() : new HashMap<>(carried);
        carried.clear();
        var names = new HashMap<String, String>();
        for (var item : snapshot.slots().values()) {
            if (!ITEMS.contains(item.id()) || given(item.id())) continue;
            carried.merge(item.id(), (long) item.count(), Long::sum);
            names.put(item.id(), item.name());
        }
        if (names.isEmpty() || carried.equals(before)) return;
        // For a few seconds after a warp nobody knows whose sacks and storage count.
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        var enough = ENOUGH.of(values);
        names.forEach((id, name) -> {
            long count = count(id);
            // What goes into a sack is missing until its message comes, so only a real drop starts it over.
            boolean now = count >= NEEDED || count >= NEEDED / 2 && Boolean.TRUE.equals(enough.get(id));
            Boolean known = enough.put(id, now);
            if (!now || !Boolean.FALSE.equals(known)) return;
            triggers.fire(Id.of("items.carrolyn_enough"), Map.of("item", id));
            if (settings.get(ALERT)) alerts.notice("minecraft:hay_block", "Enough " + name + " for Carrolyn \u00B7 /sbu area carrolyn", 4);
        });
    }
}
