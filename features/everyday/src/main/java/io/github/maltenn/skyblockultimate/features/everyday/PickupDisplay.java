package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class PickupDisplay {
    record Panel(List<PickupBook.Row> rows, boolean session, double total, double hourly, boolean npc) {
        double window() {
            return rows.stream().mapToDouble(PickupBook.Row::value).sum();
        }
    }

    static Panel preview() {
        return new Panel(List.of(
                new PickupBook.Row("ENCHANTED_DIAMOND", "Enchanted Diamond", 160, 230400, true, 0),
                new PickupBook.Row("ZOMBIE_HEART", "Zombie Heart", 1, 21000, false, 0),
                new PickupBook.Row("ROTTEN_FLESH", "Rotten Flesh", -12, -24, false, 0)),
                true, 4100000, 9800000, false);
    }

    static Element content(ValueReader reader) {
        Panel panel = reader.get(PickupLog.PANEL).orElse(null);
        if (panel == null || panel.rows().isEmpty()) {
            return Ui.card("Pickups", Ui.hint("Pick something up"));
        }
        List<Element> rows = new ArrayList<>();
        for (var row : panel.rows()) {
            String name = row.name() + (row.sack() ? " (sack)" : "");
            String text = String.format(Locale.US, "%+,d", row.amount());
            if (row.value() != 0) text += " · " + Format.shortNumber(row.value()) + " coins";
            else if (panel.npc()) text += " · ?";
            if (row.perMinute() > 0) text += " · " + Format.shortNumber(row.perMinute()) + "/min";
            Tone tone = row.amount() > 0 ? Tone.SUCCESS : Tone.DANGER;
            rows.add(row.id().isEmpty() ? Ui.row(name, text, tone)
                    : Ui.itemRow(row.id(), name, Span.of(text, tone.text())));
        }
        if (panel.session() && (!panel.npc() || panel.total() != 0)) rows.add(Ui.row("Session value", Format.shortNumber(panel.total())
                + Ui.perHour(panel.hourly(), Format.shortNumber(panel.hourly()))));
        String value = panel.rows().stream().anyMatch(row -> row.value() != 0)
                ? Format.shortNumber(panel.window()) + (panel.npc() ? " NPC" : " coins") : "";
        return Ui.card(Ui.header("Pickups", Ui.value(value, Tone.SUCCESS)), rows);
    }
}
