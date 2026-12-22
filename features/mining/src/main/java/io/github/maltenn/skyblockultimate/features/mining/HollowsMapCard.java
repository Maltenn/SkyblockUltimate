package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.ui.Element;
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
        String here = model.here().label + " " + model.heading();
        rows.add(model.missing().isEmpty() ? Ui.row("Here", here) : Ui.row(here, model.missing() + " missing"));
        // A direct vertical flow is split into separate lines by several card looks.
        rows.add(Element.row(0, grid(model)));
        if (expanded) {
            if (hint != null) {
                rows.add(Ui.row("Search " + hint.zone(), model.tracking() ? hint.percent() + "% walked"
                        : hint.crystal().display, Tone.ACCENT));
            }
            int percent = model.walked().cardinality() * 100 / HollowsGrid.TOTAL;
            int limit = percent > 0 && hint == null ? Ui.MAX_ROWS - 1 : Ui.MAX_ROWS;
            for (var pin : model.pins()) {
                if (rows.size() >= limit) break;
                rows.add(Ui.row(pin.place().name + (pin.unsure() ? " ?" : ""), pin.meters() + " m " + pin.arrow()));
            }
            if (percent > 0 && rows.size() < Ui.MAX_ROWS) rows.add(Ui.row("Walked", percent + "%"));
        }
        return Ui.card(Element.EMPTY, rows);
    }

    static Element.Flow grid(HollowsMapModel model) {
        List<Element> lines = new ArrayList<>();
        int size = model.size();
        for (int start = 0; start < HollowsGrid.TOTAL; start += HollowsGrid.SIDE) {
            var runs = new ArrayList<Element>();
            int end = start + HollowsGrid.SIDE;
            for (int i = start; i < end;) {
                var color = model.color(i);
                int first = i++;
                while (i < end && color.equals(model.color(i))) i++;
                runs.add(new Element.Bar(1f, (i - first) * size, size, color, color));
            }
            lines.add(Element.row(0, runs.toArray(Element[]::new)));
        }
        return Element.column(0, lines);
    }
}
