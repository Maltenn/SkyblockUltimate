package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** A card per menu slot, made when the pointer first rests on the slot and then kept. */
final class HoverCards<T> {
    private final Map<Integer, T> rows;
    private final Function<T, Element> card;
    private final Map<Integer, Element> made = new HashMap<>();

    HoverCards(Map<Integer, T> rows, Function<T, Element> card) {
        this.rows = rows;
        this.card = card;
    }

    Element get(int slot) {
        Element known = made.get(slot);
        if (known != null) return known;
        T row = rows.get(slot);
        if (row == null) return Element.EMPTY;
        known = card.apply(row);
        made.put(slot, known);
        return known;
    }
}
