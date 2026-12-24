package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Garden visitors (roadmap area 6, feature 1), from the tab list's {@code Visitors: (5)} widget:
 * who is waiting and when the next one comes. Alerts when a new visitor arrives (off by default)
 * and when the queue is full, since farming on then wastes visitors. SkyMart's Max Occupancy raises the queue
 * from five to ten, so the widget's own {@code Next Visitor: Queue Full!} decides, never a count. Fires
 * {@code garden.visitor_arrived} (field {@code name}). Verified in the 2026-12-14 live recording.
 */
@RegisterFeature(id = "garden.visitors", islands = {"garden"})
public final class Visitors implements Feature {
    public static final ValueKey<Long> COUNT = ValueKey.of("garden.visitors", Long.class);
    public static final ValueKey<String> NAMES = ValueKey.of("garden.visitor_names", String.class);
    public static final ValueKey<String> NEXT = ValueKey.of("garden.next_visitor", String.class);
    public static final Setting<Boolean> FULL_ALERT = Setting.toggle("garden.visitors.full_alert", true);
    public static final Setting<Boolean> ARRIVAL_ALERT = Setting.toggle("garden.visitors.arrival_alert", false);
    public static final ValueKey<Boolean> FULL = ValueKey.of("garden.visitor_queue_full", Boolean.class);
    /** The longest queue there is, with every Max Occupancy upgrade. */
    static final int LONGEST = 10;

    private List<String> last;
    private boolean wasFull;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        ValuePublisher<Long> count = context.own(values.publish(COUNT));
        ValuePublisher<String> names = context.own(values.publish(NAMES));
        ValuePublisher<String> next = context.own(values.publish(NEXT));
        ValuePublisher<Boolean> fullQueue = context.own(values.publish(FULL));
        last = null;
        wasFull = false;

        GardenTab.watch(context, "Visitors", widget -> {
            if (widget.isEmpty()) {
                return;
            }
            TabWidget w = widget.get();
            List<String> waiting = new ArrayList<>();
            for (String line : w.lines()) {
                String name = GardenTab.name(line);
                if (!name.isEmpty()) waiting.add(name);
            }
            long n = GardenTab.number(w.headerValue()).orElse(waiting.size());
            count.set(n);
            names.set(String.join(", ", waiting));
            var timer = w.value("Next Visitor");
            timer.ifPresentOrElse(next::set, next::clear);
            boolean full = n >= LONGEST
                    || timer.filter(t -> GardenPatterns.QUEUE_FULL.compiled().matcher(t.strip()).matches()).isPresent();
            fullQueue.set(full);
            if (last != null) {
                for (String name : waiting) {
                    if (!last.contains(name)) {
                        triggers.fire(Id.of("garden.visitor_arrived"), Map.of("name", name));
                        if (settings.get(ARRIVAL_ALERT)) {
                            alerts.chat("Visitor arrived: " + name);
                            alerts.sound(Alerts.Sound.PING);
                        }
                    }
                }
                if (settings.get(FULL_ALERT) && full && !wasFull) {
                    alerts.notice("minecraft:emerald", "Visitor queue full", 2);
                    alerts.sound(Alerts.Sound.BELL);
                }
            }
            last = List.copyOf(waiting);
            wasFull = full;
        });
    }
}
