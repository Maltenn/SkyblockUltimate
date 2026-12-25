package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.Locale;

record SpreadMapCard(String metal, Long target, Long best, Long average) {
    static final SpreadMapCard PREVIEW = new SpreadMapCard("Umber", 9L, 14L, 232L);

    private static String neighbors(long count) {
        return count + (count == 1 ? " neighbor" : " neighbors");
    }

    Element render() {
        return Ui.card(metal, Ui.row("Aiming at", target == null ? "no block" : neighbors(target)),
                best == null ? Element.EMPTY : Ui.row("Best", neighbors(best)),
                average == null ? Ui.hint("Extra blocks per break: still measuring")
                        : Ui.row("Extra blocks per break", String.format(Locale.ROOT, "%.2f", average / 100.0)));
    }
}
