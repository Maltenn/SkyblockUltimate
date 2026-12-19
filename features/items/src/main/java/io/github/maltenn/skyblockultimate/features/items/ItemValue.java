package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;

/**
 * Estimated value of an upgraded item (#117, round 8): what a clean copy costs plus what was put
 * into it, each upgrade at the share a buyer is likely to pay ({@link ItemEstimate}). Shown only when
 * there is something to add; pets and plain items keep just their price.
 */
@RegisterFeature(id = "items.value")
public final class ItemValue implements Feature {
    public static final Setting<Boolean> STARS = Setting.toggle("items.value.stars", true);
    public static final Setting<Boolean> BREAKDOWN = Setting.toggle("items.value.breakdown", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber("items.value.breakdown_rows", 8, 1, 20);
    public static final Setting<Boolean> COSMETICS = Setting.toggle("items.value.cosmetics", true);

    static ItemUpgrades upgrades(FeatureContext context) {
        try {
            return context.service(ItemUpgrades.class);
        } catch (IllegalStateException unavailable) {
            return null;
        }
    }

    @Override
    public void activate(FeatureContext context) {
        Prices prices = context.service(Prices.class);
        Settings settings = context.service(Settings.class);
        ItemUpgrades upgrades = upgrades(context);
        var provider = new ValueBreakdown(prices, settings, upgrades);
        context.on(PricesUpdated.class, event -> provider.refresh());
        Tooltips tooltips = context.service(Tooltips.class);
        context.own(tooltips.addWithShift(context.featureId(), provider));
        context.own(tooltips.addPrice(context.featureId(), provider));
    }

    /**
     * The text version, for the game's own tooltip: {@code Est. value: 1.3B}, then the base and what
     * each kind of upgrade adds, largest first.
     */
    static List<TooltipLine> lines(ItemEstimate estimate) {
        if (!estimate.upgraded()) {
            return List.of();
        }
        StringBuilder breakdown = new StringBuilder("base ").append(Format.coins(estimate.base().coins()));
        estimate.lines().stream().sorted(Comparator.comparingDouble(ItemEstimate.Line::coins).reversed())
                .forEach(line -> breakdown.append(" · ").append(line.key()).append(' ').append(Format.coins(line.coins())));
        return List.of(new TooltipLine("Est. value: " + Format.coins(estimate.total()) + (estimate.partial() ? "+" : ""),
                TooltipLine.GOLD), new TooltipLine(breakdown.toString(), TooltipLine.GRAY));
    }

    /**
     * One item's worth: the estimate for upgradable items, otherwise the plain value
     * ({@link Prices#value}). Used by the menu value panel, trades and auctions too.
     *
     * @param upgrades star costs, or {@code null} to leave stars out
     */
    static OptionalDouble estimate(SkyblockItem item, Prices prices, ItemUpgrades upgrades) {
        var estimate = ItemEstimate.of(item, prices, upgrades);
        return estimate.isPresent() && (estimate.get().upgraded() || prices.lowestBin(prices.priceKey(item)).isPresent())
                ? OptionalDouble.of(estimate.get().total()) : prices.value(item);
    }
}
