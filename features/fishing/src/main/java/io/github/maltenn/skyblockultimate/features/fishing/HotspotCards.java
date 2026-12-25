package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;

final class HotspotCards {
    private HotspotCards() {}

    record Row(String label, long metres) {}
    record Card(boolean inside, Row main, double outside, String radar, long distance, List<Row> others, int learned) {}

    static HudWidget widget() {
        return HudWidget.builder("fishing.hotspots").name("hud.fishing.hotspots")
                .placement(Placement.below(Id.of("fishing.barn_timer"), 4))
                .show(Show.WHEN_ACTIVE).activity(Hotspots.CARD).happening(v -> v.get(Hotspots.CARD).isPresent())
                .content(HotspotCards::content)
                .preview(Hotspots.CARD, new Card(true, new Row("Sea Creature Chance +5", 12), 0,
                        "guess", 86, List.of(new Row("Fishing Speed +15", 31)), 2)).build();
    }

    private static Element content(ValueReader values) {
        Card c = values.get(Hotspots.CARD).orElse(null);
        if (c == null) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        if (c.inside) rows.add(Ui.row(c.main.label, "", Tone.SUCCESS));
        else if (c.main != null) {
            rows.add(Ui.row("Nearest", c.main.label + " · " + c.main.metres + " m"));
            if (c.outside > 0 && c.outside <= 3)
                rows.add(Ui.row("Bobber", c.outside + " m outside", Tone.WARNING));
        }
        if (c.radar != null) {
            String prefix = switch (c.radar) {
                case "seen" -> "seen here · ";
                case "guess" -> "about ";
                default -> "";
            };
            rows.add(Ui.row("Radar", prefix + c.distance + " m", Tone.INFO));
        }
        if (values.get(HudWidget.EXPANDED).orElse(false)) {
            for (Row row : c.others) rows.add(Ui.row(row.label, row.metres + " m"));
            if (c.learned > 0) rows.add(Ui.hint(c.learned + (c.learned == 1 ? " spot" : " spots") + " seen here before"));
        }
        return Ui.card(c.inside ? Ui.header("Hotspot", Ui.chip("In", Tone.SUCCESS)) : Ui.header("Hotspot"), rows);
    }
}
