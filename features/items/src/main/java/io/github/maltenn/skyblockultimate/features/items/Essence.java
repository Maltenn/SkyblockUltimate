package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RegisterFeature(id = "items.essence")
public final class Essence implements Feature, Tooltips.ShiftProvider {
    public static final Setting<Boolean> NEXT = Setting.toggle("items.essence.next_star", true);
    public static final Setting<Boolean> MAX = Setting.toggle("items.essence.to_max", true);
    public static final Setting<Boolean> OWNED = Setting.toggle("items.essence.owned", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("items.essence.shop_panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber("items.essence.shop_rows", 6, 0, 20);
    public static final Setting<Boolean> LORE = Setting.toggle("items.essence.lore_cost", true);
    public static final Setting<Boolean> SHIFT = Setting.toggle("items.essence.shift_only", false);
    static final Id ENOUGH = Id.of("items.essence_shop_enough");
    static final ValueKey<Long> SHORT = ValueKey.of("items.essence_shop_short", Long.class);
    static final ValueKey<Double> COST = ValueKey.of("items.essence_shop_cost", Double.class);
    @SuppressWarnings("unchecked") // Map is immutable and published only by this feature.
    static final ValueKey<Map<String, Long>> BALANCES = ValueKey.of("items.essence_owned",
            (Class<Map<String, Long>>) (Class<?>) Map.class);

    private final Map<String, Long> cached = new HashMap<>();
    private final Map<String, Long> tab = new HashMap<>();
    private ValuePublisher<Map<String, Long>> balances;
    private ValuePublisher<Long> shortage;
    private ValuePublisher<Double> cost;
    private Settings settings;
    private SkyblockState state;
    private ItemUpgrades upgrades;
    private Prices prices;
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
        Values values = context.service(Values.class);
        balances = context.own(values.publish(BALANCES));
        shortage = context.own(values.publish(SHORT));
        cost = context.own(values.publish(COST));
        context.on(ProfileChanged.class, e -> {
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
        context.on(PricesUpdated.class, e -> refresh());
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this));
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents ->
                shop != null && settings.get(PANEL) && contents.menu().isPresent()
                        ? shop.panel(owned(shop.type()), prices, settings.get(ROWS).intValue()) : Element.EMPTY));
        widget(state.tabList().widget("Essence"));
        menu(state.menu(), true);
    }

    private void widget(Optional<TabWidget> widget) {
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
        shop = menu.flatMap(m -> EssenceShop.read(state, m)).orElse(null);
        if (opened || shop == null) {
            fired = false;
        }
        if (shop != null && shop.header() != null) {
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
            return;
        }
        long have = owned(shop.type());
        long missing = Math.max(0, shop.needed() - have);
        shortage.set(missing);
        if (missing == 0) {
            cost.set(0.0);
            if (!fired) {
                fired = true;
                triggers.fire(ENOUGH, Map.of("type", shop.type(), "owned", have, "needed", shop.needed()));
            }
        } else {
            prices.bazaarBuy(shop.product()).ifPresentOrElse(p -> cost.set(p * missing), cost::clear);
        }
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
        List<TooltipLine> lines = new ArrayList<>();
        var levels = EssenceCosts.levels(item, upgrades);
        if (!levels.isEmpty()) {
            int n = Math.max(0, item.stars());
            var value = EssenceCosts.invested(item, upgrades, prices);
            lines.add(new TooltipLine("Stars " + n + "/" + levels.size() + " \u00b7 " + value.display() + (value.unknown() && value.coins() > 0 ? " ?" : ""),
                    TooltipLine.GOLD));
            if (n >= levels.size()) {
                lines.add(new TooltipLine("Max stars", TooltipLine.GRAY));
                if (settings.get(NEXT)) {
                    upgrades.prestige(item.id()).ifPresent(p -> add(lines, "Prestige", List.of(p.costs()), true));
                }
            } else {
                if (settings.get(NEXT)) {
                    add(lines, "Next \u2605", List.of(levels.get(n)), !settings.get(MAX));
                }
                if (settings.get(MAX)) {
                    add(lines, "To max", levels.subList(n, levels.size()), true);
                }
            }
        }
        // How the stars were paid for and what the next one costs: upgrade detail, behind Shift in our card.
        lines.replaceAll(TooltipLine::asDetail);
        lines.addAll(iconLines(item.lore(), shift));
        return lines;
    }

    @Override
    public List<TooltipLine> iconLines(List<String> lore, boolean shift) {
        List<TooltipLine> lines = new ArrayList<>();
        if (settings.get(LORE) && (shift || !settings.get(SHIFT))) {
            for (var amount : EssenceShop.costs(state, lore)) {
                String price = EssenceShop.price(prices.bazaarBuy("ESSENCE_" + amount.type()), amount.count());
                lines.add(new TooltipLine("Essence cost: " + number(amount.count()) + " " + name(amount.type())
                        + " \u00b7 " + price, TooltipLine.GOLD));
            }
        }
        return lines;
    }

    private void add(List<TooltipLine> lines, String label, List<List<UpgradeCost>> rows, boolean showOwned) {
        var totals = EssenceCosts.totals(rows);
        String ingredients = totals.entrySet().stream()
                .sorted(java.util.Comparator.comparing(e -> !e.getKey().startsWith("ESSENCE_")))
                .map(e -> number(e.getValue()) + " " + name(e.getKey().replaceFirst("^ESSENCE_", "")))
                .collect(Collectors.joining(" + "));
        var quote = EssenceCosts.quote(rows, prices, true);
        lines.add(new TooltipLine(label + ": " + ingredients + " \u00b7 " + quote.display()
                + (quote.unknown() && quote.coins() > 0 ? " ?" : ""), TooltipLine.GOLD));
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
