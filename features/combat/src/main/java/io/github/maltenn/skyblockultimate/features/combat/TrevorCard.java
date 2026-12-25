package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;

record TrevorCard(String rarity, String zone, boolean inside, Long zoneDistance, String animal,
        Long animalDistance, Long height, Long spotDistance, Long seconds, long pelts, long rate) {
    static TrevorCard preview() {
        return new TrevorCard("Elusive", "Mushroom Gorge", true, null, "Horse", 12L, 82L, 41L, 192L, 42, 310);
    }

    Element render() {
        var rows = new ArrayList<Element>();
        if (animal != null) rows.add(Ui.row("Animal", animal + distance(animalDistance), Tone.SUCCESS));
        if (!zone.isEmpty()) {
            if (inside) rows.add(Ui.row("In zone", zone, Tone.SUCCESS));
            else rows.add(Ui.row("Go to", zone + distance(zoneDistance), Tone.NEUTRAL));
        }
        // Once the animal is in sight the estimates only repeat it.
        if (animal == null && height != null) rows.add(Ui.row("Height", "~" + height + " m", Tone.NEUTRAL));
        if (animal == null && spotDistance != null) rows.add(Ui.row("Spot", "~" + spotDistance + " m", Tone.ACCENT));
        if (seconds != null && seconds > 0) {
            rows.add(Ui.row("Time", seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "")
                    + seconds % 60 + " left", Tone.NEUTRAL));
        }
        if (pelts > 0) rows.add(Ui.row("Pelts", "+" + pelts + Ui.perHour(rate, Long.toString(rate)), Tone.SUCCESS));
        return Ui.card(rarity.isEmpty() ? Ui.header("Trevor hunt")
                : Ui.header("Trevor hunt", Ui.value(rarity, Tone.ACCENT)), rows);
    }

    private static String distance(Long blocks) {
        return blocks == null ? "" : " · " + blocks + " m";
    }
}
