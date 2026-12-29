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
        return HudWidget.builder("fishing.hotspots").hiddenByDefault().name("hud.fishing.hotspots")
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
        if (c.main != null) {
            rows.add(bonus(c.main.label));
            if (!c.inside && c.outside > 0 && c.outside <= 3)
                rows.add(Ui.row("Bobber", c.outside + " m outside", Tone.WARNING));
        }
        if (c.radar != null) {
            String prefix = switch (c.radar) {
                case "guess" -> "~";
                default -> "";
            };
            rows.add(Ui.row("Radar", prefix + c.distance + " m" + (c.radar.equals("seen") ? " · seen here" : "")));
        }
        if (values.get(HudWidget.EXPANDED).orElse(false)) {
            for (Row row : c.others) rows.add(Ui.row(row.label, row.metres + " m"));
            if (c.learned > 0) rows.add(Ui.hint(c.learned + (c.learned == 1 ? " spot" : " spots") + " seen here before"));
        }
        var header = c.inside ? Ui.header("Hotspot", Ui.chip("Inside", Tone.SUCCESS))
                : c.main != null ? Ui.header("Hotspot", Ui.value(c.main.metres + " m")) : Ui.header("Hotspot");
        return Ui.card(header, rows);
    }

    /** "Sea Creature Chance +5" as label and value; nothing while the bonus is not read yet. */
    private static Element bonus(String label) {
        int amount = label.indexOf(" +");
        if (amount >= 0) return Ui.row(label.substring(0, amount), label.substring(amount + 1));
        return label.equals(HotspotRead.Bonus.UNKNOWN.label()) ? Element.EMPTY : Ui.row("Bonus", label);
    }
}
