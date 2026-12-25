package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;

record GeckoCard(int combo, int hits, int filled, int percent, long health, long max, int mods, int deadline) {
    static final ValueKey<GeckoCard> KEY = ValueKey.of("world.gecko_card", GeckoCard.class);

    static HudWidget widget() {
        return HudWidget.builder("world.rift_gecko").name("Sun Gecko").takesTurns("world.rift_snake", 11)
                .placement(Placement.below(Id.of("world.rift_time"), 4)).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(KEY).isPresent())
                .content(v -> v.get(KEY).map(c -> c.render(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(KEY, new GeckoCard(3, 4, 6, 40, 180, 500, 2, 48)).build();
    }

    Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        if (hits >= 0) rows.add(Ui.row("Next combo", hits + (hits == 1 ? " hit" : " hits")));
        else if (filled >= 0) rows.add(Ui.row("Green squares", Integer.toString(filled)));
        if (health >= 0) rows.add(Ui.row("Health", health + "/" + max));
        if (expanded && deadline >= 0 && deadline <= 60) rows.add(Ui.row("Damage grows in", deadline + "s"));
        if (expanded && mods >= 0) rows.add(Ui.row("Modifiers", Integer.toString(mods)));
        if (percent >= 0) rows.add(Ui.meter(percent / 100f));
        return Ui.card(Ui.header("Sun Gecko", combo > 0 ? Ui.chip("×" + combo, Tone.SUCCESS) : Element.EMPTY), rows);
    }
}
