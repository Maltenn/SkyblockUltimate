package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;

record RescueCard(String faction, String tier, String place, int stop, int stops, long caught, boolean learning, String layout) {
    static RescueCard preview() { return new RescueCard("barbarian", "C", "", 4, 18, 1, false, ""); }

    Element render() {
        var rows = new ArrayList<Element>();
        if (faction.isEmpty()) rows.add(Ui.row("Faction", "open the tab list", Tone.WARNING));
        if (!place.isEmpty()) rows.add(Ui.row("Go to", "Undercover Agent · " + place, Tone.ACCENT));
        else if (stop > 0) rows.add(Ui.row("Stop", stop + " of " + stops, Tone.ACCENT));
        else if (learning) rows.add(Ui.row("Route", "learning from this run", Tone.NEUTRAL));
        rows.add(Ui.row("Tier", tier.isEmpty() ? "open Rescue menu" : tier, Tone.NEUTRAL));
        if (!layout.isEmpty()) rows.add(Ui.row("Layout", layout + " of 2", Tone.NEUTRAL));
        if (caught > 0) rows.add(Ui.row("Caught", Long.toString(caught), Tone.WARNING));
        return Ui.card(Ui.header("Rescue mission", Ui.value(faction.isEmpty() ? "" : Character.toUpperCase(faction.charAt(0)) + faction.substring(1), Tone.ACCENT)), rows);
    }
}
