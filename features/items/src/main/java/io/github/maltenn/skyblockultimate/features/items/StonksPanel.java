package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;

record StonksPanel(Element panel, Long best) {
    static final StonksPanel EMPTY = new StonksPanel(Element.EMPTY, null);

    static StonksPanel build(List<StonksReading.Rank> ranks, Prices prices, double tax) {
        if (ranks.isEmpty()) return EMPTY;
        double sell = prices.valuation() == Valuation.NPC ? 0 : prices.bazaarSell("STOCK_OF_STONKS").orElse(0);
        boolean priced = sell > 0 && Double.isFinite(sell);
        Long best = null;
        if (priced) {
            for (var rank : ranks) {
                long profit = Math.round(sell * (1 - tax) * rank.count() - rank.minimum());
                if (best == null || profit > best) best = profit;
            }
        }
        var rows = new ArrayList<Element>();
        if (priced) {
            rows.add(Ui.row("Bazaar sell", Format.coins(sell) + " each"));
            rows.add(Ui.row("Rank · Stock", "Cost each · Profit"));
        }
        for (var rank : ranks) {
            String label = rank.label() + " · ×" + rank.count();
            String value = Format.coins((double) rank.minimum() / rank.count()) + " each";
            Tone tone = Tone.NEUTRAL;
            if (priced) {
                long profit = Math.round(sell * (1 - tax) * rank.count() - rank.minimum());
                value += " · " + (profit > 0 ? "+" : "") + Format.coins(profit);
                if (profit < 0) tone = Tone.DANGER;
                else if (profit == best) tone = Tone.SUCCESS;
            }
            rows.add(Ui.row(label, value, tone));
        }
        rows.add(Ui.hint(priced ? "After Bazaar tax. Minimums move until the end." : "Minimums move until the end."));
        return new StonksPanel(Ui.card(Ui.header("Stonks Auction"), rows), best);
    }
}
