package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.features.combat.CellsAlignmentBook.Row;
import java.util.ArrayList;
import java.util.List;

record CellsAlignmentCard(long tenths, float fraction, boolean ending, List<Row> rows, long others) {
    static CellsAlignmentCard from(CellsAlignmentBook.State state, long duration, long limit, boolean casters) {
        return new CellsAlignmentCard(state.tenths(), (float) state.left() / duration, state.left() <= limit,
                casters ? state.rows().stream().limit(5).toList() : List.of(), state.others());
    }

    static CellsAlignmentCard preview() {
        return new CellsAlignmentCard(42, .7f, false,
                List.of(new Row("You", 0, 3, false), new Row("Skirtwearer", 42, 9, true)), 3);
    }

    static Element content(ValueReader values) {
        return values.get(CellsAlignment.CARD).map(CellsAlignmentCard::render).orElse(Element.EMPTY);
    }

    private static String seconds(long time) {
        return time / 10 + "." + time % 10 + "s left";
    }

    private Element render() {
        var body = new ArrayList<Element>();
        Tone tone = tenths == 0 ? Tone.DANGER : ending ? Tone.WARNING : Tone.NEUTRAL;
        body.add(HealthLabel.meter(fraction, tone));
        for (var row : rows) {
            if (row.tenths() > 0) body.add(Ui.row(row.name(), seconds(row.tenths()), Tone.NEUTRAL));
            else body.add(Ui.row(row.name(), "ready in " + (row.estimate() ? "~" : "")
                    + row.readySeconds() + "s", Tone.NEUTRAL));
        }
        if (others >= 0) body.add(Ui.row("Players you aligned", others + (others == 1 ? " player" : " players"), Tone.NEUTRAL));
        return Ui.card(Ui.header("Alignment", Ui.value(tenths == 0 ? "Ended" : seconds(tenths), tone)), body);
    }
}
