package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import java.util.function.ToLongFunction;

final class GreenhouseLayoutCard {
    private static final int ROWS = 4;

    private GreenhouseLayoutCard() {}

    /** For the HUD editor. */
    static Element preview() {
        var wheat = GreenhouseCrop.item("SEEDS").orElseThrow();
        var cactus = GreenhouseCrop.item("CACTUS").orElseThrow();
        var spots = new ArrayList<GreenhousePlan.Spot>();
        for (int x = 0; x < 8; x++) spots.add(new GreenhousePlan.Spot(x, 0, x < 5 ? wheat : cactus, false));
        var planted = List.of(new GreenhouseCheck.Seen(0, 0, wheat), new GreenhouseCheck.Seen(1, 0, wheat));
        return draw(GreenhouseCheck.of(new GreenhousePlan(spots), planted), Optional.empty(), crop -> crop == wheat ? 64 : 1);
    }

    /** @param held shown first when it is still wanted */
    static Element draw(GreenhouseCheck check, Optional<GreenhouseCrop> held, ToLongFunction<GreenhouseCrop> have) {
        var rows = new ArrayList<Element>();
        var missing = new ArrayList<>(check.missing().entrySet());
        missing.sort(Comparator.comparing(e -> held.filter(e.getKey()::same).isEmpty()));
        for (var entry : missing.subList(0, Math.min(ROWS, missing.size()))) {
            var crop = entry.getKey();
            long need = entry.getValue();
            long got = crop.name().equals("Fire") ? need : have.applyAsLong(crop);
            rows.add(got >= need ? Ui.itemRow(crop.item(), crop.name(), "" + need)
                    : Ui.itemRow(crop.item(), crop.name(), need + ", have " + got, Tone.WARNING));
        }
        if (missing.size() > ROWS) rows.add(Ui.hint(missing.size() - ROWS + " more kinds"));
        if (check.wrong() > 0) rows.add(Ui.row("Wrong", "" + check.wrong(), Tone.DANGER));
        return Ui.card(Ui.header("Layout", Ui.value(check.done(false) + "/" + check.total(false))), rows);
    }
}
