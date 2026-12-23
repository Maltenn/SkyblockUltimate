package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;

record VacuumCard(long pests, long goal, boolean away, PestBonus bonus) {
    Element render(ValueReader values) {
        var rows = new ArrayList<Element>();
        boolean ready = VacuumNotice.ready(pests, bonus, goal);
        var header = ready ? Ui.header("Vacuum", Ui.chip("Ready", Tone.SUCCESS)) : Ui.header("Vacuum");
        if (pests < goal) {
            rows.add(Ui.row("Pests in bag", pests + "/" + goal, Tone.NEUTRAL));
            rows.add(Ui.meter((float) pests / goal, Tone.ACCENT));
        } else {
            rows.add(Ui.row("Pests in bag", GardenHud.compact(pests), Tone.SUCCESS));
        }
        switch (bonus.state()) {
            case ACTIVE -> rows.add(Ui.row("Bonus", "+" + bonus.fortune() + " Fortune · " + bonus.time() + " left",
                    bonus.seconds() <= 120 ? Tone.WARNING : Tone.SUCCESS));
            case INACTIVE -> {
                rows.add(Ui.row("Bonus", "Inactive", Tone.NEUTRAL));
                rows.add(Ui.row("Hand in for", "+" + VacuumBag.fortune(pests) + " Fortune", Tone.SUCCESS));
            }
            case UNKNOWN -> { }
        }
        if (away) rows.add(Ui.hint("Vacuum not in inventory"));
        else GardenStereo.row(values, rows);
        return Ui.card(header, rows);
    }
}
