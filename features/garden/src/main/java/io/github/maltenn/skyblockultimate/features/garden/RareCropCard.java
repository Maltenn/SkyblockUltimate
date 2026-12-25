package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.garden.RareCropBook.Gap;
import io.github.maltenn.skyblockultimate.features.garden.RareCropBook.Panel;
import io.github.maltenn.skyblockultimate.features.garden.RareCropBook.Row;
import java.util.ArrayList;
import java.util.List;

final class RareCropCard {
    static final Panel PREVIEW = new Panel(List.of(
            new Row("Cropie", 3, 41L, new Gap(720000, 4200), null, 5100),
            new Row("Fermento", 1, 6L, new Gap(900000, 5400), null, 34850)),
            List.of(new Row("Rare", 2, 17L, new Gap(800000, 4800), null, 12300)), "Cropie");

    private RareCropCard() {}

    static Element render(Panel panel) {
        return render(panel, 0);
    }

    /** @param hourly what the worn armor should give an hour, 0 when unknown */
    static Element render(Panel panel, double hourly) {
        var lines = new ArrayList<Element>();
        for (Row row : panel.crops()) {
            lines.add(counts(row));
            if (row.name().equals(panel.last()) && row.since().millis() >= 60000) {
                lines.add(Ui.hint(row.since().millis() / 60000 + "m · "
                        + GardenHud.compact(row.since().breaks()) + " breaks ago"));
            }
        }
        if (!panel.tiers().isEmpty()) {
            lines.add(Ui.hint("Bonus drops"));
            panel.tiers().forEach(row -> lines.add(counts(row)));
        }
        if (!panel.crops().isEmpty() && panel.crops().getFirst().average() > 0) {
            lines.add(Ui.row("Average gap", GardenHud.compact(panel.crops().getFirst().average()) + " breaks", Tone.ACCENT));
        }
        if (hourly > 0) lines.add(Ui.row("Armor drops/h", "~" + (hourly < 10 ? hourly : Math.round(hourly))));
        if (lines.isEmpty()) lines.add(Ui.hint("No rare crops yet"));
        return Ui.card("Rare crops", lines.toArray(Element[]::new));
    }

    private static Element counts(Row row) {
        return Ui.row(row.name(), GardenHud.compact(row.session())
                + (row.total() == null ? "" : " · " + GardenHud.compact(row.total()) + " total"));
    }
}
