package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Duration;
import java.util.ArrayList;
import java.util.StringJoiner;
import java.util.function.ToLongFunction;

record SafariCard(long captured, long kinds, String search, String sparkling, String nearest, Area area,
        String todo, String trade) {
    /** What is left to catch in the biome the player is in. */
    record Area(String biome, String left) {
        /** What is left in each biome, for the way out of the centre. */
        static Area everywhere(ToLongFunction<SafariCritter.Biome> count) {
            var parts = new StringJoiner(" · ");
            for (var biome : SafariCritter.Biome.values()) {
                long left = count.applyAsLong(biome);
                if (left > 0) parts.add(biome.display + " " + left);
            }
            return new Area("Left", parts.length() == 0 ? "nothing, all caught" : parts.toString());
        }
    }

    static final ValueKey<SafariCard> KEY = ValueKey.of("foraging.safari_card", SafariCard.class);

    static HudWidget widget() {
        return HudWidget.builder("foraging.safari").hiddenByDefault().name("Safari").show(Show.WHEN_ACTIVE)
                .activity(KEY).happening(r -> r.get(KEY).isPresent())
                .placement(Placement.below(Id.of("foraging.shards"), 4)).content(SafariCard::render)
                .preview(KEY, new SafariCard(14, 6, "hiding 1m 20s · 3 places left",
                        "Gimmiegold · 12 m", "Strongarm · 9 m",
                        new Area("Icy", "5 left · Wumpa, Troodon, Nozzlenose"), "Wumpa awake · 2 ice walls",
                        "Snoozle Shard for Purple Gem · Dennis 24 m")).build();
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
        if (card.todo != null) rows.add(Ui.row("To do", card.todo));
        if (card.trade != null) rows.add(Ui.row("Trade", card.trade));
        if (card.nearest != null) rows.add(Ui.row("Nearest new", card.nearest));
        if (card.area != null) rows.add(Ui.row(card.area.biome, card.area.left));
        rows.add(Ui.row("Caught this run", card.kinds + (card.kinds == 1 ? " kind" : " kinds")));
        return Ui.card(Ui.header("Safari", Ui.value(card.captured + " caught")), rows);
    }
}
