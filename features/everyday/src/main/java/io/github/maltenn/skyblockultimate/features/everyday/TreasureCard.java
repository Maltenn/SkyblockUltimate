package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

final class TreasureCard {
    record Row(String item, long finds, Double quantity, Double coins, boolean estimated) {}
    record Breakdown(List<Row> rows) {}

    private TreasureCard() {}

    static Element content(ValueReader values) {
        if (!values.get(FrozenTreasure.SHOW).orElse(false)) return Element.EMPTY;
        var lines = new ArrayList<Element>();
        var coins = values.get(FrozenTreasure.COINS);
        String header = "Frozen Treasure ×" + values.get(FrozenTreasure.FINDS).orElseThrow();
        lines.add(coins.isPresent() ? Ui.header(header, Ui.chip(shorten(coins.get()) + " coins", Tone.SUCCESS))
                : Ui.header(header, Element.EMPTY));
        for (Row row : values.get(FrozenTreasure.BREAKDOWN).orElseThrow().rows()) {
            String amount = row.quantity == null ? row.finds + (row.finds == 1 ? " find" : " finds")
                    : (row.estimated ? "~" : "") + "×" + Math.round(row.quantity);
            lines.add(Ui.row(row.item, amount + (row.coins == null ? "" : " · " + shorten(row.coins))));
        }
        values.get(FrozenTreasure.COMPACT).ifPresent(n -> lines.add(Ui.row("Compact procs", Long.toString(n))));
        var rates = new StringJoiner(" · ");
        values.get(FrozenTreasure.COINS_PER_HOUR).ifPresent(n -> rates.add(shorten(n) + " coins/h"));
        values.get(FrozenTreasure.ICE).ifPresent(n -> rates.add(shorten(n) + " ice"));
        if (rates.length() > 0) lines.add(Ui.hint(rates.toString()));
        var gaps = new StringJoiner(" · ");
        values.get(FrozenTreasure.UNMEASURED).ifPresent(n -> gaps.add(n + " without an amount"));
        values.get(FrozenTreasure.UNPRICED).ifPresent(n -> gaps.add(n + " without a price"));
        if (gaps.length() > 0) lines.add(Ui.hint(gaps.toString()));
        return Ui.card(Element.EMPTY, lines);
    }

    private static String shorten(double value) {
        return ShortNumber.of(Math.round(value));
    }
}
