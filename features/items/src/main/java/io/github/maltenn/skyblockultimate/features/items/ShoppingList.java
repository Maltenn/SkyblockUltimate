package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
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
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

/**
 * The one list of what the player wants to get: what to craft first, what is at hand, where to buy the rest and what it costs.
 * Until 2026-12-28 there were two, the buy list and the craft plan; {@link CraftSteps} is what was the plan's alone.
 */
@RegisterFeature(id = "items.shopping_list")
public final class ShoppingList implements Feature, ModCommands.Command {
    private static final String ID = "items.shopping_list";
    public static final Setting<String> ITEMS = Setting.text(ID + ".items", "").main();
    /** The targets of the old craft plan, put there by the settings file and joined into each profile's list once. */
    static final Setting<String> PLANS = Setting.text(ID + ".plans", "");
    public static final Setting<String> MAKE = Setting.choice(ID + ".make", "cheapest", "cheapest", "craft");
    public static final Setting<String> PRICE = Setting.choice(ID + ".price", "instant", "instant", "order");
    public static final Setting<Long> DEPTH = Setting.wholeNumber(ID + ".depth", 6, 1, 10).more();
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 6, 1, 12).more();
    public static final Setting<Boolean> MENU = Setting.toggle(ID + ".menu_panel", true);
    public static final Setting<Long> MULTIPLIER = Setting.wholeNumber(ID + ".menu_multiplier", 1, 1, 1000).more();
    public static final Setting<String> AMOUNTS = Setting.text(ID + ".amounts", "").onlyIf(MENU);
    public static final Setting<Boolean> CLICK = Setting.toggle(ID + ".bazaar_click", true).onlyIf(MENU).more();
    public static final Setting<Boolean> BAZAAR = Setting.toggle(ID + ".bazaar_panel", true);
    public static final Setting<Boolean> SIGN = Setting.toggle(ID + ".sign", true);
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".done_line", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(ID + ".tooltip", true);
    public static final Setting<Boolean> COST = Setting.toggle(ID + ".cost", true);
    public static final Setting<Long> LORE_MINUTES = Setting.wholeNumber(ID + ".lore_minutes", 30, 0, 240).more();
    public static final Setting<Boolean> REMEMBER = Setting.toggle(ID + ".remember", true).more();
    public static final Setting<String> ISLANDS = Setting.text(ID + ".islands", "").more();

    static final ValueKey<Long> TARGETS = ValueKey.of(ID + "_targets", Long.class);
    static final ValueKey<Long> READY = ValueKey.of(ID + "_ready", Long.class);
    static final ValueKey<Long> COUNT = ValueKey.of(ID + "_items", Long.class);
    static final ValueKey<Long> UNITS = ValueKey.of(ID + "_units", Long.class);
    static final ValueKey<Double> TOTAL = ValueKey.of(ID + "_cost", Double.class);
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
    private CraftSteps steps;
    private MaterialSources sources;
    /** Opens the page of sources, only where there is no market. */
    private final Element where = Ui.chip("Where to get it", Tone.NEUTRAL);
    /** Beside a recipe while the list is empty: only what the player asked to see there. */
    private Element small = Element.EMPTY;
    private ShoppingListPanel.Extras smallOf;
    private Element smallToggle;
    private CraftCosts costs;
    private InstantSource clock;
    private Tracker tracker;
    private MenuPanels panels;
    /** The clickable row in a recipe menu, and what it is about. */
    private Element toggle = Element.EMPTY;
    private String toggleKey = "", toggleText = "";
    private ValuePublisher<Long> targets, ready, count, units;
    private ValuePublisher<Double> cost, progress;
    private ValuePublisher<String> next;
    private ValuePublisher<ShoppingListCard> card;
    private ValuePublisher<ShoppingListSign> offer;
    private ClipboardText clipboard;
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
        ProgressReading.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        costs = context.service(CraftCosts.class);
        clock = context.service(InstantSource.class);
        tracker = UpgradeList.tracker(context);
        targets = context.own(values.publish(TARGETS));
        ready = context.own(values.publish(READY));
        count = context.own(values.publish(COUNT));
        units = context.own(values.publish(UNITS));
        cost = context.own(values.publish(TOTAL));
        progress = context.own(values.publish(PROGRESS));
        next = context.own(values.publish(NEXT));
        card = context.own(values.publish(CARD));
        offer = context.own(values.publish(ShoppingListSign.OFFER));
        sign = new ShoppingListSign(clock);
        context.own(context.service(SignSuggestions.class).add(context.featureId(), sign));
        clipboard = context.service(ClipboardText.class);
        panels = context.service(MenuPanels.class);
        steps = new CraftSteps(context, this::list, () -> dirty = baseline = true);
        recipes = steps.recipes();
        sources = new MaterialSources(context, recipes, () -> previous);
        context.own(panels.add(context.featureId(), contents -> menuPanel(contents.menu().orElse(null)),
                element -> element == where ? Optional.of(PanelPart.local(sources::open)) : element == toggle ? Optional.of(PanelPart.local(() -> toggle(toggleKey)))
                        : settings.get(CLICK) ? steps.bazaar().part(element) : Optional.empty()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "buy", this));
        context.on(ItemKeyPressed.class, event -> {
            if (event.action().equals("buy_list")) pick(event);
        });
        var preview = Ui.card("Shopping list", Ui.row("Craft first", "Enchanted Bread ×3"), Ui.row("Wheat", "×1,234 · 4.8k coins"), Ui.meter(0.4f));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Shopping list")
                .placement(Placement.below(Id.of("items.sack_contents"), 4))
                .activity(CARD).happening(r -> r.get(CARD).isPresent())
                .content(r -> r.get(CARD).map(c -> r.get(HudWidget.EXPANDED).orElse(false)
                        ? c.details() : c.normal()).orElse(Element.EMPTY))
                .preview(CARD, new ShoppingListCard(preview, preview)).build()));

        for (var setting : List.of(ITEMS, MAKE, PRICE, DEPTH, ROWS, MENU, MULTIPLIER, BAZAAR, SIGN,
                LINE, ISLANDS, AMOUNTS, CLICK, TOOLTIP, COST, LORE_MINUTES)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> {
                if (setting == ITEMS) {
                    if (profile == null) pending = settings.get(ITEMS);
                    else {
                        ShoppingListBook.save(tracker, settings.get(ITEMS));
                        new UpgradeList(tracker, prices, settings.get(ITEMS)).save();
                        SYNCED.of(values).text = settings.get(ITEMS);
                    }
                }
                dirty = true;
                if (setting == ITEMS || setting == MAKE || setting == DEPTH || setting == LORE_MINUTES) baseline = true;
                if (setting == ITEMS) {
                    clear();
                    steps.refresh(false);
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
        for (var balance : ShopOffer.BALANCES.values()) context.own(values.observe(balance, ignored -> {
            if (previous != null && previous.shops()) dirty = true;
        }));
        context.own(values.observe(PlayerProgress.VALUE, ignored -> dirty = true));
        context.own(values.observe(SkyblockValues.PROFILE_MODE, ignored -> dirty = baseline = true));
        context.own(values.observe(ForgeTime.QUICK, ignored -> dirty = true));
        context.own(values.observe(ForgeTime.MOLTEN, ignored -> dirty = true));
        context.own(values.observe(StorageStock.STOCK, ignored -> dirty = true));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.scheduler().every(20, this::refresh);
    }

    /** "64 in Backpack 3": the page with most of it, and how much the others hold. */
    static String stored(List<StorageStock.Page> pages, String key) {
        StorageStock.Page most = null;
        long best = 0, all = 0;
        for (var page : pages) {
            long here = 0;
            for (var entry : page.entries()) if (entry.priceKey().equals(key)) here += entry.count();
            all += here;
            if (here > best) {
                best = here;
                most = page;
            }
        }
        if (most == null) return "";
        return ShoppingListCard.count(best) + " in " + StorageLayout.place(most.storage(), most.number())
                + (all > best ? " · " + ShoppingListCard.count(all - best) + " elsewhere" : "");
    }

    private Element menuPanel(Menu menu) {
        String key = settings.get(MENU) ? ShoppingListPanel.recipe(menu, prices).orElse(null) : null;
        if (key != null) {
            String text = ShoppingListBook.lists(settings.get(ITEMS), key, ShoppingListBook.name(prices, key))
                    ? "Take off shopping list" : "Add to shopping list";
            if (!key.equals(toggleKey) || !text.equals(toggleText)) {
                toggleKey = key;
                toggleText = text;
                toggle = Ui.chip(text, Tone.NEUTRAL);
            }
        } else toggle = Element.EMPTY;
        if (key == null) toggleKey = "";
        var extras = steps.extras();
        var body = panel == null ? Element.EMPTY : panel.draw(menu, settings.get(MENU),
                settings.get(MULTIPLIER).intValue(), settings.get(BAZAAR), toggle, extras);
        if (body != Element.EMPTY) return body;
        // Beside every recipe, also for players without a list: only the small button then, no card.
        if (key == null || extras.unlock().isEmpty() && extras.below().isEmpty()) return toggle;
        if (smallOf != extras || smallToggle != toggle) {
            var rows = new ArrayList<Element>(extras.unlock());
            rows.addAll(extras.below());
            rows.add(toggle);
            small = Ui.card(Ui.header(extras.below().isEmpty() ? "Recipe" : "Craft amounts"), rows);
            smallOf = extras;
            smallToggle = toggle;
        }
        return small;
    }

    /** What the player wants, as far as it is known which profile is open. */
    private String list() {
        // The settings editor still holds the last profile's text while the new UUID is in flight.
        return profile == null ? Objects.requireNonNullElse(pending, "") : settings.get(ITEMS);
    }

    private void toggle(String key) {
        if (!key.isEmpty()) alerts.urgent(change(key, 1), 2);
    }

    /** Puts an item on the list or takes it off, and says so. */
    private String change(String key, long amount) {
        String name = ShoppingListBook.name(prices, key);
        var next = ShoppingListBook.toggle(settings.get(ITEMS), key, name, amount);
        if (next.isEmpty()) return "The shopping list holds " + ShoppingListBook.MOST + " items";
        settings.set(ITEMS, next.get().text());
        panels.refresh();
        return name + (next.get().pinned() ? " is on the shopping list" : " is off the shopping list");
    }

    /** The key over an item in any menu, a Forge recipe's too. */
    private void pick(ItemKeyPressed event) {
        String name = WikiTitles.clean(event);
        String key = event.item().map(prices::priceKey).filter(id -> !id.isBlank())
                .or(() -> prices.idForName(name)).orElse(null);
        alerts.urgent(key == null ? name.isEmpty() ? "Point at an item" : name + " can't go on the shopping list"
                : change(key, 1), 2);
    }

    /** {@code /sbu buy Enchanted Bread 64}, another amount to change it, the same again to take it off, or {@code clear}. */
    @Override public String run(String input) {
        if (input.isEmpty()) return settings.get(ITEMS).isBlank() ? "Name an item, then how many" : "Shopping list: "
                + String.join(", ", ShoppingListBook.resolve(settings.get(ITEMS), prices, recipes).goals().stream()
                .map(g -> ShoppingListCard.count(g.amount()) + "× " + ShoppingListBook.name(prices, g.key())).toList());
        if (input.equalsIgnoreCase("copy")) {
            if (previous == null || previous.leaves().isEmpty()) return "Nothing left to buy";
            return clipboard.write(previous.leaves().stream().map(l -> l.units() + "x " + l.name())
                    .collect(java.util.stream.Collectors.joining("\n"))) ? "Shopping list copied" : "Clipboard unavailable";
        }
        if (input.equalsIgnoreCase("sources")) return sources.open();
        if (input.equalsIgnoreCase("clear")) {
            settings.set(ITEMS, "");
            return "Shopping list cleared";
        }
        var amount = java.util.regex.Pattern.compile("(?<name>.+?)[ :](?<count>[\\d.,]+[kKmMbB]?)").matcher(input);
        // A name may end in a number, so the whole text goes first.
        String name = input;
        long count = 1;
        boolean counted = false;
        var book = ShoppingListBook.resolve(ShoppingListBook.targetKey(input), prices, recipes);
        if (book.goals().isEmpty() && amount.matches()) {
            counted = true;
            name = amount.group("name");
            count = PinList.parse("x:" + amount.group("count")).pins().stream().findFirst()
                    .map(PinList.Pin::goal).filter(OptionalLong::isPresent).map(OptionalLong::getAsLong)
                    .orElseThrow(() -> new IllegalArgumentException("How many? " + amount.group("count")));
            book = ShoppingListBook.resolve(ShoppingListBook.targetKey(name), prices, recipes);
        }
        if (book.goals().isEmpty()) return "Unknown item: " + name;
        String key = book.goals().getFirst().key();
        // An amount on a listed item changes it; only the same line again takes it off.
        if (counted) {
            String listed = ShoppingListBook.name(prices, key);
            var resized = ShoppingListBook.resize(settings.get(ITEMS), key, listed, count);
            if (resized.isPresent()) {
                settings.set(ITEMS, resized.get());
                panels.refresh();
                return listed + ": " + ShoppingListCard.count(count) + " on the shopping list";
            }
        }
        return change(key, count);
    }

    @Override public List<String> suggest(String typed) {
        if (typed.length() < 2) return List.of("clear", "copy", "sources");
        return RecipeBook.suggestions(recipes, prices, typed);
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
            String stored = pending == null ? ShoppingListBook.restore(tracker) : pending;
            String text = ShoppingListBook.join(tracker, stored, settings.get(PLANS));
            if (pending != null || !text.equals(stored)) ShoppingListBook.save(tracker, text);
            if (!settings.get(PLANS).isBlank()) ShoppingListBook.joined(tracker);
            pending = null;
            if (!text.equals(settings.get(ITEMS))) settings.set(ITEMS, text);
            synced.text = settings.get(ITEMS);
        }
        dirty = baseline = true;
        steps.refresh(false);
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
        steps.needs(null);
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
        String items = list();
        if (items.isBlank()) return;
        if (!dirty && recipeVersion == recipes.version() && costVersion == costs.version()
                && previous != null && previous.npc() == (prices.valuation() == Valuation.NPC)) return;
        dirty = false;
        recipeVersion = recipes.version();
        costVersion = costs.version();
        var book = ShoppingListBook.resolve(items, prices, recipes);
        var snapshot = sacks;
        long now = clock.millis();
        var stock = CraftPlanner.stock(steps.book(), steps.open(), inventory, snapshot, now, settings.get(LORE_MINUTES));
        var inputs = new ShoppingListPlan.Inputs(recipes, prices, costs, key -> {
            String name = ShoppingListBook.name(prices, key);
            var held = stock.apply(new CraftPlanBook.Item(name, Optional.of(key)));
            if (snapshot == null) return held;
            var entry = snapshot.forItem(key).or(() -> snapshot.forName(name));
            if (entry.isEmpty() || entry.get().readMillis() < 0) return held;
            return new CraftPlanner.Stock(held.amount(), held.mark(),
                    SackCard.age(Math.max(0, now - entry.get().readMillis())));
        }, settings.get(PRICE).equals("order"), settings.get(DEPTH).intValue(),
                key -> stored(values.get(StorageStock.STOCK).map(StorageStock::pages).orElse(List.of()), key),
                settings.get(MAKE).equals("craft"), ForgeTime.of(values),
                new CraftAccess(values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE), steps.book()));
        var plan = sources.placed(inputs.plan(book));
        if (plan.targets().isEmpty()) {
            clear();
            previous = plan;
            return;
        }
        panel = new ShoppingListPanel(inputs, plan, sources::placed,
                plan.npc() && !plan.leaves().isEmpty() ? where : Element.EMPTY);
        panels.refresh();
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
                values.get(SkyblockValues.ISLAND).orElse(""),
                currency -> ShopOffer.balance(values, currency), settings.get(COST));
        steps.needs(plan);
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
                // CraftSteps counts the same item to the same end.
                String news = OneVoice.crafted(target.name());
                if (settings.get(LINE) && !(target.done() && voice.told(news))) {
                    alerts.asked(target.name() + (target.done() ? " done" : " ready to craft"), 3);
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
