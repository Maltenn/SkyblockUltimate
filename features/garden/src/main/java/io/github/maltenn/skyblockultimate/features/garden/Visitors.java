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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Garden visitors (roadmap area 6, feature 1), from the tab list's {@code Visitors: (5)} widget:
 * who is waiting and when the next one comes. Alerts when a new visitor arrives (off by default)
 * and when the tab list says the queue is full, since farming on then wastes visitors. How many
 * fit is the player's own number: five, and up to ten with SkyMart's Max Occupancy. Fires
 * {@code garden.visitor_arrived} (field {@code name}). Verified in the 2026-12-14 live recording.
 */
@RegisterFeature(id = "garden.visitors", islands = {"garden"}, ownOnly = true)
public final class Visitors implements Feature {
    public static final ValueKey<Long> COUNT = ValueKey.of("garden.visitors", Long.class);
    public static final ValueKey<String> NAMES = ValueKey.of("garden.visitor_names", String.class);
    public static final ValueKey<String> NEXT = ValueKey.of("garden.next_visitor", String.class);
    public static final Setting<Boolean> FULL_ALERT = Setting.toggle("garden.visitors.full_alert", true);
    public static final Setting<Boolean> ARRIVAL_ALERT = Setting.toggle("garden.visitors.arrival_alert", false);
    public static final ValueKey<Boolean> FULL = ValueKey.of("garden.visitor_queue_full", Boolean.class);

    private List<String> last;
    private boolean wasFull;

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.VISITORS.join(context);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        last = null;
        wasFull = false;

        GardenTab.watch(context, "Visitors", widget -> {
            if (widget.isEmpty()) {
                return;
            }
            TabWidget w = widget.get();
            List<String> waiting = waiting(w);
            var coming = next(w);
            boolean isFull = full(coming);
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
                if (settings.get(FULL_ALERT) && isFull && !wasFull) {
                    alerts.notice("minecraft:emerald", "Visitor queue full", 2);
                    alerts.sound(Alerts.Sound.BELL);
                }
            }
            last = List.copyOf(waiting);
            // The tab list can leave this line out for a moment: that is no free place.
            if (coming.isPresent()) wasFull = isFull;
        });
    }

    static List<String> waiting(TabWidget visitors) {
        List<String> waiting = new ArrayList<>();
        for (String line : visitors.lines()) {
            String name = GardenTab.name(line);
            if (!name.isEmpty()) waiting.add(name);
        }
        return waiting;
    }

    static Optional<String> next(TabWidget visitors) {
        return visitors.value("Next Visitor").filter(text -> !GardenPatterns.VISITORS_LOCKED.compiled().matcher(text).matches());
    }

    static boolean full(Optional<String> nextVisitor) {
        return nextVisitor.filter(GardenPatterns.QUEUE_FULL.compiled().asMatchPredicate()).isPresent();
    }

    static long count(TabWidget visitors, List<String> waiting) {
        return GardenTab.number(visitors.headerValue()).orElse(waiting.size());
    }
}
