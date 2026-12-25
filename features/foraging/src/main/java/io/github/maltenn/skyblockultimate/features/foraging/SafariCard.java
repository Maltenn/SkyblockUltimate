package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Duration;
import java.util.ArrayList;

record SafariCard(long captured, long kinds, String search, String sparkling, String nearest, Area area) {
    /** What is left to catch in the biome the player is in. */
    record Area(String biome, String left) {}

    static final ValueKey<SafariCard> KEY = ValueKey.of("foraging.safari_card", SafariCard.class);

    static HudWidget widget() {
        return HudWidget.builder("foraging.safari").hiddenByDefault().name("Safari").show(Show.WHEN_ACTIVE)
                .activity(KEY).happening(r -> r.get(KEY).isPresent())
                .placement(Placement.below(Id.of("foraging.shards"), 4)).content(SafariCard::render)
                .preview(KEY, new SafariCard(14, 6, "hiding 1m 20s · 3 places left",
                        "Gimmiegold · 12 m", "Strongarm · 9 m",
                        new Area("Icy", "5 left · Wumpa, Troodon, Nozzlenose"))).build();
    }

    static String metres(double distance) {
        return Math.round(distance) + " m";
    }

    static String hiding(long seconds, long places) {
        String time = SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
        return "hiding " + time + (places == 0 ? "" : " · " + places + (places == 1 ? " place" : " places") + " left");
    }

    static Element render(ValueReader reader) {
        var card = reader.get(KEY).orElse(null);
        if (card == null) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        // First: a closed card shows one row under its title, and a sparkling critter does not stay.
        if (card.sparkling != null) rows.add(Ui.row("Sparkling", card.sparkling));
        if (card.search != null) rows.add(Ui.row("Hideyho", card.search));
        if (card.nearest != null) rows.add(Ui.row("Nearest new", card.nearest));
        if (card.area != null) rows.add(Ui.row(card.area.biome, card.area.left));
        rows.add(Ui.row("Caught this run", card.kinds + (card.kinds == 1 ? " kind" : " kinds")));
        return Ui.card(Ui.header("Safari", Ui.value(card.captured + " caught")), rows);
    }
}
