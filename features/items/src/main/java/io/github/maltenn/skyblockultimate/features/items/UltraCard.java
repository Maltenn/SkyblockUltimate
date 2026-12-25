package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;

final class UltraCard {
    private UltraCard() {}

    static Element panel(UltraBoard board, SuperpairsTier tier, int goal, boolean observed, boolean follow) {
        var rows = new ArrayList<Element>();
        int round = board.round();
        if (round > 0) rows.add(Ui.row("Round", Integer.toString(round)));
        if (board.phase() == UltraFrame.Phase.WATCH) {
            rows.add(Ui.row("Seen", board.complete() ? "1-" + round : Integer.toString(board.numbers().size())));
        } else if (!board.complete()) {
            rows.add(Ui.hint("Missed a number, trust your memory"));
        } else if (follow) {
            int next = board.next();
            if (next != 0) {
                int slot = board.slot(next);
                rows.add(Ui.row("Next", Integer.toString(next), Tone.ACCENT));
                rows.add(Ui.row("Place", "row " + (slot / 9 + 1) + ", column " + (slot % 9 + 1)));
            }
            rows.add(Ui.row("Step", Math.min(board.position() + 1, round) + "/" + round));
        }
        rows.add(Ui.row("Goal", (observed ? "" : "~") + goal, round > goal ? Tone.SUCCESS : Tone.NEUTRAL));
        return Ui.card(Ui.header("Ultrasequencer", Ui.chip(tier.label(), Tone.ACCENT)), rows);
    }
}
