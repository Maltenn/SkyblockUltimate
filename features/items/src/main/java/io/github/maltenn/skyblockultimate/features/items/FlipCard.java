package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;

record FlipCard(double locked, double stock, double profit, double total, Double percent,
                double expected, double tax, double rate, boolean read, double hourly,
                FlipLedger.Quote quote, List<FlipLedger.ItemResult> items, double kept,
                long noCost, boolean unsure, boolean approximate, boolean unknownTax) {
    static FlipCard preview() {
        return new FlipCard(8.1e6, 4.3e6, 1.2e6, 31.5e6, 4.1, 640000, 182000, .011, true, 2.4e6,
                new FlipLedger.Quote(4396000, 4300000, 0),
                List.of(new FlipLedger.ItemResult("Enchanted Coal", 400, 900000, 1310000, 15000)),
                300000, 2, false, false, false);
    }

    static String signed(double coins) {
        return (coins > 0 ? "+" : coins < 0 ? "−" : "") + Format.coins(Math.abs(coins));
    }

    private static Tone tone(double value) {
        return value > 0 ? Tone.SUCCESS : value < 0 ? Tone.DANGER : Tone.NEUTRAL;
    }

    // The shared formatter rounds to tenths. Keep extra digits for rates such as 1.25%.
    private String taxRate() {
        long thousandths = Math.round(rate * 100000);
        String digits = Format.shortNumber(thousandths % 1000);
        String fraction = ("000" + digits).substring(digits.length()).replaceFirst("0+$", "");
        return Format.shortNumber(thousandths / 1000) + (fraction.isEmpty() ? "" : "." + fraction)
                + "% · " + (read ? "read" : "setting");
    }

    Element draw() {
        var rows = new ArrayList<Element>();
        String session = (approximate ? "~" : "") + Format.coins(profit);
        rows.add(Ui.row("Invested", Format.coins(locked + stock)));
        if (locked > 0 && stock > 0) {
            rows.add(Ui.hint(Format.coins(locked) + " orders · " + Format.coins(stock) + " stock"));
        }
        // Nothing sold yet: the rows about results would all say 0.
        if (percent != null) rows.add(Ui.row("Profit", session + " · " + Format.shortNumber(percent) + "%",
                tone(profit)));
        if (total != 0) rows.add(Ui.row("Total", Format.coins(total), tone(total)));
        if (expected != 0) rows.add(Ui.row("Expected", Format.coins(expected), tone(expected)));
        rows.add(Ui.row("Tax", (unknownTax ? "?" : Format.coins(tax)) + " · " + taxRate()));
        if (hourly != 0) rows.add(Ui.row("Profit/h", Format.coins(hourly)));
        double gain = quote.now() - quote.basis();
        if (stock > 0) rows.add(Ui.row("Stock now", quote.missing() > 0 && quote.basis() == 0 ? "?"
                : Format.coins(quote.now()) + " · " + signed(gain), tone(gain)));
        if (quote.missing() > 0) rows.add(Ui.hint(Format.shortNumber(quote.missing()) + " unpriced"));
        for (var item : items) rows.add(Ui.row(item.item(), signed(item.profit()), tone(item.profit())));
        if (kept > 0) rows.add(Ui.row("Kept", Format.coins(kept)));
        if (noCost > 0) rows.add(Ui.row("No cost", Format.shortNumber(noCost) + (noCost == 1 ? " sale" : " sales")));
        if (unsure) rows.add(Ui.hint("Check orders"));
        return Ui.card(percent == null ? Ui.header("Flips") : Ui.header("Flips", Ui.value(session, tone(profit))), rows);
    }
}
