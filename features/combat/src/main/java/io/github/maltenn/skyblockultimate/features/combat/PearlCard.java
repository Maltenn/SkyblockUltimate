package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.world.Look;
import java.util.ArrayList;

record PearlCard(double distance, String pitch, String turn, long tenths, String miss, Tone tone) {
    static PearlCard preview() {
        return new PearlCard(32, "-68.0° · 2.1° low", "1.5° right", 37, null, Tone.NEUTRAL);
    }

    static Element content(ValueReader values) {
        return values.get(KuudraSpots.CARD).map(PearlCard::render).orElse(Element.EMPTY);
    }

    private static String degrees(double angle) {
        return Math.round(angle * 10) / 10.0 + "°";
    }

    static PearlCard guide(double distance, Double needed, Long duration, Look look,
                           double error, double turn, boolean ready, double yaw) {
        if (needed == null) return new PearlCard(distance, null, null, 0, null, Tone.WARNING);
        String pitch = degrees(needed);
        if (look != null) pitch += " · " + degrees(Math.abs(error)) + (error > 0 ? " low" : error < 0 ? " high" : "");
        String heading = look == null ? degrees(yaw)
                : degrees(Math.abs(turn)) + (turn > 0 ? " right" : turn < 0 ? " left" : "");
        return new PearlCard(distance, pitch, heading, duration, null, ready ? Tone.SUCCESS : Tone.NEUTRAL);
    }

    static PearlCard landing(double distance, long left, String miss) {
        return new PearlCard(distance, null, null, left, miss, Tone.NEUTRAL);
    }

    private Element render() {
        var rows = new ArrayList<Element>();
        String time = tenths / 10.0 + "s";
        if (miss != null) {
            rows.add(Ui.row("Lands", "in " + time));
            rows.add(Ui.row("Miss", miss));
        } else if (pitch == null) {
            rows.add(Ui.row("Aim", "Out of reach", tone));
        } else {
            rows.add(Ui.row("Pitch", pitch));
            rows.add(Ui.row("Turn", turn));
            rows.add(Ui.row("Flight time", time));
        }
        return Ui.card(Ui.header("Pearl", Ui.value((tone == Tone.SUCCESS ? "Throw now · " : "") + distance + " m", tone)), rows);
    }
}
