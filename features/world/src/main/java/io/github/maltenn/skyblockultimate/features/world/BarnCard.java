package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;

record BarnCard(String place, String hint, boolean positioned, Long distance, HikerFood food,
                boolean carried, int unknownHints, int unknownRequests) {
    static final ValueKey<BarnCard> KEY = ValueKey.of("world.barn_card", BarnCard.class);

    static HudWidget widget() {
        return HudWidget.builder("world.barn_clues").name("Barn clues")
                .placement(Placement.screen(Anchor.TOP_CENTER, 0, 80)).show(Show.WHEN_ACTIVE)
                .activity(KEY).happening(v -> v.get(KEY).isPresent())
                .content(v -> v.get(KEY).map(card -> card.render(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(KEY, new BarnCard("Gorge cave", "There's a treasure chest somewhere in a small cave in the gorge.",
                        true, 42L, HikerFood.STEAK, true, 0, 0)).build();
    }

    Element render(boolean details) {
        var rows = new ArrayList<Element>();
        if (place != null) {
            Element location = Ui.row("Treasure", place, Tone.ACCENT);
            if (!positioned) rows.add(Element.row(5, location, Ui.hint("Position unknown")));
            else if (distance != null) rows.add(Element.row(5, location, Ui.hint(distance + " m")));
            else rows.add(location);
        }
        if (food != null) rows.add(Element.row(5, Ui.itemRow(food.icon, "Hiker wants", food.item, Tone.ACCENT),
                carried ? Ui.chip("Carried", Tone.SUCCESS) : Ui.chip("Not carried", Tone.WARNING)));
        if (details && hint != null) {
            var lines = new ArrayList<Element>();
            String rest = hint;
            while (rest.length() > 38) {
                int end = rest.lastIndexOf(' ', 38);
                if (end <= 0) break;
                lines.add(Ui.hint(rest.substring(0, end)));
                rest = rest.substring(end + 1);
            }
            lines.add(Ui.hint(rest));
            rows.add(Element.column(2, lines.toArray(Element[]::new)));
        }
        if (details && (unknownHints > 0 || unknownRequests > 0)) {
            var counts = new ArrayList<Element>();
            if (unknownHints > 0) counts.add(Ui.row("Unknown hint", Integer.toString(unknownHints)));
            if (unknownRequests > 0) counts.add(Ui.row("Unknown request", Integer.toString(unknownRequests)));
            rows.add(Element.column(2, counts.toArray(Element[]::new)));
        }
        return Ui.card(Ui.header("Barn clues"), rows);
    }
}
