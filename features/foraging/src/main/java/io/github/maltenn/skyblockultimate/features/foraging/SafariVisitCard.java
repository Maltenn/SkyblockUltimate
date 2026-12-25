package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.features.foraging.SafariCritter.Biome;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

record SafariVisitCard(SafariVisit visit) {
    static final ValueKey<SafariVisitCard> KEY = ValueKey.of("foraging.safari_visit_card", SafariVisitCard.class);

    /** The whole group fits: a party has five. */
    private static final int PLAYERS = 4;

    static HudWidget widget() {
        return HudWidget.builder("foraging.safari_runs").hiddenByDefault().name("Safari visit").show(Show.WHEN_ACTIVE)
                .activity(KEY).happening(r -> r.get(KEY).isPresent())
                .placement(Placement.below(Id.of("foraging.safari"), 4)).content(SafariVisitCard::render)
                .preview(KEY, new SafariVisitCard(new SafariVisit(0, 724_000, 340_000,
                        Set.of("Strongarm", "Tepid", "Foxtrot", "Bluebird"), Set.of("Cavernfish", "Areita", "Gazer"),
                        Map.of("Finch", Set.of("Areita", "Gazer"), "Moss", Set.of("Cavernfish")))))
                .build();
    }

    static Element render(ValueReader reader) {
        var card = reader.get(KEY).orElse(null);
        if (card == null) return Element.EMPTY;
        var visit = card.visit;
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Time", visit.time()));
        if (!visit.shared().isEmpty()) rows.add(Ui.row("Caught by you", visit.own().size() + ""));
        for (var player : visit.players().stream().limit(PLAYERS).toList()) {
            rows.add(Ui.row(player.getKey(), player.getValue().size() + ""));
        }
        for (var biome : Biome.values()) {
            rows.add(Ui.row(biome.display, visit.in(biome) + "/" + SafariCritter.of(biome).size()));
        }
        if (visit.coins() >= 0) rows.add(Ui.row("Shards", WoodCard.number(visit.coins()) + " coins"));
        int kinds = visit.kinds().size();
        return Ui.card(Ui.header("Safari visit", Ui.value(kinds + (kinds == 1 ? " kind" : " kinds"))), rows);
    }
}
