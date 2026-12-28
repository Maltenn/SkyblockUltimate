package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Pointers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;

final class TunnelsMapCard {
    private TunnelsMapCard() {}

    static Element render(TunnelsMapModel m, boolean expanded) {
        if (m == null || m.count() == 0 && m.ground() == 0 && !m.portal()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        var hint = m.caption();
        rows.add(hint == null ? Ui.row(m.here(), m.heading())
                : Ui.row(hint.name(), hint.text(), m.camp() == null ? Tone.NEUTRAL : Tone.WARNING));
        var g = expanded ? m.fitted() : m.local();
        rows.add(MapGrid.row(MapGrid.render(g.cols(), g.rows(), m.size(), g.colors()::get), g.cols(), g.rows(), m.size(), g.you(),
                Pointers.degrees(m.heading())));
        if (expanded) {
            rows.add(Ui.row("Here", m.here() + " " + m.heading() + (m.level().isEmpty() ? "" : " " + m.level())));
            var details = new ArrayList<Element>();
            for (var gem : m.gems()) details.add(Ui.row(gem.name(), gem.text()));
            if (m.landmark() != null) details.add(Ui.row(m.landmark().name(), m.landmark().text()));
            if (m.full()) details.add(Ui.row("Map", "Full"));
            else if (m.count() > 0) details.add(Ui.row("Walked", m.count() + " squares"));
            if (m.ground() > 0) details.add(Ui.row("Faint squares", "Not walked"));
            if (!details.isEmpty()) rows.add(Element.row(0, Element.column(0, details)));
        } else if (m.full()) {
            rows.set(0, Element.row(0, Element.column(0, java.util.List.of(rows.getFirst(), Ui.row("Map", "Full")))));
        }
        return Ui.card(Element.EMPTY, rows);
    }
}
