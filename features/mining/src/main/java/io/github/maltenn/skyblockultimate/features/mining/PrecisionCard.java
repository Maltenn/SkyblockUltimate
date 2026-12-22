package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;

record PrecisionCard(boolean aimed, Long block, Long session) {
    static final PrecisionCard PREVIEW = new PrecisionCard(true, 72L, 64L);

    Element render() {
        var rows = new ArrayList<Element>();
        if (block != null) rows.add(Ui.row("This block", block + "% on target"));
        if (session != null) rows.add(Ui.row("Session", session + "% on target"));
        return Ui.card(Ui.header("Precision", Ui.value(aimed ? "on target" : "off target",
                aimed ? Tone.SUCCESS : Tone.ACCENT)), rows);
    }
}
