package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.math.BigDecimal;
import java.util.List;
import java.util.OptionalDouble;

final class ReorderCard {
    private ReorderCard() {}

    static String decimal(double number) {
        return BigDecimal.valueOf(number).stripTrailingZeros().toPlainString();
    }

    static Element draw(CancelledOrder order, OptionalDouble market, boolean hint) {
        var price = order.price();
        return Ui.card(Ui.header(null, "Canceled order", Ui.chip(order.buy() ? "Buy" : "Sell", Tone.NEUTRAL)),
                List.of(Ui.row("Item", order.product()),
                        Ui.row("Amount", AmountPlan.number(order.amount())),
                        Ui.row("Price each", price.isPresent() ? decimal(price.getAsDouble()) : "Unknown"),
                        Ui.row(order.buy() ? "Top order" : "Lowest offer",
                                market.isPresent() ? decimal(market.getAsDouble()) : "Unknown",
                                order.beaten(market) ? Tone.WARNING : Tone.NEUTRAL),
                        Ui.row("Total", price.isPresent() ? Format.coins(price.getAsDouble() * order.amount()) : "Unknown"),
                        hint ? Ui.hint("Tab in the sign fills it") : Element.EMPTY));
    }
}
