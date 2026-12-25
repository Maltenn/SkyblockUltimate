package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "items.shopping_list")
public final class ShoppingList implements Feature {
    private static final String ID = "items.shopping_list";
    public static final Setting<String> ITEMS = Setting.text(ID + ".items", "").main();
    public static final Setting<Boolean> FOLLOW = Setting.toggle(ID + ".follow_plans", true);
    public static final Setting<String> PRICE = Setting.choice(ID + ".price", "instant", "instant", "order");
    public static final Setting<Long> DEPTH = Setting.wholeNumber(ID + ".depth", 6, 1, 10);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 6, 1, 12);
    public static final Setting<Boolean> MENU = Setting.toggle(ID + ".menu_panel", true);
    public static final Setting<Long> MULTIPLIER = Setting.wholeNumber(ID + ".menu_multiplier", 1, 1, 1000);
    public static final Setting<Boolean> BAZAAR = Setting.toggle(ID + ".bazaar_panel", true);
    public static final Setting<Boolean> SIGN = Setting.toggle(ID + ".sign", true);
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".done_line", true);
    public static final Setting<String> ISLANDS = Setting.text(ID + ".islands", "");

    static final ValueKey<Long> TARGETS = ValueKey.of(ID + "_targets", Long.class);
    static final ValueKey<Long> READY = ValueKey.of(ID + "_ready", Long.class);
    static final ValueKey<Long> COUNT = ValueKey.of(ID + "_items", Long.class);
    static final ValueKey<Long> UNITS = ValueKey.of(ID + "_units", Long.class);
    static final ValueKey<Double> COST = ValueKey.of(ID + "_cost", Double.class);
    static final ValueKey<Double> PROGRESS = ValueKey.of(ID + "_progress", Double.class);
    static final ValueKey<String> NEXT = ValueKey.of(ID + "_next", String.class);
    static final ValueKey<ShoppingListCard> CARD = ValueKey.of(ID + "_card", ShoppingListCard.class);

    private Settings settings;
    private Values values;
    private Alerts alerts;
    private OneVoice voice;
    private Triggers triggers;
    private Prices prices;
    private Recipes recipes;
    private CraftCosts costs;
    private InstantSource clock;
    private Tracker tracker;
    private ValuePublisher<Long> targets, ready, count, units;
    private ValuePublisher<Double> cost, progress;
    private ValuePublisher<String> next;
    private ValuePublisher<ShoppingListCard> card;
    private ValuePublisher<ShoppingListSign> offer;
    private ShoppingListSign sign;
    private ShoppingListPanel panel;
    private ShoppingListPlan previous;
    private ShoppingListPlan.Inputs lastInputs;
    private Map<Integer, SkyblockItem> inventory;
    private SackStock sacks;
    private String profile;
    private String pending;
    /** The text last stored with a profile. A different setting now was typed while no profile was active. */
    private static final class Synced { private String text; }
    private static final AcrossWarps<Synced> SYNCED = new AcrossWarps<>(Synced::new);
    private long recipeVersion, costVersion;
    private boolean dirty = true;
    private boolean baseline = true;

    @Override public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        recipes = context.service(Recipes.class);
        costs = context.service(CraftCosts.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("shopping_list"));
        targets = context.own(values.publish(TARGETS));
        ready = context.own(values.publish(READY));
        count = context.own(values.publish(COUNT));
        units = context.own(values.publish(UNITS));
        cost = context.own(values.publish(COST));
        progress = context.own(values.publish(PROGRESS));
        next = context.own(values.publish(NEXT));
        card = context.own(values.publish(CARD));
        offer = context.own(values.publish(ShoppingListSign.OFFER));
        sign = new ShoppingListSign(clock);
        context.own(context.service(SignSuggestions.class).add(context.featureId(), sign));
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents -> panel == null
                ? Element.EMPTY : panel.draw(contents.menu().orElse(null), settings.get(MENU),
                settings.get(MULTIPLIER).intValue(), settings.get(BAZAAR))));
        var preview = Ui.card("Buy list", Ui.line("1,234× Wheat · 4.8k"), Ui.meter(0.4f));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Buy list")
                .placement(Placement.below(Id.of("items.supercraft_presets"), 4))
                .activity(CARD).happening(r -> r.get(CARD).isPresent())
                .content(r -> r.get(CARD).map(c -> r.get(HudWidget.EXPANDED).orElse(false)
                        ? c.details() : c.normal()).orElse(Element.EMPTY))
                .preview(CARD, new ShoppingListCard(preview, preview)).build()));

        for (var setting : List.of(ITEMS, FOLLOW, PRICE, DEPTH, ROWS, MENU, MULTIPLIER, BAZAAR, SIGN,
                LINE, ISLANDS, SupercraftPresets.TARGETS)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> {
                if (setting == ITEMS) {
                    if (profile == null) pending = settings.get(ITEMS);
                    else {
                        ShoppingListBook.save(tracker, settings.get(ITEMS));
                        SYNCED.of(values).text = settings.get(ITEMS);
                    }
                }
                dirty = true;
                if (setting == ITEMS || setting == FOLLOW || setting == SupercraftPresets.TARGETS) {
                    baseline = true;
                    clear();
                }
                if (setting == SIGN) sign.update(previous, settings.get(SIGN));
            }));
        }
        context.on(MenuChanged.class, e -> {
            if (previous != null && settings.get(SIGN)) sign.menu(e.menu().orElse(null), prices);
        });
        context.on(InventorySnapshot.class, e -> {
            if (inventory == null) baseline = true;
            if (!e.slots().equals(inventory)) dirty = true;
            inventory = e.slots();
        });
        context.on(PricesUpdated.class, ignored -> dirty = true);
        context.on(GameContextChanged.class, ignored -> reset());
        context.on(ProfileChanged.class, e -> {
            if (e.previous().isPresent()) reset();
        });
        sacks = values.get(SackStock.STOCK).orElse(null);
        context.own(values.observe(SackStock.STOCK, value -> {
            if (sacks == null || value.isEmpty()) baseline = true;
            sacks = value.orElse(null);
            dirty = true;
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.scheduler().every(20, this::refresh);
    }

    private void identify(String id) {
        if (Objects.equals(profile, id)) return;
        if (profile != null) reset();
        profile = id;
        if (id != null) {
            var synced = SYNCED.of(values);
            if (pending == null && synced.text != null && !synced.text.equals(settings.get(ITEMS))) {
                pending = settings.get(ITEMS);
            }
            String text = pending == null ? ShoppingListBook.restore(tracker) : pending;
            if (pending != null) ShoppingListBook.save(tracker, pending);
            pending = null;
            if (!text.equals(settings.get(ITEMS))) settings.set(ITEMS, text);
            synced.text = settings.get(ITEMS);
        }
        dirty = baseline = true;
    }

    private void reset() {
        inventory = null;
        dirty = baseline = true;
        clear();
    }

    private void clear() {
        previous = null;
        lastInputs = null;
        panel = null;
        sign.update(null, false);
        targets.clear();
        ready.clear();
        units.clear();
        count.clear();
        cost.clear();
        progress.clear();
        next.clear();
        card.clear();
        offer.clear();
    }

    private void refresh() {
        // The settings editor still holds the last profile's text while the new UUID is in flight.
        String items = profile == null ? Objects.requireNonNullElse(pending, "") : settings.get(ITEMS);
        String plans = settings.get(FOLLOW) ? settings.get(SupercraftPresets.TARGETS) : "";
        if (items.isBlank() && plans.isBlank()) return;
        if (!dirty && recipeVersion == recipes.version() && costVersion == costs.version()
                && previous != null && previous.npc() == (prices.valuation() == Valuation.NPC)) return;
        dirty = false;
        recipeVersion = recipes.version();
        costVersion = costs.version();
        var book = ShoppingListBook.resolve(items, plans, prices, recipes);
        var snapshot = sacks;
        long now = clock.millis();
        var stock = CraftPlanner.stock(new CraftPlanBook(), null, inventory, snapshot, now, 0);
        var inputs = new ShoppingListPlan.Inputs(recipes, prices, costs, key -> {
            String name = ShoppingListBook.name(prices, key);
            var held = stock.apply(new CraftPlanBook.Item(name, Optional.of(key)));
            if (snapshot == null) return held;
            var entry = snapshot.forItem(key).or(() -> snapshot.forName(name));
            if (entry.isEmpty() || entry.get().readMillis() < 0) return held;
            return new CraftPlanner.Stock(held.amount(), held.mark(),
                    SackCard.age(Math.max(0, now - entry.get().readMillis())));
        }, settings.get(PRICE).equals("order"), settings.get(DEPTH).intValue());
        var plan = inputs.plan(book);
        if (plan.targets().isEmpty()) {
            clear();
            previous = plan;
            return;
        }
        panel = new ShoppingListPanel(inputs, plan);
        sign.update(plan, settings.get(SIGN));
        if (settings.get(SIGN) && !plan.leaves().isEmpty()) offer.set(sign);
        else offer.clear();
        targets.set((long) plan.targets().size());
        ready.set(plan.ready());
        count.set((long) plan.leaves().size());
        units.set(plan.units());
        if (plan.cost() > 0) cost.set(plan.cost()); else cost.clear();
        if (plan.progress() > 0) progress.set(plan.progress()); else progress.clear();
        if (plan.leaves().isEmpty()) next.clear(); else next.set(plan.leaves().getFirst().name());
        var view = ShoppingListCard.build(plan, settings.get(ROWS).intValue(), settings.get(ISLANDS),
                values.get(SkyblockValues.ISLAND).orElse(""));
        if (view == null) card.clear(); else card.set(view);
        transitions(plan, inputs);
        previous = plan;
        lastInputs = inputs;
        baseline = false;
    }

    private void transitions(ShoppingListPlan plan, ShoppingListPlan.Inputs inputs) {
        String lastReady = null;
        if (!baseline && lastInputs != null) {
            for (var target : plan.targets()) {
                if (!target.ready() || previous.targets().stream().noneMatch(old ->
                        old.goal().equals(target.goal()) && !old.ready())) continue;
                boolean increased = target.plan().reserved().keySet().stream().anyMatch(key ->
                        inputs.stock().apply(key).amount() > lastInputs.stock().apply(key).amount());
                if (!increased) continue;
                lastReady = target.name();
                triggers.fire(READY.id(), Map.of("item", target.name(), "amount", target.goal().amount()));
                // Craft plan counts the same item to the same end.
                String news = OneVoice.crafted(target.name());
                if (settings.get(LINE) && !(target.done() && voice.told(news))) {
                    alerts.line(target.name() + (target.done() ? " done" : " ready to craft"), 3);
                    if (target.done()) voice.tell(news);
                }
            }
        }
        if (lastReady != null && plan.errors().isEmpty() && plan.ready() == plan.targets().size())
            triggers.fire(Id.of(ID + "_done"), Map.of("item", lastReady));
        if (profile != null) {
            String state = ShoppingListBook.ready(plan.targets());
            if (!tracker.label("ready").orElse("").equals(state)) tracker.setLabel("ready", state);
        }
    }
}
