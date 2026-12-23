package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "items.city_project")
public final class CityProject implements Feature {
    public static final Setting<Boolean> REMINDER = Setting.toggle("items.city_project.reminder", true);
    public static final Setting<String> PRICE = Setting.choice("items.city_project.price", "instant", "instant", "order", "bin");
    public static final ValueKey<Long> SECONDS = ValueKey.of("items.city_project_seconds", Long.class);
    public static final ValueKey<Long> MISSING = ValueKey.of("items.city_project_missing", Long.class);

    private static final List<ValueKey<String>> BOSSES = List.of("broodmother_stage", "dragon_state",
            "arachne_state", "protector_stage").stream().map(n -> ValueKey.of("area_boss." + n, String.class)).toList();
    private static final Kept<Deadline> LIVE = new Kept<>(Deadline::new);
    private static final class Deadline {
        long due;
        long delay;
        boolean pending;
    }

    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Tracker tracker;
    private Alerts alerts;
    private SkyblockState sky;
    private Prices prices;
    private MenuPanels panels;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<Long> missing;
    private Deadline deadline;
    private Menu menu;
    private CityProjectReading reading;
    private Map<Integer, SkyblockItem> inventory;
    private CityProjectPanel panel;
    /** What was open when the inventory was last read, and what has been handed in since. */
    private String seenTitle = "";
    private final Map<Integer, Set<String>> seenOpen = new HashMap<>();
    private final Set<String> spent = new HashSet<>();

    @Override public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        alerts = context.service(Alerts.class);
        sky = context.service(SkyblockState.class);
        prices = context.service(Prices.class);
        panels = context.service(MenuPanels.class);
        seconds = context.own(values.publish(SECONDS));
        missing = context.own(values.publish(MISSING));
        settings.get(REMINDER);
        settings.get(PRICE);
        LIVE.open(context);
        context.own(panels.add(context.featureId(), contents -> panel != null && menu.equals(contents.menu().orElse(null))
                ? panel.card() : Element.EMPTY, element -> {
            var shown = panel;
            if (shown == null || element != shown.button()) return Optional.empty();
            return Optional.of(PanelPart.local(() -> {
                if (panel == shown && shown.before().equals(settings.get(ShoppingList.ITEMS))) {
                    settings.set(ShoppingList.ITEMS, shown.after());
                    refresh();
                }
            }));
        }));
        context.own(context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, view) ->
                reading != null && reading.marks().contains(item.slot()) && view.equals(menu)
                        ? Optional.of(SlotDecoration.text("✔", SlotText.GREEN)) : Optional.empty()));
        context.on(InventorySnapshot.class, e -> {
            inventory = e.slots();
            forgetSpent();
            refresh();
        });
        context.on(PricesUpdated.class, e -> refresh());
        context.own(values.observe(SackStock.STOCK, ignored -> refresh()));
        context.own(settings.onChange(PRICE, ignored -> refresh()));
        context.own(settings.onChange(SackContents.STALE_HOURS, ignored -> refresh()));
        context.own(settings.onChange(ShoppingList.ITEMS, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.isPresent())));
        identify(values.get(SkyblockValues.PROFILE_ID).isPresent());
        context.on(MenuChanged.class, e -> read(e.menu().orElse(null)));
        sky.menu().ifPresent(this::read);
        context.scheduler().every(20, this::tick);
    }

    private void identify(boolean known) {
        if (deadline != null) {
            inventory = null;
            forgetSpent();
            read(null);
        }
        seconds.clear();
        deadline = null;
        if (!known) return;
        deadline = LIVE.of(values);
        long now = clock.millis();
        long saved;
        try {
            saved = Long.parseLong(tracker.label("due").orElse("0"));
        } catch (NumberFormatException damaged) {
            saved = 0;
        }
        // Only a deadline seen in the future this session can speak after a warp.
        if (saved > now && saved <= now + 365L * 86400000) {
            deadline.due = saved;
            deadline.pending = true;
            seconds.set((saved - now + 999) / 1000);
        } else if (saved != deadline.due || !deadline.pending) {
            deadline.due = 0;
            deadline.pending = false;
            tracker.removeLabel("due");
        }
        if (reading != null) {
            remember();
            refresh();
        }
    }

    private void read(Menu next) {
        if (next == menu) return;
        var parsed = next == null ? null : CityProjectReading.read(next);
        if (parsed == null && reading == null) return;
        reading = parsed;
        menu = parsed == null ? null : next;
        if (reading != null) findSpent();
        if (reading != null && deadline != null) remember();
        if (reading == null) {
            panel = null;
            missing.clear();
            panels.refresh();
        } else refresh();
    }

    /** The inventory is read only while no screen is open, so what was just handed in still counts there. */
    private void findSpent() {
        if (!seenTitle.equals(menu.title())) seenOpen.clear();
        seenTitle = menu.title();
        seenOpen.forEach((slot, names) -> {
            if (!reading.open().containsKey(slot)) spent.addAll(names);
        });
        seenOpen.clear();
        seenOpen.putAll(reading.open());
    }

    private void forgetSpent() {
        seenOpen.clear();
        spent.clear();
        if (reading != null) seenOpen.putAll(reading.open());
    }

    private void remember() {
        long delay = reading.seconds();
        if (delay == 0) {
            deadline.due = deadline.delay = 0;
            deadline.pending = false;
            tracker.removeLabel("due");
            seconds.clear();
            return;
        }
        long now = clock.millis();
        // A repaint with the same rounded duration must not push the deadline forward.
        // Past the deadline only the last minute ("0m", "Soon!") can still be the old one; "23h 59m" is a new day.
        if (deadline.delay == delay && deadline.due > 0
                && (now < deadline.due || delay <= 60 && now < deadline.due + 60000)) return;
        deadline.delay = delay;
        deadline.due = now + delay * 1000;
        deadline.pending = true;
        tracker.setLabel("due", Long.toString(deadline.due));
        seconds.set(delay);
    }

    private void tick() {
        if (panel != null && clock.millis() >= panel.expires()) refresh();
        if (deadline == null || !deadline.pending) return;
        long left = deadline.due - clock.millis();
        if (left > 0) {
            seconds.set((left + 999) / 1000);
            return;
        }
        seconds.clear();
        if (settings.get(REMINDER) && busy()) return;
        deadline.pending = false;
        tracker.removeLabel("due");
        if (settings.get(REMINDER)) alerts.line("City Project ready • Elizabeth at the Community Center", 4);
    }

    private boolean busy() {
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        if (island.isEmpty() || island.equals("dungeon") || island.equals("kuudras_hollow")) return true;
        for (var line : sky.sidebar().lines()) {
            if (CityProjectPatterns.FIGHT.compiled().matcher(line).matches()
                    || MagmaPatterns.BOSS.compiled().matcher(line).matches()
                    || MagmaPatterns.FORMING.compiled().matcher(line).matches()
                    || MagmaPatterns.SOAKED.compiled().matcher(line).matches()
                    || MagmaPatterns.MAGMAS.compiled().matcher(line).matches()
                    || MagmaPatterns.HEALTH.compiled().matcher(line).matches()) return true;
        }
        for (var boss : BOSSES) if ("alive".equals(values.get(boss).orElse(""))) return true;
        return false;
    }

    private void refresh() {
        if (reading == null) return;
        panel = CityProjectPanel.build(reading, inventory, spent, values.get(SackStock.STOCK).orElse(null),
                prices, settings, clock.millis(), deadline != null);
        if (panel.count() == null) missing.clear();
        else missing.set(panel.count());
        panels.refresh();
    }
}
