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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

/**
 * Estimated value of an upgraded item (#117): its lowest BIN plus what was put into it, with the
 * parts on one line under the total, largest first: {@code Est. value: 1.21B} /
 * {@code base 900M · ench 210M · gems 80M · books 30M · recomb 7M}. Parts are enchantments (the
 * book of each, Bazaar sell), gemstones, Hot and Fuming Potato Books, the Art of War and the
 * Recombobulator. Shown only when the parts add something; pets and plain items keep just their
 * price lines. Stars include master stars and earlier prestige tiers.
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

    static final String GEM_TYPES = "gem_types";

    @Override
    public void activate(FeatureContext context) {
        Prices prices = context.service(Prices.class);
        Settings settings = context.service(Settings.class);
        ItemUpgrades upgrades = upgrades(context);
        var provider = new ValueBreakdown(prices, settings, upgrades);
        context.on(PricesUpdated.class, event -> provider.refresh());
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), provider));
    }

    static List<TooltipLine> lines(SkyblockItem item, Prices prices, ItemUpgrades upgrades) {
        if (item.pet().isPresent()) {
            return List.of();
        }
        OptionalDouble base = prices.lowestBin(prices.priceKey(item));
        if (base.isEmpty()) {
            return List.of();
        }
        var stars = EssenceCosts.invested(item, upgrades, prices);
        Map<String, Double> parts = parts(item, prices, stars);
        double extra = parts.values().stream().mapToDouble(Double::doubleValue).sum();
        if (extra <= 0 && !stars.unknown()) {
            return List.of();
        }
        List<Map.Entry<String, Double>> sorted = new ArrayList<>(parts.entrySet());
        sorted.removeIf(e -> e.getValue() <= 0 && !e.getKey().equals("stars"));
        sorted.sort(Map.Entry.<String, Double>comparingByValue().reversed());
        StringBuilder breakdown = new StringBuilder("base ").append(Format.coins(base.getAsDouble()));
        for (Map.Entry<String, Double> part : sorted) {
            breakdown.append(" · ").append(part.getKey()).append(' ').append(
                    part.getKey().equals("stars") ? stars.display() : Format.coins(part.getValue()));
        }
        return List.of(new TooltipLine("Est. value: " + Format.coins(base.getAsDouble() + extra)
                + (stars.unknown() ? "+" : ""), TooltipLine.GOLD),
                new TooltipLine(breakdown.toString(), TooltipLine.GRAY));
    }

    /**
     * One item's worth: lowest BIN plus its upgrades for upgradable items, otherwise the plain
     * value ({@link Prices#value}). Used by the menu value panel too.
     */
    static OptionalDouble estimate(SkyblockItem item, Prices prices, EssenceCosts.Quote stars) {
        OptionalDouble base = item.pet().isPresent() ? OptionalDouble.empty() : prices.lowestBin(prices.priceKey(item));
        if (base.isEmpty()) {
            OptionalDouble value = prices.value(item);
            return value.isPresent() ? OptionalDouble.of(value.getAsDouble() + stars.coins()) : value;
        }
        double extra = parts(item, prices, stars).values().stream().mapToDouble(Double::doubleValue).sum();
        return OptionalDouble.of(base.getAsDouble() + extra);
    }

    /** What each kind of upgrade is worth, by short label. */
    static Map<String, Double> parts(SkyblockItem item, Prices prices, EssenceCosts.Quote stars) {
        Map<String, Double> parts = new LinkedHashMap<>();
        if (stars.coins() > 0 || stars.unknown()) {
            parts.put("stars", stars.coins());
        }
        parts.put("ench", EnchantValue.coins(item, prices).coins());
        double gems = 0;
        Map<?, ?> types = item.attribute(GEM_TYPES).filter(Map.class::isInstance).map(Map.class::cast).orElse(Map.of());
        for (Map.Entry<String, String> gem : item.gems().entrySet()) {
            String slot = gem.getKey();
            int cut = slot.lastIndexOf('_');
            String type = types.get(slot) instanceof String t ? t : cut > 0 ? slot.substring(0, cut) : slot;
            gems += price(prices, gem.getValue().toUpperCase(Locale.ROOT) + "_" + type.toUpperCase(Locale.ROOT) + "_GEM");
        }
        parts.put("gems", gems);
        int hot = Math.min(10, item.hotPotatoBooks());
        int fuming = Math.max(0, item.hotPotatoBooks() - 10);
        parts.put("books", hot * price(prices, "HOT_POTATO_BOOK") + fuming * price(prices, "FUMING_POTATO_BOOK"));
        parts.put("aow", item.artOfWar() ? price(prices, "THE_ART_OF_WAR") : 0);
        parts.put("recomb", item.recombobulated() ? price(prices, "RECOMBOBULATOR_3000") : 0);
        var upgrades = UpgradeParts.of(item, prices);
        for (String group : List.of("reforge", "scrolls", "mods", "parts", "accessory")) {
            double coins = upgrades.coins(group);
            if (coins > 0) parts.put(group.equals("accessory") ? "acc" : group, coins);
        }
        return parts;
    }

    private static double price(Prices prices, String key) {
        return prices.valueOf(key).orElse(0);
    }
}
