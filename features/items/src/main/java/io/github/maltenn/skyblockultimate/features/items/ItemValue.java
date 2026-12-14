package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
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
 * price lines. Dungeon stars (essence) are not counted yet.
 */
@RegisterFeature(id = "items.value")
public final class ItemValue implements Feature {
    static final String GEM_TYPES = "gem_types";

    @Override
    public void activate(FeatureContext context) {
        Prices prices = context.service(Prices.class);
        context.own(context.service(Tooltips.class).add(context.featureId(), item -> lines(item, prices)));
    }

    static List<TooltipLine> lines(SkyblockItem item, Prices prices) {
        if (item.pet().isPresent()) {
            return List.of();
        }
        OptionalDouble base = prices.lowestBin(prices.priceKey(item));
        if (base.isEmpty()) {
            return List.of();
        }
        Map<String, Double> parts = parts(item, prices);
        double extra = parts.values().stream().mapToDouble(Double::doubleValue).sum();
        if (extra <= 0) {
            return List.of();
        }
        List<Map.Entry<String, Double>> sorted = new ArrayList<>(parts.entrySet());
        sorted.removeIf(e -> e.getValue() <= 0);
        sorted.sort(Map.Entry.<String, Double>comparingByValue().reversed());
        StringBuilder breakdown = new StringBuilder("base ").append(Format.coins(base.getAsDouble()));
        for (Map.Entry<String, Double> part : sorted) {
            breakdown.append(" · ").append(part.getKey()).append(' ').append(Format.coins(part.getValue()));
        }
        return List.of(new TooltipLine("Est. value: " + Format.coins(base.getAsDouble() + extra), TooltipLine.GOLD),
                new TooltipLine(breakdown.toString(), TooltipLine.GRAY));
    }

    /**
     * One item's worth: lowest BIN plus its upgrades for upgradable items, otherwise the plain
     * value ({@link Prices#value}). Used by the menu value panel too.
     */
    static OptionalDouble estimate(SkyblockItem item, Prices prices) {
        OptionalDouble base = item.pet().isPresent() ? OptionalDouble.empty() : prices.lowestBin(prices.priceKey(item));
        if (base.isEmpty()) {
            return prices.value(item);
        }
        double extra = parts(item, prices).values().stream().mapToDouble(Double::doubleValue).sum();
        return OptionalDouble.of(base.getAsDouble() + extra);
    }

    /** What each kind of upgrade is worth, by short label. */
    static Map<String, Double> parts(SkyblockItem item, Prices prices) {
        Map<String, Double> parts = new LinkedHashMap<>();
        double enchants = 0;
        for (Map.Entry<String, Integer> enchant : item.enchantments().entrySet()) {
            enchants += price(prices, "ENCHANTMENT_" + enchant.getKey().toUpperCase(Locale.ROOT) + "_" + enchant.getValue());
        }
        parts.put("ench", enchants);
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
        return parts;
    }

    private static double price(Prices prices, String key) {
        return prices.valueOf(key).orElse(0);
    }
}
