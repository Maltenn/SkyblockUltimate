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
        // Without a reading the rate is the player's setting, so it is a guess.
        long thousandths = Math.round(rate * 100000);
        String digits = Format.shortNumber(thousandths % 1000);
        String fraction = ("000" + digits).substring(digits.length()).replaceFirst("0+$", "");
        return Format.shortNumber(thousandths / 1000) + (fraction.isEmpty() ? "" : "." + fraction)
                + "%";
    }

    private String taxPaid() {
        String rate = (read ? "" : "~") + taxRate();
        return unknownTax ? "Unknown · " + rate : tax > 0 ? Format.coins(tax) + " · " + rate : rate;
    }

    /** Whether the player flips at all: without an order, a sale or stock the card would only repeat the tax. */
    private boolean empty() {
        return percent == null && locked + stock == 0 && total == 0 && tax == 0 && kept == 0 && noCost == 0 && items.isEmpty();
    }

    Element draw() {
        if (empty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        String session = (approximate ? "~" : "") + Format.coins(profit);
        // Nothing sold yet: the rows about results would all say 0.
        if (percent != null) rows.add(Ui.row("Profit", session + " · " + Format.shortNumber(percent) + "% return",
                tone(profit)));
        rows.add(Ui.row("Invested", Format.coins(locked + stock)));
        if (locked > 0 && stock > 0) {
            rows.add(Ui.hint(Format.coins(locked) + " in orders · " + Format.coins(stock) + " in stock"));
        }
        if (hourly != 0) rows.add(Ui.row("Profit per hour", Format.coins(hourly)));
        if (expected != 0) rows.add(Ui.row("Expected profit", Format.coins(expected), tone(expected)));
        if (total != 0) rows.add(Ui.row("All time", Format.coins(total), tone(total)));
        rows.add(Ui.row("Tax", taxPaid()));
        double gain = quote.now() - quote.basis();
        if (stock > 0) rows.add(Ui.row("Stock value", quote.missing() > 0 && quote.basis() == 0 ? "No price"
                : Format.coins(quote.now()) + " · " + signed(gain), tone(gain)));
        if (quote.missing() > 0) rows.add(Ui.hint(Format.shortNumber(quote.missing())
                + (quote.missing() == 1 ? " item" : " items") + " without a price"));
        for (var item : items) rows.add(Ui.row(item.item(), signed(item.profit()), tone(item.profit())));
        if (kept > 0) rows.add(Ui.row("Kept items", Format.coins(kept)));
        if (noCost > 0) rows.add(Ui.row("Cost unknown", Format.shortNumber(noCost) + (noCost == 1 ? " sale" : " sales")));
        if (unsure) rows.add(Ui.hint("Open Manage Orders to update"));
        return Ui.card(Ui.header("Bazaar flips"), rows);
    }
}
