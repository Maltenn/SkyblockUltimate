package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.*;

final class ChronoCard {
    private ChronoCard() {}

    static Element panel(ChronoBoard board, SuperpairsTier tier, int goal, boolean observed, boolean follow) {
        var rows = new ArrayList<Element>();
        if (board.round() > 0) rows.add(Ui.row("Round", Integer.toString(board.round())));
        int length = board.sequence().size();
        int start = 0;
        if (board.phase() == ChronoFrame.Phase.WATCH) {
            rows.add(Ui.row("Seen", length + (board.round() > 0 ? "/" + board.round() : "")));
        } else if (!board.trusted()) {
            rows.add(Ui.hint("Missed a color, use your memory"));
        } else if (follow) {
            start = board.position();
            board.next().ifPresent(color -> rows.add(Ui.row("Next",
                    color.label() + (board.nextRun() > 1 ? " ×" + board.nextRun() : ""), Tone.ACCENT)));
            rows.add(Ui.row("Step", Math.min(start + 1, length) + "/" + length));
        }
        int end = Math.min(length, start + 24);
        for (int i = start; i < end; i += 8) {
            var icons = new Element[Math.min(8, end - i)];
            for (int j = 0; j < icons.length; j++) {
                icons[j] = new Element.ItemIcon(board.sequence().get(i + j).iconId(), Ui.ICON_SIZE);
            }
            rows.add(Element.row(2, icons));
        }
        if (length > end) rows.add(Ui.hint((length - end) + " more"));
        rows.add(Ui.row("Goal", (observed ? "" : "about ") + goal,
                board.round() > goal ? Tone.SUCCESS : Tone.NEUTRAL));
        return Ui.card(Ui.header("Chronomatron", Ui.chip(tier.label(), Tone.ACCENT)), rows);
    }
}
