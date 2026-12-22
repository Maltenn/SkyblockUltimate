package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;

record WormholeCard(boolean inside, long nearest, double outside, List<Long> others, int learned) {
    static HudWidget widget() {
        return HudWidget.builder("fishing.wormholes").name("hud.fishing.wormholes")
                .placement(Placement.below(Id.of("fishing.barn_timer"), 4)).takesTurns("fishing.hotspots", 20)
                .show(Show.WHEN_ACTIVE).activity(Wormholes.CARD).happening(v -> v.get(Wormholes.CARD).isPresent())
                .content(v -> v.get(Wormholes.CARD).map(c -> c.content(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(Wormholes.CARD, new WormholeCard(false, 12, 1.5, List.of(21L), 3)).build();
    }

    private Element content(boolean details) {
        List<Element> rows = new ArrayList<>();
        if (!inside) {
            rows.add(Ui.row("Nearest", nearest + " m"));
            if (outside > 0) rows.add(Ui.row("Bobber", outside + " m outside", Tone.WARNING));
        }
        if (details) {
            for (long metres : others) rows.add(Ui.row("Other wormhole", metres + " m"));
            if (learned > 0) rows.add(Ui.hint(learned + (learned == 1 ? " spot" : " spots") + " seen here before"));
        }
        return Ui.card(inside ? Ui.header("Wormhole", Ui.chip("In", Tone.SUCCESS)) : Ui.header("Wormhole"), rows);
    }
}
