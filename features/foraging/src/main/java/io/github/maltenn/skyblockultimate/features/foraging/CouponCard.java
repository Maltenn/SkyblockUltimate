package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.item.*;

final class CouponCard {
    private CouponCard() {}

    static Element build(CouponRates rates, int limit, boolean baseline, Map<Element, PanelPart> parts) {
        var rows = new ArrayList<Element>();
        var best = rates.best().orElse(null);
        var affordable = rates.affordableBest().orElse(null);
        var sell = rates.sell();
        boolean insert = baseline && sell.isPresent();
        boolean auction = false;
        var shown = new ArrayList<>(rates.rows().subList(0, Math.min(limit, rates.rows().size())));
        if (affordable != null && !shown.contains(affordable) && limit > 1) shown.set(limit - 1, affordable);
        for (var row : shown) {
            if (insert && sell.getAsDouble() >= row.rate().orElse(Double.NEGATIVE_INFINITY)) {
                rows.add(sale(sell.getAsDouble()));
                insert = false;
            }
            if (row.rate().isEmpty()) {
                rows.add(Ui.row(row.name(), "No price: " + row.missing(), Tone.WARNING));
                parts.put(rows.getLast(), tip(row));
                continue;
            }
            auction |= row.auction();
            double rate = row.rate().getAsDouble();
            Tone tone = rate <= 0 ? Tone.DANGER : row == best && rate >= sell.orElse(0) ? Tone.SUCCESS : Tone.NEUTRAL;
            String quantity = row.buys() > 0 ? " · can buy " + row.buys() : "";
            String mark = row == affordable && row != best ? " · best you can afford" : "";
            rows.add(Ui.row(row.name(), each(rate) + quantity + mark + (row.slow() ? " · sells slowly" : ""), tone));
            parts.put(rows.getLast(), tip(row));
        }
        if (insert) rows.add(sale(sell.getAsDouble()));
        // The row limit must not hide a missing ingredient behind the priced rewards.
        rates.rows().stream().skip(limit).filter(row -> row.rate().isEmpty()).map(CouponRates.Row::missing)
                .distinct().forEach(name -> rows.add(Ui.hint("No price: " + name)));
        var hints = new StringJoiner(" · ");
        hints.add(rates.npc() ? "NPC values" : rates.offer() ? "Sell offer" : "Instant sell");
        if (auction) hints.add("Auction House after fees");
        if (rates.unread() > 0) hints.add(rates.unread() + " not readable");
        if (rates.noResale() > 0) hints.add(rates.noResale() + " cannot be sold");
        rows.add(Ui.hint(hints.toString()));
        var count = rates.owned().isPresent() ? Ui.value(Long.toString(rates.owned().getAsLong())) : Element.EMPTY;
        return Ui.card(Ui.header("Coupons", count), rows);
    }

    private static PanelPart tip(CouponRates.Row row) {
        return new PanelPart(Optional.of(new ItemTip(row.item().id(), row.name(), row.breakdown())), Optional.empty());
    }

    private static Element sale(double rate) {
        return Ui.row("Sell coupons", each(rate), Tone.ACCENT);
    }

    private static String each(double rate) {
        int scale = 0;
        while (Math.abs(rate) >= 1000 && scale < 4) {
            rate /= 1000;
            scale++;
        }
        long tenths = Math.round(rate * 10);
        String number = tenths % 10 == 0 ? Long.toString(tenths / 10) : Double.toString(tenths / 10.0);
        return number + (scale == 0 ? "" : " kMBT".charAt(scale)) + " per coupon";
    }
}
