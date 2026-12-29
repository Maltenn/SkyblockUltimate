package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.BottleCharge.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;
import java.util.function.Supplier;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

/** Reads only the item's own id, lore and data. The first inventory has no previous snapshot
 * to compare against, so it never generates a charge alert. */
@RegisterFeature(id = "fishing.charge_bottle")
public final class ChargeBottle implements Feature {
    private static final String PREFIX = "fishing.charge_bottle.";
    public static final Setting<Boolean> SLOT = Setting.toggle(PREFIX + "slot", true);
    public static final Setting<Boolean> BAR = Setting.toggle(PREFIX + "bar", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> FULL_ALERT = Setting.toggle(PREFIX + "full_alert", true);
    public static final Setting<Boolean> REMINDER = Setting.toggle(PREFIX + "reminder", false);
    public static final Setting<Long> REMINDER_MINUTES = Setting.wholeNumber(PREFIX + "reminder_minutes", 10, 1, 60).onlyIf(REMINDER);

    public static final ValueKey<Double> PERCENT = ValueKey.of("fishing.bottle_percent", Double.class);
    public static final ValueKey<String> KIND = ValueKey.of("fishing.bottle_kind", String.class);
    public static final ValueKey<Long> FULL = ValueKey.of("fishing.bottles_full", Long.class);
    public static final ValueKey<Long> CHARGING = ValueKey.of("fishing.bottles_charging", Long.class);

    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Values values;
    private InstantSource clock;
    private ValuePublisher<Double> progress;
    private ValuePublisher<String> kind;
    private ValuePublisher<Long> full;
    private ValuePublisher<Long> charging;
    private Map<BottleKind, Counts> counts = Map.of();
    private InventorySnapshot previous;
    private static final Setting<Boolean> ENABLED = Setting.toggle(PREFIX + "enabled", true);
    /** When the last reminder came, kept over the restart that every island change brings. */
    private static final AcrossWarps<AtomicReference<Instant>> REMINDED = new AcrossWarps<>(AtomicReference::new);
    private AtomicReference<Instant> lastReminder;
    private SkyblockItem cachedItem;
    private Reading cachedReading;
    private Optional<SlotDecoration> cached = Optional.empty();

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        progress = context.own(values.publish(PERCENT));
        kind = context.own(values.publish(KIND));
        full = context.own(values.publish(FULL));
        charging = context.own(values.publish(CHARGING));
        lastReminder = REMINDED.of(values);
        context.own(() -> {
            if (!settings.get(ENABLED)) REMINDED.forget(values);
        });
        context.scheduler().every(200, this::remind);
        reset();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            id.ifPresent(profile -> lastReminder = REMINDED.of(values, profile));
            reset();
        }));
        context.on(InventorySnapshot.class, this::inventory);

        Id owner = context.featureId();
        SlotOverlays slots = context.service(SlotOverlays.class);
        context.own(slots.addPlayerSlots(owner, (slot, item, surface) -> {
            if (item.isEmpty()) return Optional.empty();
            return surface == SlotSurface.INVENTORY || surface == SlotSurface.HOTBAR
                    ? text(item.get()) : Optional.empty();
        }));
        cachedProvider(context, SLOT, () -> slots.add(owner, (item, menu) -> text(item)));
        cachedProvider(context, BAR, () -> slots.addBar(owner, this::bar));
        context.own(context.service(Tooltips.class).add(owner, this::tooltip));
    }

    // The registry caches both hits and misses. Attach only while enabled to invalidate both immediately.
    private void cachedProvider(FeatureContext context, Setting<Boolean> toggle, Supplier<Subscription> register) {
        class Link implements Subscription {
            private Subscription active;

            void update(boolean enabled) {
                close();
                if (enabled) active = register.get();
            }

            public void close() {
                if (active != null) active.close();
                active = null;
            }
        }
        Link link = context.own(new Link());
        link.update(settings.get(toggle));
        context.own(settings.onChange(toggle, link::update));
    }

    private Optional<SlotDecoration> text(SkyblockItem item) {
        if (!settings.get(SLOT)) return Optional.empty();
        if (item == cachedItem) return cached;
        var reading = read(item);
        if (reading.isEmpty()) return Optional.empty();
        cachedItem = item;
        if (!reading.get().equals(cachedReading)) {
            cachedReading = reading.get();
            String label = label(cachedReading);
            cached = label.isEmpty() ? Optional.empty() : Optional.of(SlotDecoration.text(label, color(cachedReading)));
        }
        return cached;
    }

    private static int color(Reading bottle) {
        return bottle.full() ? TooltipLine.GREEN : TooltipLine.AQUA;
    }

    private Optional<ItemBar> bar(SkyblockItem item) {
        if (!settings.get(BAR)) return Optional.empty();
        return read(item).filter(b -> b.percent().isPresent())
                .map(b -> new ItemBar((float) (b.percent().getAsDouble() / 100), color(b)));
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!settings.get(TOOLTIP)) return List.of();
        var reading = read(item);
        if (reading.isEmpty()) return List.of();
        var bottle = reading.get();
        if (bottle.full()) return List.of(new TooltipLine("Charge MAX", TooltipLine.GREEN));
        if (bottle.current().isEmpty()) return List.of();
        String line = String.format(Locale.US, "Charge %,d", bottle.current().getAsLong());
        if (bottle.max().isPresent()) line += String.format(Locale.US, " / %,d", bottle.max().getAsLong());
        if (bottle.percent().isPresent()) line += " · " + label(bottle);
        return List.of(new TooltipLine(line, color(bottle)));
    }

    private void reset() {
        previous = null;
        cachedItem = null;
        counts = Map.of();
        publish();
    }

    private void inventory(InventorySnapshot snapshot) {
        var before = previous;
        var old = counts;
        previous = snapshot;
        counts = count(snapshot.slots());
        publish();
        if (before == null) return;
        counts.forEach((type, now) -> {
            Counts was = old.get(type);
            if (was == null || now.full() <= was.full() || now.empty() >= was.empty()) return;
            if (!replacement(type, before, snapshot)) return;
            triggers.fire(Id.of("fishing.bottle_charged"), Map.of("kind", type.id()));
            if (settings.get(FULL_ALERT)) {
                alerts.notice("THUNDER_IN_A_BOTTLE|minecraft:glass_bottle", type.label() + " charged", 2.5);
                alerts.sound(Alerts.Sound.LEVEL_UP);
            }
        });
    }

    // Compare only departing empties and arriving full bottles. A missing uuid permits count-based detection.
    private static boolean replacement(BottleKind type, InventorySnapshot before, InventorySnapshot after) {
        var departed = identities(before, type.emptyId());
        var arrived = identities(after, type.fullId());
        for (var id : identities(after, type.emptyId())) departed.remove(id);
        for (var id : identities(before, type.fullId())) arrived.remove(id);
        return departed.contains(Optional.empty()) || arrived.contains(Optional.empty())
                || !Collections.disjoint(departed, arrived);
    }

    private static List<Optional<String>> identities(InventorySnapshot snapshot, String id) {
        var result = new ArrayList<Optional<String>>();
        for (var item : snapshot.slots().values()) {
            if (id.equals(item.id())) result.addAll(Collections.nCopies(item.count(), item.uuid()));
        }
        return result;
    }

    private void publish() {
        if (counts.isEmpty()) {
            full.clear();
            charging.clear();
        } else {
            full.set(counts.values().stream().mapToLong(Counts::full).sum());
            charging.set(counts.values().stream().mapToLong(Counts::empty).sum());
        }
        double best = -1;
        BottleKind leader = null;
        for (var entry : counts.entrySet()) {
            double percent = entry.getValue().bestPercent().orElse(-1);
            if (percent > best) {
                best = percent;
                leader = entry.getKey();
            }
        }
        if (leader == null) {
            progress.clear();
            kind.clear();
        } else {
            progress.set(best);
            kind.set(leader.id());
        }
    }

    private void remind() {
        if (!settings.get(REMINDER) || !values.get(FishingTracker.ACTIVE).orElse(false)
                || counts.isEmpty() || counts.values().stream().anyMatch(c -> c.empty() > 0)) return;
        Instant now = clock.instant();
        Instant last = lastReminder.get();
        if (last != null && now.isBefore(last.plusSeconds(settings.get(REMINDER_MINUTES) * 60))) return;
        lastReminder.set(now);
        var kinds = counts.keySet();
        String labels = kinds.stream().map(BottleKind::label).collect(Collectors.joining(", "));
        String ids = kinds.stream().map(BottleKind::id).collect(Collectors.joining(","));
        alerts.chat(labels + " full: empty " + (kinds.size() == 1 ? "it" : "them") + " to keep charging");
        triggers.fire(Id.of("fishing.bottle_full_reminder"), Map.of("kinds", ids));
    }
}
