package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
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
        // Inside, the scoreboard names the zone twice already.
        if (!zone.isEmpty() && !inside) rows.add(Ui.row("Go to", zone + distance(zoneDistance), Tone.NEUTRAL));
        // Once the animal is in sight the estimates only repeat it.
        if (animal == null && height != null) rows.add(Ui.row("Height", "~" + height + " m", Tone.NEUTRAL));
        if (animal == null && spotDistance != null) rows.add(Ui.row("Likely spot", "~" + spotDistance + " m", Tone.NEUTRAL));
        if (seconds != null && seconds > 0) {
            rows.add(Ui.row("Time", SkyblockCalendar.countdown(seconds) + " left"));
        }
        if (pelts > 0) rows.add(Ui.symbolRow("Pelts", "+" + pelts + Ui.perHour(rate, Long.toString(rate)), Tone.SUCCESS));
        if (rows.isEmpty()) return Element.EMPTY;
        return Ui.card(rarity.isEmpty() ? Ui.header("Trevor hunt")
                : Ui.header("Trevor hunt", rarityWord()), rows);
    }

    /** Trevor's five ranks go up like the first five item rarities, and wear their colours. */
    private Element rarityWord() {
        var rank = switch (rarity) {
            case "Untrackable" -> Rarity.UNCOMMON;
            case "Undetected" -> Rarity.RARE;
            case "Endangered" -> Rarity.EPIC;
            case "Elusive" -> Rarity.LEGENDARY;
            default -> Rarity.COMMON;
        };
        return Element.text(new Span(rarity, ColorRef.rgb(rank.rgb()), true));
    }

    private static String distance(Long blocks) {
        return blocks == null ? "" : " · " + blocks + " m";
    }
}
