package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Pointers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;

final class HollowsMapCard {
    private HollowsMapCard() {}

    static Element render(HollowsMapModel model, boolean expanded) {
        if (model == null) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        var hint = model.search();
        boolean turned = model.turn() != HollowsMapModel.NORTH_UP;
        String here = model.here().label + (turned ? " · N" + model.north() : " " + model.heading());
        rows.add(model.missing().isEmpty() ? Ui.row("Here", here) : Ui.row(here, "Get " + model.missing()));
        // A direct vertical flow is split into separate lines by several card looks.
        // On a map that turns the player always looks up.
        rows.add(turned ? MapGrid.row(grid(model), TurnedGrid.WIDTH, TurnedGrid.WIDTH, TurnedGrid.size(model),
                TurnedGrid.place(model.player(), model.turn()), 0)
                : MapGrid.row(grid(model), HollowsGrid.SIDE, HollowsGrid.SIDE, model.size(), model.player(), Pointers.degrees(model.heading())));
        if (expanded) {
            if (hint != null) {
                rows.add(Ui.row("Search " + hint.zone(), model.tracking() ? hint.percent() + "% walked"
                        : hint.crystal().display));
            }
            int percent = model.walked().cardinality() * 100 / HollowsGrid.TOTAL;
            int limit = percent > 0 && hint == null ? Ui.MAX_ROWS - 1 : Ui.MAX_ROWS;
            for (var pin : model.pins()) {
                if (rows.size() >= limit) break;
                rows.add(Ui.row(pin.place().name, (pin.unsure() ? "about " : "") + pin.meters() + " m " + pin.arrow()));
            }
            if (percent > 0 && rows.size() < Ui.MAX_ROWS) rows.add(Ui.row("Walked", percent + "%"));
        }
        return Ui.card(Element.EMPTY, rows);
    }

    static Element.Flow grid(HollowsMapModel model) {
        if (model.turn() != HollowsMapModel.NORTH_UP) return TurnedGrid.render(model);
        if (model.terrain() != HollowsTerrain.NONE) return MapGrid.scaled(HollowsTerrain.SIDE, HollowsGrid.SIDE * model.size(), model::square);
        return MapGrid.render(HollowsGrid.SIDE, HollowsGrid.SIDE, model.size(), model::color);
    }
}
