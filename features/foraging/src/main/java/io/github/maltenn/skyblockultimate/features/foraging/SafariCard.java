package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.ArrayList;

record SafariCard(long captured, long kinds, String search, String sparkling, String nearest) {
    static final ValueKey<SafariCard> KEY = ValueKey.of("foraging.safari_card", SafariCard.class);

    static HudWidget widget() {
        return HudWidget.builder("foraging.safari").hiddenByDefault().name("Safari").show(Show.WHEN_ACTIVE)
                .activity(KEY).happening(r -> r.get(KEY).isPresent())
                .placement(Placement.below(Id.of("foraging.shards"), 4)).content(SafariCard::render)
                .preview(KEY, new SafariCard(14, 6, "hiding 1m 20s · 3 places left",
                        "Gimmiegold · 12 blocks", "Strongarm · 9 blocks")).build();
    }

    static String blocks(double distance) {
        long n = Math.round(distance);
        return n + (n == 1 ? " block" : " blocks");
    }

    static String hiding(long seconds, long places) {
        String time = (seconds >= 60 ? seconds / 60 + "m " : "") + seconds % 60 + "s";
        return "hiding " + time + (places == 0 ? "" : " · " + places + (places == 1 ? " place" : " places") + " left");
    }

    static Element render(ValueReader reader) {
        var card = reader.get(KEY).orElse(null);
        if (card == null) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        if (card.search != null) rows.add(Ui.row("Hideyho", card.search, Tone.ACCENT));
        if (card.sparkling != null) rows.add(Ui.row("Sparkling", card.sparkling, Tone.WARNING));
        if (card.nearest != null) rows.add(Ui.row("Nearest new", card.nearest));
        rows.add(Ui.row("Kinds", card.kinds + " caught this run"));
        return Ui.card(Ui.header("Safari", Ui.value(card.captured + " caught")), rows);
    }
}
