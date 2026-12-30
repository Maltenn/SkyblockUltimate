package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.*;
import java.util.function.Function;
import static io.github.maltenn.skyblockultimate.features.items.ShopPricer.*;

final class NpcShopCard {
    private NpcShopCard() {}

    static Element build(String title, List<ShopQuote> ranked, long limit, long minimum, String mode,
                         boolean npc, Function<ShopTrade, OptionalLong> times) {
        var rows = new ArrayList<Element>();
        // A shop with its own currency compares rates: Copper has no price at all, and what an NPC pays for a
        // soulbound Fishy Treat would only make the most expensive item look best.
        boolean unpriced = ranked.stream().allMatch(q -> q.profit().isEmpty());
        var currency = best(ranked).map(q -> q.perUnit().orElseThrow()).filter(per -> unpriced || per.bound())
                .map(PerUnit::name).orElse("");
        if (!currency.isEmpty()) {
            rows.add(Ui.hint("Coins per " + currency));
            ranked = ranked.stream().sorted(Comparator.comparingDouble((ShopQuote q) -> rate(q, currency)).reversed()).toList();
        }
        limit += rows.size();
        int heading = rows.size();
        int without = 0;
        for (var quote : ranked) {
            if (quote.profit().isEmpty() && quote.perUnit().isEmpty()) {
                without++;
                continue;
            }
            if (rows.size() >= limit) continue;
            var rate = quote.perUnit().filter(per -> per.name().equals(currency));
            if (rate.isPresent()) {
                var per = rate.get();
                var now = times.apply(quote.trade());
                // Ranked by rate, so the first row is the best one. Red: the NPC pays as much for the currency itself.
                Tone tone = per.coins() <= per.sells().orElse(0) ? Tone.DANGER
                        : rows.size() == 1 ? Tone.SUCCESS : Tone.NEUTRAL;
                rows.add(Ui.row(quote.label(), Format.coins(per.coins()) + (now.orElse(0) > 0
                        ? " · buy " + Format.shortNumber(now.getAsLong()) : ""), tone));
            } else if (quote.profit().isPresent()) {
                double profit = quote.profit().getAsDouble();
                Tone tone = profit >= minimum ? Tone.SUCCESS : profit <= -minimum ? Tone.DANGER : Tone.NEUTRAL;
                var now = times.apply(quote.trade());
                rows.add(Ui.row(quote.label(), quote.signed() + (now.orElse(0) > 0
                        ? " · buy " + Format.shortNumber(now.getAsLong()) : ""), tone));
            } else {
                var per = quote.perUnit().orElseThrow();
                rows.add(Ui.row(quote.label(), "Per " + per.name() + " " + Format.coins(per.coins())));
            }
        }
        // Only items without a price: nothing to compare.
        if (rows.size() <= heading) return Element.EMPTY;
        if (currency.isEmpty()) best(ranked).ifPresent(q -> {
            var per = q.perUnit().orElseThrow();
            rows.add(Ui.row("Best per " + per.name(), q.label() + " · " + Format.coins(per.coins()), Tone.SUCCESS));
        });
        if (without > 0) rows.add(Ui.hint(without + " without a price"));
        rows.add(Ui.hint(npc ? "NPC prices" : mode.equals("offer") ? "Sell offer · after tax" : "Instant sell · after tax"));
        return Ui.card(Ui.header(null, title, Ui.value("Resale")), rows);
    }

    private static double rate(ShopQuote quote, String currency) {
        return quote.perUnit().filter(per -> per.name().equals(currency)).map(PerUnit::coins)
                .orElse(Double.NEGATIVE_INFINITY);
    }

    /** The trade that pays most for the material most trades here ask for. */
    private static Optional<ShopQuote> best(List<ShopQuote> ranked) {
        var uses = new HashMap<String, Integer>();
        for (var quote : ranked) {
            quote.trade().costs().stream().filter(ShopTrade.Material.class::isInstance)
                    .map(c -> ((ShopTrade.Material) c).name()).distinct().forEach(name -> uses.merge(name, 1, Integer::sum));
        }
        return ranked.stream().filter(q -> q.perUnit().filter(p -> uses.get(p.name()) > ranked.size() / 2).isPresent())
                .max(Comparator.comparingDouble(q -> q.perUnit().orElseThrow().coins()));
    }
}
