package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.time.Duration;
import java.util.ArrayList;

record StonksCard(Long seconds, Long bid, Long position, boolean estimate, boolean happening) {
    Element draw(boolean expanded) {
        if (estimate && !expanded) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        if (seconds != null) rows.add(Ui.row("Ends in", (estimate ? "~" : "")
                + SkyblockCalendar.countdown(Duration.ofSeconds(seconds))));
        if (!estimate) {
            String status = bid == null ? "Unknown" : bid == 0 ? "None" : Format.coins(bid);
            if (position != null && position > 0) status += " · #" + position;
            if (bid != null || position != null && position > 0) rows.add(Ui.row("Your bid", status));
        }
        return Ui.card(Ui.header("Stonks Auction"), rows);
    }
}
