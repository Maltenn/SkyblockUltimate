package io.github.maltenn.skyblockultimate.features.items;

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
import java.util.function.Function;
import static io.github.maltenn.skyblockultimate.features.items.ShopPricer.ShopQuote;

/**
 * Reads costs from lore so changing stock needs no update. Both sides use the same price
 * mode net of Bazaar tax or auction fees. Profit requires every price. What costs Bits is left to everyday.bits.
 */
@RegisterFeature(id = "items.npc_shop")
public final class NpcShopProfit implements Feature {
    private static final String PREFIX = "items.npc_shop.";
    private static final Setting<Boolean> COUPONS = Setting.toggle("foraging.coupons.enabled", true);
    private static final Setting<Boolean> COUPON_PANEL = Setting.toggle("foraging.coupons.panel", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> SLOT_TEXT = Setting.toggle(PREFIX + "slot_text", true);
    /** The shops of the Garden card, on any of their pages: "(1/2) SkyMart Farming Essentials". */
    private static final java.util.regex.Pattern GARDEN_SHOP =
            java.util.regex.Pattern.compile("(?:\\(\\d+/\\d+\\) )?(?:Anita|SkyMart .+|Pesthunter's Wares)");
    private static final Setting<Boolean> GARDEN = Setting.toggle("garden.shops.enabled", true);
    private static final Setting<Boolean> GARDEN_PANEL = Setting.toggle("garden.shops.panel", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 8, 1, 20).onlyIf(PANEL);
    public static final Setting<String> PRICE_MODE = Setting.choice(PREFIX + "price_mode", "instant", "instant", "offer");
    public static final Setting<Long> MIN_PROFIT = Setting.wholeNumber(PREFIX + "min_profit", 10000, 0, 100000000);

    /** What the player holds of each cost, and how often a trade can be paid now. */
    public static final Setting<Boolean> STOCK = Setting.toggle(PREFIX + "stock", true);

    public static final ValueKey<Long> AFFORDABLE = ValueKey.of("items.npc_shop_affordable", Long.class);
    public static final ValueKey<String> NAME = ValueKey.of("items.npc_shop_name", String.class);
    public static final ValueKey<String> BEST = ValueKey.of("items.npc_shop_best", String.class);
    public static final ValueKey<Long> BEST_PROFIT = ValueKey.of("items.npc_shop_best_profit", Long.class);
    public static final ValueKey<Long> PROFITABLE = ValueKey.of("items.npc_shop_profitable", Long.class);
    public static final ValueKey<Long> PRICED = ValueKey.of("items.npc_shop_priced", Long.class);
    public static final ValueKey<Long> TRADES = ValueKey.of("items.npc_shop_trades", Long.class);

    private static final String PAYABLE = "\u2714";

    private Settings settings;
    private Prices prices;
    private ItemUpgrades list;
    private BazaarTax tax;
    private Values values;
    private Triggers triggers;
    private SlotOverlays overlays;
    private Id owner;
    private ValuePublisher<String> name, best;
    private ValuePublisher<Long> bestProfit, profitable, priced, trades;
    private ValuePublisher<Long> affordable;
    private ShopStock stock;
    private Subscription slots, panels, following;
    private MenuContents last;
    private Element card;
    private Map<Integer, SlotDecoration> marks = Map.of();
    /** Lines for trades whose icon is no SkyBlock item, such as a Safari Ticket: slot, then its line. */
    private Map<Integer, List<Tooltips.MenuLine>> icons = Map.of();
    private boolean fired;

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        list = ItemValue.upgrades(context);
        tax = context.service(BazaarTax.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        overlays = context.service(SlotOverlays.class);
        name = context.own(values.publish(NAME));
        best = context.own(values.publish(BEST));
        bestProfit = context.own(values.publish(BEST_PROFIT));
        profitable = context.own(values.publish(PROFITABLE));
        priced = context.own(values.publish(PRICED));
        trades = context.own(values.publish(TRADES));
        affordable = context.own(values.publish(AFFORDABLE));
        stock = new ShopStock(values);
        context.on(InventorySnapshot.class, stock::snapshot);
        // The first profile line of a connection comes after its inventory: only a switch makes that one wrong.
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) stock.reset();
        });
        for (var key : List.of(SackStock.STOCK, SkyblockValues.PURSE, SkyblockValues.BRASS, Essence.BALANCES)) {
            context.own(values.observe(key, ignored -> stock.invalidate()));
        }
        for (var key : ShopStock.COUNTED.values()) context.own(values.observe(key, ignored -> stock.invalidate()));
        context.own(context.service(Tooltips.class).addWithShift(owner, this::tooltip));
        context.own(context.service(Tooltips.class).addMenu(owner, (menu, item) -> {
            var lines = icons.get(item.slot());
            return lines != null && settings.get(TOOLTIP) && menu.equals(last.menu().orElseThrow()) ? lines : List.of();
        }));
        context.on(MenuChanged.class, event -> {
            if (event.opened() || event.menu().isEmpty()) clear();
        });
        context.on(GameContextChanged.class, ignored -> clear());
        context.on(PricesUpdated.class, ignored -> refresh(context));
        context.own(values.observe(BazaarTax.PERCENT, ignored -> refresh(context)));
        context.own(values.observe(AuctionFees.CLAIM_PERCENT, ignored -> refresh(context)));
        for (var setting : List.of(TOOLTIP, SLOT_TEXT, PANEL, ROWS, PRICE_MODE, MIN_PROFIT, STOCK,
                COUPONS, COUPON_PANEL, GARDEN, GARDEN_PANEL)) {
            context.own(settings.onChange(setting, ignored -> refresh(context)));
        }
        context.own(() -> {
            clear();
            panels.close();
        });
        refresh(context);
    }

    private void clearValues() {
        name.clear();
        best.clear();
        bestProfit.clear();
        profitable.clear();
        priced.clear();
        trades.clear();
        affordable.clear();
    }

    private void clear() {
        last = null;
        if (following != null) following.close();
        following = null;
        card = null;
        fired = false;
        icons = Map.of();
        stock.menu(null);
        updateMarks(Map.of());
        clearValues();
    }

    private void refresh(FeatureContext context) {
        card = null;
        if (last != null) panel(last);
        if (panels != null) panels.close();
        panels = context.service(MenuPanels.class).add(owner, this::panel);
    }

    private void updateMarks(Map<Integer, SlotDecoration> next) {
        if (marks.equals(next)) return;
        marks = next;
        // Invalidate slot answers cached before the panel saw the new contents.
        if (slots != null) slots.close();
        slots = marks.isEmpty() ? null : overlays.addMenuSlots(owner, (item, menu) ->
                last != null && menu.equals(last.menu().orElseThrow())
                        ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
    }

    private boolean rift() {
        return switch (values.get(SkyblockValues.ISLAND).orElse("")) {
            case "rift", "the_rift" -> true;
            default -> false;
        };
    }

    private ShopPricer pricer() {
        return new ShopPricer(prices, settings.get(PRICE_MODE), tax.points(), AuctionFees.claimRate(values),
                id -> list != null && list.soulbound(id).isPresent());
    }

    private Optional<ShopQuote> quote(ShopPricer pricer, SkyblockItem item) {
        return ShopTrade.read(item, prices::idForName).map(pricer::quote)
                .filter(q -> !q.trade().blocked() || q.value().isPresent());
    }

    /** Whether a cost is a currency that is no item and whose count is known. */
    private boolean counted(ShopTrade trade) {
        return trade.costs().stream().anyMatch(cost -> stock.counter(cost).isPresent());
    }

    private Element panel(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (menu == null || rift() || menu.type().startsWith("bazaar") || menu.type().startsWith("auction")
                || menu.type().equals("community_shop")) {
            if (last != null) clear();
            return Element.EMPTY;
        }
        boolean moved = stock.takeChanged();
        if (card != null && !moved && contents.equals(last)) return card;
        if (last != null && !last.menu().orElseThrow().title().equals(menu.title())) clear();
        last = contents;
        stock.menu(menu);
        boolean own = settings.get(STOCK);
        var pricer = pricer();
        var ranked = new ArrayList<ShopQuote>();
        var next = new HashMap<Integer, SlotDecoration>();
        long minimum = settings.get(MIN_PROFIT);
        boolean showSlots = settings.get(SLOT_TEXT);
        // Terminals and most menus hold no SkyBlock item: nothing to place, sort or publish there.
        if (!contents.items().isEmpty()) TradeSlots.assign(menu, contents.items()).placed().forEach((slot, item) -> {
            if (ChocolateRead.paysChocolate(item)) return;
            quote(pricer, item).ifPresent(q -> {
                ranked.add(q);
                boolean payable = own && stock.times(q.trade()).orElse(0) > 0;
                if (showSlots && q.profit().isPresent()) {
                    var mark = mark(q.profit().getAsDouble(), minimum);
                    next.put(slot, payable ? mark.withCorner(PAYABLE, SlotText.GREEN) : mark);
                } else if (payable) {
                    next.put(slot, SlotDecoration.corner(PAYABLE, SlotText.GREEN));
                }
            });
        });
        icons = own ? icons(menu, next) : Map.of();
        if (!(ranked.isEmpty() && icons.isEmpty()) && own && following == null) following = stock.follow(overlays, owner);
        updateMarks(next);
        if (ranked.size() > 1) ranked.sort(Comparator.comparingDouble((ShopQuote q) -> q.profit().orElse(Double.NEGATIVE_INFINITY))
                .thenComparingDouble(q -> q.perUnit().map(ShopPricer.PerUnit::coins).orElse(Double.NEGATIVE_INFINITY))
                .reversed());
        publish(menu.title(), ranked, minimum);
        // SkyHanni StarlynSisterType.kt, same titles as foraging's menu.foraging.coupon_shop.
        boolean couponCard = (menu.title().equals("Agatha's Shop") || menu.title().equals("Miria's Shop"))
                && settings.get(COUPONS) && settings.get(COUPON_PANEL);
        // Same titles as garden's menu.garden.shops: its card knows what the player's medals, Brass and pests are worth.
        // What costs coins alone is not on it, so that stays here where it earns something.
        boolean gardenCard = GARDEN_SHOP.matcher(menu.title()).matches() && settings.get(GARDEN) && settings.get(GARDEN_PANEL);
        var shown = !gardenCard ? ranked : ranked.stream().filter(q -> q.profit().orElse(0) > 0 && q.profit().getAsDouble() >= minimum
                && q.trade().costs().stream().allMatch(ShopTrade.Coins.class::isInstance)).toList();
        card = shown.isEmpty() || !settings.get(PANEL) || couponCard ? Element.EMPTY
                : NpcShopCard.build(menu.title(), shown, settings.get(ROWS), minimum, pricer.mode(),
                        prices.valuation() == Valuation.NPC, trade -> own ? stock.times(trade) : OptionalLong.empty());
        return card;
    }

    /** The lines for icons that are no SkyBlock item, and their ticks. By index: this runs in every menu. */
    private Map<Integer, List<Tooltips.MenuLine>> icons(Menu menu, Map<Integer, SlotDecoration> next) {
        Map<Integer, List<Tooltips.MenuLine>> lines = Map.of();
        var items = menu.items();
        Function<String, Optional<String>> ids = prices::idForName;
        for (int i = 0; i < items.size(); i++) {
            var icon = items.get(i);
            if (icon.slot() >= menu.slots() || icon.skyblockId().isPresent()) continue;
            var trade = ShopTrade.costs(icon.lore(), ids).orElse(null);
            if (trade == null || !counted(trade)) continue;
            if (stock.times(trade).orElse(0) > 0) next.put(icon.slot(), SlotDecoration.corner(PAYABLE, SlotText.GREEN));
            var line = stockLine(trade).orElse(null);
            if (line == null) continue;
            if (lines.isEmpty()) lines = new HashMap<>();
            lines.put(icon.slot(), List.of(new Tooltips.MenuLine(icon.lore().size() - 1, line)));
        }
        return lines;
    }

    private static SlotDecoration mark(double profit, long minimum) {
        String text = Format.shortNumber(profit);
        if (text.length() > 5) {
            double scale = Math.pow(1000, Math.floor(Math.log10(Math.abs(profit)) / 3));
            text = Format.shortNumber(Math.rint(profit / scale) * scale);
            if (text.length() > 5) text = profit < 0 ? "<-1T" : ">1T";
        }
        return SlotDecoration.text(text, profit >= minimum ? SlotText.GREEN
                : profit <= -minimum ? SlotText.RED : SlotText.WHITE);
    }

    private void publish(String title, List<ShopQuote> ranked, long minimum) {
        long known = ranked.isEmpty() ? 0 : ranked.stream().filter(q -> q.profit().isPresent()).count();
        if (known == 0) {
            clearValues();
            return;
        }
        var first = ranked.getFirst();
        String item = first.trade().item().name();
        long profit = Math.round(first.profit().orElseThrow());
        long count = ranked.stream().filter(q -> q.profit().orElse(Double.NEGATIVE_INFINITY) >= minimum).count();
        name.set(title);
        best.set(item);
        bestProfit.set(profit);
        profitable.set(count);
        priced.set(known);
        trades.set((long) ranked.size());
        if (settings.get(STOCK)) affordable.set(ranked.stream().filter(q -> stock.times(q.trade()).orElse(0) > 0).count());
        else affordable.clear();
        if (!fired && count > 0) {
            fired = true;
            triggers.fire(Id.of("items.npc_shop_profit"),
                    Map.of("shop", title, "item", item, "profit", profit, "profitable", count));
        }
    }

    private List<TooltipLine> tooltip(SkyblockItem item, boolean shift) {
        if (!settings.get(TOOLTIP) || rift()) return List.of();
        var trade = ShopTrade.read(item, prices::idForName).orElse(null);
        if (trade == null || ChocolateRead.paysChocolate(item)) return List.of();
        var q = pricer().quote(trade);
        if (trade.blocked() && q.value().isEmpty()) {
            // Too poor for something nobody sells: only what is missing, and only of a currency the player cannot see.
            return settings.get(STOCK) && counted(trade) ? stockLine(trade).map(List::of).orElse(List.of()) : List.of();
        }
        var lines = new ArrayList<TooltipLine>();
        String resale = q.value().isPresent() ? Format.coins(q.value().getAsDouble()) : "no price";
        if (q.profit().isPresent()) {
            double profit = q.profit().getAsDouble();
            long minimum = settings.get(MIN_PROFIT);
            lines.add(new TooltipLine("Resale " + resale + " · profit " + q.signed(),
                    profit >= minimum ? TooltipLine.GREEN : profit <= -minimum ? TooltipLine.RED : TooltipLine.GRAY));
        } else if (q.value().isEmpty()) {
            lines.add(new TooltipLine("Resale: no price", TooltipLine.GRAY));
        } else if (!q.missing().stream().allMatch(name -> q.perUnit().filter(per -> per.name().equals(name)).isPresent())) {
            // Where the one without a price is the one below, that line says what it brings.
            lines.add(new TooltipLine("Resale " + resale + " · no price for " + String.join(", ", q.missing()),
                    TooltipLine.GRAY));
        }
        q.perUnit().ifPresent(per -> lines.add(new TooltipLine("Per " + per.name() + ": " + Format.coins(per.coins())
                + (per.sells().isPresent() ? " · sells " + Format.coins(per.sells().getAsDouble()) : ""), TooltipLine.AQUA)));
        boolean own = settings.get(STOCK);
        if (own) stockLine(q.trade()).ifPresent(lines::add);
        if (shift) {
            if (!q.trade().readable()) lines.add(new TooltipLine("Cost not readable", TooltipLine.GRAY));
            for (var cost : q.trade().costs()) {
                String text = switch (cost) {
                    case ShopTrade.Coins c -> "Coins: " + Format.coins(c.coins());
                    case ShopTrade.Material m -> m.name() + (m.amount() == 1 ? "" : " ×" + Format.shortNumber(m.amount()))
                            + ": " + (q.totals().containsKey(m) ? Format.coins(q.totals().get(m)) : "no price");
                };
                var held = own ? stock.held(cost).map(h -> " · have " + h.text()).orElse("") : "";
                lines.add(new TooltipLine(text + held, TooltipLine.GRAY));
            }
            if (q.value().isPresent()) lines.add(new TooltipLine("Sells for " + resale + " (" + q.source() + ")", TooltipLine.GRAY));
        }
        return lines;
    }

    /** One line on whether the player can pay: how often, or what is missing. A currency that is no item is counted here. */
    private Optional<TooltipLine> stockLine(ShopTrade trade) {
        var times = stock.times(trade);
        if (times.orElse(0) > 0) {
            return Optional.of(new TooltipLine("You can buy " + Essence.number(times.getAsLong()) + have(trade), TooltipLine.GREEN));
        }
        var missing = new ArrayList<String>();
        var counts = new ArrayList<String>();
        for (var cost : trade.costs()) {
            var held = stock.held(cost).orElse(null);
            double need = ShopStock.need(cost);
            if (held == null || held.mark().equals("?") || held.amount() >= need) continue;
            if (!(cost instanceof ShopTrade.Material m)) {
                missing.add(Format.coins(need - held.amount()) + " coins");
                counts.add("");
                continue;
            }
            long lacking = (long) need - held.amount();
            boolean counted = stock.counter(cost).isPresent();
            missing.add(Essence.number(lacking) + " " + (counted ? named(m, lacking) : m.name()));
            counts.add(counted ? "have " + Essence.number(held.amount()) : "");
        }
        if (missing.isEmpty()) return Optional.empty();
        // Each count beside its own currency, or it reads as if it counted the coins.
        for (int i = 0; i < missing.size(); i++) {
            String have = counts.get(i);
            if (!have.isEmpty()) missing.set(i, missing.get(i) + (missing.size() == 1 ? " · " + have : " (" + have + ")"));
        }
        return Optional.of(new TooltipLine("Missing " + String.join(", ", missing), TooltipLine.RED));
    }

    private static String named(ShopTrade.Material m, long amount) {
        return m.name() + (amount != 1 && !m.name().endsWith("s") ? "s" : "");
    }

    /** How many of its one counted currency the player has, by name when the trade costs something else too. */
    private String have(ShopTrade trade) {
        String text = "";
        for (var cost : trade.costs()) {
            var count = stock.counter(cost);
            if (count.isEmpty() || !(cost instanceof ShopTrade.Material m)) continue;
            if (!text.isEmpty()) return "";
            text = " · have " + Essence.number(count.getAsLong())
                    + (trade.costs().size() == 1 ? "" : " " + named(m, count.getAsLong()));
        }
        return text;
    }
}
