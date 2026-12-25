package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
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
        return Ui.card(Ui.header(null, "Canceled order", Ui.chip(order.buy() ? "Buy" : "Sell", Tone.NEUTRAL)),
                List.of(Ui.row("Item", order.product()),
                        Ui.row("Amount", AmountPlan.number(order.amount())),
                        Ui.row("Price each", price.isPresent() ? decimal(price.getAsDouble()) : "Unknown"),
                        Ui.row(order.buy() ? "Top order" : "Lowest offer",
                                market.isPresent() ? market(market.getAsDouble()) : "Unknown",
                                order.beaten(market) ? Tone.WARNING : Tone.NEUTRAL),
                        Ui.row("Total", price.isPresent() ? Format.coins(price.getAsDouble() * order.amount()) : "Unknown"),
                        hint ? Ui.hint("Tab in the sign fills it") : Element.EMPTY));
    }
}
