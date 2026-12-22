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
        for (var quote : ranked) {
            if (rows.size() >= limit) break;
            if (quote.profit().isPresent()) {
                double profit = quote.profit().getAsDouble();
                Tone tone = profit >= minimum ? Tone.SUCCESS : profit <= -minimum ? Tone.DANGER : Tone.NEUTRAL;
                var now = times.apply(quote.trade());
                rows.add(Ui.row(quote.label(), quote.signed() + (now.orElse(0) > 0
                        ? " · buy " + Format.shortNumber(now.getAsLong()) : ""), tone));
            } else if (quote.perUnit().isPresent()) {
                var per = quote.perUnit().get();
                rows.add(Ui.row(quote.label(), "Per " + per.name() + " " + Format.coins(per.coins()), Tone.INFO));
            } else {
                rows.add(Ui.row(quote.label(), "no price", Tone.NEUTRAL));
            }
        }
        var uses = new HashMap<String, Integer>();
        for (var quote : ranked) {
            quote.trade().costs().stream().filter(ShopTrade.Material.class::isInstance)
                    .map(c -> ((ShopTrade.Material) c).name()).distinct().forEach(name -> uses.merge(name, 1, Integer::sum));
        }
        ranked.stream().filter(q -> q.perUnit().filter(p -> uses.get(p.name()) > ranked.size() / 2).isPresent())
                .max(Comparator.comparingDouble(q -> q.perUnit().orElseThrow().coins())).ifPresent(q -> {
                    var per = q.perUnit().orElseThrow();
                    rows.add(Ui.row("Best per " + per.name(), q.label() + " · " + Format.coins(per.coins()), Tone.ACCENT));
                });
        rows.add(Ui.hint(npc ? "NPC prices" : mode.equals("offer") ? "Sell offer · after tax" : "Instant sell · after tax"));
        return Ui.card(Ui.header(null, title, Ui.value("Resale")), rows);
    }
}
