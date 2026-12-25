package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.InstantSource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@RegisterFeature(id = "items.bazaar_graph")
public final class BazaarGraph implements Feature {
    private static final String ID = "items.bazaar_graph";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> REFRESH = Setting.toggle(ID + ".refresh", true).more();
    public static final Setting<Boolean> HISTORY = Setting.toggle(ID + ".history", true);
    public static final Setting<String> WINDOW = Setting.choice(ID + ".window", "24h", "6h", "24h", "7d", "30d");
    public static final Setting<String> SERIES = Setting.choice(ID + ".series", "sell", "sell", "buy");
    public static final Setting<Long> DEPTH_ROWS = Setting.wholeNumber(ID + ".depth_rows", 5, 0, 10);
    public static final Setting<Long> FRESH_MINUTES = Setting.wholeNumber(ID + ".fresh_minutes", 15, 1, 60);
    public static final Setting<Boolean> OWN_ORDERS = Setting.toggle(ID + ".own_orders", true).more();
    public static final Setting<Boolean> VOLUME = Setting.toggle(ID + ".volume", true).more();
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(ID + ".tooltip", true);

    public static final ValueKey<String> PRODUCT = ValueKey.of(ID + "_product", String.class);
    public static final ValueKey<Double> CHANGE = ValueKey.of(ID + "_change_percent", Double.class);
    public static final ValueKey<Double> SPREAD = ValueKey.of(ID + "_spread_percent", Double.class);
    public static final ValueKey<Long> BUY_DEPTH = ValueKey.of(ID + "_buy_depth", Long.class);
    public static final ValueKey<Long> SELL_DEPTH = ValueKey.of(ID + "_sell_depth", Long.class);

    public static final ValueKey<Long> PRICE_AGE = ValueKey.of(ID + "_price_age", Long.class);
    public static final ValueKey<Long> REFRESH_IN = ValueKey.of(ID + "_refresh_in", Long.class);

    private final LinkedHashMap<String, List<TooltipLine>> tips = new LinkedHashMap<>();
    private Settings settings;
    private InstantSource clock;
    private Prices prices;
    private BazaarTax tax;
    private Tracker watch;
    private ValuePublisher<String> product;
    private ValuePublisher<Double> change, spread;
    private ValuePublisher<Long> buyDepth, sellDepth, priceAge, refreshIn;
    private BazaarGraphView view;
    private BazaarFreshness freshness;
    private Menu page;
    private String saved;
    private Element panel = Element.EMPTY;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        tax = context.service(BazaarTax.class);
        watch = context.service(Trackers.class).tracker(Id.of("items.bazaar_watch"));
        Values values = context.service(Values.class);
        page = null;
        view = null;
        freshness = null;
        panel = Element.EMPTY;
        priceAge = context.own(values.publish(PRICE_AGE));
        refreshIn = context.own(values.publish(REFRESH_IN));
        product = context.own(values.publish(PRODUCT));
        change = context.own(values.publish(CHANGE));
        spread = context.own(values.publish(SPREAD));
        buyDepth = context.own(values.publish(BUY_DEPTH));
        sellDepth = context.own(values.publish(SELL_DEPTH));
        context.own(context.service(MenuPanels.class).add(context.featureId(),
                contents -> page == contents.menu().orElse(null) ? panel : Element.EMPTY, this::part));
        context.own(context.service(Tooltips.class).add(context.featureId(), this::tooltip));
        context.on(MenuChanged.class, event -> menu(event.menu().orElse(null)));
        context.on(PricesUpdated.class, event -> {
            if (event.source() == PricesUpdated.Source.BAZAAR) {
                tips.clear();
                if (page != null) refresh();
            }
        });
        for (var setting : List.of(PANEL, REFRESH, HISTORY, WINDOW, SERIES, DEPTH_ROWS, FRESH_MINUTES, OWN_ORDERS, VOLUME, TOOLTIP))
            context.own(settings.onChange(setting, ignored -> {
                if (setting == SERIES) tips.clear();
                if (page != null) refresh();
            }));
        context.own(values.observe(BazaarTax.PERCENT, ignored -> {
            if (page != null) refresh();
        }));
        // Tracker labels have no change event. Compare the saved string without decoding on unchanged ticks.
        context.scheduler().every(20, () -> {
            if (page == null) return;
            if (!Objects.equals(saved, orders())) refresh();
            else if (view != null) updateTime(BazaarFreshness.at(view.fetched(),
                    prices.bazaarRefresh().orElse(null), clock.instant()));
        });
        menu(context.service(SkyblockState.class).menu().orElse(null));
    }

    private Optional<PanelPart> part(Element element) {
        return view == null ? Optional.empty() : Optional.ofNullable(view.tips().get(element))
                .map(tip -> new PanelPart(Optional.of(tip), Optional.empty()));
    }

    private void menu(Menu next) {
        if (next != null && (!next.type().equals("bazaar_item")
                || BazaarMenus.view(next).page() != BazaarMenus.Page.PRODUCT)) next = null;
        if (Objects.equals(page, next)) {
            page = next;
            return;
        }
        page = next;
        refresh();
    }

    private String orders() {
        return settings.get(OWN_ORDERS) ? watch.label("book").orElse("") : "";
    }

    private static <T> void publish(ValuePublisher<T> output, T value) {
        if (value == null) output.clear();
        else output.set(value);
    }

    private void refresh() {
        String id = page == null ? null : BazaarMenus.productId(page, prices).orElse(null);
        publish(product, id);
        freshness = null;
        if (id == null) {
            view = null;
            priceAge.clear();
            refreshIn.clear();
            panel = Element.EMPTY;
            change.clear();
            spread.clear();
            buyDepth.clear();
            sellDepth.clear();
            return;
        }
        saved = orders();
        var options = new BazaarGraphView.Options(settings.get(WINDOW), settings.get(SERIES).equals("buy"),
                settings.get(HISTORY), settings.get(DEPTH_ROWS).intValue(), settings.get(FRESH_MINUTES), settings.get(VOLUME));
        view = BazaarGraphView.build(page, id, prices, options, OrderCodec.decode(saved), clock.instant(),
                tax.rate());
        updateTime(view.initial());
        publish(change, view.change());
        publish(spread, view.spread());
        publish(buyDepth, view.buyDepth());
        publish(sellDepth, view.sellDepth());
    }

    private void updateTime(BazaarFreshness next) {
        var old = freshness;
        freshness = next;
        if (old == null || !Objects.equals(old.minutes(), next.minutes())) publish(priceAge, next.minutes());
        if (old == null || !Objects.equals(old.seconds(), next.seconds())) publish(refreshIn, next.seconds());
        if (!settings.get(PANEL)) {
            panel = Element.EMPTY;
            return;
        }
        boolean show = settings.get(REFRESH);
        if (old != null) {
            if (!view.downloaded() || old.display().equals(next.display())) return;
            if (!show && old.display().chip().equals(next.display().chip())
                    && old.display().chipTone() == next.display().chipTone()) return;
        }
        panel = view.panel(next.display(), show);
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (page != null || !settings.get(TOOLTIP)) return List.of();
        String id = prices.priceKey(item);
        var cached = tips.get(id);
        if (cached != null) return cached;
        Duration day = Duration.ofDays(1);
        var chart = BazaarGraphView.chart(prices.bazaarHistory(id, day), day, settings.get(SERIES).equals("buy"),
                clock.instant());
        List<TooltipLine> result = chart == null ? List.of() : List.of(new TooltipLine("Bazaar 24h " + chart.signed()
                + " · low " + Format.coins(chart.low()) + " · high " + Format.coins(chart.high()), TooltipLine.GRAY).asDetail());
        if (tips.size() >= 256) tips.pollFirstEntry();
        tips.put(id, result);
        return result;
    }
}
