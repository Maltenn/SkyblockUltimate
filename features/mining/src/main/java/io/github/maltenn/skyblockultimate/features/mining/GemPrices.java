package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.features.mining.Gem.Tier;
import io.github.maltenn.skyblockultimate.features.mining.Gem.Type;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class GemPrices {
    private static final Tier[] TIERS = Tier.values();
    private static final String[][] NAMES = new String[Type.values().length][TIERS.length];

    static {
        for (Type type : Type.values()) {
            for (Tier tier : TIERS) {
                NAMES[type.ordinal()][tier.ordinal()] = tier.label() + " " + type.label() + " Gemstone";
            }
        }
    }

    private record Advice(Choice choice, String text) {}

    private final Prices prices;
    private final Map<Type, Optional<Choice>> quotes = new EnumMap<>(Type.class);
    private String quotedSource, quotedTarget;
    private final Advice[] advised = new Advice[Type.values().length];
    private final java.text.DecimalFormat format = new java.text.DecimalFormat("#,##0.####",
            java.text.DecimalFormatSymbols.getInstance(Locale.US));

    GemPrices(Prices prices) {
        this.prices = prices;
    }

    /** The source that counts now, never {@code auto}: the player's choice, else NPC where only that counts. */
    String source(String chosen) {
        if (!chosen.equals("auto")) return chosen;
        return prices.valuation() == Valuation.NPC ? "npc" : "insta_sell";
    }

    record Choice(Tier tier, double perRough, String id) {}

    Optional<Choice> perRough(Type type, String source, Tier tier) {
        if (tier == Tier.PERFECT) return Optional.empty();
        String id = prices.idForName(NAMES[type.ordinal()][tier.ordinal()]).orElseGet(() -> Gem.id(tier, type));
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

    /** {@link #choose}, remembered for the last source and target until {@link #forget}. */
    Optional<Choice> current(Type type, String source, String target) {
        if (!source.equals(quotedSource) || !target.equals(quotedTarget)) {
            forget();
            quotedSource = source;
            quotedTarget = target;
        }
        var known = quotes.get(type);
        if (known == null) quotes.put(type, known = choose(type, source, target));
        return known;
    }

    void forget() {
        quotes.clear();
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
        var last = advised[type.ordinal()];
        if (last == null || !last.choice.equals(choice)) {
            last = new Advice(choice, type.label() + " → " + choice.tier().label() + " · pays "
                    + format.format(choice.perRough()) + " per rough gem");
            advised[type.ordinal()] = last;
        }
        return last.text;
    }
}
