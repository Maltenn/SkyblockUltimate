package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "items.fuel_bar")
public final class FuelBar implements Feature {
    public static final Setting<Boolean> DRILLS = Setting.toggle("items.fuel_bar.drills", true);
    public static final Setting<Boolean> PICKONIMBUS = Setting.toggle("items.fuel_bar.pickonimbus", true);
    public static final Setting<Long> WARN = Setting.wholeNumber("items.fuel_bar.warn_percent", 10, 0, 100);
    public static final ValueKey<Long> HELD = ValueKey.of("items.held_fuel", Long.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of("items.held_fuel_percent", Double.class);
    public static final Id LOW = Id.of("items.low_fuel");

    /** Low tools already announced, by item UUID. A warp must not announce them again. */
    private static final AcrossWarps<Set<String>> WARNED = new AcrossWarps<>(HashSet::new);
    private Set<String> warned;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> remaining;
    private ValuePublisher<Double> percent;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        warned = WARNED.of(values);
        remaining = context.own(values.publish(HELD));
        percent = context.own(values.publish(PERCENT));
        SlotOverlays overlays = context.service(SlotOverlays.class);
        context.own(overlays.addBar(context.featureId(), item -> read(item)
                .filter(fuel -> fuel.capacity() > 0).map(Fuel::bar)));
        context.own(overlays.add(context.featureId(), (item, menu) -> read(item)
                .filter(fuel -> fuel.capacity() > 0 && fuel.percent() < settings.get(WARN))
                .map(fuel -> SlotDecoration.text((int) fuel.percent() + "%", SlotText.RED))));

        context.own(values.observe(SkyblockValues.HELD_ITEM, this::update));
        Runnable refresh = () -> update(values.get(SkyblockValues.HELD_ITEM));
        context.own(settings.onChange(DRILLS, enabled -> refresh.run()));
        context.own(settings.onChange(PICKONIMBUS, enabled -> refresh.run()));
        context.own(settings.onChange(WARN, threshold -> refresh.run()));
        refresh.run();
    }

    private Optional<Fuel> read(SkyblockItem item) {
        return Fuel.read(item, settings.get(DRILLS), settings.get(PICKONIMBUS));
    }

    private void update(Optional<SkyblockItem> held) {
        Optional<Fuel> reading = held.flatMap(this::read);
        if (reading.isEmpty()) {
            remaining.clear();
            percent.clear();
            return;
        }
        Fuel fuel = reading.get();
        remaining.set(fuel.remaining());
        if (fuel.capacity() == 0) {
            percent.clear();
            return;
        }
        double level = fuel.percent();
        percent.set(level);
        SkyblockItem item = held.orElseThrow();
        // Keep a low tool latched across empty hands, unreadable updates and switches to other tools.
        String key = item.uuid().orElse(item.id());
        long threshold = settings.get(WARN);
        if (level > threshold) {
            warned.remove(key);
        } else if (level < threshold && warned.add(key)) {
            String label = item.id().equals("PICKONIMBUS") ? "Pickonimbus uses" : "Drill fuel";
            alerts.notice("minecraft:lava_bucket", label + " low (" + fuel.remaining() + " left)", 2);
            alerts.sound(Alerts.Sound.WARNING);
            triggers.fire(LOW, Map.of("item", item.id(), "remaining", fuel.remaining(), "percent", level));
        }
    }
}
