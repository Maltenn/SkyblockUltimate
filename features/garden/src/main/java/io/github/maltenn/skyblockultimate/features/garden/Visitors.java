package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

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

    public static final ValueKey<Long> FULL_IN = ValueKey.of("garden.visitors_full_in", Long.class);
    public static final ValueKey<Long> BEHIND_IN = ValueKey.of("garden.visitor_behind_in", Long.class);
    private static final String WIDGET = "Visitors";
    private static final Kept<VisitorClock> CLOCKS = new Kept<>(VisitorClock::new);

    private VisitorClock timer;
    private List<String> last;
    private boolean wasFull;

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.VISITORS.join(context);
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        ValuePublisher<Long> fullIn = context.own(values.publish(FULL_IN));
        ValuePublisher<Long> behindIn = context.own(values.publish(BEHIND_IN));
        InstantSource clock = context.service(InstantSource.class);
        Tracker tracker = context.service(Trackers.class).tracker(context.featureId());
        last = null;
        wasFull = false;
        CLOCKS.open(context);
        Runnable profile = () -> {
            timer = CLOCKS.of(values);
            timer.arrived();
            if (values.get(SkyblockValues.PROFILE_ID).isPresent()) timer.learn(Math.round(tracker.total("interval")),
                    Math.round(tracker.total("places")));
        };
        profile.run();
        SkyblockState state = context.service(SkyblockState.class);
        Consumer<TabWidget> queue = w -> {
            var coming = next(w);
            long before = timer.interval() * 100 + timer.places();
            timer.read(count(w, waiting(w)), coming.map(text -> GardenTab.seconds(text).orElse(-1)).orElse(-1L), full(coming),
                    clock.millis());
            if (before != timer.interval() * 100 + timer.places() && values.get(SkyblockValues.PROFILE_ID).isPresent()) {
                tracker.replace("interval", timer.interval());
                tracker.replace("places", timer.places());
            }
        };
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            profile.run();
            // The tab list comes before the id of a new profile and does not repeat itself.
            if (id.isPresent()) state.tabList().widget(WIDGET).ifPresent(queue);
        }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), PestLootPatterns.LOOT,
                ignored -> timer.pestKilled()));
        context.scheduler().every(20, () -> {
            boolean ready = timer.tick(clock.millis(), values.get(BlocksPerSecond.BPS).orElse(0.0));
            // Beyond a minute whole minutes are enough, an estimate is no countdown.
            set(values, FULL_IN, fullIn, timer.fullIn());
            set(values, BEHIND_IN, behindIn, timer.behindIn());
            if (ready && last != null) {
                triggers.fire(Id.of("garden.visitor_behind"), Map.of("waiting", (long) last.size()));
                if (settings.get(FULL_ALERT)) alerts.line("Another visitor is due · make room in the queue", 3);
            }
        });

        GardenTab.watch(context, WIDGET, widget -> {
            if (widget.isEmpty()) {
                return;
            }
            TabWidget w = widget.get();
            List<String> waiting = waiting(w);
            var coming = next(w);
            boolean isFull = full(coming);
            if (isFull && last != null && !last.containsAll(waiting)) timer.replaced(clock.millis());
            queue.accept(w);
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
                    alerts.notice("minecraft:writable_book", "Visitor queue full", 2);
                    alerts.sound(Alerts.Sound.BELL);
                }
            }
            last = List.copyOf(waiting);
            // The tab list can leave this line out for a moment: that is no free place.
            if (coming.isPresent()) wasFull = isFull;
        });
    }

    private static void set(Values values, ValueKey<Long> key, ValuePublisher<Long> out, long seconds) {
        if (seconds < 0) out.clear();
        else out.set(seconds > 60 ? Math.ceilDiv(seconds, 60) * 60 : seconds);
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
