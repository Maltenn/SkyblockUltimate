package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;

final class InfernoCard {
    private InfernoCard() {}

    static Element panel(InfernoFuel fuel, long count, double cost, InfernoEstimate estimate,
                         boolean expected, boolean rare, Double profit, long used) {
        var rows = new ArrayList<Element>();
        if (fuel == null) rows.add(Ui.row("Fuel", "None", Tone.WARNING));
        else rows.add(Ui.row("Fuel", count + " × " + fuel.grade() + " · " + fuel.name()));
        if (cost > 0) rows.add(Ui.row("Cost", "≈ " + Format.coins(cost)));
        if (estimate != null) {
            if (expected && (estimate.low() != 0 || estimate.high() != 0)) {
                String range = Format.coins(estimate.low());
                if (estimate.low() != estimate.high()) range += " – " + Format.coins(estimate.high());
                rows.add(Ui.row("Profit per day", "≈ " + range));
            }
            if (rare && estimate.rare() != null) {
                double vertex = estimate.rare().vertex();
                String amount = vertex < 0.05 ? "<0.1" : Format.shortNumber(vertex);
                rows.add(Ui.row("Rare", "≈ " + amount + " Vertex/day"));
            }
        }
        if (profit != null && profit != 0) {
            rows.add(Ui.row("Profit so far", "≈ " + Format.coins(profit)));
            if (used > 0) rows.add(Ui.row("Per fuel", "≈ " + Format.coins(profit / used)));
        }
        return Ui.card(Ui.header("Inferno Minion"), rows);
    }

    static Element collection(double value, Double profit) {
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Collected", Format.coins(value) + " coins"));
        if (profit != null && profit != 0) rows.add(Ui.row("Profit so far", Format.coins(profit)));
        return Ui.card(Ui.header("Inferno Minion"), rows);
    }
}
