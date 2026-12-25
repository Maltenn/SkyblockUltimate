package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "fishing.bait")
public final class FishingBait implements Feature {
    public static final Setting<Long> WARN_AT = Setting.wholeNumber("fishing.bait.warn_at", 16, 0, 1000000);
    public static final Setting<Long> WARN_MINUTES = Setting.wholeNumber("fishing.bait.warn_minutes", 5, 0, 1440);
    public static final Setting<Boolean> CHANGE = Setting.toggle("fishing.bait.change_alert", false);
    public static final Setting<Boolean> MISMATCH = Setting.toggle("fishing.bait.mismatch_alert", true);
    public static final Setting<Boolean> EMPTY = Setting.toggle("fishing.bait.no_bait_alert", true);
    public static final ValueKey<String> TYPE = ValueKey.of("fishing.bait_type", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("fishing.bait_left", Long.class);
    public static final ValueKey<Long> BAG = ValueKey.of("fishing.bait_bag_left", Long.class);
    public static final ValueKey<Double> RATE = ValueKey.of("fishing.bait_casts_per_minute", Double.class);
    public static final ValueKey<Double> MINUTES = ValueKey.of("fishing.bait_minutes_left", Double.class);
    static final ValueKey<Boolean> LOW = ValueKey.of("fishing.bait_is_low", Boolean.class);

    /** How long the inventory may need to show a bait that a cast took. */
    private static final Duration LAG = Duration.ofSeconds(5);

    private static final class Stock {
        long observed;
        long pending;
        Instant charged = Instant.MIN;
        long lastLeft;
        boolean warned;
    }

    private static final class Profile {
        final Map<String, Long> bag = new HashMap<>();
        final Map<String, Long> sack = new HashMap<>();
        final Map<String, Stock> stocks = new HashMap<>();
        final ArrayDeque<Long> intervals = new ArrayDeque<>();
        long previous = -1;
        boolean empty;
        String mismatch = "";

        void cast(long now) {
            long gap = now - previous;
            if (previous >= 0 && gap > 0 && gap <= FishingTracker.IDLE.toMillis()) {
                intervals.addLast(gap);
                if (intervals.size() > 20) intervals.removeFirst();
            }
            previous = now;
        }

        double rate() {
            if (intervals.isEmpty()) return 0;
            long total = 0;
            for (long interval : intervals) total += interval;
            return 60000.0 * intervals.size() / total;
        }
    }

    private static final Setting<Boolean> ENABLED = Setting.toggle("fishing.bait.enabled", true);
    /** Every island change restarts the feature. Storage readings, pace and shown warnings must not go with it. */
    private static final AcrossWarps<Map<String, Profile>> PROFILES = new AcrossWarps<>(HashMap::new);
    private Map<String, Profile> profiles;
    private Profile profile;
    private Map<Integer, SkyblockItem> slots = Map.of();
    private final Map<String, Long> gains = new HashMap<>();
    private boolean snapshot;
    private boolean out;
    private Instant fished = Instant.MIN;
    private final BaitSpend spend = new BaitSpend();
    private Tracker costs;
    private Prices prices;
    private String selected;
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private Alerts alerts;
    private SkyblockState state;
    private InstantSource clock;
    private Election election;
    private ValuePublisher<String> type;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> bag;
    private ValuePublisher<Double> rate;
    private ValuePublisher<Double> minutes;
    private ValuePublisher<Boolean> low;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        state = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        election = context.service(Election.class);
        prices = context.service(Prices.class);
        costs = context.service(Trackers.class).tracker(FishingProfit.TRACKER);
        type = context.own(values.publish(TYPE));
        left = context.own(values.publish(LEFT));
        bag = context.own(values.publish(BAG));
        rate = context.own(values.publish(RATE));
        minutes = context.own(values.publish(MINUTES));
        low = context.own(values.publish(LOW));
        profiles = PROFILES.of(values);
        var kept = profiles;
        context.own(() -> {
            if (!settings.get(ENABLED)) kept.clear();
        });
        switchProfile();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> switchProfile()));
        // Alpha can be recognised after the profile name, which changes the name's key.
        for (var key : List.of(SkyblockValues.PROFILE, SkyblockValues.ALPHA)) context.own(values.observe(key, ignored -> {
            if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) switchProfile();
        }));
        context.on(InventorySnapshot.class, inventory -> {
            if (busy()) return;
            slots = inventory.slots();
            snapshot = true;
            gains.clear();
            update(false);
        });
        context.on(ItemGained.class, item -> {
            if (!snapshot && !busy() && BaitReadings.bait(item.id())) {
                gains.merge(item.id(), (long) item.count(), Long::sum);
                update(false);
            }
        });
        var storage = new BaitReadings.Storage();
        context.on(MenuChanged.class, event -> {
            if (event.menu().isEmpty()) update(false);
            else {
                spend.rebase();
                BaitReadings.read(event.menu().get(), storage, profile.bag, profile.sack);
            }
        });
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> update(false)));
        context.own(values.observe(SkyblockValues.BOBBER_TENTHS, tenths -> {
            boolean cast = !out && tenths.isPresent();
            if (out || cast) fished = clock.instant();
            out = tenths.isPresent();
            if (cast) update(true);
            if (tenths.orElse(0L) > 0 && (cast || tenths.orElseThrow() == 1)
                    && values.get(SkyblockValues.BOBBER_LIQUID).isEmpty()) checkPlace();
        }));
        context.own(values.observe(SkyblockValues.BOBBER_LIQUID, liquid -> {
            if (liquid.isPresent()) checkPlace();
        }));
        context.own(settings.onChange(WARN_AT, ignored -> update(false)));
        context.own(settings.onChange(WARN_MINUTES, ignored -> update(false)));
        update(false);
    }

    private boolean busy() {
        return state.menu().isPresent() || values.get(SkyblockValues.MENU).isPresent();
    }

    private void switchProfile() {
        String key = Profiles.key(values).orElse("");
        // After a warp the id comes seconds after the name, and first there is neither: that is still the last
        // profile, as in its saves. All three lead to the same readings and warnings.
        String name = values.get(SkyblockValues.PROFILE).map(n -> Profiles.nameKey(values, n)).orElse(key);
        profile = profiles.get(key);
        if (profile == null) profile = profiles.getOrDefault(name, new Profile());
        profiles.put(key, profile);
        profiles.put(name, profile);
        profiles.put("", profile);
        slots = Map.of();
        gains.clear();
        spend.rebase();
        snapshot = false;
        selected = null;
        out = values.get(SkyblockValues.BOBBER_TENTHS).isPresent();
        type.clear();
        left.clear();
        bag.clear();
        minutes.clear();
        rate.clear();
        low.clear();
    }

    private void update(boolean cast) {
        if (busy()) return;
        SkyblockItem held = values.get(SkyblockValues.HELD_ITEM).orElse(null);
        if (!snapshot && held != null && BaitReadings.bait(held)) {
            slots = Map.of(0, held);
            gains.remove(held.id());
        }
        if (!cast && !out && !BaitReadings.rod(held)) return;
        String id = BaitReadings.selected(held, slots);
        if (!snapshot && slots.isEmpty() && id.isEmpty() && (!cast || !BaitReadings.rod(held))) return;
        String name = BaitReadings.name(id);
        boolean changed = selected != null && !selected.isEmpty() && !id.isEmpty() && !selected.equals(id);
        if (!id.equals(selected)) profile.mismatch = "";
        if (snapshot && selected != null && !selected.isEmpty() && !selected.equals(id)
                && slots.values().stream().noneMatch(item -> item.id().equals(selected))
                && !profile.bag.containsKey(selected) && !profile.sack.containsKey(selected)) {
            Stock old = profile.stocks.get(selected);
            old.pending = 0;
            old.observed = 0;
        }
        if (changed) {
            triggers.fire(Id.of("fishing.bait_changed"), Map.of("from", BaitReadings.name(selected), "to", name));
            if (settings.get(CHANGE)) alerts.notice("minecraft:cod", "Bait changed · " + name, 2);
        }
        selected = id;
        type.set(name);
        Long cached = profile.bag.get(id);
        if (cached == null) bag.clear();
        else bag.set(cached);
        long total = gains.getOrDefault(id, 0L);
        long reserve = BaitReadings.rod(held) && !id.isEmpty() ? BaitReadings.remaining(held) : -1;
        for (var item : slots.values()) {
            if (!item.id().equals(id)) continue;
            total += item.count();
            reserve = Math.max(reserve, BaitReadings.remaining(item));
        }
        long stored = reserve >= 0 ? 0 : profile.bag.getOrDefault(id, 0L) + profile.sack.getOrDefault(id, 0L);
        total += Math.max(0, reserve);
        if (snapshot) spent(id, spend.read(id, reserve >= 0, total, fished, clock.instant()));
        total += stored;
        Stock stock = profile.stocks.computeIfAbsent(id, ignored -> new Stock());
        // What the game shows right now needs no guess. A cast that caught nothing never takes its bait.
        if (stored == 0 && stock.charged.isBefore(clock.instant().minus(LAG))) stock.pending = 0;
        // Match delayed inventory decreases against casts already charged to the estimate.
        stock.pending = Math.max(0, stock.pending - Math.max(0, stock.observed - total));
        stock.observed = total;
        if (cast && total > stock.pending) {
            stock.pending++;
            stock.charged = clock.instant();
            profile.cast(clock.millis());
        }
        long count = total - stock.pending;
        left.set(count);
        double pace = profile.rate();
        double eta = pace > 0 ? count / pace : -1;
        if (pace > 0) {
            rate.set(pace);
            minutes.set(eta);
        } else {
            rate.clear();
            minutes.clear();
        }
        warn(stock, name, count, eta, cast || out);
        if (cast && values.get(SkyblockValues.BOBBER_LIQUID).isPresent()) checkPlace();
    }

    /** Priced when it is used, as catches are. The Fishing panel takes it off the profit. */
    private void spent(String id, int count) {
        if (count == 0) return;
        costs.add(FishingProfit.BAIT_USED, count);
        double each = prices.valuation() == Valuation.NPC ? prices.worthOf(id).orElse(0)
                : prices.bazaarBuy(id).orElseGet(() -> prices.averageBin(id, 1)
                        .orElseGet(() -> prices.averageBin(id, 3).orElse(0)));
        if (Double.isFinite(each) && each > 0) costs.add(FishingProfit.BAIT_COST, count * each);
    }

    private void warn(Stock stock, String name, long count, double eta, boolean fishing) {
        long threshold = settings.get(WARN_AT);
        long time = settings.get(WARN_MINUTES);
        if (count > stock.lastLeft && count > threshold * 1.5 && (eta < 0 || eta > time * 1.5)) {
            stock.warned = false;
        }
        stock.lastLeft = count;
        boolean shortSupply = count <= threshold || (eta >= 0 && eta <= time);
        low.set(shortSupply);
        // Only while the bobber is out: holding a rod in passing is not fishing.
        if (count == 0 && fishing && !profile.empty) {
            profile.empty = true;
            triggers.fire(Id.of("fishing.bait_empty"), Map.of());
            if (settings.get(EMPTY)) alerts.notice("minecraft:cod", "No bait left", 2);
        } else if (count > 0 && shortSupply && fishing && !stock.warned) {
            stock.warned = true;
            triggers.fire(Id.of("fishing.bait_low"), Map.of("type", name, "left", count, "minutes", eta));
            alerts.notice("minecraft:cod", name + " · " + count + " left", 2);
        }
        if (count > 0) profile.empty = false;
    }

    // Unverified suitability rules. Unknown baits and mixed islands stay silent.
    private static final Map<String, String> LIQUID = Map.of(
            "LAVA_BAIT", "lava", "HOT_BAIT", "lava", "MAGMA_BAIT", "lava",
            "WATER_BAIT", "water", "FISH_BAIT", "water", "ICE_BAIT", "water", "SHARK_BAIT", "water");

    /** By the calendar and who is in office: Foxy can add a Spooky or a Fishing Festival. */
    private boolean running(SkyblockEvent event) {
        var now = clock.instant();
        return election.window(event, now).filter(window -> window.isActive(now)).isPresent();
    }

    /**
     * Live, an active Fishing Festival shows in the tab Event widget with an "Ends In" line. A player can
     * have that widget switched off, so the calendar counts too.
     */
    private boolean festival() {
        if (running(SkyblockEvent.FISHING_FESTIVAL)) return true;
        if (state.sidebar().lines().stream()
                .anyMatch(line -> BaitReadings.FESTIVAL.compiled().matcher(line).matches())) return true;
        return state.tabList().widgets().stream()
                .filter(w -> BaitReadings.FESTIVAL.compiled().matcher(w.header().strip()).matches())
                .anyMatch(w -> w.lines().stream()
                        .anyMatch(line -> BaitReadings.EVENT_ENDS.compiled().matcher(line).matches()));
    }

    private void checkPlace() {
        if (busy() || selected == null || selected.isEmpty()) return;
        String place = values.get(SkyblockValues.BOBBER_LIQUID).orElseGet(() ->
                // ISLAND holds Hypixel's mode (foraging_1, winter); compare through our ids.
                switch (Islands.id(values.get(SkyblockValues.ISLAND).orElse(""))) {
                    case "crimson_isle" -> "lava";
                    case "hub", "the_park", "jerrys_workshop" -> "water";
                    default -> "";
                });
        String expected = LIQUID.get(selected);
        if (expected == null || expected.equals(place)) place = "";
        if (selected.equals("SHARK_BAIT") && !festival()) {
            place = "Outside Fishing Festival";
        }
        if (selected.equals("SPOOKY_BAIT") && !running(SkyblockEvent.SPOOKY_FESTIVAL)) place = "Outside Spooky Festival";
        String key = place.isEmpty() ? "" : selected + place;
        if (!key.equals(profile.mismatch) && !place.isEmpty()) {
            String name = BaitReadings.name(selected);
            triggers.fire(Id.of("fishing.bait_mismatch"), Map.of("type", name, "place", place));
            if (settings.get(MISMATCH)) {
                boolean liquid = place.equals("water") || place.equals("lava");
                alerts.notice("minecraft:cod", name + " · " + (liquid ? "not for " : "") + place, 2);
            }
        }
        profile.mismatch = key;
    }
}
