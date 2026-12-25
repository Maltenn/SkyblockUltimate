package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.*;

final class DnaCard {
    private DnaCard() {}

    static Element panel(int left) {
        return left == 0 ? Ui.card("Solved") : Ui.card("DNA Analyzer", Ui.row("Swaps left", Integer.toString(left)));
    }
}
