package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

/**
 * Prices under every SkyBlock item's tooltip (roadmap M2, economy 1): Bazaar instant buy and sell,
 * lowest BIN and the NPC price, for one item and, for stacks, for the whole stack. Each line can be
 * switched off; a price nobody knows is left out rather than shown as zero.
 */
@RegisterFeature(id = "items.price_tooltips")
public final class PriceTooltips implements Feature {
    public static final Setting<Boolean> BAZAAR = Setting.toggle("items.price_tooltips.bazaar", true);
    public static final Setting<Boolean> LOWEST_BIN = Setting.toggle("items.price_tooltips.lowest_bin", true);
    public static final Setting<Boolean> NPC = Setting.toggle("items.price_tooltips.npc", true);
    /** For stacks, show the price of the whole stack beside the price of one. */
    public static final Setting<Boolean> STACK = Setting.toggle("items.price_tooltips.stack", true);

    @Override
    public void activate(FeatureContext context) {
        Prices prices = context.service(Prices.class);
        Settings settings = context.service(Settings.class);
        context.own(context.service(Tooltips.class).add(context.featureId(), item -> lines(item, prices, settings)));
    }

    static List<TooltipLine> lines(SkyblockItem item, Prices prices, Settings settings) {
        List<TooltipLine> lines = new ArrayList<>();
        String key = prices.priceKey(item);
        int count = settings.get(STACK) ? Math.max(1, item.count()) : 1;
        if (settings.get(BAZAAR)) {
            OptionalDouble buy = prices.bazaarBuy(key);
            OptionalDouble sell = prices.bazaarSell(key);
            if (buy.isPresent() || sell.isPresent()) {
                lines.add(new TooltipLine("Bazaar" + (count > 1 ? " (x" + count + ")" : "") + ": Buy "
                        + price(buy, count) + " / Sell " + price(sell, count), TooltipLine.GOLD));
            }
        }
        if (settings.get(LOWEST_BIN)) {
            OptionalDouble bin = prices.lowestBin(key);
            if (bin.isPresent()) {
                lines.add(new TooltipLine("Lowest BIN: " + price(bin, count), TooltipLine.GOLD));
            }
        }
        if (settings.get(NPC)) {
            OptionalDouble npc = prices.npcSell(item.id());
            if (npc.isPresent()) {
                lines.add(new TooltipLine("NPC sell: " + price(npc, count), TooltipLine.YELLOW));
            }
        }
        return lines;
    }

    private static String price(OptionalDouble each, int count) {
        if (each.isEmpty()) {
            return "-";
        }
        String one = Format.coins(each.getAsDouble());
        return count > 1 ? Format.coins(each.getAsDouble() * count) + " (" + one + " each)" : one;
    }
}
