package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.CraftCosts;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "items.inferno_minion")
public final class InfernoMinion implements Feature, ItemGuard.Guard {
    private static final String ID = "items.inferno_minion";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> EXPECTED = Setting.toggle(ID + ".expected", true).onlyIf(PANEL);
    public static final Setting<Boolean> RARE = Setting.toggle(ID + ".rare", true).onlyIf(PANEL);
    public static final Setting<Boolean> AFTER = Setting.toggle(ID + ".after_collect", true);
    public static final Setting<Boolean> GUARD = Setting.toggle(ID + ".guard", false);
    public static final Setting<String> GRADE = Setting.choice(ID + ".guard_grade", "any", "any", "epic", "legendary").onlyIf(GUARD);

    static final ValueKey<String> FUEL = ValueKey.of("items.inferno_fuel", String.class);
    static final ValueKey<Long> COUNT = ValueKey.of("items.inferno_fuel_count", Long.class);
    static final ValueKey<Double> COST = ValueKey.of("items.inferno_fuel_cost", Double.class);
    static final ValueKey<Double> LOW = ValueKey.of("items.inferno_expected_low", Double.class);
    static final ValueKey<Double> HIGH = ValueKey.of("items.inferno_expected_high", Double.class);
    static final ValueKey<Double> PROFIT = ValueKey.of("items.inferno_profit", Double.class);
    static final ValueKey<Long> USED = ValueKey.of("items.inferno_fuels_used", Long.class);
    static final ValueKey<Boolean> RECENT = ValueKey.of("items.inferno_recent", Boolean.class);
    static final ValueKey<Element> CARD = ValueKey.of("items.inferno_card", Element.class);
    static final Id COLLECTED = Id.of("items.inferno_collected");
    static final Id ADDED = Id.of("items.inferno_fuel_added");
    static final Id GUARDED = Id.of("items.inferno_guarded");
    // SkyHanni MinionFeatures.kt, pending a live slot capture.
    private static final int FUEL_SLOT = 19, PICKUP_SLOT = 53;
    private final InfernoLedger ledger = new InfernoLedger();
    private ValuePublisher<String> fuelId;
    private ValuePublisher<Long> count, used;
    private ValuePublisher<Double> cost, low, high, profit;
    private ValuePublisher<Boolean> recent;
    private ValuePublisher<Element> card;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Triggers triggers;
    private Prices prices;
    private CraftCosts costs;
    private Scheduler scheduler;
    private Subscription expiry, panel, temporaryHud;
    private Hud hud;
    private MenuPanels panels;
    private Menu menu;
    private MenuItem slot, pickup;
    private InfernoFuel fuel;
    private MinionStorageReading storage;
    private double unit;
    private Map<String, Long> lastLoot = Map.of();

    @Override public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("inferno_minion"));
        context.own(tracker.onReset(this::refresh));
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        costs = context.service(CraftCosts.class);
        panels = context.service(MenuPanels.class);
        scheduler = context.scheduler();
        fuelId = context.own(values.publish(FUEL));
        count = context.own(values.publish(COUNT));
        cost = context.own(values.publish(COST));
        low = context.own(values.publish(LOW));
        high = context.own(values.publish(HIGH));
        profit = context.own(values.publish(PROFIT));
        used = context.own(values.publish(USED));
        recent = context.own(values.publish(RECENT));
        card = context.own(values.publish(CARD));
        hud = context.service(Hud.class);
        context.own(values.observe(MinionHelper.VISIBLE, ignored -> syncHud()));
        context.own(this::reset);
        for (var option : List.of(PANEL, EXPECTED, RARE, MinionStorage.ITEMS_PER_ACTION)) {
            settings.get(option);
            context.own(settings.onChange(option, ignored -> refreshOpen()));
        }
        settings.get(GUARD);
        settings.get(GRADE);
        settings.get(AFTER);
        context.own(settings.onChange(AFTER, enabled -> { if (!enabled) hide(); }));
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), InfernoPatterns.EMPTY, match -> {
            if (!home()) return;
            charge(quote("CAPSAICIN_EYEDROPS_NO_CHARGES"), 1);
            refresh();
        }));
        context.on(PricesUpdated.class, ignored -> refreshOpen());
        context.own(values.observe(MinionStorage.TURBO, ignored -> refreshOpen()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            changeProfile();
            // The tracker's session outlives a warp: show its profit again.
            if (id.isPresent()) refresh();
        }));
        context.on(ProfileChanged.class, event -> { if (event.previous().isPresent()) changeProfile(); });
        context.on(MenuChanged.class, event -> read(event.menu().orElse(null)));
        refresh();
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    private boolean home() {
        return Islands.own(values, "private_island");
    }

    private void changeProfile() {
        reset();
        profit.clear();
        used.clear();
    }

    private void reset() {
        hide();
        leaveMenu();
    }

    private void leaveMenu() {
        ledger.close();
        menu = null;
        slot = pickup = null;
        fuel = null;
        storage = null;
        closePanel();
        for (var out : List.of(fuelId, count, cost, low, high)) out.clear();
    }

    private void read(Menu next) {
        if (next == null || !next.type().equals("minion")
                || !next.titleDetail().orElse("").equals("Inferno Minion") || !home()) {
            if (menu != null) {
                leaveMenu();
            }
            return;
        }
        menu = next;
        slot = next.item(FUEL_SLOT).orElse(null);
        pickup = next.item(PICKUP_SLOT).orElse(null);
        fuel = InfernoFuel.read(slot);
        storage = MinionStorageReading.read(next).orElse(null);
        if (pickup == null || storage == null) {
            ledger.close();
            refresh();
            return;
        }
        var delta = ledger.read(storage.tier(), fuel == null ? null : fuel.id(),
                fuel == null ? 0 : slot.count(), storage.stored());
        double price = fuel == null ? 0 : quote(fuel.id());
        if (delta.added() > 0) {
            tracker.add("fuels", delta.added());
            charge(price, delta.added());
        }
        delta.loot().forEach((key, amount) -> tracker.add("loot." + key, amount));
        refresh(price);
        if (delta.added() > 0) {
            triggers.fire(ADDED, price > 0
                    ? Map.of("fuel", fuel.id(), "count", delta.added(), "cost", price * delta.added())
                    : Map.of("fuel", fuel.id(), "count", delta.added()));
        }
        if (!delta.loot().isEmpty()) collect(delta.loot());
    }

    private void charge(double price, long amount) {
        if (price > 0) tracker.add("spent", price * amount);
        else tracker.add("unpriced", amount);
    }

    private double quote(String id) {
        return prices.valuation() == Valuation.NPC ? 0 : costs.quote(id).map(q -> q.unitCost()).orElse(0.0);
    }

    private double worth(String id) {
        return prices.worthOf(id).orElse(0);
    }

    private void collect(Map<String, Long> loot) {
        long items = loot.values().stream().mapToLong(Long::longValue).sum();
        double total = lootValue(loot);
        triggers.fire(COLLECTED, total > 0 ? Map.of("items", items, "value", total) : Map.of("items", items));
        hide();
        if (total > 0 && settings.get(AFTER)) {
            lastLoot = Map.copyOf(loot);
            card.set(InfernoCard.collection(total, values.get(PROFIT).orElse(null)));
            recent.set(true);
            syncHud();
            expiry = scheduler.after(200, this::hide);
        }
    }

    private double lootValue(Map<String, Long> loot) {
        double total = 0;
        for (var entry : loot.entrySet()) {
            double price = worth(entry.getKey());
            if (price <= 0) return 0;
            total += price * entry.getValue();
        }
        return total;
    }

    // Reuse the Minions widget, icon and saved placement. Supply it temporarily if its owner is off.
    private void syncHud() {
        boolean needed = !lastLoot.isEmpty() && values.get(MinionHelper.VISIBLE).isEmpty();
        if (needed && temporaryHud == null) temporaryHud = hud.add(MinionHelper.widget());
        if (!needed && temporaryHud != null) {
            temporaryHud.close();
            temporaryHud = null;
        }
    }

    private void hide() {
        lastLoot = Map.of();
        syncHud();
        if (expiry != null) expiry.close();
        expiry = null;
        recent.clear();
        card.clear();
    }

    private Double balance(java.util.Set<String> counters) {
        if (prices.valuation() == Valuation.NPC || tracker.session("unpriced") > 0) return null;
        double result = -tracker.session("spent");
        for (String key : counters) {
            if (!key.startsWith("loot.")) continue;
            double price = worth(key.substring(5));
            if (price <= 0) return null;
            result += tracker.session(key) * price;
        }
        return result;
    }

    private void closePanel() {
        if (panel != null) panel.close();
        panel = null;
    }

    private void refreshOpen() {
        if (menu != null) refresh();
    }

    private void refresh() {
        refresh(fuel == null ? 0 : quote(fuel.id()));
    }

    private static <T> void publish(ValuePublisher<T> out, T value) {
        if (value == null) out.clear();
        else out.set(value);
    }

    private void refresh(double price) {
        closePanel();
        unit = price;
        long fuels = (long) tracker.session("fuels");
        var counters = tracker.sessionCounters();
        boolean tracked = !counters.isEmpty();
        Double net = tracked ? balance(counters) : null;
        if (!lastLoot.isEmpty()) {
            double value = lootValue(lastLoot);
            if (!tracked || value == 0) hide();
            else card.set(InfernoCard.collection(value, net));
        }
        publish(profit, net);
        publish(used, tracked ? fuels : null);
        long amount = fuel == null ? 0 : slot.count();
        publish(fuelId, fuel == null ? null : fuel.id());
        publish(count, fuel == null ? null : amount);
        publish(cost, price > 0 ? price : null);
        InfernoEstimate estimate = fuel == null || storage == null ? null :
                InfernoEstimate.daily(fuel, storage.tier(), storage.actionSeconds().orElse(0),
                        values.get(MinionStorage.TURBO).orElse(false), settings.get(MinionStorage.ITEMS_PER_ACTION),
                        price, this::worth);
        publish(low, estimate == null ? null : estimate.low());
        publish(high, estimate == null ? null : estimate.high());
        if (menu != null && settings.get(PANEL) && (pickup != null || fuel != null)) {
            var view = InfernoCard.panel(fuel, amount, price, estimate, settings.get(EXPECTED),
                    settings.get(RARE), net, fuels);
            panel = panels.add(Id.of(ID), contents -> contents.menu().filter(menu::equals).isPresent()
                    ? view : Element.EMPTY);
        }
    }

    private boolean matchesFuel(SkyblockItem item) {
        return slot != null && slot.skyblockId().orElse(ItemGuard.MENU_ICON_ID).equals(item.id())
                && slot.name().equals(item.name()) && slot.count() == item.count() && slot.lore().equals(item.lore());
    }

    /** Another fuel in the player's inventory: a shift-click or the cursor puts it in place of the one inside. */
    private boolean replaces(SkyblockItem item) {
        return !item.id().equals(fuel.id()) && item.lore().stream()
                .anyMatch(line -> InfernoPatterns.ANY_FUEL.compiled().matcher(line.strip()).matches());
    }

    @Override public Optional<String> reason(SkyblockItem item, Action action) {
        if (action != Action.MENU && action != Action.MOVE || fuel == null || !settings.get(GUARD)
                || !fuel.guardedAt(settings.get(GRADE))) return Optional.empty();
        if (action == Action.MOVE) {
            return !replaces(item) ? Optional.empty() : Optional.of(unit > 0
                    ? "would replace fuel worth ≈ " + Format.coins(unit * slot.count()) : "would replace the Inferno fuel");
        }
        if (!matchesFuel(item) && (pickup == null || !pickup.name().equals(item.name()))) return Optional.empty();
        return Optional.of(unit > 0 ? "fuel worth ~" + Format.coins(unit * slot.count()) : "Inferno fuel inside");
    }

    @Override public Runnable blocked(List<SkyblockItem> items, Action action) {
        triggers.fire(GUARDED, Map.of("what", action == Action.MOVE ? "replace"
                : matchesFuel(items.getFirst()) ? "fuel" : "minion"));
        return () -> {};
    }
}
