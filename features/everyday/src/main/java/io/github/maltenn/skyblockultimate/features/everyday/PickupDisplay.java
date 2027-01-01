package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;

final class PickupDisplay {
    record Panel(List<PickupBook.Row> rows, boolean session, double total, double hourly, boolean npc) {
        double window() {
            double sum = 0;
            for (var row : rows) sum += row.value();
            return sum;
        }
    }

    /** The picture of the coins, which are no item. */
    static final String COINS = "gold_nugget";

    static Panel preview() {
        return new Panel(List.of(
                new PickupBook.Row("ENCHANTED_DIAMOND", "Enchanted Diamond", 160, 230400, true, 0),
                new PickupBook.Row("ZOMBIE_HEART", "Zombie's Heart", 1, 21000, false, 0),
                new PickupBook.Row("ROTTEN_FLESH", "Rotten Flesh", -12, -24, false, 0)),
                true, 4100000, 9800000, false);
    }

    /** The lines of the last card. A pickup changes one of them, and the others are used again. */
    private List<PickupBook.Row> drawn = List.of();
    private List<Element> lines = List.of();
    private boolean drawnNpc;

    static Element content(ValueReader reader) {
        return new PickupDisplay().draw(reader);
    }

    Element draw(ValueReader reader) {
        Panel panel = reader.get(PickupLog.PANEL).orElse(null);
        if (panel == null || panel.rows().isEmpty()) {
            return Element.EMPTY; // nothing to say yet
        }
        List<Element> rows = new ArrayList<>();
        boolean priced = false;
        for (var row : panel.rows()) {
            int known = panel.npc() == drawnNpc ? drawn.indexOf(row) : -1;
            rows.add(known >= 0 ? lines.get(known) : line(row, panel.npc()));
            priced |= row.value() != 0;
        }
        drawn = panel.rows();
        drawnNpc = panel.npc();
        lines = List.copyOf(rows);
        if (panel.session() && (!panel.npc() || panel.total() != 0)) rows.add(Ui.row("Session value", Format.shortNumber(panel.total())
                + Ui.perHour(panel.hourly(), Format.shortNumber(panel.hourly()))));
        String value = priced
                ? Format.shortNumber(panel.window()) + (panel.npc() ? " NPC coins" : " coins") : "";
        return Ui.card(Ui.header("Pickups", Ui.value(value, Tone.SUCCESS)), rows);
    }

    private static Element line(PickupBook.Row row, boolean npc) {
        String name = row.name() + (row.sack() ? " (sack)" : "");
        boolean coins = row.id().equals(COINS);
        Tone tone = row.amount() > 0 ? Tone.SUCCESS : Tone.DANGER;
        Element amount = Ui.value(coins ? "+" + Format.shortNumber(row.amount()) : Format.signed(row.amount()), tone);
        Element value = Ui.value(coins ? "" : row.value() != 0
                ? Format.shortNumber(row.value()).replace('-', '−') + " coins" : npc ? "?" : "", tone);
        Element pace = Ui.value(row.perMinute() > 0 ? Format.shortNumber(row.perMinute()) + "/min" : "");
        return row.id().isEmpty() ? Ui.columns(name, amount, value, pace)
                : Ui.itemColumns(row.id(), name, amount, value, pace);
    }
}
