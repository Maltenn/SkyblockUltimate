package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;

record FlowCard(long blocks, long bonus, long tenths, long best, long warning, boolean direct, boolean record) {
    Element render(boolean details) {
        if (blocks == 0) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        Tone time = tenths <= 10 ? Tone.DANGER : tenths <= warning * 10 ? Tone.WARNING : Tone.NEUTRAL;
        rows.add(Ui.row("About +" + bonus + " Mining Speed", tenths / 10 + "." + tenths % 10 + "s left", time));
        if (record) rows.add(Ui.chip("New best", Tone.SUCCESS));
        if (details) {
            rows.add(Ui.meter(blocks / 200f));
            rows.add(Ui.row("Best streak", best + " " + Plural.of(best, "block")));
            if (direct) rows.add(Ui.hint("Only blocks you break"));
        }
        return Ui.card(Ui.header("Flowstate", blocks >= 200 ? Ui.value(blocks + " blocks", Tone.SUCCESS)
                : Ui.value(blocks + "/200 blocks", Tone.NEUTRAL)), rows);
    }
}
