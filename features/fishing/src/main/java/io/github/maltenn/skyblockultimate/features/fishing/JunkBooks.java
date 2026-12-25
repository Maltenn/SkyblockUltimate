package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.JunkBookRules.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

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
    public static final Setting<Boolean> FISHING = Setting.toggle(PREFIX + "while_fishing", false);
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
    private long maxValue;
    private final StackMemo<Reading> readings = new StackMemo<>(Reading::new);
    /** Goes up when prices may have moved. A reading from an earlier round is priced again. */
    private int round;
    private Pattern wording;
    private Subscription menu;
    private Optional<Instant> bazaar;
    private Optional<Instant> bin;
    private InventorySnapshot previous;
    private RecentFishing fishing;
    /** Marks and hints are on: always, or only within five minutes of the last cast. */
    private boolean marking;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        count = context.own(values.publish(COUNT));
        value = context.own(values.publish(VALUE));
        previous = null;
        fishing = null;
        fishing = new RecentFishing(context, () -> cast(context), () -> cast(context));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            previous = null;
            count.clear();
            value.clear();
            refresh(context);
        }));
        context.on(InventorySnapshot.class, this::inventory);
        context.on(PricesUpdated.class, ignored -> round++);
        var slots = context.service(SlotOverlays.class);
        context.own(slots.addPlayerSlots(context.featureId(), (slot, item, surface) -> {
            boolean show = surface == SlotSurface.INVENTORY && settings.get(INVENTORY)
                    || surface == SlotSurface.HOTBAR && settings.get(HOTBAR);
            return show && marking && item.isPresent() ? decoration(item.get()) : Optional.empty();
        }));
        context.own(context.service(Tooltips.class).add(context.featureId(), this::tooltip));
        context.own((Subscription) this::detach);
        refresh(context);
        for (Setting<?> setting : List.of(NAMES, KEEP, MAX_VALUE, MENUS, INVENTORY, HOTBAR, LEVEL, TOOLTIP, FISHING, ItemLocks.LOCKED)) {
            context.own(settings.onChange(setting, ignored -> refresh(context)));
        }
        context.scheduler().every(20, () -> {
            cast(context);
            if (!prices.bazaarUpdated().equals(bazaar) || !prices.lowestBinUpdated().equals(bin)) refresh(context);
        });
    }

    private boolean wanted() {
        return !settings.get(FISHING) || fishing.active();
    }

    private void cast(FeatureContext context) {
        if (fishing != null && marking != wanted()) refresh(context);
    }

    private void detach() {
        if (menu != null) menu.close();
        menu = null;
    }

    private void refresh(FeatureContext context) {
        junk = parse(settings.get(NAMES));
        keep = parse(settings.get(KEEP));
        locked = ItemLocks.parse(settings.get(ItemLocks.LOCKED));
        maxValue = settings.get(MAX_VALUE);
        readings.clear();
        bazaar = prices.bazaarUpdated();
        bin = prices.lowestBinUpdated();
        marking = wanted();
        // Reattach to evict both marked and unmarked items from the menu registry.
        detach();
        if (settings.get(MENUS) && marking) {
            menu = context.service(SlotOverlays.class).addFirst(context.featureId(), (item, screen) -> decoration(item));
        }
        if (previous != null) publish(scan(previous));
    }

    /** A book stack under the current settings. Enchantments and lists are read once, prices once a round. */
    private final class Reading {
        private final Sorted sorted;
        private int pricedIn;
        private Optional<Verdict> verdict = Optional.empty();
        private Optional<SlotDecoration> mark = Optional.empty();
        private List<TooltipLine> tip;

        Reading(SkyblockItem item) {
            sorted = locked.contains(ItemLocks.key(item)) ? Sorted.NEVER : sort(item, junk, keep, maxValue);
            pricedIn = round - 1;
        }

        void price() {
            if (pricedIn == round) return;
            pricedIn = round;
            var next = judge(sorted, maxValue, prices::valueOf);
            if (next.equals(verdict)) return;
            verdict = next;
            mark = next.map(JunkBooks.this::mark);
            tip = null;
        }
    }

    /** Null for anything but an enchanted book. */
    private Reading read(SkyblockItem item) {
        if (!item.id().equals("ENCHANTED_BOOK")) return null;
        var reading = readings.get(item);
        reading.price();
        return reading;
    }

    private SlotDecoration mark(Verdict v) {
        if (!settings.get(LEVEL) || v.books().size() != 1) return SlotDecoration.highlight(TINT);
        return new SlotDecoration(Optional.of(roman(v.books().getFirst().level())), TooltipLine.AQUA, OptionalInt.of(TINT));
    }

    private Optional<SlotDecoration> decoration(SkyblockItem item) {
        var reading = read(item);
        return reading == null ? Optional.empty() : reading.mark;
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!settings.get(TOOLTIP) || !marking) return List.of();
        var reading = read(item);
        if (reading == null) return List.of();
        if (reading.tip == null) reading.tip = lines(reading.verdict);
        return reading.tip;
    }

    private List<TooltipLine> lines(Optional<Verdict> verdict) {
        return verdict.map(v -> {
            String reason = v.reason() == Reason.LISTED ? "in your list" : "";
            if (v.each().isPresent()) {
                if (!reason.isEmpty()) reason += " · ";
                reason += coins(v.each().getAsDouble()) + " each";
            }
            if (v.reason() == Reason.CHEAP) reason += " (under " + coins(maxValue) + ")";
            if (v.books().size() > 1) reason += " · " + v.books().size() + " enchants";
            return List.of(new TooltipLine("Junk · " + reason, TooltipLine.RED));
        }).orElse(List.of());
    }

    private record Totals(long size, double coins, boolean priced) {}

    private Totals scan(InventorySnapshot snapshot) {
        long size = 0;
        double coins = 0;
        boolean priced = false;
        for (int i = 0; i < 36; i++) {
            var item = snapshot.slots().get(i);
            if (item == null) continue;
            var reading = read(item);
            if (reading == null || reading.verdict.isEmpty()) continue;
            var v = reading.verdict.get();
            size += item.count();
            if (v.each().isPresent()) {
                coins += v.each().getAsDouble() * item.count();
                priced = true;
            }
        }
        return new Totals(size, coins, priced);
    }

    /** How many of each kind of junk, in slot order. */
    private Map<Verdict, Long> stacks(InventorySnapshot snapshot) {
        Map<Verdict, Long> stacks = new LinkedHashMap<>();
        for (int i = 0; i < 36; i++) {
            var item = snapshot.slots().get(i);
            var reading = item == null ? null : read(item);
            if (reading != null && reading.verdict.isPresent()) {
                stacks.merge(reading.verdict.get(), (long) item.count(), Long::sum);
            }
        }
        return stacks;
    }

    private void publish(Totals totals) {
        count.set(totals.size);
        if (totals.priced) value.set(Math.round(totals.coins));
        else value.clear();
    }

    private void inventory(InventorySnapshot snapshot) {
        // Evaluate both inventories under today's prices and settings so reclassification isn't a drop.
        round++;
        if (wording != JunkBookPatterns.ENCHANT.compiled()) {
            wording = JunkBookPatterns.ENCHANT.compiled();
            readings.clear();
        }
        var old = previous;
        var before = old == null ? null : scan(old);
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
        var had = stacks(old);
        for (var stack : stacks(snapshot).entrySet()) {
            var v = stack.getKey();
            long increase = stack.getValue() - had.getOrDefault(v, 0L);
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
