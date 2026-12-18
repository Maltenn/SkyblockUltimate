package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;

final class PairHover {
    private PairHover() {}

    static Element panel(PairBoard board, int slot) {
        Card card = board.card(slot);
        if (card == null || !board.hidden(slot)) return Element.EMPTY;
        String partner = card.powerup() ? "Powerup" : board.partner(slot)
                .map(other -> "Partner: row " + (other / 9 + 1) + ", column " + (other % 9 + 1))
                .orElse("Partner not seen yet");
        long age = board.sequence() - card.seenAt();
        return Ui.card(Ui.itemRow(card.itemId(), card.label(), board.letter(slot)), Ui.hint(partner),
                Ui.hint("Seen " + age + (age == 1 ? " turn ago" : " turns ago")));
    }
}
