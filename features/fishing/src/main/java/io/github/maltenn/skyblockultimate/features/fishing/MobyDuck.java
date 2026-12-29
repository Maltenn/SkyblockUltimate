package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.MobyProgress.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Progress changes only when the server rewrites the stack. No time is estimated between updates. */
@RegisterFeature(id = "fishing.moby_duck")
public final class MobyDuck implements Feature {
    private static final String PREFIX = "fishing.moby_duck.";
    public static final Setting<Boolean> SLOT = Setting.toggle(PREFIX + "slot", true);
    public static final Setting<Boolean> BAR = Setting.toggle(PREFIX + "bar", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> EVOLVED_ALERT = Setting.toggle(PREFIX + "evolved_alert", true);

    public static final ValueKey<Double> PERCENT = ValueKey.of("fishing.moby_duck_percent", Double.class);
    public static final ValueKey<Long> SECONDS_LEFT = ValueKey.of("fishing.moby_duck_seconds_left", Long.class);
    public static final ValueKey<Long> DUCKS = ValueKey.of("fishing.moby_ducks", Long.class);

    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Double> progress;
    private ValuePublisher<Long> remaining;
    private ValuePublisher<Long> count;
    private static final Best NONE = new Best(0, 0);
    private Best previous;
    private long editions;
    private long cachedHeld = -1;
    private Optional<SlotDecoration> cached = Optional.empty();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        progress = context.own(values.publish(PERCENT));
        remaining = context.own(values.publish(SECONDS_LEFT));
        count = context.own(values.publish(DUCKS));
        reset();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> reset()));
        context.on(InventorySnapshot.class, this::inventory);

        Id owner = context.featureId();
        SlotOverlays slots = context.service(SlotOverlays.class);
        context.own(slots.addPlayerSlots(owner, (slot, item, surface) -> {
            if (item.isEmpty() || !ID.equals(item.get().id())) return Optional.empty();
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
        var seconds = seconds(item);
        if (seconds.isEmpty() || !settings.get(SLOT)) return Optional.empty();
        long held = seconds.getAsLong();
        if (held != cachedHeld) {
            cachedHeld = held;
            cached = Optional.of(SlotDecoration.text(label(held), color(held)));
        }
        return cached;
    }

    private static int color(long held) {
        return held >= SPAN ? TooltipLine.GREEN : TooltipLine.AQUA;
    }

    private Optional<ItemBar> bar(SkyblockItem item) {
        var seconds = seconds(item);
        if (seconds.isEmpty() || !settings.get(BAR)) return Optional.empty();
        long held = seconds.getAsLong();
        return Optional.of(new ItemBar((float) (percent(held) / 100), color(held)));
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        var seconds = seconds(item);
        if (seconds.isEmpty() || !settings.get(TOOLTIP)) return List.of();
        long held = seconds.getAsLong();
        String line = held >= SPAN ? "Ready to evolve" : "Evolves after " + duration(left(held))
                + " more held · " + (held * 1000 / SPAN) / 10.0 + "%";
        return List.of(new TooltipLine(line, color(held)));
    }

    private void reset() {
        previous = null;
        editions = 0;
        progress.clear();
        remaining.clear();
        count.clear();
    }

    private void inventory(InventorySnapshot snapshot) {
        Best current = best(snapshot.slots()).orElse(NONE);
        long collectors = 0;
        for (int slot = 0; slot < 36; slot++) {
            var item = snapshot.slots().get(slot);
            if (item != null && EVOLVED.equals(item.id())) collectors++;
        }
        Best before = previous;
        boolean evolved = before != null && before.held() >= SPAN - 600
                && current.count() < before.count() && collectors > editions;
        previous = current;
        editions = collectors;
        count.set((long) current.count());
        if (current.count() == 0) {
            progress.clear();
            remaining.clear();
        } else {
            progress.set(percent(current.held()));
            remaining.set(left(current.held()));
        }
        if (!evolved) return;
        triggers.fire(Id.of("fishing.moby_duck_evolved"), Map.of("held", before.held()));
        if (settings.get(EVOLVED_ALERT)) {
            alerts.notice("MOBY_DUCK_COLLECTOR_EDITION|minecraft:cod", "Moby-Duck evolved", 2);
            alerts.sound(Alerts.Sound.LEVEL_UP);
        }
    }
}
