package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.features.mining.Gem.Tier;
import io.github.maltenn.skyblockultimate.features.mining.Gem.Type;
import java.util.Locale;
import java.util.Optional;

final class GemPrices {
    private static final Tier[] TIERS = Tier.values();
    private final Prices prices;
    private final java.text.DecimalFormat format = new java.text.DecimalFormat("#,##0.####",
            java.text.DecimalFormatSymbols.getInstance(Locale.US));

    GemPrices(Prices prices) {
        this.prices = prices;
    }

    record Choice(Tier tier, double perRough, String id) {}

    Optional<Choice> perRough(Type type, String source, Tier tier) {
        if (tier == Tier.PERFECT) return Optional.empty();
        String name = tier.label() + " " + type.label() + " Gemstone";
        String id = prices.idForName(name).orElseGet(() -> Gem.id(tier, type));
        double price = switch (source) {
            case "npc" -> prices.npcSell(id).orElse(0);
            case "sell_order" -> prices.bazaarBuy(id).orElse(0);
            case "best" -> Math.max(prices.npcSell(id).orElse(0), prices.bazaarSell(id).orElse(0));
            default -> prices.bazaarSell(id).orElse(0);
        };
        return price > 0 && Double.isFinite(price)
                ? Optional.of(new Choice(tier, price / tier.rough().orElseThrow(), id)) : Optional.empty();
    }

    Optional<Choice> best(Type type, String source) {
        return choose(type, source, "auto");
    }

    Optional<Choice> choose(Type type, String source, String target) {
        boolean auto = target.equals("auto");
        Choice selected = null;
        for (Tier tier : TIERS) {
            var quote = perRough(type, source, tier);
            if (quote.isPresent() && (!auto || selected == null || quote.get().perRough() > selected.perRough()))
                selected = quote.get();
            if (tier.name().equalsIgnoreCase(target)) break;
        }
        return Optional.ofNullable(selected);
    }

    String advice(Type type) {
        return best(type, "insta_sell").map(choice -> advice(type, choice)).orElse("?");
    }

    String advice(Type type, Choice choice) {
        return type.label() + " → " + choice.tier().label() + " · " + format.format(choice.perRough()) + "/rough";
    }
}
