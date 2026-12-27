package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

@RegisterFeature(id = "foraging.coupons")
public final class Coupons implements Feature {
    private static final String PREFIX = "foraging.coupons.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 6, 1, 14).onlyIf(PANEL);
    public static final Setting<String> PRICE = Setting.choice(PREFIX + "price", "instant", "instant", "offer");
    public static final Setting<Boolean> BASELINE = Setting.toggle(PREFIX + "baseline", true).onlyIf(PANEL);

    public static final ValueKey<String> SHOP = ValueKey.of("foraging.coupon_shop", String.class);
    public static final ValueKey<String> BEST = ValueKey.of("foraging.coupon_best", String.class);
    public static final ValueKey<Double> RATE = ValueKey.of("foraging.coupon_best_rate", Double.class);
    public static final ValueKey<Double> SELL = ValueKey.of("foraging.coupon_sell_rate", Double.class);
    public static final ValueKey<Long> OWNED = ValueKey.of("foraging.coupon_owned", Long.class);
    public static final ValueKey<Long> AFFORDABLE = ValueKey.of("foraging.coupon_affordable", Long.class);

    private ValuePublisher<String> shop, best;
    private ValuePublisher<Double> rate, sell;
    private ValuePublisher<Long> owned, affordable;
    private Settings settings;
    private Prices prices;
    private BazaarTax tax;
    private Triggers triggers;
    private Values values;
    private InventorySnapshot inventory;
    private MenuContents last;
    private CouponRead page;
    private Element card = Element.EMPTY;
    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();
    private SlotOverlays slots;
    private Id owner;
    private Subscription mark = () -> {};
    private Subscription panels;
    private boolean fired, waiting;

    private void mark(SkyblockItem reward) {
        mark.close();
        if (reward == null) {
            mark = () -> {};
            return;
        }
        // Menu lore loses private-use icons and trailing spaces. Only use it to resolve duplicate offers.
        boolean duplicate = page.trades().stream().map(CouponRead.Trade::item).anyMatch(other ->
                other != reward && other.id().equals(reward.id()) && other.name().equals(reward.name())
                        && other.count() == reward.count());
        mark = slots.addMenuSlots(owner, (item, menu) -> {
            if (last == null || !menu.equals(last.menu().orElse(null))
                    || item.skyblockId().filter(reward.id()::equals).isEmpty()
                    || item.count() != reward.count() || !item.name().equals(reward.name())
                    || (duplicate && !item.lore().equals(reward.lore()))) return Optional.empty();
            return Optional.of(SlotDecoration.highlight(0x4435C987));
        });
    }

    @Override public void activate(FeatureContext context) {
        slots = context.service(SlotOverlays.class);
        owner = context.featureId();
        context.own(() -> mark.close());
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        tax = context.service(BazaarTax.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        shop = context.own(values.publish(SHOP));
        best = context.own(values.publish(BEST));
        rate = context.own(values.publish(RATE));
        sell = context.own(values.publish(SELL));
        owned = context.own(values.publish(OWNED));
        affordable = context.own(values.publish(AFFORDABLE));
        panels = context.service(MenuPanels.class).add(context.featureId(), this::panel, e -> Optional.ofNullable(parts.get(e)));
        context.own(() -> panels.close());
        context.on(MenuChanged.class, event -> {
            if (event.opened() || event.menu().isEmpty()) {
                waiting = false;
                clear();
            }
        });
        context.on(GameContextChanged.class, event -> {
            inventory = null;
            // The previous menu can survive a warp until its close packet arrives.
            waiting = event.previous().onSkyblock() && context.service(SkyblockState.class).menu().isPresent();
            clear();
        });
        context.on(InventorySnapshot.class, next -> {
            inventory = next;
            refresh(context);
        });
        context.own(values.observe(SackStock.STOCK, ignored -> refresh(context)));
        context.on(PricesUpdated.class, ignored -> refresh(context));
        context.own(values.observe(BazaarTax.PERCENT, ignored -> refresh(context)));
        context.own(values.observe(AuctionFees.CLAIM_PERCENT, ignored -> refresh(context)));
        for (var setting : List.of(PANEL, ROWS, PRICE, BASELINE))
            context.own(settings.onChange(setting, ignored -> refresh(context)));
    }

    private void clear() {
        mark(null);
        parts.clear();
        last = null;
        page = null;
        fired = false;
        card = Element.EMPTY;
        shop.clear();
        best.clear();
        rate.clear();
        sell.clear();
        owned.clear();
        affordable.clear();
    }

    private Element panel(MenuContents contents) {
        if (waiting) return Element.EMPTY;
        if (contents.equals(last)) return card;
        var next = CouponRead.read(contents).orElse(null);
        if (page != null && (next == null || !next.shop().equals(page.shop()))) clear();
        last = contents;
        page = next;
        if (page != null) update();
        return card;
    }

    private void refresh(FeatureContext context) {
        if (page == null) return;
        update();
        panels.close();
        panels = context.service(MenuPanels.class).add(context.featureId(), this::panel, e -> Optional.ofNullable(parts.get(e)));
    }

    private OptionalLong balance() {
        if (inventory == null) return OptionalLong.empty();
        String id = page.id();
        long count = inventory.slots().values().stream().filter(i -> id.equals(i.id())).mapToLong(SkyblockItem::count).sum();
        long sacks = values.get(SackStock.STOCK).flatMap(stock -> stock.forItem(id)).filter(SackStock.Entry::exact)
                .map(SackStock.Entry::amount).orElse(0L);
        return OptionalLong.of(count + sacks);
    }

    private void update() {
        var rates = CouponRates.price(page, prices, settings.get(PRICE).equals("offer"), tax.points(),
                AuctionFees.claimRate(values), balance());
        parts.clear();
        card = settings.get(PANEL) && !page.trades().isEmpty()
                ? CouponCard.build(rates, settings.get(ROWS).intValue(), settings.get(BASELINE), parts) : Element.EMPTY;
        shop.set(page.shop());
        rates.sell().ifPresentOrElse(sell::set, sell::clear);
        rates.owned().ifPresentOrElse(owned::set, owned::clear);
        if (rates.owned().isPresent()) affordable.set(rates.affordable());
        else affordable.clear();
        var first = rates.best().orElse(null);
        // Green says buy this: never on a page where even the best reward loses coins.
        mark(first == null || first.rate().orElseThrow() <= 0 ? null : first.item());
        if (first == null) {
            best.clear();
            rate.clear();
            return;
        }
        best.set(first.name());
        rate.set(first.rate().orElseThrow());
        if (!fired) {
            fired = true;
            triggers.fire(Id.of("foraging.coupon_shop_read"), Map.of("shop", page.shop(), "best", first.name(),
                    "rate", first.rate().orElseThrow(), "sell_rate", rates.sell().orElse(-1), "affordable", rates.affordable()));
        }
    }
}
