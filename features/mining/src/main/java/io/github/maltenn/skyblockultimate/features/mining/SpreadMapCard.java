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
        return Ui.card(metal, target == null ? Element.EMPTY : Ui.row("Aiming at", blocks(target)),
                best == null ? Element.EMPTY : Ui.row("Best spot", blocks(best)),
                average == null ? Ui.hint("Measuring")
                        : Ui.row("Extra per break", String.format(Locale.ROOT, "%.2f", average / 100.0)));
    }

    private static String blocks(long count) { return count + (count == 1 ? " block" : " blocks"); }
}
