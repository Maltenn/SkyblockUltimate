package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.OptionalDouble;

final class ReorderCard {
    private ReorderCard() {}

    static String decimal(double number) {
        return BigDecimal.valueOf(number).stripTrailingZeros().toPlainString();
    }

    /** A market price: the price feed has more decimals than the game's one. */
    static String market(double number) {
        return decimal(BigDecimal.valueOf(number).setScale(1, RoundingMode.HALF_UP).doubleValue());
    }

    static Element draw(CancelledOrder order, OptionalDouble market, boolean hint) {
        var price = order.price();
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Item", order.product()));
        rows.add(Ui.row("Amount", AmountPlan.number(order.amount())));
        if (price.isPresent()) rows.add(Ui.row("Price each", decimal(price.getAsDouble())));
        if (market.isPresent()) rows.add(Ui.row(order.buy() ? "Top order" : "Lowest offer", market(market.getAsDouble()),
                order.beaten(market) ? Tone.WARNING : Tone.NEUTRAL));
        if (price.isPresent()) rows.add(Ui.row("Total", Format.coins(price.getAsDouble() * order.amount())));
        if (hint) rows.add(Ui.hint("Tab in the sign fills it"));
        return Ui.card(Ui.header(null, "Canceled order", Ui.chip(order.buy() ? "Buy" : "Sell", Tone.NEUTRAL)), rows);
    }
}
