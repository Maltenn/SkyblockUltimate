package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.Locale;

record SpreadMapCard(String metal, Long target, Long best, Long average) {
    static final SpreadMapCard PREVIEW = new SpreadMapCard("Umber", 9L, 14L, 232L);

    Element render() {
        return Ui.card(metal, Ui.row("Aiming at", target == null ? "—" : target.toString()),
                best == null ? Element.EMPTY : Ui.row("Best", Long.toString(best)),
                average == null ? Ui.hint("measuring")
                        : Ui.row("Extra per break", String.format(Locale.ROOT, "%.2f", average / 100.0)));
    }
}
