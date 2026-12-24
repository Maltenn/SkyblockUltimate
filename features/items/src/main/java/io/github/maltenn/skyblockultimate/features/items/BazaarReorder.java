package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.BazaarMenus.Page;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

@RegisterFeature(id = "items.bazaar_reorder")
public final class BazaarReorder implements Feature, SignSuggestions.Provider {
    private static final String ID = "items.bazaar_reorder";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> BUTTON = Setting.toggle(ID + ".button", true);
    public static final Setting<Boolean> SIGN_AMOUNT = Setting.toggle(ID + ".sign_amount", true);
    public static final Setting<Boolean> SIGN_PRICE = Setting.toggle(ID + ".sign_price", true);
    public static final Setting<Long> KEEP = Setting.wholeNumber(ID + ".keep_minutes", 10, 1, 60);
    public static final ValueKey<String> ITEM = ValueKey.of("items.bazaar_cancelled_item", String.class);
    public static final ValueKey<String> SIDE = ValueKey.of("items.bazaar_cancelled_side", String.class);
    public static final ValueKey<Long> AMOUNT = ValueKey.of("items.bazaar_cancelled_amount", Long.class);
    public static final ValueKey<Double> PRICE = ValueKey.of("items.bazaar_cancelled_price", Double.class);
    public static final ValueKey<Long> SIGN = ValueKey.of("items.bazaar_reorder_sign", Long.class);

    private static final TitleMatch OFFER_TITLE = new TitleMatch(ReorderPatterns.OFFER);
    private static final Setting<Boolean> ENABLED = Setting.toggle(ID + ".enabled", true);
    private static final AcrossWarps<ReorderBook> KEPT = new AcrossWarps<>(ReorderBook::new);
    private ReorderBook book = new ReorderBook();
    private CancelMatch match = new CancelMatch();
    private Settings settings;
    private MenuButtons buttons;
    private Prices prices;
    private InstantSource clock;
    private Triggers triggers;
    private ValuePublisher<String> item, side;
    private ValuePublisher<Long> amount, sign;
    private ValuePublisher<Double> price;
    private CancelledOrder active;
    private String product;
    private Page page = Page.NONE;
    private boolean sellPrice;
    private long productUntil, pageUntil, deadline = Long.MAX_VALUE;
    private List<Suggestion> offer = List.of();
    private List<String> checked;
    private List<Suggestion> cached;

    @Override
    public void activate(FeatureContext context) {
        var owner = context.featureId();
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        buttons = context.service(MenuButtons.class);
        context.scheduler().every(20, this::checkTime);
        var values = context.service(Values.class);
        item = context.own(values.publish(ITEM));
        side = context.own(values.publish(SIDE));
        amount = context.own(values.publish(AMOUNT));
        price = context.own(values.publish(PRICE));
        sign = context.own(values.publish(SIGN));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(id -> book = KEPT.of(values, id));
        context.own(() -> {
            if (!settings.get(ENABLED)) KEPT.of(values).clear();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            book = id.map(profile -> KEPT.of(values, profile)).orElseGet(ReorderBook::new);
            match = new CancelMatch();
            product = null;
            refresh();
        }));
        context.on(MenuChanged.class, this::changed);
        context.on(PricesUpdated.class, e -> {
            if (active != null && e.source() == PricesUpdated.Source.BAZAAR) refresh();
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, OrderPatterns.BUY_CANCEL, m ->
                match.buy(OrderPatterns.number(m.group("coins")), clock.millis()).ifPresent(this::remember)));
        context.own(chat.on(owner, OrderPatterns.SELL_CANCEL, m ->
                match.sell(m.group("item"), Math.round(OrderPatterns.number(m.group("amount"))), clock.millis())
                        .ifPresent(this::remember)));
        context.own(chat.on(owner, OrderPatterns.SETUP, m -> {
            checkTime();
            book.setup(m.group("side").equalsIgnoreCase("Buy Order"), m.group("item")).ifPresent(order -> {
                refresh();
                triggers.fire(Id.of("items.bazaar_reordered"), Map.of("item", order.product(), "side", order.side()));
            });
        }));
        context.own(settings.onChange(BUTTON, ignored -> buttons.invalidate()));
        context.own(settings.onChange(SIGN_AMOUNT, ignored -> refresh()));
        context.own(settings.onChange(SIGN_PRICE, ignored -> refresh()));
        context.own(settings.onChange(KEEP, ignored -> refresh()));
        context.own(context.service(MenuPanels.class).add(owner, contents -> {
            checkTime();
            return active != null && settings.get(PANEL) && contents.menu().filter(BazaarReorder::bazaar).isPresent()
                    ? ReorderCard.draw(active, market(), !offer.isEmpty()) : Element.EMPTY;
        }));
        context.own(buttons.add(owner, this::search));
        context.own(context.service(SignSuggestions.class).add(owner, this));
    }

    private void remember(CancelledOrder order) {
        book.add(order);
        refresh();
        triggers.fire(Id.of("items.bazaar_cancelled"), Map.of("side", order.side(), "item", order.product(),
                "amount", order.amount(), "price", order.price().orElse(0)));
    }

    private static boolean bazaar(Menu menu) {
        return menu.type().startsWith("bazaar") || OrderPatterns.MENU_TITLE.test(menu.title())
                || BazaarMenus.view(menu).page() != Page.NONE || OFFER_TITLE.test(menu.title());
    }

    private List<MenuButton> search(Optional<Menu> menu) {
        checkTime();
        if (active == null || !settings.get(BUTTON) || menu.filter(BazaarReorder::bazaar).isEmpty()) return List.of();
        var view = BazaarMenus.view(menu.orElseThrow());
        if (view.product().filter(active.product()::equalsIgnoreCase).isPresent()) return List.of();
        String name = active.product().replaceAll("[\\p{Cc}\\p{Zl}\\p{Zp}\\u00a7;&]", "").strip();
        if (name.isEmpty() || name.length() > 253) return List.of();
        String label = "Reorder " + name;
        return List.of(new MenuButton("bazaar_reorder", label.substring(0, Math.min(24, label.length())),
                "minecraft:paper", "bz " + name, MenuButtons.State.NORMAL, false));
    }

    private void changed(MenuChanged event) {
        long now = clock.millis();
        if (page == Page.PRODUCT && pageUntil == Long.MAX_VALUE) productUntil = now + 60_000;
        if (event.menu().isEmpty()) {
            pageUntil = now + 10_000;
        } else {
            var menu = event.menu().orElseThrow();
            var view = BazaarMenus.view(menu);
            page = view.page();
            sellPrice = OFFER_TITLE.test(menu.title());
            pageUntil = Long.MAX_VALUE;
            if (page == Page.PRODUCT) {
                product = view.product().orElseThrow();
                productUntil = Long.MAX_VALUE;
            } else if (page != Page.ORDER_AMOUNT && page != Page.ORDER_PRICE && !sellPrice) {
                product = null;
            }
            var resolved = match.menu(menu, now);
            if (resolved.isPresent()) {
                remember(resolved.get());
                return;
            }
        }
        refresh();
    }

    private OptionalDouble market() {
        String id = active.id().isBlank() ? prices.idForName(active.product()).orElse("") : active.id();
        if (id.isBlank()) return OptionalDouble.empty();
        var top = active.buy() ? prices.bazaarSell(id) : prices.bazaarBuy(id);
        return top.orElse(0) > 0 && Double.isFinite(top.getAsDouble()) ? top : OptionalDouble.empty();
    }

    private void checkTime() {
        if (deadline != Long.MAX_VALUE && clock.millis() >= deadline) refresh();
    }

    private void refresh() {
        long now = clock.millis();
        boolean recent = product != null && now < productUntil && now < pageUntil;
        long minutes = settings.get(KEEP);
        var next = book.active(recent ? product : null, now, minutes);
        if (active != next) {
            active = next;
            buttons.invalidate();
            if (active == null) {
                item.clear();
                side.clear();
                amount.clear();
                price.clear();
            } else {
                item.set(active.product());
                side.set(active.side());
                amount.set(active.amount());
                if (active.price().isPresent()) price.set(active.price().getAsDouble());
                else price.clear();
            }
        }
        checked = null;
        offer = recent && active != null && active.product().equalsIgnoreCase(product) ? signOffer() : List.of();
        if (!offer.isEmpty() && (page == Page.ORDER_AMOUNT || page == Page.PRODUCT)) sign.set(active.amount());
        else sign.clear();

        // Refresh only at an expiry boundary so values also disappear while menus are closed.
        deadline = book.nextExpiry(minutes);
        if (recent && active != null) deadline = Math.min(deadline, Math.min(pageUntil, productUntil));
    }

    private List<Suggestion> signOffer() {
        if (page == Page.ORDER_AMOUNT || page == Page.PRODUCT) {
            if (!settings.get(SIGN_AMOUNT) || active.amount() >= 1_000_000_000_000_000L) return List.of();
            return List.of(new Suggestion(Long.toString(active.amount()), "Canceled order"));
        }
        if (!(active.buy() ? page == Page.ORDER_PRICE : sellPrice)
                || !settings.get(SIGN_PRICE) || active.price().isEmpty()) return List.of();
        String text = ReorderCard.decimal(active.price().getAsDouble());
        if (!text.matches("[0-9]{1,15}(?:[.][0-9])?")) return List.of();
        var top = market();
        String label = active.beaten(top) ? "Old price · best now " + ReorderCard.decimal(top.getAsDouble()) : "Old price";
        return List.of(new Suggestion(text, label));
    }

    /** Quantity can win provider dispatch before this feature ever sees the sign. */
    static final class QuantityOffers {
        private final Values values;
        private List<Suggestion> base, joined;
        private List<String> checked;
        private long recovered;
        private boolean buy, applies;

        QuantityOffers(Values values) {
            this.values = values;
        }

        List<Suggestion> join(List<Suggestion> answers, List<String> lines) {
            long count = values.get(SIGN).orElse(0L);
            if (count == 0 || answers.isEmpty()) return answers;
            boolean side = values.get(SIDE).orElse("").equals("buy");
            if (side != buy || !lines.equals(checked)) {
                buy = side;
                checked = List.copyOf(lines);
                applies = amountLines(lines, buy);
            }
            if (!applies) return answers;
            if (base != answers || recovered != count) {
                base = answers;
                recovered = count;
                var first = new Suggestion(Long.toString(count), "Canceled order");
                var list = new ArrayList<Suggestion>();
                list.add(first);
                for (var answer : answers) if (!answer.text().equals(first.text())) list.add(answer);
                joined = List.copyOf(list);
            }
            return joined;
        }
    }

    private static boolean amountLines(List<String> lines, boolean buy) {
        if (lines.isEmpty()) return true;
        if (lines.size() != 4 || !ReorderPatterns.AMOUNT.compiled().matcher(lines.get(2)).matches()) return false;
        var side = ReorderPatterns.SIDE.compiled().matcher(lines.get(3));
        return side.matches() && side.group("side").equals(buy ? "order" : "sell");
    }

    @Override
    public Optional<Suggestion> suggest(List<String> lines) {
        return suggestions(lines).stream().findFirst();
    }

    @Override
    public List<Suggestion> suggestions(List<String> lines) {
        checkTime();
        if (offer.isEmpty()) return List.of();
        if (!lines.equals(checked)) {
            checked = List.copyOf(lines);
            boolean applies = switch (page) {
                case PRODUCT -> !lines.isEmpty() && amountLines(lines, active.buy());
                case ORDER_AMOUNT -> amountLines(lines, active.buy());
                default -> lines.isEmpty() || BazaarMenus.priceSign(lines);
            };
            cached = applies ? offer : List.of();
        }
        return cached;
    }
}
