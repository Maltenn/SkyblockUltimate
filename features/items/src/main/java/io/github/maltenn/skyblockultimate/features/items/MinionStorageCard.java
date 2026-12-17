package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.Format.shortNumber;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

final class MinionStorageCard {
    private MinionStorageCard() {}

    static Element panel(MinionStorageReading reading, XpRates.Estimate xp, ProductionEstimate output,
                         Optional<XpRates.Rate> mainRate, boolean turbo) {
        var rows = new ArrayList<Element>();
        var header = Ui.header("Storage");
        int missing = xp.unknown().size();
        if (xp.totals().isEmpty()) {
            rows.add(Ui.hint("Collect once to learn the XP"));
        } else {
            String text = xp.totals().entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .map(e -> shortNumber(e.getValue()) + " " + e.getKey() + " XP")
                    .collect(Collectors.joining(", "));
            header = Ui.header("Storage", missing == 0 ? Ui.value(text, Tone.SUCCESS)
                    : Ui.value("≈ " + text + "+", Tone.NEUTRAL));
        }
        if (output.actionsPerHour() > 0) {
            rows.add(Ui.row("Actions", shortNumber(output.actionsPerHour()) + "/h"));
            rows.add(Ui.row("Items", "≈ " + shortNumber(output.itemsPerHour()) + "/h"));
            output.coinsPerHour().ifPresent(c -> rows.add(Ui.row("Coins", "≈ " + Format.coins(c) + "/h")));
        }
        if (reading.full()) {
            rows.add(Ui.row("Full in", "Full", Tone.DANGER));
        } else if (output.hoursToFull().isPresent()) {
            long minutes = output.minutes();
            rows.add(Ui.row("Full in", minutes / 60 + " h " + minutes % 60 + " m",
                    output.hoursToFull().getAsDouble() < 1 ? Tone.WARNING : Tone.NEUTRAL));
        }
        if (output.itemsPerHour() > 0) {
            mainRate.ifPresent(r -> rows.add(Ui.row("XP rate",
                    "≈ " + shortNumber(output.itemsPerHour() * r.xpPerItem()) + " " + r.skill() + " XP/h")));
        }
        if (missing > 0) rows.add(Ui.hint(missing + (missing == 1 ? " item type" : " item types") + " not learned yet"));
        if (turbo) rows.add(Ui.hint("Derpy: output doubled"));
        return Ui.card(header, rows);
    }

    static Element hover(MenuItem item, Optional<XpRates.Rate> rate) {
        return Ui.card(Ui.header(item.name()), rate.map(r ->
                Ui.row(r.skill() + " XP", "≈ " + shortNumber(item.count() * r.xpPerItem())))
                .orElseGet(() -> Ui.hint("XP not learned yet")));
    }
}
