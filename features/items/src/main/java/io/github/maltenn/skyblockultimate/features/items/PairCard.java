package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;

final class PairCard {
    private PairCard() {}

    static Element panel(PairBoard board, boolean advice) {
        var rows = new ArrayList<Element>();
        var clicks = board.clicksLeft();
        boolean shortBudget = clicks.isPresent() && clicks.getAsLong() < 2L * board.knownPairs();
        rows.add(Ui.row("Clicks left", clicks.isPresent() ? Long.toString(clicks.getAsLong()) : "unknown",
                shortBudget ? Tone.WARNING : Tone.NEUTRAL));
        rows.add(Ui.row("Known pairs", Integer.toString(board.knownPairs()), Tone.SUCCESS));
        rows.add(Ui.row("Seen once", Long.toString(board.seenOnce())));
        rows.add(Ui.row("Unseen", Integer.toString(board.unseen())));
        if (board.collected() > 0) rows.add(Ui.row("Collected", Integer.toString(board.collected())));
        if (board.powerups() > 0) rows.add(Ui.row("Powerups", Long.toString(board.powerups())));
        for (Card card : board.pairs()) {
            rows.add(Ui.itemRow(card.itemId(), card.label(), board.letter(card.slot())));
        }
        if (advice) rows.add(Ui.hint(hint(board, shortBudget)));
        return Ui.card(Ui.header("Superpairs", Ui.chip(board.tier().label(), Tone.ACCENT)), rows);
    }

    private static String hint(PairBoard board, boolean shortBudget) {
        long clicks = board.clicksLeft().orElse(-1);
        if (clicks == 0) return "No clicks left";
        if (board.phase() == PairBoard.Phase.INSTANT && board.unseen() > 0) {
            return "Instant Find: turn an unseen card";
        }
        var ready = board.matchReady();
        if (ready.isPresent()) return "Partner known: letter " + board.letter(ready.get().slot());
        if (shortBudget) return "Enough clicks for " + clicks / 2 + " of " + board.knownPairs() + " known pairs";
        if (board.phase() == PairBoard.Phase.FIRST && board.knownPairs() > 0) return "Match two equal letters";
        return board.unseen() > 0 ? "Turn an unseen card" : "Check the remembered cards";
    }
}
