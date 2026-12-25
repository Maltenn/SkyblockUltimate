package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.*;

final class MuseumPanel {
    /** What is still to get and at what price; a click searches the first missing piece. */
    private static PanelPart part(MuseumRanking.Row row, Prices prices) {
        var lore = new ArrayList<String>();
        boolean market = prices.valuation() != Valuation.NPC && !row.entry().bound();
        for (String piece : row.entry().pieces()) {
            if (row.entry().pieces().size() == 1 && !row.owned()) break;
            var price = prices.worthOf(piece);
            lore.add("§7" + prices.nameForId(piece).orElse(piece.replace('_', ' ')) + ": " + (!row.lacking().contains(piece)
                    ? "§aowned" : price.isPresent() && market ? "§f" + Format.coins(price.getAsDouble()) : "§fmissing"));
        }
        if (!row.owned() && Double.isFinite(row.rate())) lore.add("§7Coins per XP: §f" + Format.coins(row.rate()));
        Optional<MenuButton> click = Optional.empty();
        if (!row.owned() && market) {
            String piece = row.lacking().getFirst();
            String name = prices.nameForId(piece).orElse(piece.replace('_', ' '));
            click = Optional.of(new MenuButton("museum_search", "Search auctions", "minecraft:paper", "ahs " + name,
                    MenuButtons.State.NORMAL, false));
        }
        return new PanelPart(Optional.of(new ItemTip(row.entry().pieces().getFirst(), "§f" + row.name(), lore)), click);
    }

    static Element build(List<MuseumRanking.Row> rows, MuseumBook book, long limit, Prices prices, long resale,
                         Map<Element, PanelPart> parts) {
        if (rows.isEmpty()) return Element.EMPTY;
        var body = new ArrayList<Element>();
        int shown = 0;
        boolean dear = false;
        for (var row : rows) {
            if (shown++ >= limit) break;
            Element line = Ui.itemRow(row.entry().pieces().getFirst(), row.name() + (row.owned() ? " · owned" : ""),
                    row.xp() + (row.cost().isEmpty() ? "" : " · " + row.cost()));
            body.add(line);
            parts.put(line, part(row, prices));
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
