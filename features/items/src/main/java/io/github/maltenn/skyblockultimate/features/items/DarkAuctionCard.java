package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.DarkAuctionBook.Result;
import java.util.ArrayList;
import java.util.List;

record DarkAuctionCard(String item, Long start, Long usual, Long value, List<Result> results) {
    static DarkAuctionCard preview() {
        return new DarkAuctionCard("Protection VII Book", 100000L, 24100000L, 26000000L, List.of(
                new Result("Nether Artifact", 0, 1, false),
                new Result("Ender Artifact", 25900000, 2, true)));
    }

    static String coins(long amount) { return Format.coins(amount) + " coins"; }

    Element draw(boolean details) {
        var rows = new ArrayList<Element>();
        if (start != null) rows.add(Ui.row("Starting bid", coins(start)));
        if (usual != null) rows.add(Ui.row("Usual bid", coins(usual)));
        if (value != null) rows.add(Ui.row("Market value", coins(value)));
        if (!details && item == null) rows.add(Ui.row("Results", results.size() == 1 ? "1 lot" : results.size() + " lots"));
        if (details) {
            long spent = 0;
            for (Result result : results.reversed()) {
                rows.add(Ui.row(result.display(), result.bid() == 0 ? "no bids" : coins(result.bid()),
                        result.mine() ? Tone.SUCCESS : Tone.NEUTRAL));
                if (result.mine()) spent += result.bid();
            }
            if (spent > 0) rows.add(Ui.row("Spent", coins(spent)));
        }
        // The scoreboard names the item. Without a price there is nothing to add.
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Dark Auction"), rows);
    }
}
