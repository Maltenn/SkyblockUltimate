package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;

record BacteCard(int phase, long health, long max, int count, long distance, long seconds, long kills, long best) {
    static final ValueKey<BacteCard> KEY = ValueKey.of("world.bacte_card", BacteCard.class);

    static HudWidget widget() {
        return HudWidget.builder("world.rift_bacte").name("Bacte").takesTurns("world.rift_snake", 10)
                .placement(Placement.below(Id.of("world.rift_time"), 4)).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(KEY).isPresent())
                .content(v -> v.get(KEY).map(c -> c.render(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(KEY, new BacteCard(3, 800, 1000, 2, 9, 68, 4, 134)).build();
    }

    static String time(long seconds) {
        return (seconds >= 60 ? seconds / 60 + "m " : "") + seconds % 60 + "s";
    }

    Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        if (health > 0) rows.add(Ui.row("Health", health + (max > 0 ? "/" + max : "")));
        if (count > 0) rows.add(Ui.row("Tentacles", count + " · " + distance + " m"));
        if (seconds > 0) rows.add(Ui.row("Time", time(seconds)));
        if (expanded && kills > 0) rows.add(Ui.row("Kills", Long.toString(kills)));
        if (expanded && best > 0) rows.add(Ui.row("Best", time(best)));
        return Ui.card(Ui.header("Bacte", Ui.chip(phase + "/5", Tone.SUCCESS)), rows);
    }
}
