package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

final class PairCard {
    private static final int PAIRS = 6;

    private PairCard() {}

    static Element panel(PairBoard board, boolean advice, PairWorth worth) {
        var rows = new ArrayList<Element>();
        var clicks = board.clicksLeft();
        boolean shortBudget = clicks.isPresent() && clicks.getAsLong() < 2L * board.knownPairs();
        if (clicks.isPresent()) rows.add(Ui.row("Clicks left", Long.toString(clicks.getAsLong()),
                shortBudget ? Tone.WARNING : Tone.NEUTRAL));
        rows.add(Ui.row("Known pairs", Integer.toString(board.knownPairs()), Tone.SUCCESS));
        rows.add(Ui.row("Seen once", Long.toString(board.seenOnce())));
        rows.add(Ui.row("Unseen", Integer.toString(board.unseen())));
        if (board.collected() > 0) rows.add(Ui.row("Collected", Integer.toString(board.collected())));
        if (board.powerups() > 0) rows.add(Ui.row("Powerups", Long.toString(board.powerups())));
        var pairs = worth.ranked(board);
        int shown = Ui.shown(pairs.size(), PAIRS);
        for (Card card : pairs.subList(0, shown)) {
            String value = worth.of(card).text();
            String letter = board.letter(card.slot());
            rows.add(Ui.itemColumns(card.itemId(), card.label(), Ui.value(value), Ui.value(letter)));
        }
        if (pairs.size() > shown) rows.add(Ui.hint("+" + (pairs.size() - shown) + " more"));
        if (advice) rows.add(Ui.hint(hint(board, shortBudget, pairs)));
        return Ui.card(Ui.header("Superpairs", Ui.chip(board.tier().label(), Tone.ACCENT)), rows);
    }

    private static String hint(PairBoard board, boolean shortBudget, List<Card> pairs) {
        long clicks = board.clicksLeft().orElse(-1);
        if (clicks == 0) return "No clicks left";
        if (board.phase() == PairBoard.Phase.INSTANT && board.unseen() > 0) {
            return "Instant Find: turn an unseen card";
        }
        var ready = board.matchReady();
        if (ready.isPresent()) return "Partner known: letter " + board.letter(ready.get().slot());
        if (shortBudget) {
            String take = pairs.stream().limit(clicks / 2).map(card -> board.letter(card.slot()))
                    .collect(Collectors.joining(", "));
            return "Enough clicks for " + clicks / 2 + " of " + board.knownPairs() + (take.isEmpty() ? " known pairs" : ": take " + take);
        }
        if (board.phase() == PairBoard.Phase.FIRST && board.knownPairs() > 0) return "Match two equal letters";
        return board.unseen() > 0 ? "Turn an unseen card" : "Check the remembered cards";
    }
}
