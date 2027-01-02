package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.AmountPlan.Mode;
import io.github.maltenn.skyblockultimate.features.items.BazaarMenus.Page;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

@RegisterFeature(id = "items.bazaar_quantity")
public final class BazaarQuantity implements Feature {
    private static final String ID = "items.bazaar_quantity";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> SIGN = Setting.toggle(ID + ".sign", true);
    public static final Setting<String> PRESETS = Setting.text(ID + ".presets", "max,space,half,stack");
    public static final Setting<Long> RESERVE_K = Setting.wholeNumber(ID + ".reserve_k", 0, 0, 1_000_000).main();
    public static final Setting<Long> BUDGET_K = Setting.wholeNumber(ID + ".budget_k", 0, 0, 10_000_000);
    public static final Setting<Long> MARGIN_PERCENT = Setting.wholeNumber(ID + ".margin_percent", 4, 0, 10);
    public static final Setting<String> ORDER_PRICE = Setting.choice(ID + ".order_price", "top_plus", "top_plus", "top");

    public static final ValueKey<Long> MAX = ValueKey.of("items.bazaar_max", Long.class);
    public static final ValueKey<String> LIMIT = ValueKey.of("items.bazaar_max_limit", String.class);
    public static final ValueKey<Long> AFFORDABLE = ValueKey.of("items.bazaar_affordable", Long.class);
    public static final ValueKey<Long> SPACE = ValueKey.of("items.bazaar_space", Long.class);
    public static final ValueKey<Long> COST = ValueKey.of("items.bazaar_max_cost", Long.class);
    public static final ValueKey<Double> UNIT_PRICE = ValueKey.of("items.bazaar_unit_price", Double.class);

    private record Product(String name, String id, String key) {}

    private Settings settings;
    private Prices prices;
    private Triggers triggers;
    private InstantSource clock;
    private ValuePublisher<Long> max;
    private ValuePublisher<String> limit;
    private ValuePublisher<Long> affordable;
    private ValuePublisher<Long> space;
    private ValuePublisher<Long> cost;
    private ValuePublisher<Double> unit;
    private long purse;
    private Map<Integer, SkyblockItem> inventory;
    private final Map<String, Integer> stacks = new HashMap<>();
    private Product remembered;
    private Instant validUntil;
    private Product product;
    private Menu current;
    private boolean fired;
    private List<Suggestion> answers = List.of();
    private Instant expires;
    private List<String> checkedLines;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        Values values = context.service(Values.class);
        max = context.own(values.publish(MAX));
        limit = context.own(values.publish(LIMIT));
        affordable = context.own(values.publish(AFFORDABLE));
        space = context.own(values.publish(SPACE));
        cost = context.own(values.publish(COST));
        unit = context.own(values.publish(UNIT_PRICE));
        reset();
        purse = values.get(SkyblockValues.PURSE).orElse(-1L);
        context.own(values.observe(SkyblockValues.PURSE, value -> {
            purse = value.orElse(-1L);
            if (current != null && product != null) {
                calculate(current);
            }
        }));
        context.on(InventorySnapshot.class, snapshot -> {
            inventory = snapshot.slots();
            // InventoryWatch resumes once the player has left the sign screen.
            if (expires != null && checkedLines != null) {
                answers = List.of();
            }
        });
        context.on(GameContextChanged.class, ignored -> reset());
        context.on(MenuChanged.class, this::changed);
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
        context.own(context.service(SignSuggestions.class).add(context.featureId(), new AmountSign(values)));
    }

    private void clearValues() {
        max.clear();
        limit.clear();
        affordable.clear();
        space.clear();
        cost.clear();
        unit.clear();
    }

    private void reset() {
        clearValues();
        remembered = null;
        product = null;
        current = null;
        checkedLines = null;
        inventory = null;
        answers = List.of();
        expires = null;
        fired = false;
    }

    private void changed(MenuChanged change) {
        if (current != null && BazaarMenus.view(current).page() == Page.PRODUCT) {
            validUntil = clock.instant().plusSeconds(60);
        }
        if (change.menu().isEmpty()) {
            clearValues();
            if (current != null && !answers.isEmpty()
                    && change.previous().map(previous -> previous.title().equals(current.title())).orElse(true)) {
                expires = clock.instant().plusSeconds(10);
            } else {
                answers = List.of();
            }
            current = null;
            product = null;
            return;
        }
        if (change.opened()) {
            clearValues();
            answers = List.of();
            expires = null;
            checkedLines = null;
            fired = false;
            product = null;
        }
        current = change.menu().orElseThrow();
        var view = BazaarMenus.view(current);
        switch (view.page()) {
            case PRODUCT -> remembered = resolve(current, List.of(), view.product().orElseThrow());
            case INSTANT -> {
                String name = view.product().orElseThrow();
                if (remembered != null && !remembered.name().equalsIgnoreCase(name)) {
                    remembered = null;
                }
                product = instantProduct(current, List.of(), name);
            }
            case ORDER_AMOUNT -> {
                if (product == null && remembered != null && clock.instant().isBefore(validUntil)) {
                    product = remembered;
                }
            }
            case NONE -> {
                if (!current.type().startsWith("bazaar")) {
                    remembered = null;
                }
            }
            case ORDER_PRICE -> { }
        }
    }

    private Product resolve(Menu menu, List<SkyblockItem> items, String name) {
        for (SkyblockItem item : items) {
            if (item.name().equalsIgnoreCase(name) && !item.id().isBlank()) {
                return new Product(name, item.id(), prices.priceKey(item));
            }
        }
        return menu.item(name).flatMap(MenuItem::skyblockId).filter(id -> !id.isBlank())
                .or(() -> prices.idForName(name)).map(id -> new Product(name, id, id)).orElse(null);
    }

    private Product instantProduct(Menu menu, List<SkyblockItem> items, String name) {
        if (remembered != null && remembered.name().equalsIgnoreCase(name) && clock.instant().isBefore(validUntil)) {
            return remembered;
        }
        return resolve(menu, items, name);
    }

    private Element panel(MenuContents contents) {
        if (contents.menu().isEmpty()) {
            return Element.EMPTY;
        }
        Menu menu = contents.menu().get();
        var view = BazaarMenus.view(menu);
        if (view.page() == Page.PRODUCT) {
            remembered = resolve(menu, contents.items(), view.product().orElseThrow());
            validUntil = clock.instant().plusSeconds(60);
            return Element.EMPTY;
        }
        if (view.page() == Page.INSTANT) {
            product = instantProduct(menu, contents.items(), view.product().orElseThrow());
        } else if (view.page() != Page.ORDER_AMOUNT) {
            return Element.EMPTY;
        }
        return calculate(menu);
    }

    private Element calculate(Menu menu) {
        boolean instant = BazaarMenus.view(menu).page() == Page.INSTANT;
        Mode mode = instant ? Mode.INSTANT : Mode.ORDER;
        if (purse < 0 || product == null) {
            return unavailable(purse < 0 ? "Your coins are not read yet" : "Item not recognized");
        }
        String key = product.key();
        int stack = stacks.getOrDefault(key, product.id().startsWith("ENCHANTMENT_")
                || key.startsWith("ENCHANTMENT_") ? 1 : 64);
        long room = 0;
        long carried = 0;
        long cap = Long.MAX_VALUE;
        boolean estimate = false;
        OptionalDouble price;
        if (instant) {
            var buy = BazaarMenus.instant(menu);
            if (buy.stack() > 0) {
                stack = buy.stack();
                stacks.put(key, stack);
            }
            price = buy.price().isPresent() ? buy.price() : prices.bazaarBuy(key);
            estimate = buy.space().isEmpty();
            if (!estimate) {
                room = buy.space().getAsLong();
            } else if (inventory != null) {
                room = (36L - inventory.size()) * stack;
                for (SkyblockItem item : inventory.values()) {
                    if (prices.priceKey(item).equals(key)) {
                        carried += item.count();
                        room += Math.max(0, stack - item.count());
                    }
                }
            } else {
                return unavailable("Inventory not read yet");
            }
        } else {
            cap = BazaarMenus.cap(menu).orElse(stack == 1 ? 256 : 71_680);
            price = prices.bazaarSell(key);
            if (price.isPresent() && price.getAsDouble() > 0 && Double.isFinite(price.getAsDouble())
                    && settings.get(ORDER_PRICE).equals("top_plus")) {
                price = OptionalDouble.of(BigDecimal.valueOf(price.getAsDouble()).add(BigDecimal.ONE.movePointLeft(1))
                        .doubleValue());
            }
        }
        var plan = AmountPlan.plan(mode, purse, settings.get(RESERVE_K) * 1000, price,
                settings.get(MARGIN_PERCENT), stack, room, cap, carried);
        if (plan.isEmpty()) {
            return unavailable("No price for this item yet");
        }
        AmountPlan p = plan.get();
        var choices = p.choices(settings.get(PRESETS), settings.get(BUDGET_K) * 1000);
        answers = choices.stream().map(c -> new Suggestion(Long.toString(c.amount()), c.label())).toList();
        max.set(p.max());
        limit.set(p.limit());
        affordable.set(p.affordable());
        if (instant) {
            space.set(room);
        } else {
            space.clear();
        }
        cost.set(p.costAtMax());
        unit.set(Math.round(p.unitPrice() * 10) / 10.0);
        String label = instant ? "instant" : "order";
        if (!fired) {
            fired = true;
            triggers.fire(Id.of(ID), Map.of("mode", label, "max", p.max(), "limit", p.limit(), "cost", p.costAtMax()));
        }
        return settings.get(PANEL) ? card(p, label, choices, estimate) : Element.EMPTY;
    }

    /** No amounts to offer: one line says why. */
    private Element unavailable(String reason) {
        clearValues();
        answers = List.of();
        return settings.get(PANEL) ? Ui.card("Amount", Ui.hint(reason)) : Element.EMPTY;
    }

    private Element card(AmountPlan p, String label, List<AmountPlan.Choice> choices, boolean estimate) {
        List<Element> rows = new ArrayList<>();
        if (p.max() == 0) {
            rows.add(Ui.hint(p.limit().equals("space") ? "Inventory full" : "Not enough coins"));
        } else {
            rows.add(Ui.row("Max", AmountPlan.number(p.max())));
            rows.add(Ui.row("Cost", Format.coins(p.costAtMax())));
            rows.add(Ui.row("Purse left", Format.coins(p.purseAfter())));
            rows.add(Ui.row("Limited by", switch (p.limit()) {
                case "purse" -> "your coins";
                case "space" -> "your space";
                default -> "order limit";
            }));
            for (var choice : choices) {
                if (choice.amount() != p.max()) {
                    rows.add(Ui.row(choice.label(), Format.coins(choice.cost())));
                }
            }
            if (settings.get(SIGN) && !choices.isEmpty()) {
                rows.add(Ui.hint("Press Tab in the sign for these"));
            }
        }
        if (estimate) {
            rows.add(Ui.hint("Space is an estimate"));
        }
        prices.bazaarUpdated().map(time -> Duration.between(time, clock.instant()))
                .filter(age -> age.compareTo(Duration.ofMinutes(5)) > 0)
                .ifPresent(age -> rows.add(Ui.hint(age.toMinutes() < 1 ? "Prices just read" : "Prices " + age.toMinutes() + "m old")));
        return Ui.card(Ui.header(null, "Amount", Ui.value(label.equals("instant") ? "instant buy" : "buy order")), rows);
    }

    private final class AmountSign implements SignSuggestions.Provider {
        private final BazaarReorder.QuantityOffers recovery;
        private final Values values;

        AmountSign(Values values) {
            this.values = values;
            recovery = new BazaarReorder.QuantityOffers(values);
        }

        private List<Suggestion> offers(List<String> lines) {
            var base = recovery.join(answers, lines);
            for (var key : List.of(ShoppingListSign.OFFER, ShoppingListSign.ESSENCE)) {
                var list = values.get(key).orElse(null);
                if (list != null) base = list.append(base, lines);
            }
            return base;
        }

        @Override
        public Optional<Suggestion> suggest(List<String> lines) {
            return suggestions(lines).stream().findFirst();
        }

        @Override
        public List<Suggestion> suggestions(List<String> lines) {
            // Sign init can precede delivery of the queued MenuClosed fact by one tick.
            if (answers.isEmpty() || !settings.get(SIGN)) {
                return List.of();
            }
            if (expires != null && !clock.instant().isBefore(expires)) {
                answers = List.of();
                return answers;
            }
            if (lines.equals(checkedLines)) {
                return offers(lines);
            }
            if (checkedLines == null && !lines.isEmpty()) {
                System.getLogger(ID).log(System.Logger.Level.DEBUG, "Bazaar sign lines: {0}", lines);
            }
            checkedLines = List.copyOf(lines);
            if (BazaarMenus.priceSign(lines)) {
                answers = List.of();
            }
            return offers(lines);
        }
    }
}
