package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.EssenceCosts;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Collectors;

@RegisterFeature(id = "items.essence")
public final class Essence implements Feature, Tooltips.ShiftProvider {
    public static final Setting<Boolean> NEXT = Setting.toggle("items.essence.next_star", true);
    public static final Setting<Boolean> MAX = Setting.toggle("items.essence.to_max", true);
    public static final Setting<Boolean> OWNED = Setting.toggle("items.essence.owned", true).more();
    public static final Setting<Boolean> PANEL = Setting.toggle("items.essence.shop_panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber("items.essence.shop_rows", 6, 0, 20).onlyIf(PANEL);
    public static final Setting<Boolean> LORE = Setting.toggle("items.essence.lore_cost", true);
    public static final Setting<Boolean> SHIFT = Setting.toggle("items.essence.shift_only", false);
    public static final Setting<Boolean> ALL_TIERS = Setting.toggle("items.essence.all_tiers", true).more();
    public static final Setting<Boolean> SIGN = Setting.toggle("items.essence.sign", true);
    private static final Setting<Boolean> AUDIT = Setting.toggle("items.upgrade_audit.enabled", true);
    static final Id ENOUGH = Id.of("items.essence_shop_enough");
    static final ValueKey<Long> SHORT = ValueKey.of("items.essence_shop_short", Long.class);
    static final ValueKey<Double> COST = ValueKey.of("items.essence_shop_cost", Double.class);
    static final ValueKey<Long> ALL_SHORT = ValueKey.of("items.essence_shop_all_short", Long.class);
    static final ValueKey<Double> ALL_COST = ValueKey.of("items.essence_shop_all_cost", Double.class);
    /** How long after the shop the Bazaar's amount sign still offers what was missing. */
    private static final long OFFER_MILLIS = 5 * 60_000;
    @SuppressWarnings("unchecked") // Map is immutable and published only by this feature.
    static final ValueKey<Map<String, Long>> BALANCES = ValueKey.of("items.essence_owned",
            (Class<Map<String, Long>>) (Class<?>) Map.class);

    private final Map<String, Long> cached = new HashMap<>();
    private final Map<String, Long> tab = new HashMap<>();
    private ValuePublisher<Map<String, Long>> balances;
    private ValuePublisher<Long> shortage;
    private ValuePublisher<Double> cost;
    private ValuePublisher<Long> allShortage;
    private ValuePublisher<Double> allCost;
    private ValuePublisher<ShoppingListSign> offer;
    private ShoppingListSign sign;
    private InstantSource clock;
    /** What the last essence shop asked for. Kept over a warp, because the way to the Bazaar often is one. */
    private static final class Wish {
        private String type;
        private long total, owned, until;
    }

    private static final Kept<Wish> WISHES = new Kept<>(Wish::new);
    private Wish wish;
    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();
    private Settings settings;
    private SkyblockState state;
    private ItemUpgrades upgrades;
    private Prices prices;
    private Values values;
    private SkyblockItem lastItem;
    private long lastCatalog;
    private boolean lastMarket;
    private List<TooltipLine> starLines;
    private Triggers triggers;
    private EssenceShop shop;
    private boolean fired;

    @Override
    public void activate(FeatureContext context) {
        upgrades = ItemValue.upgrades(context);
        if (upgrades == null) {
            return;
        }
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        state = context.service(SkyblockState.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        for (var setting : List.of(NEXT, MAX, OWNED, AUDIT)) {
            context.own(settings.onChange(setting, value -> lastItem = null));
        }
        context.own(values.observe(AuctionFees.CLAIM_PERCENT, value -> lastItem = null));
        context.own(values.observe(SackStock.STOCK, value -> lastItem = null));
        balances = context.own(values.publish(BALANCES));
        shortage = context.own(values.publish(SHORT));
        cost = context.own(values.publish(COST));
        allShortage = context.own(values.publish(ALL_SHORT));
        allCost = context.own(values.publish(ALL_COST));
        offer = context.own(values.publish(ShoppingListSign.ESSENCE));
        clock = context.service(InstantSource.class);
        sign = new ShoppingListSign(clock, "Missing");
        sign.want(this::wanted, true);
        wish = WISHES.open(context);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            wish = WISHES.of(values);
            offer();
        }));
        context.own(context.service(SignSuggestions.class).add(context.featureId(), lines ->
                settings.get(SIGN) ? sign.suggest(lines) : Optional.empty()));
        context.own(settings.onChange(SIGN, on -> offer()));
        context.on(ProfileChanged.class, e -> {
            lastItem = null;
            // A warp says the profile again without a previous one.
            if (e.previous().isPresent()) {
                WISHES.forget(values);
                wish = WISHES.of(values);
                offer();
            }
            cached.clear();
            tab.clear();
            menu(Optional.empty(), true);
        });
        context.on(TabWidgetChanged.class, e -> {
            if ("Essence".equalsIgnoreCase(e.name())) {
                widget(e.widget());
            }
        });
        context.on(MenuChanged.class, e -> menu(e.menu(), e.opened()));
        context.on(PricesUpdated.class, e -> {
            lastItem = null;
            refresh();
        });
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this));
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents ->
                shop != null && settings.get(PANEL) && contents.menu().isPresent()
                        ? shop.panel(owned(shop.type()), prices, settings.get(ROWS).intValue(), market(),
                                settings.get(ALL_TIERS), parts) : Element.EMPTY,
                element -> Optional.ofNullable(parts.get(element))));
        widget(state.tabList().widget("Essence"));
        menu(state.menu(), true);
        offer();
    }

    /** What is still missing now, so essence bought meanwhile is not offered again. */
    private long wanted(String product) {
        if (wish.type == null || !product.equals("ESSENCE_" + wish.type) || clock.millis() >= wish.until) return 0;
        return Math.max(0, wish.total - tab.getOrDefault(wish.type, wish.owned));
    }

    private void widget(Optional<TabWidget> widget) {
        lastItem = null;
        tab.clear();
        for (String line : widget.map(TabWidget::lines).orElse(List.of())) {
            var match = state.compiled(EssencePatterns.TAB).matcher(line.strip());
            if (match.matches()) {
                var value = EssenceShop.amount(match);
                tab.put(value.type(), value.count());
            }
        }
        refresh();
    }

    private void menu(Optional<Menu> menu, boolean opened) {
        sign.menu(menu.orElse(null), prices);
        shop = menu.flatMap(m -> EssenceShop.read(state, m)).orElse(null);
        if (opened || shop == null) {
            fired = false;
        }
        if (shop != null && shop.header() != null) {
            lastItem = null;
            cached.put(shop.type(), shop.header());
        }
        refresh();
    }

    private Long owned(String type) {
        return tab.getOrDefault(type, cached.get(type));
    }

    private void refresh() {
        Map<String, Long> all = new HashMap<>(cached);
        all.putAll(tab);
        balances.set(Map.copyOf(all));
        if (shop == null || owned(shop.type()) == null || shop.perks().isEmpty()) {
            shortage.clear();
            cost.clear();
            allShortage.clear();
            allCost.clear();
            // The last tier was just bought.
            if (shop != null && shop.header() != null && shop.type().equals(wish.type)) wish.type = null;
            return;
        }
        long have = owned(shop.type());
        long missing = Math.max(0, shop.needed() - have);
        shortage.set(missing);
        long rest = Math.max(0, shop.all() - have);
        allShortage.set(rest);
        cost(allCost, rest);
        wish.type = shop.type();
        wish.total = settings.get(ALL_TIERS) && missing == 0 ? shop.all() : shop.needed();
        wish.owned = have;
        wish.until = clock.millis() + OFFER_MILLIS;
        offer();
        if (missing == 0) {
            if (!fired) {
                fired = true;
                triggers.fire(ENOUGH, Map.of("type", shop.type(), "owned", have, "needed", shop.needed()));
            }
        }
        cost(cost, missing);
    }

    private void cost(ValuePublisher<Double> value, long missing) {
        if (missing == 0) value.set(0.0);
        else if (!market()) value.clear();
        else prices.bazaarBuy(shop.product()).ifPresentOrElse(p -> value.set(p * missing), value::clear);
    }

    private void offer() {
        if (settings.get(SIGN) && wish.type != null) offer.set(sign);
        else offer.clear();
    }

    /** Profiles without the Bazaar have to farm their essence, so a price tag would only mislead. */
    private boolean market() {
        return prices.valuation() == Valuation.MARKET;
    }

    static String number(long count) {
        return String.format(Locale.US, "%,d", count);
    }

    static String name(String key) {
        return Arrays.stream(key.split("_")).filter(word -> !word.isEmpty())
                .map(word -> word.charAt(0) + word.substring(1).toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(" "));
    }

    @Override
    public List<TooltipLine> lines(SkyblockItem item, boolean shift) {
        if (!shift && settings.get(SHIFT)) {
            return List.of();
        }
        if (!item.equals(lastItem) || lastCatalog != prices.catalogVersion() || lastMarket != market()) {
            starLines = stars(item);
            lastItem = item;
            lastCatalog = prices.catalogVersion();
            lastMarket = market();
        }
        List<TooltipLine> lines = new ArrayList<>(starLines);
        lines.addAll(iconLines(item.lore(), shift));
        return lines;
    }

    private List<TooltipLine> stars(SkyblockItem item) {
        var levels = EssenceCosts.levels(item, upgrades);
        if (levels.isEmpty()) return List.of();
        List<TooltipLine> lines = new ArrayList<>();
        int n = Math.max(0, item.stars());
        Optional<Prestige> prestige = settings.get(NEXT) ? upgrades.prestige(item.id()) : Optional.empty();
        if (n < levels.size()) {
            if (settings.get(NEXT)) add(lines, "Next star", List.of(levels.get(n)), market() || prestige.isEmpty(), market());
            var rest = levels.subList(n, levels.size());
            boolean master = n >= upgrades.starCosts(item.id()).size();
            boolean told = settings.get(AUDIT) && MissingUpgrades.listsStars(item, upgrades);
            // The non-market prestige line already lists every material. Missing upgrades prices the stars.
            if (settings.get(MAX) && !master && (prestige.isEmpty() || market() && !told)
                    && !(told && EssenceCosts.totals(rest).size() == 1)
                    && (rest.size() > 1 || !settings.get(NEXT))) {
                add(lines, "To max stars", rest, !settings.get(NEXT), market() && !told);
            }
        }
        prestige.ifPresent(p -> {
            var path = PrestigeCost.of(item, levels, p, prices);
            if (market()) {
                var buy = PrestigeCost.replacement(item, p.nextId(), upgrades, prices, AuctionFees.claimRate(values));
                // At the cap the player shops for the prestige itself, so what it takes keeps a line of its own.
                if (n >= levels.size()) add(lines, "Prestige", List.of(p.costs()), true, false);
                lines.add(new TooltipLine(path.comparison(prices, buy), TooltipLine.GOLD));
            } else {
                var materials = EssenceCosts.totals(path.rows());
                materials.remove(UpgradeCost.COINS);
                String amounts = materials.entrySet().stream().map(e -> material(e.getKey(), e.getValue()))
                        .collect(Collectors.joining(" + "));
                if (!amounts.isEmpty()) lines.add(new TooltipLine("To " + path.tier() + ": " + amounts, TooltipLine.GOLD));
            }
        });
        lines.replaceAll(TooltipLine::asDetail);
        return lines;
    }

    private String material(String key, long amount) {
        boolean essence = key.startsWith("ESSENCE_");
        String type = essence ? key.substring(8) : key;
        String label = number(amount) + " " + name(type);
        if (!settings.get(OWNED)) return label;
        Long have = essence ? owned(type) : values.get(SackStock.STOCK).flatMap(s -> s.forItem(key))
                .filter(SackStock.Entry::exact).map(SackStock.Entry::amount).orElse(null);
        return have == null ? label : label + " (" + number(have) + (essence ? " owned)" : " in sacks)");
    }

    @Override
    public List<TooltipLine> iconLines(List<String> lore, boolean shift) {
        List<TooltipLine> lines = new ArrayList<>();
        if (settings.get(LORE) && (shift || !settings.get(SHIFT))) {
            for (var amount : EssenceShop.costs(state, lore)) {
                String price = market() ? " \u00b7 "
                        + EssenceShop.price(prices.bazaarBuy("ESSENCE_" + amount.type()), amount.count()) : "";
                lines.add(new TooltipLine("Essence cost: " + number(amount.count()) + " " + name(amount.type())
                        + price, TooltipLine.GOLD));
            }
            if (shop != null && settings.get(ALL_TIERS)) {
                for (var perk : shop.perks()) {
                    if (perk.lore().equals(lore)) {
                        EssenceShop.toMax(perk, settings.get(OWNED) ? owned(shop.type()) : null,
                                market() ? prices.bazaarBuy(shop.product()) : OptionalDouble.empty(), market())
                                .ifPresent(perkLines -> perkLines.forEach(line -> lines.add(line.startsWith("\u00a7c")
                                        ? new TooltipLine(line.substring(2), TooltipLine.RED)
                                        : line.startsWith("\u00a7a") ? new TooltipLine(line.substring(2), TooltipLine.GREEN)
                                        : new TooltipLine(line, TooltipLine.GOLD))));
                        break;
                    }
                }
            }
        }
        return lines;
    }

    private static String ingredients(Map<String, Long> totals) {
        return totals.entrySet().stream()
                .sorted(java.util.Comparator.comparing(e -> !e.getKey().startsWith("ESSENCE_")))
                .map(e -> number(e.getValue()) + " " + name(e.getKey().replaceFirst("^ESSENCE_", "")))
                .collect(Collectors.joining(" + "));
    }

    private void add(List<TooltipLine> lines, String label, List<List<UpgradeCost>> rows, boolean showOwned,
                     boolean priced) {
        var totals = EssenceCosts.totals(rows);
        if (!market()) totals.remove(UpgradeCost.COINS);
        if (totals.isEmpty()) return;
        String ingredients = ingredients(totals);
        String price = priced ? " \u00b7 " + EssenceCosts.quote(rows, prices, true).display() : "";
        lines.add(new TooltipLine(label + ": " + ingredients + price, TooltipLine.GOLD));
        if (showOwned && settings.get(OWNED)) {
            totals.forEach((key, count) -> {
                if (key.startsWith("ESSENCE_")) {
                    String type = key.substring(8);
                    Long have = owned(type);
                    if (have != null) {
                        lines.add(new TooltipLine("You have " + number(have) + " " + name(type)
                                + (have < count ? " (need " + number(count - have) + " more)" : " (enough)"),
                                have < count ? TooltipLine.RED : TooltipLine.GREEN));
                    }
                }
            });
        }
    }
}
