package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.JunkBookRules.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Instant;
import java.util.*;

/** Marks enchanted books using item data, player lists and Bazaar prices. Display only. Idea from Feesh. */
@RegisterFeature(id = "fishing.junk_books")
public final class JunkBooks implements Feature {
    private static final String PREFIX = "fishing.junk_books.";
    public static final Setting<String> NAMES = Setting.text(PREFIX + "names", "Corruption I").main();
    public static final Setting<String> KEEP = Setting.text(PREFIX + "keep", "");
    public static final Setting<Long> MAX_VALUE = Setting.wholeNumber(PREFIX + "max_value", 1000, 0, 100_000_000).main();
    public static final Setting<Boolean> MENUS = Setting.toggle(PREFIX + "menus", true);
    public static final Setting<Boolean> INVENTORY = Setting.toggle(PREFIX + "inventory", true);
    public static final Setting<Boolean> HOTBAR = Setting.toggle(PREFIX + "hotbar", false).more();
    public static final Setting<Boolean> LEVEL = Setting.toggle(PREFIX + "level", true).more();
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final ValueKey<Long> COUNT = ValueKey.of("fishing.junk_books", Long.class);
    public static final ValueKey<Long> VALUE = ValueKey.of("fishing.junk_books_value", Long.class);
    private static final Id ADDED = Id.of("fishing.junk_book_added");
    private static final int TINT = 0x60F7768E;

    private Settings settings;
    private Prices prices;
    private Triggers triggers;
    private ValuePublisher<Long> count;
    private ValuePublisher<Long> value;
    private List<Entry> junk;
    private List<Entry> keep;
    private Set<String> locked;
    private SkyblockItem last;
    private Optional<Verdict> cached;
    private Subscription menu;
    private Optional<Instant> bazaar;
    private Optional<Instant> bin;
    private InventorySnapshot previous;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        count = context.own(values.publish(COUNT));
        value = context.own(values.publish(VALUE));
        previous = null;
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            previous = null;
            count.clear();
            value.clear();
            refresh(context);
        }));
        context.on(InventorySnapshot.class, this::inventory);
        var slots = context.service(SlotOverlays.class);
        context.own(slots.addPlayerSlots(context.featureId(), (slot, item, surface) -> {
            boolean show = surface == SlotSurface.INVENTORY && settings.get(INVENTORY)
                    || surface == SlotSurface.HOTBAR && settings.get(HOTBAR);
            return show ? item.flatMap(this::decoration) : Optional.empty();
        }));
        context.own(context.service(Tooltips.class).add(context.featureId(), this::tooltip));
        context.own((Subscription) this::detach);
        refresh(context);
        for (Setting<?> setting : List.of(NAMES, KEEP, MAX_VALUE, MENUS, INVENTORY, HOTBAR, LEVEL, TOOLTIP, ItemLocks.LOCKED)) {
            context.own(settings.onChange(setting, ignored -> refresh(context)));
        }
        context.scheduler().every(20, () -> {
            if (!prices.bazaarUpdated().equals(bazaar) || !prices.lowestBinUpdated().equals(bin)) refresh(context);
        });
    }

    private void detach() {
        if (menu != null) menu.close();
        menu = null;
    }

    private void refresh(FeatureContext context) {
        junk = parse(settings.get(NAMES));
        keep = parse(settings.get(KEEP));
        locked = ItemLocks.parse(settings.get(ItemLocks.LOCKED));
        last = null;
        bazaar = prices.bazaarUpdated();
        bin = prices.lowestBinUpdated();
        // Reattach to evict both marked and unmarked items from the menu registry.
        detach();
        if (settings.get(MENUS)) {
            menu = context.service(SlotOverlays.class).addFirst(context.featureId(), (item, screen) -> decoration(item));
        }
        if (previous != null) publish(scan(previous));
    }

    private Optional<Verdict> read(SkyblockItem item) {
        if (!item.id().equals("ENCHANTED_BOOK") || locked.contains(ItemLocks.key(item))) return Optional.empty();
        if (last != item) {
            cached = judge(item, junk, keep, settings.get(MAX_VALUE), prices::valueOf);
            last = item;
        }
        return cached;
    }

    private Optional<SlotDecoration> decoration(SkyblockItem item) {
        return read(item).map(v -> {
            if (!settings.get(LEVEL) || v.books().size() != 1) return SlotDecoration.highlight(TINT);
            return new SlotDecoration(Optional.of(roman(v.books().getFirst().level())), TooltipLine.AQUA, OptionalInt.of(TINT));
        });
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!settings.get(TOOLTIP)) return List.of();
        return read(item).map(v -> {
            String reason = v.reason() == Reason.LISTED ? "in your list" : "";
            if (v.each().isPresent()) {
                if (!reason.isEmpty()) reason += " · ";
                reason += coins(v.each().getAsDouble()) + " each";
            }
            if (v.reason() == Reason.CHEAP) reason += " (under " + coins(settings.get(MAX_VALUE)) + ")";
            if (v.books().size() > 1) reason += " · " + v.books().size() + " enchants";
            return List.of(new TooltipLine("Junk · " + reason, TooltipLine.RED));
        }).orElse(List.of());
    }

    private record Totals(long size, double coins, boolean priced, Map<Verdict, Long> stacks) {}

    private Totals scan(InventorySnapshot snapshot) {
        Map<Verdict, Long> stacks = new LinkedHashMap<>();
        long size = 0;
        double coins = 0;
        boolean priced = false;
        for (int i = 0; i < 36; i++) {
            var item = snapshot.slots().get(i);
            if (item == null) continue;
            var verdict = read(item);
            if (verdict.isEmpty()) continue;
            var v = verdict.get();
            stacks.merge(v, (long) item.count(), Long::sum);
            size += item.count();
            if (v.each().isPresent()) {
                coins += v.each().getAsDouble() * item.count();
                priced = true;
            }
        }
        return new Totals(size, coins, priced, stacks);
    }

    private void publish(Totals totals) {
        count.set(totals.size);
        if (totals.priced) value.set(Math.round(totals.coins));
        else value.clear();
    }

    private void inventory(InventorySnapshot snapshot) {
        // Evaluate both inventories under today's prices and settings so reclassification isn't a drop.
        last = null;
        var before = previous == null ? null : scan(previous);
        var now = scan(snapshot);
        previous = snapshot;
        publish(now);
        if (before == null || now.size <= before.size) return;
        long added = now.size - before.size;
        long remaining = added;
        double coins = 0;
        boolean priced = true;
        Map<String, Object> fields = new HashMap<>();
        fields.put("count", added);
        for (var stack : now.stacks.entrySet()) {
            var v = stack.getKey();
            long increase = stack.getValue() - before.stacks.getOrDefault(v, 0L);
            if (increase <= 0) continue;
            fields.putIfAbsent("name", v.books().getFirst().name());
            long copies = Math.min(remaining, increase);
            if (v.each().isEmpty()) priced = false;
            else coins += copies * v.each().getAsDouble();
            remaining -= copies;
            if (remaining == 0) break;
        }
        if (priced) fields.put("coins", Math.round(coins));
        triggers.fire(ADDED, fields);
    }
}
