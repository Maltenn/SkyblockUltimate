package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.DraconicAltar;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/** Compares after-tax Bazaar proceeds with the NPC payout on any island. */
@RegisterFeature(id = "items.sell_method", enabledByDefault = false)
public final class SellMethod implements Feature {
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.sell_method.tooltip", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("items.sell_method.panel", true);
    public static final Setting<Long> TAX_PERCENT = BazaarTax.SETTING;
    public static final Setting<Long> MIN_GAIN_PERCENT = Setting.wholeNumber("items.sell_method.min_gain_percent", 2, 0, 50);
    public static final Setting<Boolean> NPC_ONLY = Setting.toggle("items.sell_method.npc_only", false);

    public static final ValueKey<String> BEST = ValueKey.of("items.sell_method_best", String.class);
    public static final ValueKey<Long> GAIN = ValueKey.of("items.sell_method_gain", Long.class);
    public static final ValueKey<Long> AMOUNT = ValueKey.of("items.sell_method_amount", Long.class);

    /** Bought less often than this in a week, an offer may never fill. */
    private static final long WEEKLY = 10;

    private record Product(String id, String key) {
    }

    private Settings settings;
    private Prices prices;
    private BazaarTax tax;
    private Values values;
    private SkyblockItem hovered;
    private List<TooltipLine> cached;
    private ValuePublisher<String> best;
    private ValuePublisher<Long> gain;
    private ValuePublisher<Long> amount;
    private Map<Integer, SkyblockItem> inventory = Map.of();
    private Optional<Product> product = Optional.empty();
    private long carried;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        tax = context.service(BazaarTax.class);
        values = context.service(Values.class);
        hovered = null;
        context.on(PricesUpdated.class, ignored -> hovered = null);
        context.own(values.observe(DraconicAltar.TOOLTIP, ignored -> hovered = null));
        context.own(settings.onChange(NPC_ONLY, ignored -> hovered = null));
        context.own(settings.onChange(PriceTooltips.STACK, ignored -> hovered = null));
        best = context.own(values.publish(BEST));
        gain = context.own(values.publish(GAIN));
        amount = context.own(values.publish(AMOUNT));
        context.own(context.service(Tooltips.class).add(context.featureId(), this::tooltip));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
        context.on(MenuChanged.class, change -> {
            product = change.menu().flatMap(menu -> resolve(menu, List.of()));
            refresh();
        });
        context.on(InventorySnapshot.class, snapshot -> {
            inventory = snapshot.slots();
            if (product.isPresent()) {
                refresh();
            }
        });
        context.own(values.observe(BazaarTax.PERCENT, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.PROFILE_MODE, ignored -> refresh()));
        context.own(settings.onChange(MIN_GAIN_PERCENT, ignored -> refresh()));
    }

    private Optional<SellQuote> quote(Product item, long count, OptionalDouble npc) {
        // Without a Bazaar there is one way to sell, and the price line already says what it pays.
        if (prices.valuation() == Valuation.NPC) return Optional.empty();
        return SellQuote.quote(moves(item.key(), count) ? prices.bazaarBuy(item.key()) : OptionalDouble.empty(),
                prices.bazaarSell(item.key()), npc, count, tax.rate(), settings.get(MIN_GAIN_PERCENT));
    }

    /** Where fewer are bought in a week than are sold here, or hardly any, an offer's price is only a wish. */
    private boolean moves(String key, long count) {
        return prices.bazaarBook(key).map(book -> book.instantBuysWeek() >= Math.max(WEEKLY, count)).orElse(true);
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!settings.get(TOOLTIP)) {
            return List.of();
        }
        if (!DraconicAltar.small(item.id())) return saleLines(item, false);
        if (!item.equals(hovered)) {
            cached = saleLines(item, true);
            hovered = item;
        }
        return cached;
    }

    private List<TooltipLine> saleLines(SkyblockItem item, boolean small) {
        long count = settings.get(PriceTooltips.STACK) ? Math.max(1, item.count()) : 1;
        OptionalDouble npc = prices.npcSell(item.id());
        Optional<SellQuote> result = quote(new Product(item.id(), prices.priceKey(item)), count, npc);
        if (small && npc.isPresent() && result.map(q -> q.best().equals(SellQuote.NPC)).orElse(true)) {
            var fees = SaleFees.of(values);
            double altar = DraconicAltar.proceeds(item.id(), prices, fees);
            if (altar > npc.getAsDouble() && altar > fees.afterBin(prices.lowestBin(item.id()).orElse(0))) {
                if (values.get(DraconicAltar.TOOLTIP).orElse(false)) return List.of();
                return List.of(new TooltipLine("Draconic Altar: " + Format.coins(altar * count)
                        + " after tax vs NPC " + Format.coins(npc.getAsDouble() * count), TooltipLine.GREEN));
            }
        }
        if (result.isEmpty()) {
            if (npc.isPresent() && settings.get(NPC_ONLY)) {
                return List.of(new TooltipLine("Best sale: NPC " + Format.coins(npc.getAsDouble() * count), TooltipLine.GREEN));
            }
            return List.of();
        }
        SellQuote q = result.get();
        boolean instant = q.best().equals(SellQuote.INSTANT);
        String text = "Best sale: " + label(q.best()) + " " + Format.coins(q.total());
        if (!instant && q.gain() > 0) {
            String other = q.best().equals(SellQuote.NPC) ? "Bazaar" : q.second().equals(SellQuote.INSTANT) ? "instant" : comparison(q.second());
            text += " (+" + Format.coins(q.gain()) + " vs " + other + ")";
        }
        return List.of(new TooltipLine(text, instant ? TooltipLine.GRAY : TooltipLine.GREEN));
    }

    private Optional<Product> resolve(Menu menu, List<SkyblockItem> items) {
        if (!menu.type().equals("bazaar_item") || menu.titleDetail().isEmpty()) {
            return Optional.empty();
        }
        String name = menu.titleDetail().get();
        for (SkyblockItem item : items) {
            if (item.name().equalsIgnoreCase(name) && !item.id().isBlank()) {
                return Optional.of(new Product(item.id(), prices.priceKey(item)));
            }
        }
        return menu.item(name).flatMap(MenuItem::skyblockId).filter(id -> !id.isBlank())
                .or(() -> prices.idForName(name)).map(id -> new Product(id, id));
    }

    private Optional<SellQuote> refresh() {
        hovered = null;
        Optional<SellQuote> result = product.flatMap(item -> {
            carried = inventory.values().stream().filter(stack -> prices.priceKey(stack).equals(item.key()))
                    .mapToLong(SkyblockItem::count).sum();
            return quote(item, Math.max(1, carried), prices.npcSell(item.id()));
        });
        if (result.isPresent()) {
            SellQuote q = result.get();
            amount.set(carried);
            gain.set(Math.round(q.gain()));
            best.set(q.best());
        } else {
            best.clear();
            gain.clear();
            amount.clear();
        }
        return result;
    }

    private Element panel(MenuContents contents) {
        product = contents.menu().flatMap(menu -> resolve(menu, contents.items()));
        Optional<SellQuote> result = refresh();
        if (!settings.get(PANEL) || result.isEmpty()) {
            return Element.EMPTY;
        }
        SellQuote q = result.get();
        List<Element> rows = new ArrayList<>();
        rows.add(row(SellQuote.INSTANT, q.instant(), q.best()));
        boolean slow = product.filter(item -> !moves(item.key(), Math.max(1, carried))).isPresent();
        rows.add(slow ? Ui.row(label(SellQuote.OFFER), "few buyers") : row(SellQuote.OFFER, q.offer(), q.best()));
        rows.add(row(SellQuote.NPC, q.npc(), q.best()));
        if (q.gain() > 0) {
            rows.add(Ui.row("+" + Format.coins(q.gain()), "vs " + comparison(q.second())));
        }
        return Ui.card(Ui.header(null, "Sell", Ui.value(carried == 0 ? "each" : "×" + carried)), rows);
    }

    private static Element row(String method, OptionalDouble total, String winner) {
        return Ui.row(label(method) + (method.equals(winner) ? " · best" : ""), total.isPresent() ? Format.coins(total.getAsDouble()) : "No price",
                method.equals(winner) ? Tone.SUCCESS : Tone.NEUTRAL);
    }

    private static String label(String method) {
        return switch (method) {
            case SellQuote.INSTANT -> "Instant sell";
            case SellQuote.OFFER -> "Sell offer";
            default -> "NPC";
        };
    }

    private static String comparison(String method) {
        return switch (method) {
            case SellQuote.INSTANT -> "instant sell";
            case SellQuote.OFFER -> "sell offer";
            default -> "NPC";
        };
    }
}
