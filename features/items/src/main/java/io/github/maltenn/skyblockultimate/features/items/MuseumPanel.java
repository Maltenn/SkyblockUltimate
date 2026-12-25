package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.*;

final class MuseumPanel {
    static Element build(List<MuseumRanking.Row> rows, MuseumBook book, long limit, Prices prices, long resale) {
        if (rows.isEmpty()) return Element.EMPTY;
        var body = new ArrayList<Element>();
        int shown = 0;
        boolean dear = false;
        for (var row : rows) {
            if (shown++ >= limit) break;
            body.add(Ui.itemRow(row.entry().pieces().getFirst(), row.name() + (row.owned() ? " · owned" : ""),
                    row.xp() + (row.cost().isEmpty() ? "" : " · " + row.cost())));
            dear |= row.dear(resale);
            if (row.entry().pieces().size() > 1) {
                var pieces = new StringJoiner(", ");
                for (String piece : row.entry().pieces()) {
                    String label = prices.nameForId(piece).orElse(piece.replace('_', ' '));
                    if (label.regionMatches(true, 0, row.name() + " ", 0, row.name().length() + 1)) {
                        label = label.substring(row.name().length() + 1);
                    }
                    if (pieces.length() > 0 && pieces.length() + label.length() > 36) {
                        body.add(Ui.hint(pieces.toString()));
                        pieces = new StringJoiner(", ");
                    }
                    pieces.add(label);
                }
                body.add(Ui.hint(pieces.toString()));
            }
        }
        if (dear) body.add(Ui.hint("Donated items can't be sold again"));
        var footer = new StringJoiner(" · ");
        if (book.done != null) footer.add(String.format(Locale.US, "%,d/%,d donated", book.done, book.total));
        if (book.xp != null) footer.add(String.format(Locale.US, "%,d/%,d XP", book.xp, book.xpTotal));
        if (footer.length() > 0) body.add(Ui.hint(footer.toString()));
        return Ui.card(Ui.header("Missing"), body);
    }
}
