package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.math.BigDecimal;
import java.util.ArrayList;

record DianaCrownCard(long coins, double magicFind, long session, long rate, long term, long total, long maxed,
                      long lastTerm, CrownWorth worth) {
    static DianaCrownCard preview() {
        return new DianaCrownCard(8_000_000, 17.5, 750_000, 1_500_000, 6_000_000, 1_006_000_000, 1, 900_000_000,
                new CrownWorth(900_000_000, 2_400_000_000d));
    }

    double percent() {
        return (coins * 1000 / DianaCrownWatch.MAX) / 10.0;
    }

    long seconds(long target) {
        return rate > 0 && coins < DianaCrownWatch.MAX ? Math.ceilDiv((target - coins) * 3600, rate) : 0;
    }

    Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Gained", compact(session) + Ui.perHour(rate, compact(rate))));
        if (worth.profit(session) > 0) rows.add(Ui.row("Profit", compact(worth.profit(session))
                + Ui.perHour(rate, compact(worth.profit(rate))), Tone.SUCCESS));
        if (coins > 0) {
            rows.add(Ui.row("Crown", compact(coins) + "/1B · " + percent() + "%"));
            rows.add(Ui.meter((float) coins / DianaCrownWatch.MAX));
        }
        var details = new ArrayList<Element>();
        if (rate > 0 && coins < DianaCrownWatch.MAX) {
            long next = DianaCrownWatch.nextDigit(coins);
            details.add(Ui.row("Next digit", compact(next) + " in " + duration(seconds(next))));
            details.add(Ui.row("Maxed in", duration(seconds(DianaCrownWatch.MAX))));
        }
        if (magicFind > 0) details.add(Ui.row("Magic Find", "+" + decimal(magicFind)));
        if (expanded) {
            if (term > 0) details.add(Ui.row("This event", earned(term)));
            if (lastTerm > 0) details.add(Ui.row("Last event", earned(lastTerm)));
            if (total > 0) details.add(Ui.row("All time", earned(total)));
            if (maxed > 0) details.add(Ui.row("Crowns maxed", compact(maxed)));
        }
        // Keep the detail rows together when the HUD folds a card to four top-level lines.
        if (expanded && !details.isEmpty()) rows.add(Element.column(Ui.ROW_GAP, details));
        else rows.addAll(details);
        return Ui.card(Ui.header("Crown of Avarice", Ui.chip("this session", Tone.ACCENT)), rows);
    }

    private String earned(long amount) {
        long profit = worth.profit(amount);
        return compact(amount) + (profit > 0 ? " · " + compact(profit) + " profit" : "");
    }

    private static String duration(long seconds) {
        if (seconds < 60) return seconds + "s";
        if (seconds < 3600) return seconds / 60 + "m";
        return seconds / 3600 + "h " + seconds / 60 % 60 + "m";
    }

    private static String decimal(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    static String compact(long value) {
        if (value < 1000) return Long.toString(value);
        long scale = value >= 1_000_000_000 ? 1_000_000_000 : value >= 1_000_000 ? 1_000_000 : 1000;
        String suffix = scale == 1000 ? "k" : scale == 1_000_000 ? "M" : "B";
        long tenths = Math.round(value / (scale / 10.0));
        // Rounding just below a threshold should never imply the next digit was reached.
        if (scale < 1_000_000_000) tenths = Math.min(tenths, 9999);
        return decimal(tenths / 10.0) + suffix;
    }
}
