package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;

/**
 * The Composter (roadmap area 6, feature 5), from the tab list's {@code Composter} widget: organic
 * matter, fuel, time left and stored compost. An alert when it stops ({@code Time Left: INACTIVE})
 * while it was running. Verified in the 2026-12-14 live recording.
 */
@RegisterFeature(id = "garden.composter", islands = {"garden"}, ownOnly = true)
public final class Composter implements Feature {
    public static final ValueKey<Long> ORGANIC_MATTER = ValueKey.of("garden.organic_matter", Long.class);
    public static final ValueKey<Long> FUEL = ValueKey.of("garden.composter_fuel", Long.class);
    public static final ValueKey<String> TIME_LEFT = ValueKey.of("garden.composter_time_left", String.class);
    public static final ValueKey<Long> STORED = ValueKey.of("garden.stored_compost", Long.class);
    public static final Setting<Boolean> STOP_ALERT = Setting.toggle("garden.composter.stop_alert", true);
    static boolean inactive(String value) {
        return GardenPatterns.INACTIVE.compiled().matcher(value).matches();
    }

    private String lastTime;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        ValuePublisher<Long> matter = context.own(values.publish(ORGANIC_MATTER));
        ValuePublisher<Long> fuel = context.own(values.publish(FUEL));
        ValuePublisher<String> time = context.own(values.publish(TIME_LEFT));
        ValuePublisher<Long> stored = context.own(values.publish(STORED));
        lastTime = null;
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> {
            lastTime = null;
            time.clear();
            matter.clear();
            fuel.clear();
            stored.clear();
        }));

        GardenTab.watch(context, "Composter", widget -> {
            if (widget.isEmpty()) {
                return;
            }
            TabWidget w = widget.get();
            w.value("Organic Matter").map(GardenTab::number).ifPresent(n -> n.ifPresent(matter::set));
            w.value("Fuel").map(GardenTab::number).ifPresent(n -> n.ifPresent(fuel::set));
            w.value("Stored Compost").map(GardenTab::number).ifPresent(n -> n.ifPresent(stored::set));
            String left = w.value("Time Left").orElse("");
            time.set(left);
            if (settings.get(STOP_ALERT) && inactive(left) && lastTime != null
                    && !inactive(lastTime)) {
                alerts.notice("minecraft:composter", "Composter stopped", 2);
                alerts.sound(Alerts.Sound.BELL);
            }
            lastTime = left;
        });
    }
}
